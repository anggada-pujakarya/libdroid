#!/usr/bin/env python3
"""
LibDroid daily auto-pilot content pipeline.

Runs from GitHub Actions (.github/workflows/daily-update.yml) at 23:07, 04:37 and 12:00 WIB,
early enough for the app's 07:05 WIB sync even when GitHub starts the runs hours late:

  1. Fetch authoritative Android sources (JSON, official pages, RSS feeds).
  2. Compare content signatures and seen links against data/state.json.
  3. Only when genuinely new Android news is detected, ask Gemini
     (GEMINI_MODEL, default "gemini-4-hydrogen") for structured JSON:
     new/updated topic cards in EN + ID across Normies / Enthusiast / Developer,
     plus refreshed Next-Update Radar entries.
  4. Apply deterministic facts (latest patch level, next bulletin date, EOL
     status), validate against data/bulletin.schema.json, write
     data/bulletin.json + data/state.json. The workflow commits them to main.

The API key only ever lives in GitHub Secrets; the APK just downloads
data/bulletin.json.

Usage:
  python scripts/fetch_and_generate.py            # normal daily run
  python scripts/fetch_and_generate.py --force    # call Gemini even if nothing changed
  python scripts/fetch_and_generate.py --dry-run  # print decisions, write nothing
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import html
import json
import logging
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from datetime import date, datetime, timedelta
from email.utils import parsedate_to_datetime
from pathlib import Path
from typing import Any, Literal, Optional
from zoneinfo import ZoneInfo

import jsonschema
import requests
from bs4 import BeautifulSoup
from pydantic import BaseModel, Field, ValidationError

ROOT = Path(__file__).resolve().parent.parent
DATA_DIR = ROOT / "data"
BULLETIN_PATH = DATA_DIR / "bulletin.json"
STATE_PATH = DATA_DIR / "state.json"
SCHEMA_PATH = DATA_DIR / "bulletin.schema.json"

WIB = ZoneInfo("Asia/Jakarta")
DEFAULT_MODEL = "gemini-4-hydrogen"
USER_AGENT = "LibDroidBot/1.0 (+https://github.com/anggada-pujakarya/libdroid)"
MAX_NEW_ITEMS = 12
MAX_SEEN_LINKS = 600

log = logging.getLogger("libdroid")


# --------------------------------------------------------------------------- sources

@dataclass(frozen=True)
class Source:
    name: str
    url: str
    kind: Literal["eol-json", "html", "rss", "wiki-json"]
    official: bool = False


SOURCES: list[Source] = [
    Source("endoflife", "https://endoflife.date/api/v1/products/android", "eol-json", official=True),
    Source("aosp-build-numbers", "https://source.android.com/docs/setup/reference/build-numbers", "html", official=True),
    Source("aosp-security-bulletin", "https://source.android.com/docs/security/bulletin", "html", official=True),
    Source("dev-latest-updates", "https://developer.android.com/latest-updates", "html", official=True),
    Source("dev-blog", "https://developer.android.com/blog", "html", official=True),
    Source("android-18-release-notes", "https://developer.android.com/about/versions/18/release-notes", "html", official=True),
    Source("google-blog-android", "https://blog.google/products-and-platforms/platforms/android/rss/", "rss", official=True),
    Source("wikipedia-version-history", "https://en.wikipedia.org/api/rest_v1/page/summary/Android_version_history", "wiki-json"),
    Source("9to5google-android", "https://9to5google.com/guides/android/feed/", "rss"),
    Source("android-authority", "https://www.androidauthority.com/feed/", "rss"),
    Source("android-police", "https://www.androidpolice.com/feed/", "rss"),
]

# A news item must mention Android *and* something release-related to be worth a Gemini call.
ANDROID_RE = re.compile(r"\bandroid\b", re.I)
RELEASE_RE = re.compile(
    r"android\s*1[6-9]\b|android\s*2\d\b|\bqpr\s*\d?\b|pixel (feature )?drop|security (patch|bulletin|update)|"
    r"\bbeta\b|\bcanary\b|platform stability|api (level )?3[7-9]|one ui\s*\d+|material 3|"
    r"feature drop|rollout|rolling out|release date|rumou?r|leak",
    re.I,
)


@dataclass
class NewsItem:
    source: str
    title: str
    link: str
    published: str = ""
    summary: str = ""
    image: Optional[str] = None
    official: bool = False

    def as_prompt(self) -> dict[str, Any]:
        return {
            "source": self.source,
            "official": self.official,
            "title": self.title,
            "link": self.link,
            "published": self.published,
            "summary": self.summary[:900],
            "image": self.image,
        }


@dataclass
class FetchResult:
    source: Source
    ok: bool
    signature: str = ""
    text_excerpt: str = ""
    items: list[NewsItem] = field(default_factory=list)
    payload: Any = None


def http_get(url: str, timeout: int = 30) -> requests.Response:
    last_error: Exception | None = None
    for _ in range(2):
        try:
            response = requests.get(
                url,
                timeout=timeout,
                headers={"User-Agent": USER_AGENT, "Accept": "*/*"},
            )
            response.raise_for_status()
            return response
        except requests.RequestException as error:  # noqa: PERF203 - tiny retry loop
            last_error = error
    raise RuntimeError(f"GET {url} failed: {last_error}")


def sha(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def clean_text(raw: str) -> str:
    text = BeautifulSoup(raw or "", "html.parser").get_text(" ", strip=True)
    return re.sub(r"\s+", " ", html.unescape(text)).strip()


def first_img(raw_html: str) -> Optional[str]:
    match = re.search(r"<img[^>]+src=[\"'](https://[^\"']+)[\"']", raw_html or "", re.I)
    return match.group(1) if match else None


def parse_feed(xml_text: str, source: Source) -> list[NewsItem]:
    """Minimal RSS 2.0 / Atom parser (no extra dependency)."""
    items: list[NewsItem] = []
    try:
        root = ET.fromstring(xml_text.encode("utf-8") if isinstance(xml_text, str) else xml_text)
    except ET.ParseError as error:
        log.warning("Feed parse error for %s: %s", source.name, error)
        return items

    def local(tag: str) -> str:
        return tag.rsplit("}", 1)[-1]

    entries = [el for el in root.iter() if local(el.tag) in ("item", "entry")]
    for entry in entries[:40]:
        fields: dict[str, Any] = {"title": "", "link": "", "published": "", "summary": "", "image": None}
        for child in entry:
            name = local(child.tag)
            text = (child.text or "").strip()
            if name == "title":
                fields["title"] = clean_text(text)
            elif name == "link":
                href = child.attrib.get("href")
                if href and child.attrib.get("rel", "alternate") == "alternate":
                    fields["link"] = href
                elif text:
                    fields["link"] = text
            elif name in ("pubDate", "published", "updated") and not fields["published"]:
                fields["published"] = text
            elif name in ("content", "thumbnail") and child.attrib.get("url", "").startswith("https://"):
                # media:content / media:thumbnail carry the image in a url attribute
                if child.attrib.get("medium", "image") == "image":
                    fields["image"] = fields["image"] or child.attrib["url"]
            elif name in ("description", "summary", "encoded", "content"):
                if not fields["image"]:
                    fields["image"] = first_img(text)
                if text and (not fields["summary"] or name == "description"):
                    fields["summary"] = clean_text(text)
            elif name == "enclosure" and child.attrib.get("type", "").startswith("image/"):
                url = child.attrib.get("url", "")
                if url.startswith("https://"):
                    fields["image"] = fields["image"] or url
        if fields["title"] and fields["link"]:
            items.append(NewsItem(source=source.name, official=source.official, **fields))
    return items


def html_signature(raw_html: str) -> tuple[str, str]:
    """Signature from headings + table rows: stable against timestamps/ads, sensitive to new releases."""
    soup = BeautifulSoup(raw_html, "html.parser")
    for tag in soup(["script", "style", "nav", "footer", "header", "noscript", "devsite-feedback"]):
        tag.decompose()
    main = soup.find("main") or soup.find("article") or soup.body or soup
    parts: list[str] = []
    for el in main.find_all(["h1", "h2", "h3", "tr"])[:400]:
        text = re.sub(r"\s+", " ", el.get_text(" ", strip=True))
        if text:
            parts.append(text)
    signature_text = "\n".join(parts)
    excerpt = re.sub(r"\s+", " ", main.get_text(" ", strip=True))[:3500]
    return sha(signature_text), excerpt


def fetch_source(source: Source) -> FetchResult:
    try:
        response = http_get(source.url)
        if source.kind == "eol-json":
            payload = response.json()
            releases = extract_eol_releases(payload)
            compact = sorted(
                (r.get("name", ""), str(r.get("isEol")), str(r.get("eolFrom")), str((r.get("latest") or {}).get("name")))
                for r in releases
            )
            return FetchResult(source, True, signature=sha(json.dumps(compact)), payload=payload,
                               text_excerpt=json.dumps(compact)[:2000])
        if source.kind == "wiki-json":
            payload = response.json()
            extract = payload.get("extract", "")
            return FetchResult(source, True, signature=sha(extract), text_excerpt=extract[:2000], payload=payload)
        if source.kind == "rss":
            items = parse_feed(response.text, source)
            return FetchResult(source, True, signature=sha("\n".join(i.link for i in items)), items=items)
        signature, excerpt = html_signature(response.text)
        return FetchResult(source, True, signature=signature, text_excerpt=excerpt, payload=response.text)
    except Exception as error:  # noqa: BLE001 - one bad source must not stop the run
        log.warning("Source %s failed: %s", source.name, error)
        return FetchResult(source, False)


def extract_eol_releases(payload: Any) -> list[dict[str, Any]]:
    if isinstance(payload, dict):
        result = payload.get("result", payload)
        if isinstance(result, dict) and isinstance(result.get("releases"), list):
            return [r for r in result["releases"] if isinstance(r, dict)]
    if isinstance(payload, list):  # legacy API shape
        return [{"name": r.get("cycle"), "isEol": bool(r.get("eol")) if not isinstance(r.get("eol"), str) else r.get("eol") <= date.today().isoformat(), **r}
                for r in payload if isinstance(r, dict)]
    return []


# --------------------------------------------------------------------------- deterministic facts

def now_wib() -> datetime:
    return datetime.now(WIB).replace(microsecond=0)


def wib_iso(moment: datetime) -> str:
    return moment.astimezone(WIB).isoformat(timespec="seconds")


def first_monday(year: int, month: int) -> date:
    day = date(year, month, 1)
    return day + timedelta(days=(0 - day.weekday()) % 7)


def next_bulletin_date(today: date) -> date:
    """Android Security Bulletins usually publish on the first Monday of the month."""
    candidate = first_monday(today.year, today.month)
    if candidate >= today:
        return candidate
    year, month = (today.year + 1, 1) if today.month == 12 else (today.year, today.month + 1)
    return first_monday(year, month)


def latest_patch_from_bulletin(raw_html: str | None, today: date) -> Optional[str]:
    if not raw_html:
        return None
    found = {m for m in re.findall(r"\b(20\d{2}-\d{2}-0[15])\b", raw_html)}
    valid = sorted(d for d in found if d <= today.isoformat())
    if not valid:
        return None
    latest = valid[-1]
    # Prefer the complete "-05" level of the latest month when present.
    month_prefix = latest[:8]
    return month_prefix + "05" if (month_prefix + "05") in valid else latest


def apply_deterministic_facts(bulletin: dict, results: dict[str, FetchResult], today: date) -> None:
    radar = bulletin["radar"]

    patch = latest_patch_from_bulletin(
        results.get("aosp-security-bulletin", FetchResult(SOURCES[0], False)).payload, today
    )
    if patch and patch > radar.get("latestPatch", ""):
        log.info("Latest patch level updated: %s -> %s", radar.get("latestPatch"), patch)
        radar["latestPatch"] = patch

    upcoming = next_bulletin_date(today)
    month_en = upcoming.strftime("%B %Y")
    month_id = f"{ID_MONTHS[upcoming.month - 1]} {upcoming.year}"
    day_en = f"{upcoming.strftime('%a')} {upcoming.day} {upcoming.strftime('%b %Y')}"
    day_id = f"Senin {upcoming.day} {ID_MONTHS_SHORT[upcoming.month - 1]} {upcoming.year}"
    level = f"{upcoming.year}-{upcoming.month:02d}"
    patch_item = {
        "id": "next-security-patch",
        "kind": "patch",
        "title": {"en": "Next monthly security patch", "id": "Patch keamanan bulanan berikutnya"},
        "window": {
            "en": f"{month_en} bulletin · expected {day_en} (levels {level}-01 / {level}-05)",
            "id": f"Buletin {month_id} · diperkirakan {day_id} (level {level}-01 / {level}-05)",
        },
        "targetDate": upcoming.isoformat(),
        "status": "cadence",
        "detail": {
            "en": f"Google usually publishes the Android Security Bulletin on the first Monday of the month. Latest published level: {radar['latestPatch']}. Samsung and other makers ship on their own schedule afterwards.",
            "id": f"Google biasanya merilis Buletin Keamanan Android pada Senin pertama tiap bulan. Level terbaru yang sudah terbit: {radar['latestPatch']}. Samsung dan produsen lain mengirim sesuai jadwal masing-masing setelahnya.",
        },
    }
    items = [i for i in radar.get("items", []) if i.get("id") != "next-security-patch"]
    radar["items"] = [patch_item] + items

    # End-of-life status from endoflife.date.
    eol = results.get("endoflife")
    if eol and eol.ok:
        releases = extract_eol_releases(eol.payload)
        eol_names = {str(r.get("name")) for r in releases if r.get("isEol") is True}
        for version in bulletin["versions"]:
            major = version["number"].split()[0].split("–")[0]
            if version.get("section") == "older" and major in eol_names and version.get("support") != "eol":
                log.info("Marking Android %s as end-of-life", major)
                version["support"] = "eol"
                version["supportNote"] = {
                    "en": "No longer receives security updates.",
                    "id": "Sudah tidak menerima pembaruan keamanan.",
                }


ID_MONTHS = ["Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus",
             "September", "Oktober", "November", "Desember"]
ID_MONTHS_SHORT = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"]


# --------------------------------------------------------------------------- change detection

def detect_changes(results: dict[str, FetchResult], state: dict) -> tuple[list[NewsItem], list[dict], bool]:
    """Returns (new news items, changed official pages, is_bootstrap)."""
    bootstrap = not state.get("sources")
    seen = set(state.get("seenLinks", []))
    new_items: list[NewsItem] = []
    changed_pages: list[dict] = []

    for name, result in results.items():
        if not result.ok:
            continue
        previous = state.get("sources", {}).get(name, {}).get("hash")
        if result.source.kind == "rss":
            for item in result.items:
                if item.link in seen:
                    continue
                blob = f"{item.title} {item.summary}"
                if ANDROID_RE.search(blob) and (result.source.official or RELEASE_RE.search(blob)):
                    new_items.append(item)
        elif previous and previous != result.signature and result.source.official:
            changed_pages.append({
                "source": name,
                "url": result.source.url,
                "excerpt": result.text_excerpt[:2500],
            })

    def sort_key(item: NewsItem) -> float:
        try:
            return parsedate_to_datetime(item.published).timestamp()
        except (TypeError, ValueError, IndexError):
            try:
                return datetime.fromisoformat(item.published.replace("Z", "+00:00")).timestamp()
            except ValueError:
                return 0.0

    new_items.sort(key=sort_key, reverse=True)
    return new_items[:MAX_NEW_ITEMS], changed_pages, bootstrap


def updated_state(results: dict[str, FetchResult], state: dict, stamp: str, gemini_ran: bool,
                  pending_links: set[str] | None = None, pending_sources: set[str] | None = None) -> dict:
    """pending_* are items Gemini couldn't process; they stay 'unseen' so the next run retries them."""
    pending_links = pending_links or set()
    pending_sources = pending_sources or set()
    new_state = copy.deepcopy(state) if state else {}
    sources = new_state.setdefault("sources", {})
    seen: list[str] = list(new_state.get("seenLinks", []))
    seen_set = set(seen)
    for name, result in results.items():
        if not result.ok:
            continue
        if name not in pending_sources:
            sources[name] = {"hash": result.signature, "checkedAt": stamp}
        for item in result.items:
            if item.link not in seen_set and item.link not in pending_links:
                seen.append(item.link)
                seen_set.add(item.link)
    new_state["seenLinks"] = seen[-MAX_SEEN_LINKS:]
    new_state["lastRunWib"] = stamp
    if gemini_ran:
        new_state["lastGeminiRunWib"] = stamp
    return new_state


# --------------------------------------------------------------------------- Gemini structured output

class LText(BaseModel):
    en: str = Field(description="English text")
    id: str = Field(description="Natural Bahasa Indonesia text")


class LList(BaseModel):
    en: list[str]
    id: list[str]


class Persona(BaseModel):
    normies: LText = Field(description="Plain everyday language, zero jargon, relatable analogies")
    enthusiast: LText = Field(description="Power-user detail: hardware/ecosystem impact, comparisons")
    developer: LText = Field(description="Concise engineering detail: API levels, SDK/NDK, ART, Jetpack, behaviour changes, permissions")


class TopicOut(BaseModel):
    id: str = Field(description="kebab-case id, unique, prefixed with 'auto-'")
    versionId: str = Field(description="Existing version id, or the id of a version in newVersions")
    tag: str = Field(description="One of: Privacy, Security, Foldables, Large Screen, UI, Personalization, Performance, Beta, Connectivity, Audio, AI, Accessibility, Location, Media, Gaming, Notifications, Platform, Rumor")
    headline: LText
    summary: LText = Field(description="2-3 lines")
    pointers: LList = Field(description="3-4 scannable bullet takeaways per language")
    explanation: Persona
    scenarios: LList = Field(description="2-3 concrete real-world use-scenarios per language")
    sourceUrl: str = Field(description="Must be one of the provided item links")
    sourceName: str
    imageUrl: Optional[str] = Field(default=None, description="Only an image URL provided in the input items, else null")


class VersionOut(BaseModel):
    id: str
    number: str
    codename: str
    apiLevel: str
    releaseDate: str
    support: Literal["current", "beta", "supported", "security", "eol"]
    tagline: LText
    supportNote: LText


class RadarItemOut(BaseModel):
    id: str
    kind: Literal["patch", "qpr", "major"]
    title: LText
    window: LText
    targetDate: Optional[str] = Field(default=None, description="YYYY-MM-DD only when a specific day is announced or a clear cadence projection; else null")
    status: Literal["confirmed", "cadence", "rumor"]
    detail: LText


class GeminiDelta(BaseModel):
    hasMeaningfulUpdate: bool
    newVersions: list[VersionOut] = Field(default_factory=list)
    newTopics: list[TopicOut] = Field(default_factory=list)
    updatedTopics: list[TopicOut] = Field(default_factory=list)
    radarItems: list[RadarItemOut] = Field(default_factory=list, description="Full replacement list for qpr/major/rumor radar entries (the patch entry is computed separately)")
    currentStable: Optional[LText] = None
    apiLevel: Optional[str] = None
    notes: str = ""


SYSTEM_INSTRUCTION = """You are the editor of LibDroid, a bilingual (English + Bahasa Indonesia) Android learning bulletin.
Write accurate, specific, non-generic content. Never invent features, dates, build numbers or API names.
Use only facts present in the provided items; if something is a leak or rumour, say so and tag it 'Rumor'.
Bahasa Indonesia must read naturally (not literal translation); Normies uses 'kamu' and everyday analogies,
Developer may keep English technical terms. Every topic must cite a sourceUrl taken from the provided items."""


def build_prompt(bulletin: dict, items: list[NewsItem], pages: list[dict], today: date) -> str:
    current_versions = [
        {k: v[k] for k in ("id", "number", "codename", "apiLevel", "releaseDate", "support")}
        for v in bulletin["versions"] if v["section"] == "current"
    ]
    existing = [
        {"id": t["id"], "versionId": t["versionId"], "headline": t["headline"]["en"]}
        for t in bulletin["topics"]
        if any(v["id"] == t["versionId"] for v in bulletin["versions"] if v["section"] == "current")
    ]
    radar = {k: bulletin["radar"][k] for k in ("currentStable", "apiLevel", "latestPatch")}
    radar["items"] = [{k: i.get(k) for k in ("id", "kind", "status", "targetDate")} | {"window": i["window"]["en"]}
                      for i in bulletin["radar"]["items"]]
    payload = {
        "today_wib": today.isoformat(),
        "current_versions": current_versions,
        "existing_current_topics": existing,
        "current_radar": radar,
        "new_items": [i.as_prompt() for i in items],
        "changed_official_pages": pages,
    }
    return (
        "Review the NEW items below against LibDroid's existing Current Version section.\n"
        "Tasks:\n"
        "1. Decide whether there is genuinely new Android platform information (new features, security patches, "
        "QPR or Pixel Drop releases, beta builds, platform stability, release dates, or significant rumours). "
        "Ignore deals, app reviews, phone reviews and non-platform news. Set hasMeaningfulUpdate accordingly.\n"
        "2. For each genuinely new feature/change not already covered by existing_current_topics, write a thorough "
        "topic card in newTopics. If an existing topic needs correction or a status change (e.g. a beta feature "
        "reached stable), rewrite it in updatedTopics keeping its id.\n"
        "3. If a new build/version appears (e.g. 'Android 18 Beta 2', 'Android 17 QPR3'), add it to newVersions "
        "with an id like 'android-18-beta2' and attach its topics to it.\n"
        "4. Return the complete refreshed radarItems list for qpr, major and rumor entries (do not include the "
        "monthly patch entry). Clearly distinguish confirmed dates from historical cadence and rumours.\n"
        "5. Keep every field in both en and id; explanations should be 80-160 words each and distinct per persona.\n\n"
        f"DATA:\n{json.dumps(payload, ensure_ascii=False, indent=1)}"
    )


def call_gemini(prompt: str, model: str) -> GeminiDelta:
    from google import genai  # imported lazily so tests don't need the SDK
    from google.genai import types

    api_key = os.environ.get("GEMINI_API_KEY")
    if not api_key:
        raise RuntimeError("GEMINI_API_KEY is not set")
    client = genai.Client(api_key=api_key)
    response = client.models.generate_content(
        model=model,
        contents=prompt,
        config=types.GenerateContentConfig(
            system_instruction=SYSTEM_INSTRUCTION,
            response_mime_type="application/json",
            response_schema=GeminiDelta,
            temperature=0.4,
        ),
    )
    parsed = getattr(response, "parsed", None)
    if isinstance(parsed, GeminiDelta):
        return parsed
    return GeminiDelta.model_validate_json(response.text)


TRANSIENT_MARKERS = ("503", "UNAVAILABLE", "429", "RESOURCE_EXHAUSTED", "500", "INTERNAL",
                     "overloaded", "high demand", "timed out", "timeout", "deadline")
RETRY_DELAYS_SECONDS = (30, 90, 180)


def is_transient(error: Exception) -> bool:
    text = f"{type(error).__name__} {error}"
    return any(marker.lower() in text.lower() for marker in TRANSIENT_MARKERS)


def model_chain(primary: str) -> list[str]:
    """Primary model first, then fallbacks (GEMINI_FALLBACK_MODELS, comma-separated)."""
    fallbacks = os.environ.get("GEMINI_FALLBACK_MODELS", "gemini-flash-latest")
    chain = [primary] + [m.strip() for m in fallbacks.split(",") if m.strip()]
    return list(dict.fromkeys(chain))


def generate_resilient(prompt: str, primary: str, gemini=None, sleep=None) -> tuple[GeminiDelta, str]:
    """Retries overloads with backoff, then falls back to other models. Raises if all fail."""
    import time

    gemini = gemini or call_gemini
    sleep = sleep or time.sleep
    last_error: Exception | None = None
    for model in model_chain(primary):
        for attempt in range(len(RETRY_DELAYS_SECONDS) + 1):
            try:
                return gemini(prompt, model), model
            except (ValidationError, json.JSONDecodeError) as error:
                log.warning("%s returned invalid structured output: %s", model, str(error)[:300])
                last_error = error
                break  # try the next model
            except Exception as error:  # noqa: BLE001
                last_error = error
                if is_transient(error) and attempt < len(RETRY_DELAYS_SECONDS):
                    delay = RETRY_DELAYS_SECONDS[attempt]
                    log.warning("%s busy (%s); retrying in %ss", model, str(error)[:120], delay)
                    sleep(delay)
                    continue
                log.warning("%s failed: %s", model, str(error)[:300])
                break  # non-transient or out of retries → next model
    raise RuntimeError(f"All Gemini models failed; last error: {last_error}")


# --------------------------------------------------------------------------- merge

SLUG_RE = re.compile(r"[^a-z0-9-]+")


def slugify(value: str, prefix: str = "") -> str:
    slug = SLUG_RE.sub("-", value.lower()).strip("-")
    slug = re.sub(r"-{2,}", "-", slug)[:70] or "item"
    if prefix and not slug.startswith(prefix):
        slug = f"{prefix}{slug}"
    return slug[:80]


def is_complete(topic: dict) -> bool:
    """Every localized field must have non-empty English and Indonesian content."""
    texts = [topic["headline"], topic["summary"], *topic["explanation"].values()]
    lists = [topic["pointers"], topic["scenarios"]]
    return (
        all(t.get("en", "").strip() and t.get("id", "").strip() for t in texts)
        and all(l.get("en") and l.get("id") and all(x.strip() for x in l["en"] + l["id"]) for l in lists)
    )


def merge_delta(bulletin: dict, delta: GeminiDelta, items: list[NewsItem], today: date) -> bool:
    """Applies Gemini's delta in place. Returns True when content changed."""
    changed = False
    allowed_sources = {i.link for i in items}
    allowed_images = {i.image for i in items if i.image}
    source_names = {i.link: i.source for i in items}
    versions = bulletin["versions"]
    version_ids = {v["id"] for v in versions}

    for new_version in delta.newVersions:
        vid = slugify(new_version.id)
        if vid in version_ids:
            continue
        max_order = max((v.get("order", 0) for v in versions if v["section"] == "current"), default=0)
        versions.append({
            "id": vid, "section": "current", "number": new_version.number, "codename": new_version.codename,
            "apiLevel": new_version.apiLevel, "releaseDate": new_version.releaseDate,
            "support": new_version.support, "supportNote": new_version.supportNote.model_dump(),
            "era": "", "order": max_order + 1, "tagline": new_version.tagline.model_dump(),
        })
        version_ids.add(vid)
        changed = True

    current_ids = [v["id"] for v in sorted(versions, key=lambda v: v.get("order", 0)) if v["section"] == "current"]
    fallback_version = current_ids[-1] if current_ids else versions[-1]["id"]
    topics = bulletin["topics"]
    by_id = {t["id"]: t for t in topics}

    def to_topic(out: TopicOut, keep_id: Optional[str]) -> Optional[dict]:
        if out.sourceUrl not in allowed_sources and keep_id is None:
            log.warning("Dropping topic %s: source not among new items", out.id)
            return None
        version_id = out.versionId if out.versionId in version_ids else fallback_version
        siblings = [t.get("order", 0) for t in topics if t["versionId"] == version_id]
        topic = {
            "id": keep_id or slugify(out.id, prefix="auto-"),
            "versionId": version_id,
            "tag": (out.tag or "Platform")[:24],
            "imageUrl": out.imageUrl if out.imageUrl in allowed_images else None,
            "sourceUrl": out.sourceUrl,
            "sourceName": out.sourceName or source_names.get(out.sourceUrl, "Source"),
            "headline": out.headline.model_dump(),
            "summary": out.summary.model_dump(),
            "pointers": out.pointers.model_dump(),
            "explanation": out.explanation.model_dump(),
            "scenarios": out.scenarios.model_dump(),
            "order": (max(siblings) + 1) if siblings else 100000 + len(topics),
            "publishedAt": today.isoformat(),
        }
        if not is_complete(topic):
            log.warning("Dropping topic %s: missing EN/ID text in some field", topic["id"])
            return None
        return topic

    for out in delta.updatedTopics:
        if out.id in by_id:
            existing = by_id[out.id]
            replacement = to_topic(out, keep_id=out.id)
            if replacement:
                replacement["order"] = existing.get("order", replacement["order"])
                if replacement["sourceUrl"] not in allowed_sources:
                    replacement["sourceUrl"] = existing["sourceUrl"]
                    replacement["sourceName"] = existing["sourceName"]
                if replacement["imageUrl"] is None:
                    replacement["imageUrl"] = existing.get("imageUrl")
                topics[topics.index(existing)] = replacement
                by_id[out.id] = replacement
                changed = True

    for out in delta.newTopics:
        topic = to_topic(out, keep_id=None)
        if not topic:
            continue
        base_id = topic["id"]
        suffix = 2
        while topic["id"] in by_id:
            topic["id"] = f"{base_id}-{suffix}"[:80]
            suffix += 1
        topics.append(topic)
        by_id[topic["id"]] = topic
        changed = True

    radar = bulletin["radar"]
    if delta.radarItems:
        patch_items = [i for i in radar["items"] if i.get("kind") == "patch"]
        refreshed = []
        for item in delta.radarItems:
            if item.kind == "patch":
                continue
            data = item.model_dump()
            data["id"] = slugify(data["id"])
            if data["targetDate"] and not re.fullmatch(r"\d{4}-\d{2}-\d{2}", data["targetDate"]):
                data["targetDate"] = None
            refreshed.append(data)
        if refreshed:
            radar["items"] = patch_items + refreshed
            changed = True
    if delta.currentStable and delta.currentStable.en.strip():
        radar["currentStable"] = delta.currentStable.model_dump()
        changed = True
    if delta.apiLevel and delta.apiLevel.strip():
        radar["apiLevel"] = delta.apiLevel.strip()
    return changed


# --------------------------------------------------------------------------- main

def load_json(path: Path, default: Any) -> Any:
    if not path.exists():
        return default
    with path.open(encoding="utf-8") as fh:
        return json.load(fh)


def write_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def validate(bulletin: dict) -> None:
    schema = load_json(SCHEMA_PATH, None)
    if schema is None:
        raise RuntimeError(f"Missing schema at {SCHEMA_PATH}")
    jsonschema.Draft202012Validator(schema).validate(bulletin)
    version_ids = {v["id"] for v in bulletin["versions"]}
    for topic in bulletin["topics"]:
        if topic["versionId"] not in version_ids:
            raise ValueError(f"Topic {topic['id']} points to unknown version {topic['versionId']}")
    ids = [t["id"] for t in bulletin["topics"]]
    if len(ids) != len(set(ids)):
        raise ValueError("Duplicate topic ids")


def run(force: bool = False, dry_run: bool = False, fetcher=fetch_source, gemini=call_gemini, sleep=None) -> int:
    stamp_dt = now_wib()
    stamp = wib_iso(stamp_dt)
    today = stamp_dt.date()
    model = os.environ.get("GEMINI_MODEL", DEFAULT_MODEL)

    original = load_json(BULLETIN_PATH, None)
    if original is None:
        log.error("data/bulletin.json is missing — copy app/src/main/assets/bulletin_seed.json there first.")
        return 1
    bulletin = copy.deepcopy(original)
    state = load_json(STATE_PATH, {})

    results = {s.name: fetcher(s) for s in SOURCES}
    ok_count = sum(1 for r in results.values() if r.ok)
    log.info("Fetched %d/%d sources", ok_count, len(SOURCES))

    new_items, changed_pages, bootstrap = detect_changes(results, state)
    log.info("New items: %d · changed official pages: %d · bootstrap: %s", len(new_items), len(changed_pages), bootstrap)
    for item in new_items:
        log.info("  NEW [%s] %s", item.source, item.title)

    content_changed = False
    gemini_ran = False
    gemini_failed = False
    pending_links: set[str] = set()
    pending_sources: set[str] = set()
    should_call = force or (not bootstrap and (new_items or changed_pages))
    if bootstrap and not force:
        log.info("First run: recording a baseline of all sources without calling Gemini.")

    if should_call:
        if not new_items and force:
            # On a forced run with nothing new, give Gemini the freshest items for a meaningful test.
            pool = [i for r in results.values() for i in r.items if ANDROID_RE.search(f"{i.title} {i.summary}")]
            new_items = pool[:MAX_NEW_ITEMS]
        prompt = build_prompt(bulletin, new_items, changed_pages, today)
        if dry_run:
            log.info("[dry-run] Would call %s with %d chars of prompt", model, len(prompt))
        else:
            try:
                delta, used_model = generate_resilient(prompt, model, gemini=gemini, sleep=sleep)
                gemini_ran = True
                log.info("%s says meaningful update: %s (%s)", used_model, delta.hasMeaningfulUpdate, delta.notes[:200])
                if delta.hasMeaningfulUpdate or force:
                    content_changed = merge_delta(bulletin, delta, new_items, today)
            except Exception as error:  # noqa: BLE001
                # Don't lose the day: still publish facts + lastChecked, and keep the new
                # items/pages un-seen so tomorrow's run (or the midday retry) tries them again.
                gemini_failed = True
                pending_links = {i.link for i in new_items}
                pending_sources = {p["source"] for p in changed_pages}
                log.error("Gemini unavailable today, publishing deterministic update only: %s", error)
                print(f"::warning title=Gemini unavailable::{str(error)[:300]}")

    before_facts = json.dumps(bulletin, sort_keys=True)
    apply_deterministic_facts(bulletin, results, today)
    facts_changed = json.dumps(bulletin, sort_keys=True) != before_facts
    if content_changed or facts_changed:
        bulletin["lastContentUpdatedWib"] = stamp
    bulletin["lastCheckedWib"] = stamp

    try:
        validate(bulletin)
    except (jsonschema.ValidationError, ValueError) as error:
        log.error("Updated bulletin failed validation; keeping previous file. %s", error)
        return 1

    new_state = updated_state(results, state, stamp, gemini_ran, pending_links, pending_sources)
    if gemini_failed:
        new_state["lastGeminiFailureWib"] = stamp
    if dry_run:
        log.info("[dry-run] content_changed=%s facts_changed=%s — nothing written.", content_changed, facts_changed)
        return 0
    write_json(BULLETIN_PATH, bulletin)
    write_json(STATE_PATH, new_state)
    log.info("Wrote bulletin (content changed: %s) and state.", content_changed or facts_changed)
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--force", action="store_true", help="Call Gemini even if no new items were detected")
    parser.add_argument("--dry-run", action="store_true", help="Don't call Gemini or write files")
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    force = args.force or os.environ.get("FORCE_GENERATE", "").lower() == "true"
    return run(force=force, dry_run=args.dry_run)


if __name__ == "__main__":
    sys.exit(main())

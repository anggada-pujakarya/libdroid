# LibDroid

An auto-updating Android learning bulletin covering Android's history (1.0 → 16) and what's happening now (Android 17, QPR2 and the December 2026 update, plus an Android 18 Beta tracker). It's bilingual (🇬🇧 EN / 🇮🇩 ID) with three reading levels (Normies / Enthusiast / Developer), and it's tuned for the Galaxy Z Fold8 Wide's folded and unfolded screens.

- **Package:** `com.anggada.libdroid` · **minSdk** 26 · **compile/targetSdk** 36
- **Stack:** Kotlin, Jetpack Compose, Material 3, Material 3 Adaptive (`ListDetailPaneScaffold`), WindowManager `FoldingFeature`, Room, DataStore, WorkManager, Ktor, Coil 3, kotlinx.serialization
- **Auto-pilot:** GitHub Actions regenerates `data/bulletin.json` every night, and the app syncs it at **07:05 WIB**. There's no refresh button and no pull-to-refresh.

## Repository layout

```
libdroid/
├── .github/workflows/
│   ├── build-apk.yml            # builds + publishes libdroid-latest.apk to Release "latest"
│   └── daily-update.yml         # 23:07, 04:37, 12:00 WIB Gemini content pipeline
├── app/
│   ├── build.gradle.kts         # signing + run-number versionCode (upgrade-safe)
│   ├── debug-fallback.keystore  # PUBLIC fallback key, used only when no KEYSTORE_* secrets exist
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml  # resizeable, no orientation lock
│       ├── assets/bulletin_seed.json   # full offline library (53 topics, EN+ID × 3 levels)
│       ├── java/com/anggada/libdroid/
│       │   ├── LibDroidApplication.kt, AppContainer.kt, MainActivity.kt
│       │   ├── data/  (model, Room database, DataStore prefs, Ktor API, repository)
│       │   ├── sync/  (DailySyncWorker, SyncScheduler — 07:05 Asia/Jakarta)
│       │   └── ui/    (theme, top bar, home, section list-detail, radar, topic detail)
│       └── res/   (adaptive launcher icon, theme, colors)
├── data/
│   ├── bulletin.json            # what the app downloads (same shape as the seed)
│   ├── bulletin.schema.json     # JSON Schema the pipeline validates against
│   └── state.json               # source signatures + seen links
├── scripts/
│   ├── fetch_and_generate.py    # fetch → diff → Gemini (structured JSON) → validate → write
│   └── requirements.txt
├── gradle/ (libs.versions.toml, wrapper)
├── build.gradle.kts, settings.gradle.kts, gradle.properties, gradlew, gradlew.bat
└── README.md
```

## First-time setup

### 1. Create the repository (public)

Create `anggada-pujakarya/libdroid` on GitHub as a **public** repository with **no** README, license or .gitignore. It has to be public because the app downloads `data/bulletin.json` from `raw.githubusercontent.com` without signing in, and your phone downloads the APK from Releases the same way.

### 2. Add secrets *before* the first push

Go to **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret | Value |
|---|---|
| `GEMINI_API_KEY` | Your key from Google AI Studio (aistudio.google.com/apikey) |
| `KEYSTORE_BASE64` | Base64 of your release `.jks` (one long line) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | `libdroid` |
| `KEY_PASSWORD` | Key password (the same as the keystore password for PKCS12) |

Adding the keystore secrets first means even your very first APK is signed with your own key, so every later build installs over it. If you install a fallback-signed build first and add the secrets later, you'll have to uninstall once, because the signature changes.

Optional: under the **Variables** tab, add `GEMINI_MODEL` to override the default `gemini-4-hydrogen`.

<details>
<summary>Generate your own keystore (if you don't already have one)</summary>

```bash
keytool -genkeypair -v -keystore libdroid-release.jks -storetype PKCS12 \
  -alias libdroid -keyalg RSA -keysize 4096 -validity 36500 \
  -dname "CN=Anggada Pujakarya, OU=LibDroid, O=anggada-pujakarya, C=ID"
base64 -w0 libdroid-release.jks > keystore.b64     # macOS: base64 -i libdroid-release.jks -o keystore.b64
```

Keep `libdroid-release.jks` and its password somewhere safe outside the repo. If you lose them, future builds can't update the installed app. `.gitignore` already excludes `*.jks` and `keystore.b64`.
</details>

### 3. Push the code

```bash
cd libdroid
git init -b main
git add .
git commit -m "LibDroid: initial commit"
git remote add origin https://github.com/anggada-pujakarya/libdroid.git
git push -u origin main
```

The push starts **Build & publish APK** (Actions tab). It takes roughly 6–10 minutes.

With the GitHub CLI you can set the secrets from a terminal instead:
`gh secret set GEMINI_API_KEY`, `gh secret set KEYSTORE_BASE64 < keystore.b64`, `gh secret set KEYSTORE_PASSWORD`, `gh secret set KEY_ALIAS --body libdroid`, `gh secret set KEY_PASSWORD`.

### 4. Test the daily pipeline once

Go to **Actions → Daily bulletin update (before 07:05 WIB) → Run workflow**, tick **force_generate**, then click **Run**. This calls Gemini immediately and commits `data/bulletin.json` + `data/state.json`. Without the tick, the first run only records a baseline of all sources.

### 5. Install on your Galaxy Z Fold8 Wide

1. On the phone, open `https://github.com/anggada-pujakarya/libdroid/releases/latest`.
2. Download **libdroid-latest.apk** and open it. When asked, allow your browser to **install unknown apps**.
3. For later versions, do the same: the new APK installs over the old one and keeps your settings.

> Advanced Protection mode blocks sideloading. Turn it off temporarily if you want to install or update LibDroid.

## How the auto-pilot works

1. **23:07, 04:37 and 12:00 WIB:** `daily-update.yml` runs `scripts/fetch_and_generate.py`. It fetches endoflife.date, AOSP build numbers and security bulletins, the Android Developers updates/blog, the Android 18 release notes, the Google Android blog RSS, Wikipedia, 9to5Google, Android Authority and Android Police.
2. It compares page signatures and RSS links with `data/state.json`. Gemini is called **only** when there's genuinely new Android platform news (betas, QPRs, patches, features or rumours). Gemini returns schema-constrained JSON with new or updated topic cards in EN + ID × three levels, plus refreshed radar entries.
3. Some facts are computed in code rather than by the model: the next security-bulletin date (the first-Monday cadence), the latest patch level (parsed from the AOSP bulletin page) and EOL status (from endoflife.date).
4. The result is validated against `data/bulletin.schema.json` and committed. If validation fails, the previous bulletin is kept and the run fails, so you get GitHub's failure email.
5. **07:05 WIB:** the app's WorkManager job downloads the bulletin into Room. The night runs are scheduled hours ahead because GitHub often starts them late. If neither has finished, or the bulletin was last checked before 07:00, the app retries quietly with backoff (15 min → 4 h). If the phone was off at 07:05, it catches up the next time you open the app. All of this is silent; the footer just shows `Auto-synced • 07:05 WIB`.

Commits that only touch `data/` don't rebuild the APK, because new content reaches the app over the air.

## Signing and in-place updates

- `versionCode = 100 + GITHUB_RUN_NUMBER`, so every CI build is strictly newer.
- With the `KEYSTORE_*` secrets set, CI runs `assembleRelease` with your key.
- Without them, CI runs `assembleDebug`, signed with the committed `app/debug-fallback.keystore`. Fallback builds still upgrade over each other, but that key is public, so use your own key for real use.
- The Release notes and the "Verify APK signature" step show which key was used.

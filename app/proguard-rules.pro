# Minification is disabled for LibDroid (isMinifyEnabled = false).
# These rules are kept so turning R8 on later is safe.
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class com.anggada.libdroid.**$$serializer { *; }
-keepclassmembers class com.anggada.libdroid.** { *** Companion; }
-keepclasseswithmembers class com.anggada.libdroid.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**

# --- NewPipe Extractor -------------------------------------------------------
# ServiceList builds every service in a static initialiser and the extractors are
# reached through reflection-free but highly indirect call paths; keep the whole tree.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep interface org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**

# --- Rhino (JS engine used for YouTube signature / n-parameter descrambling) --
# Verified 2026-12-22: without these rules R8 strips Rhino completely and the
# release dex contains zero org/mozilla/javascript classes.
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.javascript.engine.** { *; }
-keep class * implements javax.script.ScriptEngineFactory { *; }
-dontwarn org.mozilla.javascript.**

# --- Annotations / optional deps NewPipe references but does not need ---------
-dontwarn javax.annotation.**
-dontwarn com.google.protobuf.**
-dontwarn org.jsoup.**
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

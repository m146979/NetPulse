# --- NetPulse ProGuard / R8 rules ---

# Keep Room generated code and entity classes (KSP codegen is mostly self-registered,
# but keeping the model classes is safer for reflection-based query validation).
-keep class com.example.data.db.** { *; }

# Retrofit/OkHttp-style annotations (kept for safety; OkHttp ships its own consumer rules)
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses
-keepattributes SourceFile
-keepattributes LineNumberTable

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Kotlin coroutines
-dontwarn kotlinx.coroutines.**

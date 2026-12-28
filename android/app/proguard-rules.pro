# ─── Nakama / Kotlin Serialization ─────────────────────────────
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep interface com.raulalvarado.nakama.data.NakamaApi { *; }
-keep class com.raulalvarado.nakama.data.** { *; }
-keep,includedescriptorclasses class com.raulalvarado.nakama.data.**$$serializer { *; }
-keepclassmembers class com.raulalvarado.nakama.data.** { *** Companion; }
-keepclasseswithmembers class com.raulalvarado.nakama.data.** { kotlinx.serialization.KSerializer serializer(...); }
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }

# ─── Retrofit / OkHttp ──────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepattributes Exceptions

# ─── AndroidX Room ──────────────────────────────────────────────
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

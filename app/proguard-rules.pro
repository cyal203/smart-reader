# Regras de keep para o Smart Reader.
# O R8/ProGuard já remove código não usado; aqui protegemos apenas o que é
# refletido em tempo de execução.

# Room
-keep class * extends androidx.room.RoomDatabase { *; }

# Modelos usados em serialização JSON (backup)
-keep class com.smartreader.app.data.backup.** { *; }

# ML Kit
-keep class com.google.mlkit.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Google Play Services (Auth)
-keep class com.google.android.gms.** { *; }

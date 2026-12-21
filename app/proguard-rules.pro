# Контур — правила R8/ProGuard для release-сборки.
# Цель: сжатие не ломает JSON-парсинг kotlinx.serialization, Room и Retrofit.

# ---------- Kotlinx Serialization ----------
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.kontur.privacy.**$$serializer { *; }
-keepclassmembers class com.kontur.privacy.** {
    *** Companion;
}
-keepclasseswithmembers class com.kontur.privacy.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Генерируемые сериализаторы и дескрипторы для DTO
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }
-dontwarn kotlinx.serialization.**

# ---------- DTO-модели (сеть + база) ----------
# RiskDatabaseDto, RiskEntryDto
-keep class com.kontur.privacy.data.remote.RiskDatabaseDto { *; }
-keep class com.kontur.privacy.data.remote.RiskEntryDto { *; }
-keep class com.kontur.privacy.data.remote.RiskDatabaseDto$* { *; }
-keep class com.kontur.privacy.data.remote.RiskEntryDto$* { *; }
# ExodusAppDetailsDto, ExodusTrackerDto
-keep class com.kontur.privacy.data.remote.ExodusAppDetailsDto { *; }
-keep class com.kontur.privacy.data.remote.ExodusTrackerDto { *; }
-keep class com.kontur.privacy.data.remote.ExodusAppDetailsDto$* { *; }
-keep class com.kontur.privacy.data.remote.ExodusTrackerDto$* { *; }
# Все DTO пакета — на случай добавления новых
-keep class com.kontur.privacy.data.remote.** { *; }

# ---------- Room ----------
-keep class com.kontur.privacy.data.local.VerdictEntity { *; }
-keep class com.kontur.privacy.data.local.Converters { *; }
-keep class com.kontur.privacy.data.local.KonturDatabase_Impl { *; }
-keep class com.kontur.privacy.data.local.VerdictDao_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
    @androidx.room.* <fields>;
}
-dontwarn androidx.room.paging.**

# ---------- Retrofit / OkHttp ----------
-keepattributes Signature, Exceptions
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
# Интерфейсы Retrofit (RiskApi, ExodusApi) и их методы с аннотациями
-keep interface com.kontur.privacy.data.remote.RiskApi { *; }
-keep interface com.kontur.privacy.data.remote.ExodusApi { *; }
-keep interface com.kontur.privacy.data.remote.** { *; }
-keepclasseswithmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---------- Прочее ----------
-keep class com.kontur.privacy.domain.model.** { *; }
-keep class com.kontur.privacy.core.notify.** { *; }
-keep class com.kontur.privacy.core.receiver.** { *; }

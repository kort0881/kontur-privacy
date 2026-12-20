# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.kontur.privacy.**$$serializer { *; }
-keepclassmembers class com.kontur.privacy.** {
    *** Companion;
}
-keepclasseswithmembers class com.kontur.privacy.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit
-keepattributes Signature, Exceptions
-dontwarn okhttp3.**
-dontwarn retrofit2.**

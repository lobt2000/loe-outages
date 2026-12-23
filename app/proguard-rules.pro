# kotlinx.serialization, Retrofit, OkHttp, WorkManager and Glance ship their own consumer
# rules; the rules below cover what is specific to this app.

# Keep serializers of the app's @Serializable models (looked up via serializer() and by the
# Retrofit converter for suspend-function return types).
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class ua.loe.outages.**$$serializer { *; }
-keepclassmembers class ua.loe.outages.** {
    *** Companion;
}
-keepclasseswithmembers class ua.loe.outages.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit service interfaces: method signatures and annotations are read reflectively.
-keep,allowobfuscation interface ua.loe.outages.data.api.LoeAddressApi
-keep,allowobfuscation interface ua.loe.outages.data.api.LoeScheduleApi
-keepclassmembers,allowobfuscation interface ua.loe.outages.data.api.Loe*Api {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

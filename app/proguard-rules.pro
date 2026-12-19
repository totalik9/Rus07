# Add project specific ProGuard rules here.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep kotlinx.serialization generated serializers and serializable models
-keepclassmembers class com.rus07.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.rus07.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.rus07.app.**$$serializer { *; }
-keep enum com.rus07.app.** { *; }

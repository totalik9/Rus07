# Add project specific ProGuard rules here.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.rus07.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.rus07.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
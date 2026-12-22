# Keep kotlinx.serialization serializers & models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.fuzzylogic112.clearpop.core.model.**$$serializer { *; }
-keepclassmembers class io.github.fuzzylogic112.clearpop.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.fuzzylogic112.clearpop.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.fuzzylogic112.clearpop.core.backup.**$$serializer { *; }
-keepclassmembers class io.github.fuzzylogic112.clearpop.core.backup.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.fuzzylogic112.clearpop.core.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}

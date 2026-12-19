# kotlinx.serialization: keep generated serializers for @Serializable classes (routes, backup models).
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class io.github.harshaggarwal18.stackup.** {
    kotlinx.serialization.KSerializer serializer(...);
}

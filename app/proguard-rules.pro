# kotlinx.serialization: keep generated serializers for the backup format.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class app.dadsdiary.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

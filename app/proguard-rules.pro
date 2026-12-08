# kotlinx.serialization: keep generated serializers for seed DTOs, repositories & backup DTOs
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.**

-keepclassmembers class com.englishmaster.academy.data.seed.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.data.seed.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keepclassmembers class com.englishmaster.academy.data.repository.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.data.repository.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keepclassmembers class com.englishmaster.academy.core.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.core.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keepclassmembers class com.englishmaster.academy.data.mapper.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.data.mapper.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keepclassmembers class com.englishmaster.academy.data.illustrations.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.data.illustrations.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep @Serializable Room entities (used by BackupManager)
-keepclassmembers class com.englishmaster.academy.core.database.entity.** {
    *** Companion;
}
-keepclasseswithmembers class com.englishmaster.academy.core.database.entity.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.englishmaster.academy.core.database.** { *; }

# Keep kotlinx.serialization generated classes, serializers & @Serializable models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sirezhakrutoi.fyp.**$$serializer { *; }
-keep class com.sirezhakrutoi.fyp.data.model.** { *; }
-keep class com.sirezhakrutoi.fyp.data.local.** { *; }
-keep class com.sirezhakrutoi.fyp.domain.** { *; }
-keepclassmembers class com.sirezhakrutoi.fyp.** {
    *** Companion;
}
-keepclasseswithmembers class com.sirezhakrutoi.fyp.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room & SQLite
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# OkHttp / Coil 3
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

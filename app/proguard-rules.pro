# Preserve stack traces for Crashlytics / Play Console
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# kotlinx.serialization
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.xx.wishyouwere.data.**$$serializer { *; }
-keepclassmembers class com.xx.wishyouwere.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.xx.wishyouwere.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve Firestore models & @Keep annotations
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
}

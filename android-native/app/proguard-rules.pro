# Keep kotlinx.serialization serializers & descriptors
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.spriteforge.studio.**$$serializer { *; }
-keepclassmembers class com.spriteforge.studio.** {
    *** Companion;
}
-keepclasseswithmembers class com.spriteforge.studio.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep AndroidViewModel / ViewModel constructors
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(...);
}

# Keep domain models & local preferences intact
-keep class com.spriteforge.studio.domain.model.** { *; }
-keep class com.spriteforge.studio.data.local.** { *; }

# Keep Filament & SceneView JNI native callbacks and reflection targets
-keep class com.google.android.filament.** {
    native <methods>;
    *;
}
-keepclassmembers class * {
    @com.google.android.filament.proguard.UsedByReflection <methods>;
    @com.google.android.filament.proguard.UsedByReflection <fields>;
    @com.google.android.filament.proguard.UsedByReflection <init>(...);
}
-keep class io.github.sceneview.** { *; }
-keepclassmembers class io.github.sceneview.** { *; }
-keep class dev.romainguy.kotlin.math.** { *; }

# Allow R8 release shrinking to ignore optional/compile-only classes from Filament/SceneView/Compose
-dontwarn **

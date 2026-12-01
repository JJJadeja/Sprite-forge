# Keep kotlinx.serialization serializers & descriptors
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontnote kotlinx.serialization.SerializationKt
-dontwarn kotlinx.serialization.**
-keep,includedescriptorclasses class com.spriteforge.studio.**$$serializer { *; }
-keepclassmembers class com.spriteforge.studio.** {
    *** Companion;
}
-keepclasseswithmembers class com.spriteforge.studio.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep AndroidViewModel / ViewModel reflective constructors
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(...);
}

# Keep Filament & SceneView JNI native callbacks and reflection targets
-keep class com.google.android.filament.** {
    native <methods>;
    *;
}
-keepclassmembers class * {
    @com.google.android.filament.proguard.UsedByReflection <methods>;
    @com.google.android.filament.proguard.UsedByReflection <fields>;
    @com.google.android.filament.proguard.UsedByReflection <init>;
}
-dontwarn com.google.android.filament.**

-keep class io.github.sceneview.** { *; }
-keepclassmembers class io.github.sceneview.** { *; }
-dontwarn io.github.sceneview.**
-dontwarn com.google.ar.core.**

-keep class dev.romainguy.kotlin.math.** { *; }
-dontwarn dev.romainguy.kotlin.math.**

-keep class com.spriteforge.studio.domain.model.** { *; }
-keep class com.spriteforge.studio.data.local.** { *; }

# Keep kotlinx.serialization serializers & descriptors
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.spriteforge.studio.**$$serializer { *; }
-keepclassmembers class com.spriteforge.studio.** {
    *** Companion;
}
-keepclasseswithmembers class com.spriteforge.studio.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Filament & SceneView JNI native callbacks
-keep class com.google.android.filament.** { *; }
-dontwarn com.google.android.filament.**
-keep class io.github.sceneview.** { *; }
-dontwarn io.github.sceneview.**

package com.spriteforge.studio

import android.app.Application
import com.google.android.filament.Filament
import com.google.android.filament.gltfio.Gltfio

class SpriteForgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Filament.init()
        Gltfio.init()
    }
}

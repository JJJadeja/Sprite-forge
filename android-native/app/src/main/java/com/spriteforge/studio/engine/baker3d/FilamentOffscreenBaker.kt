package com.spriteforge.studio.engine.baker3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import android.graphics.Color
import com.spriteforge.studio.domain.model.BakeConfig
import com.spriteforge.studio.domain.model.OutlineShaderMode
import com.spriteforge.studio.domain.model.colorDistanceSq
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

class FilamentOffscreenBaker(private val context: Context) {

    suspend fun bakeModelToSprites(
        modelUri: Uri,
        config: BakeConfig,
        palette: List<Int>,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): List<BakedFrame> = bakeMultiPoseModelToSprites(
        poseUris = listOf(modelUri),
        config = config,
        palette = palette,
        onProgress = onProgress
    )

    suspend fun bakeMultiPoseModelToSprites(
        poseUris: List<Uri>,
        config: BakeConfig,
        palette: List<Int>,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): List<BakedFrame> = withContext(Dispatchers.Main) {
        val validUris = poseUris.ifEmpty { error("No 3D pose assets provided") }
        val isMultiPose = validUris.size > 1
        val effectiveFramesPerDir = if (isMultiPose) validUris.size else config.framesPerDirection
        val totalFrames = (config.directions * effectiveFramesPerDir).coerceAtLeast(1)
        onProgress(0, totalFrames)

        if (!isMultiPose) {
            return@withContext bakeSingleAsset(
                modelUri = validUris.first(),
                config = config,
                palette = palette,
                framesPerDir = effectiveFramesPerDir,
                onProgress = onProgress
            )
        }

        val perDirFrames = Array<ArrayList<BakedFrame>>(config.directions) { ArrayList(effectiveFramesPerDir) }
        var completed = 0
        for ((poseIdx, uri) in validUris.withIndex()) {
            val singleConfig = config.copy(framesPerDirection = 1)
            val dirShots = bakeSingleAsset(
                modelUri = uri,
                config = singleConfig,
                palette = palette,
                framesPerDir = 1
            ) { _, _ -> }
            for (shot in dirShots) {
                perDirFrames[shot.directionIndex].add(
                    BakedFrame(
                        directionIndex = shot.directionIndex,
                        animFrameIndex = poseIdx,
                        bitmap = shot.bitmap
                    )
                )
                completed++
                onProgress(completed, totalFrames)
            }
        }
        perDirFrames.flatMap { it }
    }

    private suspend fun bakeSingleAsset(
        modelUri: Uri,
        config: BakeConfig,
        palette: List<Int>,
        framesPerDir: Int,
        onProgress: (completed: Int, total: Int) -> Unit
    ): List<BakedFrame> = withContext(Dispatchers.Main) {
        val modelBytes = if (modelUri.scheme == "file" && !modelUri.path.isNullOrBlank()) {
            java.io.File(modelUri.path!!).readBytes()
        } else {
            context.contentResolver.openInputStream(modelUri)?.use { it.readBytes() }
        } ?: error("Unable to open GLB/GLTF file")

        val engine = Engine.create()
        val imageReader = ImageReader.newInstance(
            config.renderSize,
            config.renderSize,
            PixelFormat.RGBA_8888,
            2
        )
        val swapChain = engine.createSwapChain(imageReader.surface)
        val renderer = engine.createRenderer()
        val scene = engine.createScene()
        val view = engine.createView()
        val cameraEntity = EntityManager.get().create()
        val camera = engine.createCamera(cameraEntity)

        renderer.clearOptions = renderer.clearOptions.apply {
            clear = true
            clearColor = floatArrayOf(0f, 0f, 0f, 0f)
        }

        val materialProvider = UbershaderProvider(engine)
        val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        val resourceLoader = ResourceLoader(engine)

        val asset = assetLoader.createAsset(ByteBuffer.wrap(modelBytes))
            ?: error("Unsupported or corrupt GLB/GLTF asset")
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        applyVoxelMaterialOverrides(asset, config)
        scene.addEntities(asset.entities)

        val keyAzimuthRad = Math.toRadians(config.keyLightAngleDeg.toDouble())
        val keyElevRad = Math.toRadians(config.keyLightElevationDeg.toDouble())
        val keyDirX = (cos(keyElevRad) * sin(keyAzimuthRad)).toFloat()
        val keyDirY = (-sin(keyElevRad)).toFloat()
        val keyDirZ = (cos(keyElevRad) * cos(keyAzimuthRad)).toFloat()

        val keyLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1f, 0.98f, 0.95f)
            .intensity(95_000f)
            .direction(keyDirX, keyDirY, keyDirZ)
            .castShadows(false)
            .build(engine, keyLight)
        scene.addEntity(keyLight)

        val rimLight = if (config.enableRimLight) {
            val rc = config.rimLightColorHex.toInt()
            EntityManager.get().create().also { entity ->
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(Color.red(rc) / 255f, Color.green(rc) / 255f, Color.blue(rc) / 255f)
                    .intensity(52_000f)
                    .direction(-keyDirX * 0.85f, 0.35f, -keyDirZ * 0.85f)
                    .castShadows(false)
                    .build(engine, entity)
                scene.addEntity(entity)
            }
        } else {
            null
        }

        val secondaryRimLight = if (config.enableRimLight && config.secondaryRimEnabled) {
            val sc = config.secondaryRimColorHex.toInt()
            EntityManager.get().create().also { entity ->
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(Color.red(sc) / 255f, Color.green(sc) / 255f, Color.blue(sc) / 255f)
                    .intensity(42_000f)
                    .direction(keyDirZ * 0.8f, 0.25f, -keyDirX * 0.8f)
                    .castShadows(false)
                    .build(engine, entity)
                scene.addEntity(entity)
            }
        } else {
            null
        }

        view.scene = scene
        view.camera = camera
        view.viewport = Viewport(0, 0, config.renderSize, config.renderSize)
        view.blendMode = View.BlendMode.TRANSLUCENT
        camera.setProjection(35.0, 1.0, 0.1, 100.0, Camera.Fov.VERTICAL)

        val box = asset.boundingBox
        val cx = box.center[0]
        val cy = box.center[1]
        val cz = box.center[2]
        val radius = maxOf(box.halfExtent[0], box.halfExtent[1], box.halfExtent[2], 0.5f) * 3.2f

        val animator = asset.instance?.animator
        val animCount = animator?.animationCount ?: 0
        val animDuration = if (animCount > 0) animator!!.getAnimationDuration(0) else 0f
        val mainHandler = Handler(Looper.getMainLooper())
        val totalFrames = (config.directions * framesPerDir).coerceAtLeast(1)
        val baked = ArrayList<BakedFrame>(totalFrames)
        onProgress(0, totalFrames)

        try {
            for (dir in 0 until config.directions) {
                val yawRad = Math.toRadians(dir * (360.0 / config.directions))
                val pitchRad = Math.toRadians(config.cameraPreset.pitchDeg.toDouble())
                val camX = cx + (radius * cos(pitchRad) * sin(yawRad)).toFloat()
                val camY = cy + (radius * sin(pitchRad)).toFloat()
                val camZ = cz + (radius * cos(pitchRad) * cos(yawRad)).toFloat()

                camera.lookAt(
                    camX.toDouble(), camY.toDouble(), camZ.toDouble(),
                    cx.toDouble(), cy.toDouble(), cz.toDouble(),
                    0.0, 1.0, 0.0
                )

                for (f in 0 until framesPerDir) {
                    if (animator != null && animCount > 0 && animDuration > 0f) {
                        val timeSec = (f.toFloat() / framesPerDir) * animDuration
                        animator.applyAnimation(0, timeSec)
                        animator.updateBoneMatrices()
                    }

                    val rawBmp = captureOffscreenFrame(
                        engine = engine,
                        renderer = renderer,
                        swapChain = swapChain,
                        view = view,
                        size = config.renderSize,
                        handler = mainHandler
                    )
                    val resolvedOutlineMode = if (!config.addOutline) {
                        OutlineShaderMode.OFF
                    } else {
                        config.outlineMode
                    }
                    val processedRaw = PixelArtProcessor.pixelizeAndOutline(
                        source = rawBmp,
                        targetWidth = config.pixelSize,
                        targetHeight = config.pixelSize,
                        palette = palette,
                        ditherStrength = config.ditherStrength,
                        ditherPattern = config.ditherPattern,
                        outlineColor = if (config.addOutline) config.outlineColor else null,
                        outlineMode = resolvedOutlineMode,
                        outlineTintColor = config.outlineTintColor,
                        paletteLocked = config.paletteLocked,
                        enableAmbientOcclusion = config.enableAmbientOcclusion,
                        enableFloorShadow = config.enableFloorShadow
                    )
                    rawBmp.recycle()
                    val withBloom = if (config.enableEmissiveBloom) {
                        val emissiveSwatches = config.voxelMaterials.filterValues { it.emissive > 0.05f }.keys
                        PixelArtProcessor.applyEmissivePixelBloom(
                            bitmap = processedRaw,
                            emissiveSwatches = emissiveSwatches,
                            intensity = config.bloomIntensity
                        ).also { processedRaw.recycle() }
                    } else {
                        processedRaw
                    }
                    val processed = if (config.anchorBottomCenter) {
                        PixelArtProcessor.alignSpriteBottomCenter(withBloom).also { withBloom.recycle() }
                    } else {
                        withBloom
                    }
                    baked.add(BakedFrame(dir, f, processed))
                    onProgress(baked.size, totalFrames)
                }
            }
        } finally {
            assetLoader.destroyAsset(asset)
            resourceLoader.destroy()
            materialProvider.destroy()
            assetLoader.destroy()
            scene.removeEntity(keyLight)
            engine.destroyEntity(keyLight)
            EntityManager.get().destroy(keyLight)
            if (rimLight != null) {
                scene.removeEntity(rimLight)
                engine.destroyEntity(rimLight)
                EntityManager.get().destroy(rimLight)
            }
            if (secondaryRimLight != null) {
                scene.removeEntity(secondaryRimLight)
                engine.destroyEntity(secondaryRimLight)
                EntityManager.get().destroy(secondaryRimLight)
            }
            engine.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyRenderer(renderer)
            engine.destroySwapChain(swapChain)
            imageReader.close()
            engine.destroy()
        }

        baked
    }

    private suspend fun captureOffscreenFrame(
        engine: Engine,
        renderer: Renderer,
        swapChain: SwapChain,
        view: View,
        size: Int,
        handler: Handler
    ): Bitmap {
        val deferred = CompletableDeferred<Bitmap>()
        val pixelBuffer = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())

        if (renderer.beginFrame(swapChain, System.nanoTime())) {
            renderer.render(view)
            val descriptor = Texture.PixelBufferDescriptor(
                pixelBuffer,
                Texture.Format.RGBA,
                Texture.Type.UBYTE,
                1,
                0,
                0,
                0,
                handler
            ) {
                pixelBuffer.rewind()
                val raw = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                raw.copyPixelsFromBuffer(pixelBuffer)
                val flip = Matrix().apply { preScale(1f, -1f) }
                val upright = Bitmap.createBitmap(raw, 0, 0, size, size, flip, false)
                raw.recycle()
                deferred.complete(upright)
            }
            renderer.readPixels(0, 0, size, size, descriptor)
            renderer.endFrame()
            engine.flushAndWait()
        } else {
            deferred.complete(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888))
        }

        return deferred.await()
    }

    private fun applyVoxelMaterialOverrides(asset: FilamentAsset, config: BakeConfig) {
        if (config.voxelMaterials.isEmpty()) return
        val instances = asset.instance?.materialInstances ?: return
        val hexRegex = Regex("#?([0-9a-fA-F]{6})")

        instances.forEachIndexed { index, mi ->
            runCatching {
                val material = mi.material
                val parsedColor = hexRegex.find(mi.name)?.groupValues?.getOrNull(1)?.let { hex ->
                    (0xFF000000L or hex.toLong(16)).toInt()
                }
                val targetProps = when {
                    parsedColor != null -> config.voxelMaterials.entries
                        .minByOrNull { (argb, _) -> colorDistanceSq(parsedColor, argb) }
                        ?.value
                        ?.clamped()
                        ?: config.defaultMaterial
                    else -> config.voxelMaterials.values.elementAtOrNull(index)?.clamped()
                        ?: config.defaultMaterial
                }

                if (material.hasParameter("metallicFactor")) {
                    mi.setParameter("metallicFactor", targetProps.metallic)
                }
                if (material.hasParameter("roughnessFactor")) {
                    mi.setParameter("roughnessFactor", targetProps.roughness)
                }
                if (parsedColor != null && targetProps.emissive > 0.01f && material.hasParameter("emissiveFactor")) {
                    val eScale = targetProps.emissive * 1.45f
                    mi.setParameter(
                        "emissiveFactor",
                        (Color.red(parsedColor) / 255f) * eScale,
                        (Color.green(parsedColor) / 255f) * eScale,
                        (Color.blue(parsedColor) / 255f) * eScale
                    )
                }
            }
        }
    }
}

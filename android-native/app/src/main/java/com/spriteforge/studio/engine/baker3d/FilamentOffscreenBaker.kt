package com.spriteforge.studio.engine.baker3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.SwapChainFlags
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.spriteforge.studio.domain.model.BakeConfig
import com.spriteforge.studio.domain.model.OutlineShaderMode
import com.spriteforge.studio.domain.model.colorDistanceSq
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class FilamentOffscreenBaker(private val context: Context) {

    private val workerCounter = AtomicInteger(0)

    private class BakeWorker(id: Int) : AutoCloseable {
        val thread = HandlerThread(
            "FilamentOffscreenBaker-$id",
            Process.THREAD_PRIORITY_DEFAULT
        ).apply { start() }
        val handler = Handler(thread.looper)
        val dispatcher = handler.asCoroutineDispatcher("FilamentOffscreenBaker-$id")

        override fun close() {
            thread.quitSafely()
        }
    }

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
    ): List<BakedFrame> {
        val validUris = poseUris.ifEmpty { error("No 3D pose assets provided") }
        val isMultiPose = validUris.size > 1
        val effectiveFramesPerDir = if (isMultiPose) validUris.size else config.framesPerDirection
        val totalFrames = (config.directions * effectiveFramesPerDir).coerceAtLeast(1)
        onProgress(0, totalFrames)

        if (!isMultiPose) {
            return bakeSingleAsset(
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
        return perDirFrames.flatMap { it }
    }

    private suspend fun bakeSingleAsset(
        modelUri: Uri,
        config: BakeConfig,
        palette: List<Int>,
        framesPerDir: Int,
        onProgress: (completed: Int, total: Int) -> Unit
    ): List<BakedFrame> {
        val modelBytes = withContext(Dispatchers.IO) {
            if (modelUri.scheme == "file" && !modelUri.path.isNullOrBlank()) {
                java.io.File(modelUri.path!!).readBytes()
            } else {
                context.contentResolver.openInputStream(modelUri)?.use { it.readBytes() }
            }
        } ?: error("Unable to open GLB/GLTF file")

        val renderSize = config.renderSize.coerceIn(64, 512)

        return BakeWorker(workerCounter.incrementAndGet()).use { worker ->
            withContext(worker.dispatcher) {
                val engine = Engine.create()
                val imageReader = ImageReader.newInstance(
                    renderSize,
                    renderSize,
                    PixelFormat.RGBA_8888,
                    3
                )
                val swapChain = engine.createSwapChain(
                    imageReader.surface,
                    SwapChainFlags.CONFIG_TRANSPARENT or SwapChainFlags.CONFIG_READABLE
                )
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
                scene.skybox = null

                // Procedural studio reflection cubemap + diffuse SH IBL keeps metallic GLBs (gold, armor) gleaming
                val studioCubemap = FilamentStudioLighting.createStudioReflectionCubemap(engine)
                val indirectLight = FilamentStudioLighting.createStudioIndirectLight(engine, studioCubemap)
                scene.indirectLight = indirectLight

                val keyAzimuthRad = Math.toRadians(config.keyLightAngleDeg.toDouble())
                val keyElevRad = Math.toRadians(config.keyLightElevationDeg.toDouble())
                val keyDirX = (cos(keyElevRad) * sin(keyAzimuthRad)).toFloat()
                val keyDirY = (-sin(keyElevRad)).toFloat()
                val keyDirZ = (cos(keyElevRad) * cos(keyAzimuthRad)).toFloat()

                val keyLight = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(1f, 0.98f, 0.95f)
                    .intensity(88_000f)
                    .direction(keyDirX, keyDirY, keyDirZ)
                    .castShadows(false)
                    .build(engine, keyLight)
                scene.addEntity(keyLight)

                val fillLight = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.84f, 0.90f, 1.0f)
                    .intensity(46_000f)
                    .direction(-keyDirX * 0.55f, -0.35f, -keyDirZ * 0.55f)
                    .castShadows(false)
                    .build(engine, fillLight)
                scene.addEntity(fillLight)

                val rimLight = if (config.enableRimLight) {
                    val rc = config.rimLightColorHex.toInt()
                    EntityManager.get().create().also { entity ->
                        LightManager.Builder(LightManager.Type.DIRECTIONAL)
                            .color(Color.red(rc) / 255f, Color.green(rc) / 255f, Color.blue(rc) / 255f)
                            .intensity(55_000f)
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
                            .intensity(44_000f)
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
                view.viewport = Viewport(0, 0, renderSize, renderSize)
                view.blendMode = View.BlendMode.TRANSLUCENT
                // Disable post-processing & shadow maps so Filament preserves alpha=0 transparent cutouts cleanly
                view.isPostProcessingEnabled = false
                view.setShadowingEnabled(false)

                val animator = asset.instance?.animator
                val animCount = animator?.animationCount ?: 0
                val animDuration = if (animCount > 0) animator!!.getAnimationDuration(0) else 0f
                if (animator != null && animCount > 0) {
                    animator.applyAnimation(0, 0f)
                    animator.updateBoneMatrices()
                }

                val box = asset.boundingBox
                val cx = box.center[0].takeIf { it.isFinite() } ?: 0f
                val cy = box.center[1].takeIf { it.isFinite() } ?: 0f
                val cz = box.center[2].takeIf { it.isFinite() } ?: 0f
                val hx = box.halfExtent[0].takeIf { it.isFinite() && it > 0f } ?: 0.5f
                val hy = box.halfExtent[1].takeIf { it.isFinite() && it > 0f } ?: 0.5f
                val hz = box.halfExtent[2].takeIf { it.isFinite() && it > 0f } ?: 0.5f
                val maxHalf = maxOf(hx, hy, hz, 1e-3f)

                val orthoHalf = (maxHalf * 1.45).coerceAtLeast(0.002)
                val camDist = (maxHalf * 4.5).coerceAtLeast(0.05)
                val nearPlane = (camDist * 0.05).coerceAtLeast(0.001)
                val farPlane = (camDist + maxHalf * 6.0).coerceAtLeast(nearPlane + 10.0)
                camera.setProjection(
                    Camera.Projection.ORTHO,
                    -orthoHalf, orthoHalf,
                    -orthoHalf, orthoHalf,
                    nearPlane,
                    farPlane
                )

                val totalFrames = (config.directions * framesPerDir).coerceAtLeast(1)
                val baked = ArrayList<BakedFrame>(totalFrames)
                var frameTimeNs = System.nanoTime()
                fun nextFrameTimeNs(): Long {
                    frameTimeNs = maxOf(System.nanoTime(), frameTimeNs + 16_666_667L)
                    return frameTimeNs
                }

                onProgress(0, totalFrames)

                try {
                    // Warm up Filament ubershaders and prime ImageReader swapchain before capturing
                    val initialPitchDeg = config.cameraPreset.pitchDeg.toDouble()
                    val initialPitchRad = Math.toRadians(initialPitchDeg)
                    val initialYawRad = Math.toRadians(config.cameraPreset.yawOffsetDeg.toDouble())
                    val warmVertical = abs(initialPitchDeg) >= 88.0
                    camera.lookAt(
                        (cx + camDist * cos(initialPitchRad) * sin(initialYawRad)),
                        (cy + camDist * sin(initialPitchRad)),
                        (cz + camDist * cos(initialPitchRad) * cos(initialYawRad)),
                        cx.toDouble(), cy.toDouble(), cz.toDouble(),
                        if (warmVertical) -sin(initialYawRad) else 0.0,
                        if (warmVertical) 0.0 else 1.0,
                        if (warmVertical) -cos(initialYawRad) else 0.0
                    )
                    warmupFrame(engine, renderer, swapChain, view, imageReader, ::nextFrameTimeNs)

                    val pitchDeg = config.cameraPreset.pitchDeg.toDouble()
                    val pitchRad = Math.toRadians(pitchDeg)
                    val isNearVertical = abs(pitchDeg) >= 88.0

                    for (dir in 0 until config.directions) {
                        val angleDeg = dir * (360.0 / config.directions) + config.cameraPreset.yawOffsetDeg
                        val yawRad = Math.toRadians(angleDeg)
                        val camX = cx + camDist * cos(pitchRad) * sin(yawRad)
                        val camY = cy + camDist * sin(pitchRad)
                        val camZ = cz + camDist * cos(pitchRad) * cos(yawRad)

                        val upX = if (isNearVertical) -sin(yawRad) else 0.0
                        val upY = if (isNearVertical) 0.0 else 1.0
                        val upZ = if (isNearVertical) -cos(yawRad) else 0.0

                        camera.lookAt(
                            camX, camY, camZ,
                            cx.toDouble(), cy.toDouble(), cz.toDouble(),
                            upX, upY, upZ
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
                                imageReader = imageReader,
                                size = renderSize,
                                handler = worker.handler,
                                nextFrameTimeNs = ::nextFrameTimeNs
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
                    baked
                } finally {
                    assetLoader.destroyAsset(asset)
                    resourceLoader.destroy()
                    materialProvider.destroy()
                    assetLoader.destroy()
                    scene.indirectLight = null
                    engine.destroyIndirectLight(indirectLight)
                    if (studioCubemap != null) {
                        engine.destroyTexture(studioCubemap)
                    }
                    scene.removeEntity(keyLight)
                    scene.removeEntity(fillLight)
                    engine.destroyEntity(keyLight)
                    engine.destroyEntity(fillLight)
                    EntityManager.get().destroy(keyLight)
                    EntityManager.get().destroy(fillLight)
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
            }
        }
    }

    private suspend fun warmupFrame(
        engine: Engine,
        renderer: Renderer,
        swapChain: SwapChain,
        view: View,
        imageReader: ImageReader,
        nextFrameTimeNs: () -> Long
    ) {
        repeat(4) {
            if (renderer.beginFrame(swapChain, nextFrameTimeNs())) {
                renderer.render(view)
                renderer.endFrame()
                engine.flushAndWait()
                drainImageReader(imageReader)
                return
            }
            drainImageReader(imageReader)
            delay(16L)
        }
    }

    private suspend fun captureOffscreenFrame(
        engine: Engine,
        renderer: Renderer,
        swapChain: SwapChain,
        view: View,
        imageReader: ImageReader,
        size: Int,
        handler: Handler,
        nextFrameTimeNs: () -> Long
    ): Bitmap {
        var begun = false
        for (attempt in 0 until 16) {
            if (renderer.beginFrame(swapChain, nextFrameTimeNs())) {
                begun = true
                break
            }
            drainImageReader(imageReader)
            delay(16L)
        }
        if (!begun) {
            return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }

        val deferred = CompletableDeferred<Bitmap>()
        val pixelBuffer = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())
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

        val readPixelsBmp = withTimeoutOrNull(2500L) { deferred.await() }
        val readerFallbackBmp = acquireBitmapFromImageReader(imageReader, size)

        val selected = if (readPixelsBmp != null && hasVisiblePixels(readPixelsBmp)) {
            readerFallbackBmp?.recycle()
            readPixelsBmp
        } else if (readerFallbackBmp != null && hasVisiblePixels(readerFallbackBmp)) {
            readPixelsBmp?.recycle()
            readerFallbackBmp
        } else {
            readerFallbackBmp?.recycle()
            readPixelsBmp ?: Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }
        return FilamentStudioLighting.applyLinearToSrgb(selected)
    }

    private fun drainImageReader(imageReader: ImageReader) {
        runCatching {
            while (true) {
                val img = imageReader.acquireNextImage() ?: break
                img.close()
            }
        }
    }

    private fun acquireBitmapFromImageReader(imageReader: ImageReader, expectedSize: Int): Bitmap? =
        runCatching {
            val image = imageReader.acquireLatestImage() ?: return null
            try {
                val plane = image.planes.firstOrNull() ?: return null
                val width = image.width.coerceAtLeast(1)
                val height = image.height.coerceAtLeast(1)
                val rowStride = plane.rowStride
                val pixelStride = plane.pixelStride.coerceAtLeast(4)
                val buf = plane.buffer
                buf.rewind()

                val pixels = IntArray(width * height)
                val rowBytes = ByteArray(rowStride)
                for (y in 0 until height) {
                    val remaining = buf.remaining()
                    if (remaining <= 0) break
                    val toRead = minOf(rowStride, remaining)
                    buf.get(rowBytes, 0, toRead)
                    val rowOffset = y * width
                    for (x in 0 until width) {
                        val bIdx = x * pixelStride
                        if (bIdx + 3 < toRead) {
                            val r = rowBytes[bIdx].toInt() and 0xFF
                            val g = rowBytes[bIdx + 1].toInt() and 0xFF
                            val b = rowBytes[bIdx + 2].toInt() and 0xFF
                            val a = rowBytes[bIdx + 3].toInt() and 0xFF
                            pixels[rowOffset + x] = Color.argb(a, r, g, b)
                        }
                    }
                }
                val bmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
                if (width == expectedSize && height == expectedSize) {
                    bmp
                } else {
                    Bitmap.createScaledBitmap(bmp, expectedSize, expectedSize, false).also {
                        bmp.recycle()
                    }
                }
            } finally {
                image.close()
            }
        }.getOrNull()

    private fun hasVisiblePixels(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val row = IntArray(w)
        val stepY = (h / 32).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            for (x in row.indices) {
                if (Color.alpha(row[x]) >= 16) return true
            }
            y += stepY
        }
        return false
    }

    private fun applyVoxelMaterialOverrides(asset: FilamentAsset, config: BakeConfig) {
        if (config.voxelMaterials.isEmpty()) return
        val instances = asset.instance?.materialInstances ?: return
        val hexRegex = Regex("#([0-9a-fA-F]{6})")

        instances.forEach { mi ->
            runCatching {
                val parsedColor = hexRegex.find(mi.name)?.groupValues?.getOrNull(1)?.let { hex ->
                    (0xFF000000L or hex.toLong(16)).toInt()
                } ?: return@runCatching

                val material = mi.material
                val targetProps = config.voxelMaterials.entries
                    .minByOrNull { (argb, _) -> colorDistanceSq(parsedColor, argb) }
                    ?.value
                    ?.clamped()
                    ?: config.defaultMaterial

                if (material.hasParameter("metallicFactor")) {
                    mi.setParameter("metallicFactor", targetProps.metallic)
                }
                if (material.hasParameter("roughnessFactor")) {
                    mi.setParameter("roughnessFactor", targetProps.roughness)
                }
                if (targetProps.emissive > 0.01f && material.hasParameter("emissiveFactor")) {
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

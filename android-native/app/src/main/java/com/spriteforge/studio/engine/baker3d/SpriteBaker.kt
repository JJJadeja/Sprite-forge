package com.spriteforge.studio.engine.baker3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.math.Position
import io.github.sceneview.node.CameraNode
import io.github.sceneview.node.ModelNode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.cos
import kotlin.math.sin

@Serializable
data class BakedSpriteFrameMeta(
    val name: String,
    val directionIndex: Int,
    val angleDegrees: Float,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

@Serializable
data class BakedSpriteSheetMeta(
    val assetName: String,
    val tileWidth: Int,
    val tileHeight: Int,
    val columns: Int,
    val rows: Int,
    val projection: String = "ORTHO",
    val cameraPreset: String = "Isometric",
    val frames: List<BakedSpriteFrameMeta>
)

data class SpriteBakeOutput(
    val spriteSheet: Bitmap,
    val pngBytes: ByteArray,
    val metadata: BakedSpriteSheetMeta,
    val metadataJson: String
)

/**
 * SceneView + Filament offscreen 8-directional orthographic GLB sprite baker
 * with predefined orthographic camera [Preset] configurations (Isometric, Top-Down, Side-View).
 *
 * Uses a dedicated [HandlerThread] Worker for EGL/Filament rendering and pixel readback
 * so the Android UI thread remains completely responsive during heavy 3D-to-2D bakes.
 */
class SpriteBaker(private val context: Context) {

    /**
     * Predefined orthographic camera presets users can cycle through before baking.
     */
    enum class Preset(
        val label: String,
        val pitchDegrees: Double,
        val yawOffsetDegrees: Double,
        val orthoHalfExtent: Double,
        val cameraDistance: Double
    ) {
        ISOMETRIC(
            label = "Isometric",
            pitchDegrees = 35.264,
            yawOffsetDegrees = 45.0,
            orthoHalfExtent = 0.85,
            cameraDistance = 5.0
        ),
        TOP_DOWN(
            label = "Top-Down",
            pitchDegrees = 89.0,
            yawOffsetDegrees = 0.0,
            orthoHalfExtent = 0.85,
            cameraDistance = 5.0
        ),
        SIDE_VIEW(
            label = "Side-View",
            pitchDegrees = 0.0,
            yawOffsetDegrees = 0.0,
            orthoHalfExtent = 0.85,
            cameraDistance = 5.0
        );

        fun next(): Preset = entries[(ordinal + 1) % entries.size]
    }

    /**
     * Dedicated single-thread Looper Worker hosting the Filament EGL context and readback handler.
     */
    private class RenderWorker(workerId: Int) : AutoCloseable {
        val thread = HandlerThread(
            "SpriteBakerWorker-$workerId",
            Process.THREAD_PRIORITY_DEFAULT
        ).apply { start() }
        val handler = Handler(thread.looper)
        val dispatcher = handler.asCoroutineDispatcher("SpriteBakerWorker-$workerId")

        override fun close() {
            thread.quitSafely()
        }
    }

    var activePreset: Preset = Preset.ISOMETRIC
        private set

    fun selectPreset(preset: Preset): Preset {
        activePreset = preset
        return activePreset
    }

    fun cyclePreset(): Preset {
        activePreset = activePreset.next()
        return activePreset
    }

    fun availablePresets(): List<Preset> = Preset.entries

    private val json = Json { prettyPrint = true }
    private val workerCounter = AtomicInteger(0)

    suspend fun bakeGlb8Directions(
        glbUri: Uri,
        assetName: String = "character",
        tileSize: Int = 128,
        preset: Preset = activePreset,
        orthoHalfExtent: Double = preset.orthoHalfExtent,
        pitchDegrees: Double = preset.pitchDegrees,
        sheetColumns: Int = 4,
        onDirectionProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): SpriteBakeOutput {
        val glbBytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(glbUri)?.use { it.readBytes() }
                ?: error("Unable to read GLB from URI: $glbUri")
        }

        val directions = 8
        val capturedFrames = RenderWorker(workerCounter.incrementAndGet()).use { worker ->
            withContext(worker.dispatcher) {
                val engine = Engine.create()
                val imageReader = ImageReader.newInstance(tileSize, tileSize, PixelFormat.RGBA_8888, 2)
                val swapChain = engine.createSwapChain(imageReader.surface)
                val renderer = engine.createRenderer()
                val scene = engine.createScene()
                val view = engine.createView()

                renderer.clearOptions = renderer.clearOptions.apply {
                    clear = true
                    clearColor = floatArrayOf(0f, 0f, 0f, 0f)
                }

                val modelLoader = ModelLoader(engine, context)
                val modelInstance = modelLoader.createModelInstance(ByteBuffer.wrap(glbBytes))
                    ?: error("Invalid or unsupported GLB asset")

                val modelNode = ModelNode(
                    modelInstance = modelInstance,
                    scaleToUnits = 1.0f,
                    centerOrigin = Position(0f, 0f, 0f)
                )
                scene.addEntities(modelNode.sceneEntities)

                val cameraNode = CameraNode(engine)
                cameraNode.camera.setProjection(
                    Camera.Projection.ORTHO,
                    -orthoHalfExtent,
                    orthoHalfExtent,
                    -orthoHalfExtent,
                    orthoHalfExtent,
                    0.1,
                    100.0
                )

                // Two-light rig for clean silhouette readability across all 8 angles
                val keyLight = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(1f, 0.98f, 0.95f)
                    .intensity(100_000f)
                    .direction(-0.4f, -1.0f, -0.5f)
                    .castShadows(false)
                    .build(engine, keyLight)
                scene.addEntity(keyLight)

                val fillLight = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.75f, 0.85f, 1.0f)
                    .intensity(45_000f)
                    .direction(0.6f, 0.2f, 0.7f)
                    .castShadows(false)
                    .build(engine, fillLight)
                scene.addEntity(fillLight)

                view.scene = scene
                view.camera = cameraNode.camera
                view.viewport = Viewport(0, 0, tileSize, tileSize)
                view.blendMode = View.BlendMode.TRANSLUCENT

                val frames = ArrayList<Bitmap>(directions)
                val cameraDistance = preset.cameraDistance
                val pitchRad = Math.toRadians(pitchDegrees)
                val isNearVertical = kotlin.math.abs(pitchDegrees) >= 88.0

                try {
                    for (dir in 0 until directions) {
                        val angleDeg = (dir * 45f) + preset.yawOffsetDegrees.toFloat()
                        val yawRad = Math.toRadians(angleDeg.toDouble())
                        val camX = cameraDistance * cos(pitchRad) * sin(yawRad)
                        val camY = cameraDistance * sin(pitchRad)
                        val camZ = cameraDistance * cos(pitchRad) * cos(yawRad)

                        // Guard against gimbal lock at top-down 89-90 deg pitch
                        val upX = if (isNearVertical) -sin(yawRad) else 0.0
                        val upY = if (isNearVertical) 0.0 else 1.0
                        val upZ = if (isNearVertical) -cos(yawRad) else 0.0

                        cameraNode.camera.lookAt(
                            camX, camY, camZ,
                            0.0, 0.0, 0.0,
                            upX, upY, upZ
                        )

                        val frameBmp = captureOffscreenFrame(
                            engine = engine,
                            renderer = renderer,
                            swapChain = swapChain,
                            view = view,
                            size = tileSize,
                            handler = worker.handler
                        )
                        frames.add(frameBmp)
                        onDirectionProgress?.invoke(dir + 1, directions)
                    }
                    frames
                } finally {
                    modelNode.destroy()
                    modelLoader.destroy()
                    cameraNode.destroy()
                    scene.removeEntity(keyLight)
                    scene.removeEntity(fillLight)
                    engine.destroyEntity(keyLight)
                    engine.destroyEntity(fillLight)
                    EntityManager.get().destroy(keyLight)
                    EntityManager.get().destroy(fillLight)
                    engine.destroyView(view)
                    engine.destroyScene(scene)
                    engine.destroyRenderer(renderer)
                    engine.destroySwapChain(swapChain)
                    imageReader.close()
                    engine.destroy()
                }
            }
        }

        // Pack captured 8-directional frames into a PNG atlas + JSON metadata off the UI thread
        return withContext(Dispatchers.Default) {
            val cols = sheetColumns.coerceIn(1, directions)
            val rows = (directions + cols - 1) / cols
            val atlas = Bitmap.createBitmap(cols * tileSize, rows * tileSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(atlas)
            val paint = Paint().apply {
                isFilterBitmap = false
                isAntiAlias = false
            }

            val frameMetas = ArrayList<BakedSpriteFrameMeta>(directions)
            capturedFrames.forEachIndexed { idx, frameBmp ->
                val col = idx % cols
                val row = idx / cols
                val px = col * tileSize
                val py = row * tileSize
                canvas.drawBitmap(frameBmp, px.toFloat(), py.toFloat(), paint)
                frameBmp.recycle()

                frameMetas.add(
                    BakedSpriteFrameMeta(
                        name = "${assetName}_dir_$idx",
                        directionIndex = idx,
                        angleDegrees = idx * 45f,
                        x = px,
                        y = py,
                        width = tileSize,
                        height = tileSize
                    )
                )
            }

            val pngBytes = ByteArrayOutputStream().use { baos ->
                atlas.compress(Bitmap.CompressFormat.PNG, 100, baos)
                baos.toByteArray()
            }

            val metadata = BakedSpriteSheetMeta(
                assetName = assetName,
                tileWidth = tileSize,
                tileHeight = tileSize,
                columns = cols,
                rows = rows,
                cameraPreset = preset.label,
                frames = frameMetas
            )
            val metadataJson = json.encodeToString(metadata)

            SpriteBakeOutput(
                spriteSheet = atlas,
                pngBytes = pngBytes,
                metadata = metadata,
                metadataJson = metadataJson
            )
        }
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
        val buffer = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())

        if (renderer.beginFrame(swapChain, System.nanoTime())) {
            renderer.render(view)
            val descriptor = Texture.PixelBufferDescriptor(
                buffer,
                Texture.Format.RGBA,
                Texture.Type.UBYTE,
                1,
                0,
                0,
                0,
                handler
            ) {
                buffer.rewind()
                val raw = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                raw.copyPixelsFromBuffer(buffer)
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
}

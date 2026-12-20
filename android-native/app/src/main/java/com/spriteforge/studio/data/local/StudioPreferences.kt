package com.spriteforge.studio.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
enum class CanvasBackgroundStyle(val label: String) {
    CHECKER_DARK("Dark Checker"),
    CHECKER_SLATE("Slate Checker"),
    SOLID_DARK("Midnight"),
    SOLID_LIGHT("Paper")
}

@Serializable
enum class VisionPipelineMode(val label: String, val hint: String) {
    STANDARD_OFFLINE(
        "Standard Offline",
        "Android 7+ built-in foreground cutout & local depth relief (0 MB setup)"
    ),
    CUSTOM_LOCAL_MODEL(
        "Custom Local",
        "Run your own .onnx or .tflite cutout/depth model from device storage"
    ),
    CUSTOM_SERVER(
        "Custom Server",
        "Send photo to your own endpoint URL (auto-falls back offline)"
    )
}

@Serializable
enum class CustomServerFormat(val label: String) {
    AUTO_DETECT("Auto Detect"),
    SPRITE_IMAGE("2D Image"),
    DEPTH_MAP("Depth Map"),
    VOXEL_OR_GLB("3D Model (.vox/.glb)")
}

@Serializable
enum class ModelInputNorm(val label: String) {
    IMAGENET("ImageNet"),
    RMBG_CENTERED("[-0.5..0.5]"),
    UNIT_01("[0..1]")
}

@Serializable
enum class StylusButtonAction(val label: String) {
    ERASE("Temp Erase"),
    EYEDROPPER("Color Pick"),
    PAN("Pan / Move")
}

@Serializable
data class StudioPreferences(
    val defaultCanvasSize: Int = 32,
    val defaultBrushSize: Int = 1,
    val showGridByDefault: Boolean = true,
    val gridOpacity: Float = 0.16f,
    val hapticsEnabled: Boolean = true,
    val twoFingerUndoEnabled: Boolean = true,
    val showPixelCoordsHud: Boolean = true,
    val leftHandedLayout: Boolean = false,
    val stylusHoverCursor: Boolean = true,
    val stylusPalmRejection: Boolean = true,
    val stylusOnlyDraw: Boolean = false,
    val stylusPressureSize: Boolean = false,
    val stylusButtonAction: StylusButtonAction = StylusButtonAction.ERASE,
    val canvasBackground: CanvasBackgroundStyle = CanvasBackgroundStyle.CHECKER_DARK,
    val visionMode: VisionPipelineMode = VisionPipelineMode.STANDARD_OFFLINE,
    val smartCutoutEnabled: Boolean = true,
    val customCutoutModelPath: String = "",
    val customCutoutModelName: String = "",
    val customCutoutModelStatus: String = "",
    val customDepthModelPath: String = "",
    val customDepthModelName: String = "",
    val customDepthModelStatus: String = "",
    val customModelInputNorm: ModelInputNorm = ModelInputNorm.IMAGENET,
    val invertCustomDepth: Boolean = false,
    val customServerUrl: String = "",
    val customServerApiKey: String = "",
    val customServerHeaderName: String = "Authorization",
    val customServerFormat: CustomServerFormat = CustomServerFormat.AUTO_DETECT
) {
    fun clamped(): StudioPreferences = copy(
        defaultCanvasSize = defaultCanvasSize.coerceIn(8, 128),
        defaultBrushSize = defaultBrushSize.coerceIn(1, 3),
        gridOpacity = gridOpacity.coerceIn(0.04f, 0.50f),
        customServerUrl = customServerUrl.trim(),
        customServerHeaderName = customServerHeaderName.trim().ifBlank { "Authorization" }
    )
}

object StudioPreferencesStore {
    private const val PREFS_FILE = "studio_prefs.json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _preferences = MutableStateFlow(StudioPreferences())
    val preferences: StateFlow<StudioPreferences> = _preferences.asStateFlow()

    @Volatile
    private var initialized = false

    suspend fun load(context: Context): StudioPreferences = withContext(Dispatchers.IO) {
        if (initialized) return@withContext _preferences.value
        val file = File(context.filesDir, PREFS_FILE)
        val loaded = if (file.exists()) {
            runCatching {
                json.decodeFromString<StudioPreferences>(file.readText(Charsets.UTF_8)).clamped()
            }.getOrNull()
        } else {
            null
        } ?: StudioPreferences()
        _preferences.value = loaded
        initialized = true
        loaded
    }

    suspend fun update(context: Context, transform: (StudioPreferences) -> StudioPreferences): StudioPreferences =
        withContext(Dispatchers.IO) {
            val next = transform(_preferences.value).clamped()
            _preferences.value = next
            initialized = true
            val file = File(context.filesDir, PREFS_FILE)
            val tmp = File(context.filesDir, "$PREFS_FILE.tmp")
            val payload = json.encodeToString(next)
            tmp.writeText(payload, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
            next
        }
}

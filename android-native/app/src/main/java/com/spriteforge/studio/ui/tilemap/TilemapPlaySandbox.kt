package com.spriteforge.studio.ui.tilemap

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.data.local.HudThemeSeed
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.engine.audio.ChiptuneSfxEngine
import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import com.spriteforge.studio.engine.tilemap.BossArchetypePreset
import com.spriteforge.studio.engine.tilemap.BossBehaviorCard
import com.spriteforge.studio.engine.tilemap.BossPatternConfig
import com.spriteforge.studio.engine.tilemap.Hd2dLightingEngine
import com.spriteforge.studio.engine.tilemap.LivingWeatherEngine
import com.spriteforge.studio.engine.tilemap.LivingWeatherMode
import com.spriteforge.studio.engine.tilemap.WorldMoodPreset
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SandboxActor(
    val x: Float,
    val y: Float,
    val hp: Int = 3,
    val maxHp: Int = 3,
    val hitFlashSec: Float = 0f,
    val nudgeX: Float = 0f,
    val nudgeY: Float = 0f,
    val cardIdx: Int = 0,
    val cardTimerSec: Float = 0f,
    val dashVx: Float = 0f,
    val dashVy: Float = 0f,
    val firedNovaInCard: Boolean = false
)

private data class SandboxProjectile(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float
)

private data class SandboxSpark(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TilemapPlaySandbox(
    gridSize: Int,
    groundCells: List<TilePlacement?>,
    propCells: List<TilePlacement?>,
    collisionCells: List<Boolean>,
    showGround: Boolean,
    showProps: Boolean,
    showCollision: Boolean,
    imagePalette: Map<String, ImageBitmap>,
    worldMood: WorldMoodPreset,
    hd2dTorchEnabled: Boolean,
    hudTheme: HudThemeSeed?,
    heroName: String,
    heroWidth: Int,
    heroHeight: Int,
    heroFrames: List<ImageBitmap>,
    heroAlbedos: List<IntArray>,
    heroNormals: List<IntArray>,
    heroJuiceEvents: List<FrameJuiceEvent?>,
    heroDirections: Int,
    heroFrameDelayMs: Int,
    bossConfig: BossPatternConfig,
    weatherMode: LivingWeatherMode,
    livingTurfEnabled: Boolean,
    onSelectWorldMood: (WorldMoodPreset) -> Unit,
    onToggleHd2dTorch: () -> Unit,
    onSelectWeatherMode: (LivingWeatherMode) -> Unit,
    onToggleLivingTurf: () -> Unit,
    onToggleCollisionOverlay: () -> Unit,
    onSelectBossArchetype: (BossArchetypePreset) -> Unit,
    onCycleBossCard: (Int) -> Unit,
    onAddBossCard: () -> Unit,
    onRemoveLastBossCard: () -> Unit,
    onTogglePhase2Enrage: () -> Unit,
    onExportHtml5Game: () -> Unit,
    onExitPlayTest: () -> Unit,
    modifier: Modifier = Modifier,
    gridWidth: Int = gridSize,
    gridHeight: Int = gridSize,
    overheadCells: List<TilePlacement?> = emptyList(),
    showOverhead: Boolean = true,
    objects: List<MapObjectPlacement> = emptyList()
) {
    BackHandler(enabled = true) {
        onExitPlayTest()
    }
    val mapW = gridWidth.coerceAtLeast(1)
    val mapH = gridHeight.coerceAtLeast(1)

    val initialSpawn = remember(mapW, mapH, collisionCells, objects) {
        val heroMarker = objects.firstOrNull { it.type == MapObjectType.HERO_SPAWN }
        if (heroMarker != null) {
            (heroMarker.x + 0.5f) to (heroMarker.y + 0.5f)
        } else {
            var sx = mapW / 2f + 0.5f
            var sy = mapH / 2f + 0.5f
            outer@ for (y in 0 until mapH) {
                for (x in 0 until mapW) {
                    if (collisionCells.getOrNull(y * mapW + x) != true) {
                        sx = x + 0.5f
                        sy = y + 0.5f
                        break@outer
                    }
                }
            }
            sx to sy
        }
    }

    val initialActors = remember(mapW, mapH, collisionCells, initialSpawn, bossConfig.archetype, objects) {
        val found = ArrayList<SandboxActor>(3)
        val wantCount = if (bossConfig.isDummyOnly) 2 else 1
        val maxHp = bossConfig.archetype.maxHp
        val bossMarker = objects.firstOrNull { it.type == MapObjectType.BOSS_SPAWN }
        if (bossMarker != null) {
            found += SandboxActor(bossMarker.x + 0.5f, bossMarker.y + 0.5f, hp = maxHp, maxHp = maxHp)
        }
        if (found.size < wantCount) {
            for (y in mapH - 2 downTo 1) {
                for (x in mapW - 2 downTo 1) {
                    if (collisionCells.getOrNull(y * mapW + x) != true) {
                        val cx = x + 0.5f
                        val cy = y + 0.5f
                        if (hypot(cx - initialSpawn.first, cy - initialSpawn.second) >= 2.2f) {
                            if (found.none { hypot(cx - it.x, cy - it.y) < 2.2f }) {
                                found += SandboxActor(cx, cy, hp = maxHp, maxHp = maxHp)
                                if (found.size >= wantCount) break
                            }
                        }
                    }
                }
                if (found.size >= wantCount) break
            }
        }
        if (found.isEmpty()) {
            found += SandboxActor(
                x = (mapW - 1.5f).coerceAtLeast(1.5f),
                y = (mapH / 2f + 0.5f),
                hp = maxHp,
                maxHp = maxHp
            )
        }
        found
    }

    var playerX by remember(mapW, mapH, objects) { mutableFloatStateOf(initialSpawn.first) }
    var playerY by remember(mapW, mapH, objects) { mutableFloatStateOf(initialSpawn.second) }
    var inputVecX by remember { mutableFloatStateOf(0f) }
    var inputVecY by remember { mutableFloatStateOf(0f) }
    var aimDirX by remember { mutableFloatStateOf(1f) }
    var aimDirY by remember { mutableFloatStateOf(0f) }
    var isDashing by remember { mutableStateOf(false) }
    var facingLeft by remember { mutableStateOf(false) }
    var facingDirIdx by remember { mutableIntStateOf(0) }
    var animClockMs by remember { mutableFloatStateOf(0f) }
    var worldClockSec by remember { mutableFloatStateOf(0f) }
    var isCollidingWall by remember { mutableStateOf(false) }

    var stepAudioTimer by remember { mutableFloatStateOf(0f) }
    var slashTimerSec by remember { mutableFloatStateOf(0f) }
    var hitStopTimerSec by remember { mutableFloatStateOf(0f) }
    var screenShakePx by remember { mutableFloatStateOf(0f) }
    var heroInvulnSec by remember { mutableFloatStateOf(0f) }
    var comboCount by remember { mutableIntStateOf(0) }
    var hpRemaining by remember { mutableIntStateOf(99) }
    var arenaResultBanner by remember { mutableStateOf<String?>(null) }
    var showFxBossSheet by remember { mutableStateOf(false) }

    val actors = remember(mapW, mapH, initialActors) {
        mutableStateListOf<SandboxActor>().apply { addAll(initialActors) }
    }
    val projectiles = remember(mapW, mapH, bossConfig.archetype) {
        mutableStateListOf<SandboxProjectile>()
    }
    val sparks = remember { mutableStateListOf<SandboxSpark>() }

    fun collidesAt(nx: Float, ny: Float): Boolean {
        val half = 0.28f
        if (nx - half < 0f || nx + half > mapW.toFloat()) return true
        if (ny - half < 0f || ny + half > mapH.toFloat()) return true
        val minGx = floor((nx - half).toDouble()).toInt().coerceIn(0, mapW - 1)
        val maxGx = floor((nx + half).toDouble()).toInt().coerceIn(0, mapW - 1)
        val minGy = floor((ny - half).toDouble()).toInt().coerceIn(0, mapH - 1)
        val maxGy = floor((ny + half).toDouble()).toInt().coerceIn(0, mapH - 1)
        for (gy in minGy..maxGy) {
            for (gx in minGx..maxGx) {
                if (collisionCells.getOrNull(gy * mapW + gx) == true) return true
            }
        }
        return false
    }

    fun resetArenaState() {
        playerX = initialSpawn.first
        playerY = initialSpawn.second
        comboCount = 0
        hpRemaining = 99
        heroInvulnSec = 0f
        arenaResultBanner = null
        projectiles.clear()
        sparks.clear()
        actors.clear()
        actors.addAll(initialActors)
    }

    fun triggerSlashAttack() {
        if (arenaResultBanner != null) return
        slashTimerSec = 0.22f
        val totalFrames = heroFrames.size.coerceAtLeast(1)
        val framesPerDir = (totalFrames / heroDirections.coerceAtLeast(1)).coerceAtLeast(1)
        val animStep = ((animClockMs / heroFrameDelayMs.coerceAtLeast(50)).toInt()) % framesPerDir
        val curIdx = (facingDirIdx * framesPerDir + animStep).coerceIn(0, heroFrames.lastIndex)
        val curJuice = heroJuiceEvents.getOrNull(curIdx) ?: heroJuiceEvents.firstOrNull { it != null }

        val sfx = curJuice?.sfxPreset?.takeIf { it != ChiptuneSfxPreset.NONE } ?: ChiptuneSfxPreset.SWORD_SLASH
        ChiptuneSfxEngine.play(sfx)

        val strikeX = playerX + aimDirX * 0.9f
        val strikeY = playerY + aimDirY * 0.9f
        val sparkTint = Color((curJuice?.sparkColorHex ?: 0xFFFACC15L).toInt())
        val baseSparks = (curJuice?.sparkCount ?: 10).coerceIn(6, 20)

        var anyHit = false
        for (i in actors.indices) {
            val d = actors[i]
            if (d.hp <= 0) continue
            val dist = hypot(d.x - strikeX, d.y - strikeY)
            if (dist <= 1.32f) {
                anyHit = true
                val activeCard = bossConfig.cards.getOrNull(d.cardIdx % bossConfig.cards.size.coerceAtLeast(1))
                val dmg = if (!bossConfig.isDummyOnly && activeCard?.isVulnerable == true) 2 else 1
                comboCount += dmg
                val rawNextHp = d.hp - dmg
                val nextHp = if (bossConfig.isDummyOnly && rawNextHp <= 0) d.maxHp else rawNextHp.coerceAtLeast(0)
                val kx = if (dist > 0.05f) (d.x - playerX) / hypot(d.x - playerX, d.y - playerY) else aimDirX
                val ky = if (dist > 0.05f) (d.y - playerY) / hypot(d.x - playerX, d.y - playerY) else aimDirY
                actors[i] = d.copy(
                    hp = nextHp,
                    hitFlashSec = 0.16f,
                    nudgeX = kx * 0.18f,
                    nudgeY = ky * 0.18f
                )
                for (s in 0 until baseSparks) {
                    val ang = (s.toFloat() / baseSparks) * 6.283f + animClockMs * 0.01f
                    val spd = 2.2f + ((s * 37) % 10) * 0.25f
                    sparks += SandboxSpark(
                        x = d.x,
                        y = d.y,
                        vx = cos(ang) * spd,
                        vy = sin(ang) * spd,
                        life = 0.34f,
                        maxLife = 0.34f,
                        color = if (dmg > 1) Color(0xFFFDE047) else sparkTint
                    )
                }
                if (!bossConfig.isDummyOnly && nextHp <= 0) {
                    arenaResultBanner = "BOSS DEFEATED! (COMBO x$comboCount)"
                    ChiptuneSfxEngine.play(ChiptuneSfxPreset.POWER_UP)
                    for (s in 0 until 20) {
                        val ang = (s / 20f) * 6.283f
                        sparks += SandboxSpark(
                            x = d.x,
                            y = d.y,
                            vx = cos(ang) * 4.0f,
                            vy = sin(ang) * 4.0f,
                            life = 0.6f,
                            maxLife = 0.6f,
                            color = Color(0xFFFACC15)
                        )
                    }
                }
            }
        }
        if (anyHit) {
            ChiptuneSfxEngine.play(ChiptuneSfxPreset.HIT_IMPACT)
            screenShakePx = (curJuice?.shakePx ?: 4).coerceAtLeast(3).toFloat()
            hitStopTimerSec = ((curJuice?.hitStopMs ?: 60).coerceIn(30, 140)) / 1000f
        } else {
            screenShakePx = (curJuice?.shakePx ?: 1).toFloat()
        }
    }

    LaunchedEffect(gridSize, collisionCells, heroDirections, heroFrameDelayMs, bossConfig) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) {
                    lastNs = nowNs
                    return@withFrameNanos
                }
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = nowNs
                worldClockSec += dt

                if (screenShakePx > 0.1f) {
                    screenShakePx = (screenShakePx - dt * 28f).coerceAtLeast(0f)
                } else {
                    screenShakePx = 0f
                }

                if (slashTimerSec > 0f) slashTimerSec = (slashTimerSec - dt).coerceAtLeast(0f)
                if (heroInvulnSec > 0f) heroInvulnSec = (heroInvulnSec - dt).coerceAtLeast(0f)

                for (i in sparks.lastIndex downTo 0) {
                    val sp = sparks[i]
                    val nextLife = sp.life - dt
                    if (nextLife <= 0f) {
                        sparks.removeAt(i)
                    } else {
                        sparks[i] = sp.copy(
                            x = sp.x + sp.vx * dt,
                            y = sp.y + sp.vy * dt,
                            life = nextLife
                        )
                    }
                }

                if (hitStopTimerSec > 0f) {
                    hitStopTimerSec = (hitStopTimerSec - dt).coerceAtLeast(0f)
                    return@withFrameNanos
                }

                if (arenaResultBanner != null) return@withFrameNanos

                val mag = hypot(inputVecX, inputVecY)
                if (mag > 0.08f) {
                    val nx = inputVecX / mag
                    val ny = inputVecY / mag
                    aimDirX = nx
                    aimDirY = ny

                    val speed = if (isDashing) 5.6f else 3.2f
                    val stepX = nx * speed * dt
                    val stepY = ny * speed * dt
                    var touchedWall = false

                    val candX = playerX + stepX
                    if (!collidesAt(candX, playerY)) playerX = candX else touchedWall = true
                    val candY = playerY + stepY
                    if (!collidesAt(playerX, candY)) playerY = candY else touchedWall = true
                    isCollidingWall = touchedWall

                    if (nx < -0.15f) facingLeft = true
                    else if (nx > 0.15f) facingLeft = false

                    if (heroDirections > 1) {
                        val rawRad = atan2(nx.toDouble(), ny.toDouble())
                        val norm = ((rawRad / (2.0 * PI)) + 1.0) % 1.0
                        facingDirIdx = (norm * heroDirections).roundToInt() % heroDirections
                    } else {
                        facingDirIdx = 0
                    }
                    animClockMs += dt * 1000f * (if (isDashing) 1.55f else 1f)

                    stepAudioTimer += dt
                    val stepInterval = if (isDashing) 0.18f else 0.28f
                    if (stepAudioTimer >= stepInterval) {
                        stepAudioTimer = 0f
                        ChiptuneSfxEngine.play(ChiptuneSfxPreset.FOOTSTEP)
                    }
                } else {
                    isCollidingWall = false
                    stepAudioTimer = 0.18f
                }

                // Update Actors / No-Code Boss Pattern AI
                val cards = bossConfig.cards.ifEmpty { listOf(BossBehaviorCard.PATROL) }
                for (i in actors.indices) {
                    val a = actors[i]
                    if (a.hp <= 0) continue

                    val recFlash = (a.hitFlashSec - dt).coerceAtLeast(0f)
                    val recNudgeX = a.nudgeX * (1f - (dt * 12f).coerceAtMost(0.9f))
                    val recNudgeY = a.nudgeY * (1f - (dt * 12f).coerceAtMost(0.9f))

                    if (bossConfig.isDummyOnly) {
                        actors[i] = a.copy(hitFlashSec = recFlash, nudgeX = recNudgeX, nudgeY = recNudgeY)
                        continue
                    }

                    val enraged = bossConfig.phase2Enrage && a.hp <= (a.maxHp + 1) / 2
                    val speedMult = if (enraged) 1.45f else 1.0f
                    val card = cards[a.cardIdx % cards.size]
                    var bx = a.x
                    var by = a.y
                    var bDashVx = a.dashVx
                    var bDashVy = a.dashVy
                    var firedNova = a.firedNovaInCard

                    when (card) {
                        BossBehaviorCard.PATROL -> {
                            val dx = playerX - bx
                            val dy = playerY - by
                            val dist = hypot(dx, dy).coerceAtLeast(0.05f)
                            val move = 1.35f * speedMult * dt
                            val cx = bx + (dx / dist) * move
                            val cy = by + (dy / dist) * move
                            if (!collidesAt(cx, by)) bx = cx
                            if (!collidesAt(bx, cy)) by = cy
                        }
                        BossBehaviorCard.TELEGRAPH -> {
                            val dx = playerX - bx
                            val dy = playerY - by
                            val dist = hypot(dx, dy).coerceAtLeast(0.05f)
                            bDashVx = (dx / dist) * 4.5f * speedMult
                            bDashVy = (dy / dist) * 4.5f * speedMult
                        }
                        BossBehaviorCard.DASH_LUNGE -> {
                            val cx = bx + bDashVx * dt
                            val cy = by + bDashVy * dt
                            if (!collidesAt(cx, by)) bx = cx
                            if (!collidesAt(bx, cy)) by = cy
                        }
                        BossBehaviorCard.NOVA_RING -> {
                            if (!firedNova) {
                                firedNova = true
                                ChiptuneSfxEngine.play(ChiptuneSfxPreset.LASER_ZAP)
                                val boltCount = if (enraged) 10 else 6
                                for (b in 0 until boltCount) {
                                    val ang = (b.toFloat() / boltCount) * 6.28318f
                                    projectiles += SandboxProjectile(
                                        x = bx,
                                        y = by,
                                        vx = cos(ang) * (2.9f * speedMult),
                                        vy = sin(ang) * (2.9f * speedMult),
                                        life = 2.4f
                                    )
                                }
                            }
                        }
                        BossBehaviorCard.STUN_WINDOW -> {
                            // Boss rests briefly, taking 2x combo damage
                        }
                    }

                    var nextTimer = a.cardTimerSec + dt * speedMult
                    var nextIdx = a.cardIdx
                    if (nextTimer >= card.durationSec) {
                        nextTimer = 0f
                        nextIdx = (a.cardIdx + 1) % cards.size
                        firedNova = false
                    }

                    actors[i] = a.copy(
                        x = bx,
                        y = by,
                        hitFlashSec = recFlash,
                        nudgeX = recNudgeX,
                        nudgeY = recNudgeY,
                        cardIdx = nextIdx,
                        cardTimerSec = nextTimer,
                        dashVx = bDashVx,
                        dashVy = bDashVy,
                        firedNovaInCard = firedNova
                    )

                    if (heroInvulnSec <= 0f && !card.isVulnerable && hypot(bx - playerX, by - playerY) < 0.56f) {
                        hpRemaining = (hpRemaining - 12).coerceAtLeast(0)
                        heroInvulnSec = 0.85f
                        screenShakePx = 5f
                        ChiptuneSfxEngine.play(ChiptuneSfxPreset.HIT_IMPACT)
                    }
                }

                // Update Boss Projectiles
                for (i in projectiles.lastIndex downTo 0) {
                    val p = projectiles[i]
                    val nx = p.x + p.vx * dt
                    val ny = p.y + p.vy * dt
                    val nl = p.life - dt
                    val gx = floor(nx.toDouble()).toInt()
                    val gy = floor(ny.toDouble()).toInt()
                    val hitWall = gx !in 0 until mapW || gy !in 0 until mapH || collisionCells.getOrNull(gy * mapW + gx) == true
                    if (nl <= 0f || hitWall) {
                        projectiles.removeAt(i)
                        continue
                    }
                    if (heroInvulnSec <= 0f && hypot(nx - playerX, ny - playerY) < 0.42f) {
                        hpRemaining = (hpRemaining - 10).coerceAtLeast(0)
                        heroInvulnSec = 0.75f
                        screenShakePx = 4f
                        ChiptuneSfxEngine.play(ChiptuneSfxPreset.HIT_IMPACT)
                        projectiles.removeAt(i)
                        continue
                    }
                    projectiles[i] = p.copy(x = nx, y = ny, life = nl)
                }

                if (hpRemaining <= 0) {
                    arenaResultBanner = "DEFEATED BY ${bossConfig.archetype.label.uppercase()}!"
                    ChiptuneSfxEngine.play(ChiptuneSfxPreset.EXPLOSION)
                }
            }
        }
    }

    val totalHeroFrames = heroFrames.size.coerceAtLeast(1)
    val framesPerDir = (totalHeroFrames / heroDirections.coerceAtLeast(1)).coerceAtLeast(1)
    val animStep = ((animClockMs / heroFrameDelayMs.coerceAtLeast(50)).toInt()) % framesPerDir
    val chosenIdx = (facingDirIdx * framesPerDir + animStep).coerceIn(0, heroFrames.lastIndex.coerceAtLeast(0))
    val lightBucketX = ((aimDirX * 3f).roundToInt()) / 3f
    val lightBucketY = ((aimDirY * 3f).roundToInt()) / 3f
    val torchPulseBucket = if (hd2dTorchEnabled) (0.94f + 0.08f * sin(animClockMs * 0.008f)) else 1.0f

    val relitHeroBitmap: ImageBitmap? = remember(
        chosenIdx,
        worldMood,
        hd2dTorchEnabled,
        lightBucketX,
        lightBucketY,
        (torchPulseBucket * 10).roundToInt(),
        heroAlbedos,
        heroNormals,
        slashTimerSec > 0.12f
    ) {
        val albedo = heroAlbedos.getOrNull(chosenIdx)
        if (albedo == null || (!hd2dTorchEnabled && worldMood == WorldMoodPreset.DAYLIGHT)) {
            heroFrames.getOrNull(chosenIdx)
        } else {
            val normal = heroNormals.getOrNull(chosenIdx)
            val effectiveMood = if (hd2dTorchEnabled) worldMood else WorldMoodPreset.DAYLIGHT
            Hd2dLightingEngine.relightHeroBitmap(
                width = heroWidth,
                height = heroHeight,
                albedoPixels = albedo,
                normalPixels = normal,
                mood = effectiveMood,
                lightDirX = lightBucketX,
                lightDirY = lightBucketY - 0.35f,
                torchPulse = torchPulseBucket,
                tintOverlayArgb = if (slashTimerSec > 0.15f) 0x44FFFFFF else 0
            ).asImageBitmap()
        }
    }

    val shakeOffX = if (screenShakePx > 0.1f) (sin(animClockMs * 0.45f) * screenShakePx) else 0f
    val shakeOffY = if (screenShakePx > 0.1f) (cos(animClockMs * 0.62f) * screenShakePx) else 0f

    val moodOverlayColor = remember(worldMood, hd2dTorchEnabled) {
        if (!hd2dTorchEnabled && worldMood == WorldMoodPreset.DAYLIGHT) {
            Color.Transparent
        } else {
            when (worldMood) {
                WorldMoodPreset.DAYLIGHT -> Color.Transparent
                WorldMoodPreset.SUNSET -> Color(0x38EA580C)
                WorldMoodPreset.TORCH_NIGHT -> Color(0x88040B1A)
                WorldMoodPreset.CYBER_NEON -> Color(0x6E170A32)
                WorldMoodPreset.POISON_MIST -> Color(0x6E0B2618)
            }
        }
    }

    val leadActor = actors.firstOrNull()
    val leadCard = if (leadActor != null && !bossConfig.isDummyOnly) {
        val cards = bossConfig.cards.ifEmpty { listOf(BossBehaviorCard.PATROL) }
        cards[leadActor.cardIdx % cards.size]
    } else null

    val fxBossBadgeCount = (if (!bossConfig.isDummyOnly) 1 else 0) +
        (if (weatherMode != LivingWeatherMode.NONE) 1 else 0) +
        (if (worldMood != WorldMoodPreset.DAYLIGHT) 1 else 0)

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Test · $heroName (${mapW}×${mapH})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF38BDF8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (fxBossBadgeCount > 0) Color(0xFF1E1B4B) else Color(0xFF0F172A))
                        .border(
                            1.dp,
                            if (fxBossBadgeCount > 0) Color(0xFFA78BFA) else Color(0xFF334155),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { showFxBossSheet = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (bossConfig.isDummyOnly) "FX & Boss" else "Boss: ${bossConfig.archetype.label}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (fxBossBadgeCount > 0) Color(0xFFDDD6FE) else Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF065F46))
                        .border(1.dp, Color(0xFF34D399), RoundedCornerShape(8.dp))
                        .clickable(onClick = onExportHtml5Game)
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = ".HTML5",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA7F3D0),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showCollision) Color(0xFF0369A1) else Color(0xFF0F172A))
                        .border(
                            1.dp,
                            if (showCollision) Color(0xFF38BDF8) else Color(0xFF334155),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable(onClick = onToggleCollisionOverlay)
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Hit",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onExitPlayTest)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Paint",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        val hudStatus = if (leadActor != null && !bossConfig.isDummyOnly) {
            "HP $hpRemaining  x$comboCount  ${leadActor.hp}/${leadActor.maxHp} ${leadCard?.badge ?: ""}"
        } else {
            "HP $hpRemaining  COMBO $comboCount  ${worldMood.label.uppercase()}"
        }

        if (hudTheme != null) {
            SyncedHudBar(hud = hudTheme, label = hudStatus)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("HP $hpRemaining", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF34D399), maxLines = 1, softWrap = false)
                Text("COMBO x$comboCount", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFACC15), maxLines = 1, softWrap = false)
                Text(
                    text = if (leadActor != null && !bossConfig.isDummyOnly) "${bossConfig.archetype.label} ${leadActor.hp}/${leadActor.maxHp}" else worldMood.label,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFF472B6),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Playable HD-2D Viewport (locked in weighted BoxWithConstraints so arena NEVER scrolls off-screen)
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val fitScale = min(maxWidth.value / mapW.toFloat(), maxHeight.value / mapH.toFloat())
            val arenaW = (fitScale * mapW).dp
            val arenaH = (fitScale * mapH).dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = arenaW, height = arenaH)
                    .offset(x = shakeOffX.dp, y = shakeOffY.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF070C18))
                    .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(6.dp)
            ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / mapW
                val cellH = size.height / mapH

                val checkLight = Color(0xFF141E33)
                val checkDark = Color(0xFF0E1628)
                for (y in 0 until mapH) {
                    for (x in 0 until mapW) {
                        drawRect(
                            color = if (((x + y) and 1) == 0) checkLight else checkDark,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                        )
                    }
                }

                if (showGround) drawTileLayer(groundCells, mapW, mapH, cellW, cellH, imagePalette)
                if (showProps) drawTileLayer(propCells, mapW, mapH, cellW, cellH, imagePalette)

                // Engine #4: Living Interactive Turf & Water Ripples (bends away from hero / slash!)
                if (livingTurfEnabled) {
                    val bladeH = (cellH * 0.28f).coerceIn(4f, 14f)
                    val bladeW = (cellW * 0.08f).coerceIn(1.5f, 3.5f)
                    for (ty in 0 until mapH) {
                        for (tx in 0 until mapW) {
                            val idx = ty * mapW + tx
                            val gId = groundCells.getOrNull(idx)?.tileId
                            val pId = propCells.getOrNull(idx)?.tileId
                            val isGrass = LivingWeatherEngine.isFoliageTileId(gId) || LivingWeatherEngine.isFoliageTileId(pId)
                            val isWater = LivingWeatherEngine.isWaterTileId(gId)
                            val cxTile = tx + 0.5f
                            val cyTile = ty + 0.5f
                            val heroDist = hypot(playerX - cxTile, playerY - cyTile)

                            if (isGrass) {
                                val pushDir = if (heroDist < 1.35f) {
                                    val dx = cxTile - playerX
                                    val strength = (1.35f - heroDist) * (if (slashTimerSec > 0f || isDashing) 10f else 5.5f)
                                    (if (dx >= 0f) 1f else -1f) * strength
                                } else 0f
                                val wind = sin(worldClockSec * 2.6f + tx * 0.8f + ty * 0.5f) * (cellW * 0.09f)
                                val totalLean = wind + pushDir
                                val baseX1 = tx * cellW + cellW * 0.30f
                                val baseX2 = tx * cellW + cellW * 0.68f
                                val baseY = (ty + 0.85f) * cellH
                                drawLine(
                                    color = Color(0xFF4ADE80).copy(alpha = 0.72f),
                                    start = Offset(baseX1, baseY),
                                    end = Offset(baseX1 + totalLean, baseY - bladeH),
                                    strokeWidth = bladeW
                                )
                                drawLine(
                                    color = Color(0xFF22C55E).copy(alpha = 0.72f),
                                    start = Offset(baseX2, baseY - 2f),
                                    end = Offset(baseX2 + totalLean * 0.9f, baseY - bladeH * 0.9f),
                                    strokeWidth = bladeW
                                )
                            } else if (isWater) {
                                val wavePhase = sin(worldClockSec * 3.2f + tx + ty)
                                val rippleAlpha = if (heroDist < 1.4f) 0.65f else 0.32f
                                drawLine(
                                    color = Color(0xFFBAE6FD).copy(alpha = rippleAlpha),
                                    start = Offset(tx * cellW + cellW * 0.2f + wavePhase * 3f, ty * cellH + cellH * 0.45f),
                                    end = Offset(tx * cellW + cellW * 0.75f + wavePhase * 3f, ty * cellH + cellH * 0.45f),
                                    strokeWidth = 2f
                                )
                            }
                        }
                    }
                }

                val pxCenter = playerX * cellW
                val pyCenter = playerY * cellH

                if (moodOverlayColor != Color.Transparent) {
                    drawRect(color = moodOverlayColor, size = size)
                }

                if (hd2dTorchEnabled && worldMood != WorldMoodPreset.DAYLIGHT) {
                    val pulse = 1.0f + 0.06f * sin(animClockMs * 0.01f)
                    val torchRadius = min(size.width, size.height) * 0.42f * pulse
                    val torchColor = Color(
                        red = worldMood.torchColorR.coerceIn(0f, 1f),
                        green = worldMood.torchColorG.coerceIn(0f, 1f),
                        blue = worldMood.torchColorB.coerceIn(0f, 1f),
                        alpha = 0.42f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(torchColor, torchColor.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(pxCenter, pyCenter),
                            radius = torchRadius
                        ),
                        radius = torchRadius,
                        center = Offset(pxCenter, pyCenter),
                        blendMode = BlendMode.Screen
                    )
                    // Dynamic light glow on placed TORCH objects
                    objects.forEach { obj ->
                        if (obj.type == MapObjectType.TORCH) {
                            val tx = (obj.x + 0.5f) * cellW
                            val ty = (obj.y + 0.5f) * cellH
                            val tr = maxOf(cellW, cellH) * 2.8f * pulse
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0x88FB923C), Color(0x28F59E0B), Color.Transparent),
                                    center = Offset(tx, ty),
                                    radius = tr
                                ),
                                radius = tr,
                                center = Offset(tx, ty),
                                blendMode = BlendMode.Screen
                            )
                        }
                    }
                }

                if (showCollision) {
                    val solidFill = Color(0x55EF4444)
                    val solidStroke = Color(0xAAFCA5A5)
                    for (y in 0 until mapH) {
                        for (x in 0 until mapW) {
                            if (collisionCells.getOrNull(y * mapW + x) == true) {
                                val left = x * cellW
                                val top = y * cellH
                                drawRect(
                                    color = solidFill,
                                    topLeft = Offset(left + 1f, top + 1f),
                                    size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f))
                                )
                                drawRect(
                                    color = solidStroke,
                                    topLeft = Offset(left + 1f, top + 1f),
                                    size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f)),
                                    style = Stroke(width = 1.2f)
                                )
                            }
                        }
                    }
                }

                // Draw Target Dummies or No-Code Boss
                val customBossBmp = bossConfig.bossSpriteTileId?.let { imagePalette[it] }
                val cards = bossConfig.cards.ifEmpty { listOf(BossBehaviorCard.PATROL) }
                actors.forEach { d ->
                    if (d.hp <= 0) return@forEach
                    val dx = (d.x + d.nudgeX) * cellW
                    val dy = (d.y + d.nudgeY) * cellH
                    val radius = cellW * (if (bossConfig.isDummyOnly) 0.28f else 0.36f)
                    val activeCard = cards[d.cardIdx % cards.size]
                    val enraged = !bossConfig.isDummyOnly && bossConfig.phase2Enrage && d.hp <= (d.maxHp + 1) / 2

                    drawOval(
                        color = Color(0x66000000),
                        topLeft = Offset(dx - radius, dy + radius * 0.55f),
                        size = Size(radius * 2f, radius * 0.7f)
                    )

                    if (!bossConfig.isDummyOnly && activeCard == BossBehaviorCard.TELEGRAPH) {
                        drawCircle(
                            color = Color(0xCCEF4444),
                            radius = radius * 1.48f,
                            center = Offset(dx, dy),
                            style = Stroke(width = 3f)
                        )
                    }
                    if (enraged) {
                        drawCircle(
                            color = Color(0x55F97316),
                            radius = radius * 1.28f,
                            center = Offset(dx, dy),
                            style = Stroke(width = 2.5f)
                        )
                    }

                    if (!bossConfig.isDummyOnly && customBossBmp != null) {
                        val bSz = (radius * 2.4f).roundToInt().coerceAtLeast(12)
                        drawImage(
                            image = customBossBmp,
                            dstOffset = IntOffset((dx - bSz / 2f).roundToInt(), (dy - bSz / 2f).roundToInt()),
                            dstSize = IntSize(bSz, bSz),
                            filterQuality = FilterQuality.None
                        )
                    } else {
                        val bodyCol = if (d.hitFlashSec > 0f) Color.White else Color(bossConfig.archetype.primaryArgb.toInt())
                        val headCol = if (d.hitFlashSec > 0f) Color(0xFFFDE047) else Color(bossConfig.archetype.accentArgb.toInt())
                        drawRect(
                            color = bodyCol,
                            topLeft = Offset(dx - radius * 0.72f, dy - radius * 0.35f),
                            size = Size(radius * 1.44f, radius * 1.25f)
                        )
                        drawCircle(
                            color = headCol,
                            radius = radius * 0.56f,
                            center = Offset(dx, dy - radius * 0.55f)
                        )
                        if (!bossConfig.isDummyOnly && activeCard.isVulnerable) {
                            drawCircle(
                                color = Color(0xFFFACC15),
                                radius = radius * 0.9f,
                                center = Offset(dx, dy),
                                style = Stroke(width = 2.2f)
                            )
                        }
                    }

                    // Mini HP bar above enemy
                    val barW = radius * 2.1f
                    val barTop = dy - radius * 1.55f
                    drawRect(color = Color(0xCC0F172A), topLeft = Offset(dx - barW / 2f, barTop), size = Size(barW, 5f))
                    drawRect(
                        color = if (enraged) Color(0xFFF97316) else Color(0xFFEF4444),
                        topLeft = Offset(dx - barW / 2f, barTop),
                        size = Size(barW * (d.hp.toFloat() / d.maxHp.coerceAtLeast(1)), 5f)
                    )
                }

                // Boss Projectiles
                projectiles.forEach { p ->
                    drawCircle(
                        color = Color(0xFFF43F5E),
                        radius = (cellW * 0.16f).coerceIn(4f, 12f),
                        center = Offset(p.x * cellW, p.y * cellH)
                    )
                    drawCircle(
                        color = Color(0xFFFDE047),
                        radius = (cellW * 0.08f).coerceIn(2f, 6f),
                        center = Offset(p.x * cellW, p.y * cellH)
                    )
                }

                // Ground shadow for hero
                val moving = hypot(inputVecX, inputVecY) > 0.08f
                val bobOffset = if (moving) sin(animClockMs / 65f) * (cellH * 0.06f) else 0f
                drawOval(
                    color = Color(0x77000000),
                    topLeft = Offset(pxCenter - cellW * 0.30f, pyCenter + cellH * 0.24f),
                    size = Size(cellW * 0.60f, cellH * 0.22f)
                )

                val blinkHide = heroInvulnSec > 0f && ((heroInvulnSec * 16f).toInt() and 1) == 1
                val heroBmp = relitHeroBitmap
                if (heroBmp != null && !blinkHide) {
                    val drawSize = (minOf(cellW, cellH) * 1.15f).roundToInt().coerceAtLeast(8)
                    val dstLeft = (pxCenter - drawSize / 2f).roundToInt()
                    val dstTop = (pyCenter - drawSize * 0.62f + bobOffset).roundToInt()
                    val flipHoriz = heroDirections <= 1 && facingLeft
                    if (flipHoriz) {
                        withTransform({
                            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(pxCenter, dstTop + drawSize / 2f))
                        }) {
                            drawImage(
                                image = heroBmp,
                                dstOffset = IntOffset(dstLeft, dstTop),
                                dstSize = IntSize(drawSize, drawSize),
                                filterQuality = FilterQuality.None
                            )
                        }
                    } else {
                        drawImage(
                            image = heroBmp,
                            dstOffset = IntOffset(dstLeft, dstTop),
                            dstSize = IntSize(drawSize, drawSize),
                            filterQuality = FilterQuality.None
                        )
                    }
                }

                if (slashTimerSec > 0f) {
                    val progress = 1f - (slashTimerSec / 0.22f)
                    val arcAngleDeg = (atan2(aimDirY.toDouble(), aimDirX.toDouble()) * 180.0 / PI).toFloat()
                    val arcRadius = cellW * 0.92f
                    drawArc(
                        color = Color(0xFFE0F2FE).copy(alpha = (1f - progress).coerceIn(0f, 1f)),
                        startAngle = arcAngleDeg - 65f + progress * 40f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(pxCenter - arcRadius, pyCenter - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = (cellW * 0.22f).coerceIn(4f, 14f))
                    )
                }

                sparks.forEach { sp ->
                    val alpha = (sp.life / sp.maxLife).coerceIn(0f, 1f)
                    drawRect(
                        color = sp.color.copy(alpha = alpha),
                        topLeft = Offset(sp.x * cellW - 3f, sp.y * cellH - 3f),
                        size = Size(6f, 6f)
                    )
                }

                // Overhead layer drawn ABOVE hero & actors (roofs, tree tops, arches, bridges)
                if (showOverhead && overheadCells.isNotEmpty()) {
                    drawTileLayer(overheadCells, mapW, mapH, cellW, cellH, imagePalette)
                }

                // Engine #4: Living Weather Particles overlay (Fireflies, Rain & Splash, Snow, Embers)
                when (weatherMode) {
                    LivingWeatherMode.NONE -> Unit
                    LivingWeatherMode.FIREFLIES -> {
                        for (i in 0 until 16) {
                            val sx = (((i * 73) % 100) / 100f) * size.width + sin(worldClockSec * 1.4f + i) * 18f
                            val sy = (((i * 41) % 100) / 100f) * size.height + cos(worldClockSec * 1.1f + i * 2f) * 14f
                            val glow = (0.35f + 0.55f * (0.5f + 0.5f * sin(worldClockSec * 3.5f + i))).coerceIn(0.1f, 0.9f)
                            drawCircle(
                                color = Color(0xFFFDE047).copy(alpha = glow),
                                radius = 3.2f,
                                center = Offset(sx, sy)
                            )
                        }
                    }
                    LivingWeatherMode.RAIN_SPLASH -> {
                        for (i in 0 until 26) {
                            val rx = ((((i * 53) % 100) / 100f) * size.width + worldClockSec * 45f) % size.width
                            val ry = ((((i * 37) % 100) / 100f) * size.height + worldClockSec * 290f) % size.height
                            drawLine(
                                color = Color(0x887DD3FC),
                                start = Offset(rx, ry),
                                end = Offset(rx - 3f, ry + 11f),
                                strokeWidth = 1.6f
                            )
                            if (ry > size.height * 0.88f) {
                                drawOval(
                                    color = Color(0x66BAE6FD),
                                    topLeft = Offset(rx - 4f, ry + 10f),
                                    size = Size(8f, 3f),
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    }
                    LivingWeatherMode.SNOW_DRIFT -> {
                        for (i in 0 until 22) {
                            val sx = ((((i * 67) % 100) / 100f) * size.width + sin(worldClockSec * 1.8f + i) * 16f + size.width) % size.width
                            val sy = ((((i * 29) % 100) / 100f) * size.height + worldClockSec * 52f) % size.height
                            drawRect(
                                color = Color(0xCCFFFFFF),
                                topLeft = Offset(sx, sy),
                                size = Size(4f, 4f)
                            )
                        }
                    }
                    LivingWeatherMode.EMBER_ASH -> {
                        for (i in 0 until 20) {
                            val ex = ((((i * 59) % 100) / 100f) * size.width + sin(worldClockSec * 2.2f + i) * 14f + size.width) % size.width
                            val ey = size.height - (((((i * 43) % 100) / 100f) * size.height + worldClockSec * 75f) % size.height)
                            drawRect(
                                color = Color(0xFFF97316).copy(alpha = 0.85f),
                                topLeft = Offset(ex, ey),
                                size = Size(4f, 4f)
                            )
                        }
                    }
                }
            }

            val gx = floor(playerX.toDouble()).toInt().coerceIn(0, mapW - 1)
            val gy = floor(playerY.toDouble()).toInt().coerceIn(0, mapH - 1)
            Text(
                text = "Tile ($gx,$gy) · ${if (isCollidingWall) "WALL" else if (slashTimerSec > 0f) "SLASH!" else if (leadCard != null) leadCard.badge else if (isDashing) "DASH" else "WALK"}",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (isCollidingWall) Color(0xFFFCA5A5) else Color(0xFF34D399),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC020617))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )

            arenaResultBanner?.let { banner ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xEB020617))
                        .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = banner,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFACC15),
                        maxLines = 1,
                        softWrap = false
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0284C7))
                            .clickable { resetArenaState() }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Rematch",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        } // closes BoxWithConstraints

        // Virtual Touch Joystick + SLASH + DASH Controls (always pinned below arena!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(94.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF070C18))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { inputVecX = 0f; inputVecY = 0f },
                            onDragCancel = { inputVecX = 0f; inputVecY = 0f }
                        ) { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val maxR = (min(size.width, size.height) / 2f) - 14f
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            val d = hypot(dx, dy).coerceAtLeast(1f)
                            val clamped = (d / maxR).coerceIn(0f, 1f)
                            inputVecX = (dx / d) * clamped
                            inputVecY = (dy / d) * clamped
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (size.minDimension / 2f) - 5f
                drawCircle(color = Color(0xFF334155), radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))
                val knobX = center.x + inputVecX * (radius * 0.62f)
                val knobY = center.y + inputVecY * (radius * 0.62f)
                drawCircle(color = Color(0xFF38BDF8), radius = 17.dp.toPx(), center = Offset(knobX, knobY))
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 80.dp, height = 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (slashTimerSec > 0f) Color(0xFFEF4444) else Color(0xFF7F1D1D))
                            .border(1.5.dp, if (slashTimerSec > 0f) Color(0xFFFCA5A5) else Color(0xFFEF4444), RoundedCornerShape(12.dp))
                            .clickable { triggerSlashAttack() }
                    ) {
                        Text("SLASH", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = Color.White, maxLines = 1, softWrap = false)
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 82.dp, height = 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDashing) Color(0xFFF59E0B) else Color(0xFF1E293B))
                            .border(1.5.dp, if (isDashing) Color(0xFFFDE68A) else Color(0xFF334155), RoundedCornerShape(12.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isDashing = true
                                        tryAwaitRelease()
                                        isDashing = false
                                    }
                                )
                            }
                    ) {
                        Text(
                            text = if (isDashing) "DASH!" else "DASH",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDashing) Color(0xFF0F172A) else Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${worldMood.label} · ${weatherMode.label}",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showFxBossSheet = true }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Text(
                        text = "Reset",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1E293B))
                            .clickable { resetArenaState() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }

    if (showFxBossSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFxBossSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF0B1120)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Atmosphere, Living Turf & Boss Maker",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text("HD-2D Mood, Torch & Living Turf", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = hd2dTorchEnabled,
                        onClick = onToggleHd2dTorch,
                        label = { Text(if (hd2dTorchEnabled) "Torch: ON" else "Torch: OFF", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = livingTurfEnabled,
                        onClick = onToggleLivingTurf,
                        label = { Text(if (livingTurfEnabled) "Turf: ON" else "Turf: OFF", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    WorldMoodPreset.entries.forEach { mood ->
                        FilterChip(
                            selected = worldMood == mood,
                            onClick = { onSelectWorldMood(mood) },
                            label = { Text(mood.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text("Living Weather Engine", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LivingWeatherMode.entries.forEach { w ->
                        FilterChip(
                            selected = weatherMode == w,
                            onClick = { onSelectWeatherMode(w) },
                            label = { Text(w.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text("No-Code Enemy & Boss Pattern Maker", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF472B6))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BossArchetypePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = bossConfig.archetype == preset,
                            onClick = { onSelectBossArchetype(preset) },
                            label = { Text(preset.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                    if (!bossConfig.isDummyOnly) {
                        FilterChip(
                            selected = bossConfig.phase2Enrage,
                            onClick = onTogglePhase2Enrage,
                            label = { Text("Enrage P2", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                if (!bossConfig.isDummyOnly) {
                    Text("Behavior Card Sequence (Tap any card to cycle)", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        bossConfig.cards.forEachIndexed { idx, card ->
                            val isRunning = leadActor != null && (leadActor.cardIdx % bossConfig.cards.size) == idx
                            FilterChip(
                                selected = isRunning,
                                onClick = { onCycleBossCard(idx) },
                                label = {
                                    Text(
                                        text = "${idx + 1}.${card.label}",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = onAddBossCard,
                            label = { Text("+Card", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                        if (bossConfig.cards.size > 1) {
                            FilterChip(
                                selected = false,
                                onClick = onRemoveLastBossCard,
                                label = { Text("-Card", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedHudBar(
    hud: HudThemeSeed,
    label: String
) {
    val bmp = remember(hud.revision, label) {
        val outW = 192
        val outH = 24
        val px = IntArray(outW * outH)
        val pSize = hud.panelSize.coerceAtLeast(3)
        val margin = hud.insetMargin.coerceIn(1, pSize / 3)
        val centerEndSrc = pSize - margin

        for (y in 0 until outH) {
            val sy = when {
                y < margin -> y
                y >= outH - margin -> pSize - (outH - y)
                else -> {
                    val innerH = (outH - margin * 2).coerceAtLeast(1)
                    val srcInner = (centerEndSrc - margin).coerceAtLeast(1)
                    margin + ((y - margin) * srcInner) / innerH
                }
            }.coerceIn(0, pSize - 1)
            for (x in 0 until outW) {
                val sx = when {
                    x < margin -> x
                    x >= outW - margin -> pSize - (outW - x)
                    else -> {
                        val innerW = (outW - margin * 2).coerceAtLeast(1)
                        val srcInner = (centerEndSrc - margin).coerceAtLeast(1)
                        margin + ((x - margin) * srcInner) / innerW
                    }
                }.coerceIn(0, pSize - 1)
                px[y * outW + x] = hud.panelPixels[sy * pSize + sx]
            }
        }

        val safeText = label.uppercase().take(22)
        val startX = margin + 4
        val startY = (outH - 8) / 2
        safeText.forEachIndexed { idx, ch ->
            val glyph = hud.glyphs[ch]
            val gxBase = startX + idx * 8
            if (glyph != null && glyph.size == 64) {
                for (gy in 0 until 8) {
                    val py = startY + gy
                    if (py !in 0 until outH) continue
                    for (gx in 0 until 8) {
                        val dstX = gxBase + gx
                        if (dstX !in 0 until outW) continue
                        if (glyph[gy * 8 + gx] != 0) {
                            px[py * outW + dstX] = hud.fontColorArgb
                        }
                    }
                }
            }
        }
        Bitmap.createBitmap(px, outW, outH, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        drawImage(
            image = bmp,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.None
        )
    }
}

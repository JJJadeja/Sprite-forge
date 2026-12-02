package com.spriteforge.studio.engine.tilemap

/**
 * No-Code Enemy & Boss Pattern Cards:
 * defines modular AI phases that can be chained, reordered, and exported into playable micro-games.
 */
enum class BossBehaviorCard(
    val label: String,
    val badge: String,
    val durationSec: Float,
    val isVulnerable: Boolean
) {
    PATROL("Patrol", "PATROL", 1.7f, false),
    TELEGRAPH("Warn Ring", "WARN!", 0.9f, false),
    DASH_LUNGE("Dash Lunge", "DASH!", 0.7f, false),
    NOVA_RING("Nova Bolts", "NOVA!", 0.85f, false),
    STUN_WINDOW("Stun 2x", "STUN 2X", 1.9f, true);

    fun next(): BossBehaviorCard {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

enum class BossArchetypePreset(
    val label: String,
    val maxHp: Int,
    val primaryArgb: Long,
    val accentArgb: Long,
    val defaultCards: List<BossBehaviorCard>,
    val defaultPhase2Enrage: Boolean
) {
    TRAINING_DUMMY(
        label = "Dummies",
        maxHp = 3,
        primaryArgb = 0xFFDC2626L,
        accentArgb = 0xFFFCA5A5L,
        defaultCards = listOf(BossBehaviorCard.PATROL),
        defaultPhase2Enrage = false
    ),
    SLIME_GUARD(
        label = "Slime King",
        maxHp = 6,
        primaryArgb = 0xFF22C55EL,
        accentArgb = 0xFF86EFACL,
        defaultCards = listOf(
            BossBehaviorCard.PATROL,
            BossBehaviorCard.TELEGRAPH,
            BossBehaviorCard.DASH_LUNGE,
            BossBehaviorCard.STUN_WINDOW
        ),
        defaultPhase2Enrage = false
    ),
    EMBER_MAGE(
        label = "Ember Mage",
        maxHp = 8,
        primaryArgb = 0xFFF97316L,
        accentArgb = 0xFFFDE047L,
        defaultCards = listOf(
            BossBehaviorCard.PATROL,
            BossBehaviorCard.TELEGRAPH,
            BossBehaviorCard.NOVA_RING,
            BossBehaviorCard.STUN_WINDOW
        ),
        defaultPhase2Enrage = true
    ),
    IRON_TITAN(
        label = "Iron Titan",
        maxHp = 12,
        primaryArgb = 0xFF6366F1L,
        accentArgb = 0xFFF43F5EL,
        defaultCards = listOf(
            BossBehaviorCard.PATROL,
            BossBehaviorCard.TELEGRAPH,
            BossBehaviorCard.DASH_LUNGE,
            BossBehaviorCard.NOVA_RING,
            BossBehaviorCard.STUN_WINDOW
        ),
        defaultPhase2Enrage = true
    )
}

data class BossPatternConfig(
    val archetype: BossArchetypePreset = BossArchetypePreset.SLIME_GUARD,
    val cards: List<BossBehaviorCard> = BossArchetypePreset.SLIME_GUARD.defaultCards,
    val phase2Enrage: Boolean = true,
    val bossSpriteTileId: String? = null
) {
    val isDummyOnly: Boolean
        get() = archetype == BossArchetypePreset.TRAINING_DUMMY
}

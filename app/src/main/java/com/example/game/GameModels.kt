package com.example.game

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ScreenRoute {
    MENU,
    MATCH,
}

enum class Difficulty(
    val label: String,
    val reactionInterval: Float,
    val aggression: Float,
    val kickoutPower: Float,
    val damageScale: Float,
) {
    ROOKIE("ROOKIE", reactionInterval = 0.42f, aggression = 0.55f, kickoutPower = 0.55f, damageScale = 0.85f),
    CONTENDER("CONTENDER", reactionInterval = 0.24f, aggression = 0.78f, kickoutPower = 0.85f, damageScale = 1.0f),
    LEGEND("LEGEND", reactionInterval = 0.14f, aggression = 0.94f, kickoutPower = 1.15f, damageScale = 1.15f),
}

enum class GearStyle {
    POWER_ARMOR,
    CYBER_MASK,
    BRAWLER_MOHAWK,
    VIPER_CREST,
}

@Immutable
data class Superstar(
    val id: String,
    val name: String,
    val moniker: String,
    val styleTag: String,
    val finisherName: String,
    val maxHp: Float,
    val moveSpeed: Float,
    val strikePower: Float,
    val grapplePower: Float,
    val gearStyle: GearStyle,
    val primaryColor: Color,
    val secondaryColor: Color,
    val skinTone: Color,
    val speedStat: Int,
    val powerStat: Int,
    val techStat: Int,
)

object SuperstarRoster {
    val all: List<Superstar> = listOf(
        Superstar(
            id = "apex",
            name = "TITAN VANCE",
            moniker = "APEX PROTOCOL",
            styleTag = "POWERHOUSE",
            finisherName = "ORBITAL POWERBOMB",
            maxHp = 125f,
            moveSpeed = 305f,
            strikePower = 1.05f,
            grapplePower = 1.25f,
            gearStyle = GearStyle.POWER_ARMOR,
            primaryColor = Color(0xFF00E5FF),
            secondaryColor = Color(0xFFFFB800),
            skinTone = Color(0xFFD9A37C),
            speedStat = 76,
            powerStat = 94,
            techStat = 82,
        ),
        Superstar(
            id = "spectre",
            name = "SPECTRE ZERO",
            moniker = "CYBER LUCHADOR",
            styleTag = "HIGH FLYER",
            finisherName = "450 HYPER SPLASH",
            maxHp = 105f,
            moveSpeed = 375f,
            strikePower = 1.0f,
            grapplePower = 0.98f,
            gearStyle = GearStyle.CYBER_MASK,
            primaryColor = Color(0xFF38BDF8),
            secondaryColor = Color(0xFF00E676),
            skinTone = Color(0xFFC98D68),
            speedStat = 98,
            powerStat = 78,
            techStat = 92,
        ),
        Superstar(
            id = "kane",
            name = "IRONCLAD KANE",
            moniker = "HEAVY ARTILLERY",
            styleTag = "JUGGERNAUT",
            finisherName = "REACTOR CHOKESLAM",
            maxHp = 140f,
            moveSpeed = 270f,
            strikePower = 1.22f,
            grapplePower = 1.20f,
            gearStyle = GearStyle.BRAWLER_MOHAWK,
            primaryColor = Color(0xFFFF2E54),
            secondaryColor = Color(0xFFFF7A00),
            skinTone = Color(0xFFE0B18F),
            speedStat = 64,
            powerStat = 98,
            techStat = 72,
        ),
        Superstar(
            id = "viper",
            name = "VIPER VALKYRIE",
            moniker = "STRIKE SPECIALIST",
            styleTag = "TECHNICIAN",
            finisherName = "APEX VIPER DRIVER",
            maxHp = 115f,
            moveSpeed = 340f,
            strikePower = 1.12f,
            grapplePower = 1.12f,
            gearStyle = GearStyle.VIPER_CREST,
            primaryColor = Color(0xFF00E676),
            secondaryColor = Color(0xFFFFB800),
            skinTone = Color(0xFFE7BA9A),
            speedStat = 88,
            powerStat = 84,
            techStat = 96,
        ),
    )
}

enum class FighterAction {
    IDLE,
    MOVE,
    PUNCH,
    KICK,
    GRAPPLE_SLAM,
    FINISHER,
    HIT_STUN,
    KNOCKED_DOWN,
    PINNING,
    PINNED,
    KICKOUT_BURST,
    VICTORY,
    DEFEATED,
}

@Immutable
data class FighterState(
    val isPlayer: Boolean,
    val superstar: Superstar,
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val facingRight: Boolean,
    val hp: Float,
    val trailingHp: Float,
    val momentum: Float = 0f,
    val action: FighterAction = FighterAction.IDLE,
    val actionTimer: Float = 0f,
    val actionDuration: Float = 0f,
    val hasHitCurrentMove: Boolean = false,
    val comboStep: Int = 0,
    val comboResetTimer: Float = 0f,
    val knockdownTimer: Float = 0f,
    val hitFlashTimer: Float = 0f,
    val walkPhase: Float = 0f,
) {
    val hpRatio: Float get() = (hp / superstar.maxHp).coerceIn(0f, 1f)
    val trailingHpRatio: Float get() = (trailingHp / superstar.maxHp).coerceIn(0f, 1f)
    val isFinisherReady: Boolean get() = momentum >= 100f
    val isKnockedDown: Boolean get() = action == FighterAction.KNOCKED_DOWN
    val isPinVulnerable: Boolean get() = hpRatio <= 0.35f
    val isBusy: Boolean
        get() = action == FighterAction.PUNCH ||
            action == FighterAction.KICK ||
            action == FighterAction.GRAPPLE_SLAM ||
            action == FighterAction.FINISHER ||
            action == FighterAction.HIT_STUN ||
            action == FighterAction.KNOCKED_DOWN ||
            action == FighterAction.PINNING ||
            action == FighterAction.PINNED ||
            action == FighterAction.KICKOUT_BURST ||
            action == FighterAction.VICTORY ||
            action == FighterAction.DEFEATED
}

@Immutable
data class PinState(
    val active: Boolean = false,
    val pinnerIsPlayer: Boolean = true,
    val elapsed: Float = 0f,
    val targetDuration: Float = 3.0f,
    val currentCount: Int = 0,
    val escapeProgress: Float = 0f,
    val kickoutDifficultyThreshold: Float = 1.0f,
)

enum class BannerTone {
    CYAN,
    CRIMSON,
    GOLD,
    EMERALD,
}

@Immutable
data class SlamBannerMessage(
    val id: Long,
    val title: String,
    val subtitle: String,
    val tone: BannerTone,
    val ageSeconds: Float = 0f,
    val durationSeconds: Float = 1.35f,
)

@Immutable
data class FloatingCallout(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val color: Color,
    val scale: Float = 1f,
    val ageSeconds: Float = 0f,
    val durationSeconds: Float = 0.75f,
)

@Immutable
data class ImpactEffect(
    val id: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val color: Color,
    val maxRadius: Float,
    val ageSeconds: Float = 0f,
    val durationSeconds: Float = 0.35f,
)

@Immutable
data class MatchTelemetry(
    val elapsedSeconds: Float = 0f,
    val playerStrikesLanded: Int = 0,
    val playerGrapplesLanded: Int = 0,
    val playerCurrentCombo: Int = 0,
    val playerMaxCombo: Int = 0,
    val playerDamageDealt: Int = 0,
    val aiDamageDealt: Int = 0,
    val nearFalls: Int = 0,
)

enum class WinMethod(val label: String) {
    PINFALL("3-COUNT PINFALL"),
    KNOCKOUT("KNOCKOUT"),
}

@Immutable
data class MatchOutcome(
    val winnerIsPlayer: Boolean,
    val winnerName: String,
    val loserName: String,
    val winMethod: WinMethod,
    val telemetry: MatchTelemetry,
)

@Immutable
data class RingWorldState(
    val player: FighterState,
    val opponent: FighterState,
    val pin: PinState = PinState(),
    val activeBanner: SlamBannerMessage? = null,
    val callouts: List<FloatingCallout> = emptyList(),
    val impacts: List<ImpactEffect> = emptyList(),
    val cameraShake: Float = 0f,
    val hitStopTimer: Float = 0f,
    val ropeFlexLeft: Float = 0f,
    val ropeFlexRight: Float = 0f,
    val ropeFlexTop: Float = 0f,
    val ropeFlexBottom: Float = 0f,
    val telemetry: MatchTelemetry = MatchTelemetry(),
    val canPlayerPinNow: Boolean = false,
    val outcome: MatchOutcome? = null,
)

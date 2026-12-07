package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "Player",
  val highScore: Long = 0L,
  val bestWave: Long = 1L,
  val gems: Long = 100L,
  val totalBlocksBroken: Long = 0L,
  val gamesPlayed: Long = 0L,
  val proPass: Boolean = false,
  val selectedSkin: String = OrbSkin.CYAN.id,
  val unlockedSkins: List<String> = listOf(OrbSkin.CYAN.id),
  val dailyClaimCount: Long = 0L,
  val lastDailyClaimEpochDay: Long = 0L,
  val claimedQuests: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRun(
  @DocumentId val id: String = "",
  val userId: String = "",
  val score: Long = 0L,
  val wave: Long = 1L,
  val blocksBroken: Long = 0L,
  val maxCombo: Long = 0L,
  val gemsEarned: Long = 0L,
  val skinUsed: String = OrbSkin.CYAN.id,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class OrbSkin(
  val id: String,
  val displayName: String,
  val costGems: Int,
  val proOnly: Boolean,
  val primaryHex: Long,
  val trailHex: Long,
  val tagline: String,
) {
  CYAN(
    id = "cyan",
    displayName = "Cyan Pulse",
    costGems = 0,
    proOnly = false,
    primaryHex = 0xFF22E4FF,
    trailHex = 0xFF0099CC,
    tagline = "Standard issue plasma core",
  ),
  SOLAR(
    id = "solar",
    displayName = "Solar Flare",
    costGems = 120,
    proOnly = false,
    primaryHex = 0xFFFF8C24,
    trailHex = 0xFFFF3B9A,
    tagline = "Superheated amber-magenta trail",
  ),
  VIOLET(
    id = "violet",
    displayName = "Violet Nova",
    costGems = 200,
    proOnly = false,
    primaryHex = 0xFF9D5CFF,
    trailHex = 0xFF22E4FF,
    tagline = "Ultraviolet prism resonance",
  ),
  EMERALD(
    id = "emerald",
    displayName = "Emerald Matrix",
    costGems = 300,
    proOnly = false,
    primaryHex = 0xFF10E89B,
    trailHex = 0xFF22E4FF,
    tagline = "High-velocity cyber glow",
  ),
  GOLD(
    id = "gold",
    displayName = "Royal Prism",
    costGems = 0,
    proOnly = true,
    primaryHex = 0xFFFFC83D,
    trailHex = 0xFFFFF1A8,
    tagline = "Exclusive PrismPass Pro radiance",
  );

  companion object {
    fun fromId(raw: String): OrbSkin = entries.firstOrNull { it.id == raw } ?: CYAN
  }
}

data class RewardQuest(
  val id: String,
  val title: String,
  val description: String,
  val rewardGems: Int,
  val target: Int,
  val progressSelector: (UserProfile) -> Int,
)

object GameCatalog {
  val quests =
    listOf(
      RewardQuest(
        id = "quest_first_run",
        title = "First Ignition",
        description = "Complete 1 arcade run",
        rewardGems = 50,
        target = 1,
        progressSelector = { it.gamesPlayed.toInt() },
      ),
      RewardQuest(
        id = "quest_wave_8",
        title = "Prism Breaker",
        description = "Reach Wave 8 in a single run",
        rewardGems = 80,
        target = 8,
        progressSelector = { it.bestWave.toInt() },
      ),
      RewardQuest(
        id = "quest_blocks_100",
        title = "Shard Storm",
        description = "Shatter 100 lifetime blocks",
        rewardGems = 120,
        target = 100,
        progressSelector = { it.totalBlocksBroken.toInt() },
      ),
      RewardQuest(
        id = "quest_score_5000",
        title = "Neon Overdrive",
        description = "Set a High Score of 5,000+",
        rewardGems = 180,
        target = 5000,
        progressSelector = { it.highScore.toInt() },
      ),
      RewardQuest(
        id = "quest_blocks_500",
        title = "Cosmic Demolition",
        description = "Shatter 500 lifetime blocks",
        rewardGems = 300,
        target = 500,
        progressSelector = { it.totalBlocksBroken.toInt() },
      ),
    )
}

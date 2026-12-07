package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.app.Activity
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdsManager
import com.example.data.GameCatalog
import com.example.data.OrbSkin
import com.example.data.RewardQuest
import com.example.data.UserProfile
import com.example.game.GameViewModel
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceHigh
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StarlightWhite

@Composable
fun RewardsScreen(
  viewModel: GameViewModel,
  profile: UserProfile?,
  adsManager: AdsManager,
  onNavigateToProPass: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val rewardedReady by adsManager.rewardedReady.collectAsStateWithLifecycle()
  val currentProfile = profile ?: UserProfile()
  val todayEpochDay = System.currentTimeMillis() / 86_400_000L
  val dailyAvailable = todayEpochDay > currentProfile.lastDailyClaimEpochDay
  val dailyRewardAmount =
    if (currentProfile.proPass) GameViewModel.BASE_DAILY_REWARD_GEMS * 2
    else GameViewModel.BASE_DAILY_REWARD_GEMS
  val rewardedAdGems =
    if (currentProfile.proPass) GameViewModel.BASE_REWARDED_AD_GEMS * 2
    else GameViewModel.BASE_REWARDED_AD_GEMS

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Rewards & Skins",
              style = MaterialTheme.typography.headlineMedium,
              color = StarlightWhite,
            )
            Text(
              text = "Earn Prism Gems from streaks & quests",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            color = SolarGold.copy(alpha = 0.18f),
            shape = RoundedCornerShape(14.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.Diamond, contentDescription = "Gems", tint = SolarGold, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${currentProfile.gems}",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = SolarGold,
              )
            }
          }
        }
      }

      // Daily Energy Drop Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = CosmicSurfaceHigh),
          shape = RoundedCornerShape(20.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.AutoAwesome,
                  contentDescription = null,
                  tint = NeonCyan,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Daily Energy Drop",
                  style = MaterialTheme.typography.titleMedium,
                  color = StarlightWhite,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  if (currentProfile.proPass) "+$dailyRewardAmount Gems (2x Pro Boost active)"
                  else "+$dailyRewardAmount Gems • Total claims: ${currentProfile.dailyClaimCount}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
              onClick = { viewModel.claimDailyReward(currentProfile.proPass) },
              enabled = dailyAvailable && profile != null,
              colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightVoid),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("claim_daily_button"),
            ) {
              Text(
                text = if (dailyAvailable) "Claim" else "Claimed",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      // Optional Rewarded Video Bonus (remains active even after $5.99 No-Ads upgrade)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = CosmicSurfaceHigh),
          shape = RoundedCornerShape(20.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Rewarded Video Bonus",
                  style = MaterialTheme.typography.titleMedium,
                  color = StarlightWhite,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "+$rewardedAdGems Gems • Always available (even with $5.99 No-Ads Pro)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
              onClick = {
                adsManager.showRewardedAd(
                  activity = activity,
                  onRewardEarned = { viewModel.grantRewardedAdGems(currentProfile.proPass) },
                  onUnavailable = { msg -> viewModel.showStatusMessage(msg) },
                )
              },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = StarlightWhite,
                ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("watch_rewarded_gems_button"),
            ) {
              Text(
                text = if (rewardedReady) "Watch +$rewardedAdGems" else "Load Ad",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      item {
        Text(
          text = "Milestone Quests",
          style = MaterialTheme.typography.titleLarge,
          color = StarlightWhite,
        )
      }

      items(GameCatalog.quests, key = { it.id }) { quest ->
        QuestRowCard(
          quest = quest,
          profile = currentProfile,
          isClaimed = quest.id in currentProfile.claimedQuests,
          onClaim = { viewModel.claimQuest(quest, currentProfile.proPass) },
        )
      }

      item {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Orb Skin Workshop",
          style = MaterialTheme.typography.titleLarge,
          color = StarlightWhite,
        )
      }

      items(OrbSkin.entries, key = { it.id }) { skin ->
        SkinRowCard(
          skin = skin,
          profile = currentProfile,
          onEquipOrUnlock = {
            if (skin.proOnly && !currentProfile.proPass) {
              onNavigateToProPass()
            } else {
              viewModel.selectOrUnlockSkin(skin)
            }
          },
        )
      }
    }
  }
}

@Composable
private fun QuestRowCard(
  quest: RewardQuest,
  profile: UserProfile,
  isClaimed: Boolean,
  onClaim: () -> Unit,
) {
  val progress = quest.progressSelector(profile).coerceAtMost(quest.target)
  val ready = progress >= quest.target && !isClaimed
  val rewardDisplay = if (profile.proPass) quest.rewardGems * 2 else quest.rewardGems

  Card(
    colors = CardDefaults.cardColors(containerColor = CosmicSurface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(quest.title, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
          Text(quest.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (isClaimed) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "Claimed", tint = EmeraldPulse, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Done", style = MaterialTheme.typography.labelLarge, color = EmeraldPulse)
          }
        } else {
          Button(
            onClick = onClaim,
            enabled = ready,
            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = MidnightVoid),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp).testTag("claim_quest_${quest.id}"),
          ) {
            Icon(Icons.Filled.Diamond, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("+$rewardDisplay", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
      LinearProgressIndicator(
        progress = { (progress.toFloat() / quest.target.toFloat()).coerceIn(0f, 1f) },
        color = if (isClaimed) EmeraldPulse else NeonCyan,
        trackColor = CosmicSurfaceHigh,
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
      )
      Text(
        text = "$progress / ${quest.target}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SkinRowCard(
  skin: OrbSkin,
  profile: UserProfile,
  onEquipOrUnlock: () -> Unit,
) {
  val unlocked = skin.id in profile.unlockedSkins || (skin.proOnly && profile.proPass)
  val equipped = profile.selectedSkin == skin.id
  val primary = Color(skin.primaryHex)
  val trail = Color(skin.trailHex)

  Card(
    colors = CardDefaults.cardColors(containerColor = CosmicSurface),
    shape = RoundedCornerShape(16.dp),
    modifier =
      Modifier.fillMaxWidth().let { mod ->
        if (equipped) mod.border(1.5.dp, primary, RoundedCornerShape(16.dp)) else mod
      },
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(Brush.radialGradient(listOf(StarlightWhite, primary, trail)))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(skin.displayName, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
          Text(skin.tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      when {
        equipped -> {
          Surface(color = primary.copy(alpha = 0.2f), shape = RoundedCornerShape(12.dp)) {
            Text(
              "Equipped",
              style = MaterialTheme.typography.labelLarge,
              color = primary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
        unlocked -> {
          FilledTonalButton(
            onClick = onEquipOrUnlock,
            modifier = Modifier.height(48.dp).testTag("equip_skin_${skin.id}"),
          ) {
            Text("Equip", style = MaterialTheme.typography.labelLarge)
          }
        }
        skin.proOnly -> {
          Button(
            onClick = onEquipOrUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = MidnightVoid),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp).testTag("pro_skin_${skin.id}"),
          ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Pro Pass", style = MaterialTheme.typography.labelLarge)
          }
        }
        else -> {
          val canAfford = profile.gems >= skin.costGems
          Button(
            onClick = onEquipOrUnlock,
            enabled = canAfford,
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightVoid),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp).testTag("unlock_skin_${skin.id}"),
          ) {
            Icon(Icons.Filled.Diamond, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("${skin.costGems}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
          }
        }
      }
    }
  }
}

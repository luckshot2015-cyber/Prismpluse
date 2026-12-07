package com.example.ui

import android.app.Activity
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.BillingManager
import com.example.billing.BillingUiState
import com.example.data.GameRun
import com.example.data.UserProfile
import com.example.game.UiState
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceHigh
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StarlightWhite

@Composable
fun ProPassScreen(
  profile: UserProfile?,
  runsState: UiState<List<GameRun>>,
  billingState: BillingUiState,
  billingManager: BillingManager,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val currentProfile = profile ?: UserProfile()
  val isProActive = currentProfile.proPass || billingState is BillingUiState.Purchased

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // PrismPass Pro Storefront Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = CosmicSurfaceHigh),
          shape = RoundedCornerShape(24.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.5.dp, SolarGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
        ) {
          Column {
            Box(modifier = Modifier.fillMaxWidth().height(145.dp)) {
              Image(
                painter = painterResource(id = R.drawable.img_prism_hero_1796132604087),
                contentDescription = "PrismPass Pro showcase",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .background(
                      Brush.verticalGradient(
                        listOf(MidnightVoid.copy(alpha = 0.2f), CosmicSurfaceHigh)
                      )
                    )
              )
              Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Surface(
                  color = SolarGold.copy(alpha = 0.22f),
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = if (isProActive) "ACTIVE • LIFETIME" else "ONE-TIME UPGRADE • $5.99",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "PrismPass Pro",
                  style = MaterialTheme.typography.headlineMedium,
                  color = StarlightWhite,
                )
              }
            }

            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              ProPerkRow(
                icon = Icons.Filled.Shield,
                title = "Remove Banner & Interstitial Ads",
                subtitle = "Removes all forced banner and between-run ads while keeping optional Rewarded Video bonuses.",
              )
              ProPerkRow(
                icon = Icons.Filled.Diamond,
                title = "Permanent 2x Prism Gems",
                subtitle = "Double gem rewards from pickups, daily drops, quests, and rewarded videos.",
              )
              ProPerkRow(
                icon = Icons.Filled.AutoAwesome,
                title = "2 Pro Shields & Royal Prism Skin",
                subtitle = "2 free emergency row-clear shields every run plus the exclusive gold skin.",
              )

              Spacer(modifier = Modifier.height(4.dp))

              when {
                isProActive -> {
                  Surface(
                    color = EmeraldPulse.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.padding(14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                    ) {
                      Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldPulse)
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "PrismPass Pro Active",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPulse,
                      )
                    }
                  }
                }
                billingState is BillingUiState.Connecting -> {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Connecting to Google Play Billing...", style = MaterialTheme.typography.bodyMedium)
                  }
                }
                billingState is BillingUiState.Ready -> {
                  Button(
                    onClick = {
                      val activity = context as? Activity
                      if (activity != null) {
                        billingManager.launchProPassPurchase(activity)
                      }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = MidnightVoid),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("upgrade_pro_pass_button"),
                  ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "Unlock PrismPass Pro • ${billingState.formattedPrice}",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                  }
                  OutlinedButton(
                    onClick = { billingManager.queryExistingPurchases() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_purchase_button"),
                  ) {
                    Text("Restore Purchase")
                  }
                }
                billingState is BillingUiState.Unavailable -> {
                  Surface(
                    color = CosmicSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = billingState.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      OutlinedButton(
                        onClick = { billingManager.startConnection() },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retry_billing_button"),
                      ) {
                        Text("Retry Play Billing Connection")
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Player Profile & Lifetime Stats
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = CosmicSurface),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = currentProfile.displayName,
                  style = MaterialTheme.typography.titleLarge,
                  color = StarlightWhite,
                )
                Text(
                  text = "Cloud-Synced Player Profile",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("sign_out_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign Out")
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              StatTile("HIGH SCORE", "${currentProfile.highScore}", NeonCyan)
              StatTile("BEST WAVE", "${currentProfile.bestWave}", StarlightWhite)
              StatTile("RUNS", "${currentProfile.gamesPlayed}", MaterialTheme.colorScheme.secondary)
              StatTile("SHATTERED", "${currentProfile.totalBlocksBroken}", SolarGold)
            }
          }
        }
      }

      item {
        Text(
          text = "Recent Cloud Runs",
          style = MaterialTheme.typography.titleLarge,
          color = StarlightWhite,
        )
      }

      when (runsState) {
        is UiState.Loading -> {
          item {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
        }
        is UiState.Error -> {
          item {
            Text(
              text = runsState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          if (runsState.data.isEmpty()) {
            item {
              Card(
                colors = CardDefaults.cardColors(containerColor = CosmicSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "No completed runs yet. Finish your first game in Play to log your score!",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(runsState.data, key = { it.id }) { run ->
              Card(
                colors = CardDefaults.cardColors(containerColor = CosmicSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column {
                    Text(
                      text = "Score ${run.score}",
                      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                      color = NeonCyan,
                    )
                    Text(
                      text = "Wave ${run.wave} • ${run.blocksBroken} blocks • x${run.maxCombo} combo",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Diamond, contentDescription = null, tint = SolarGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = "+${run.gemsEarned}",
                      style = MaterialTheme.typography.labelLarge,
                      color = SolarGold,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProPerkRow(icon: ImageVector, title: String, subtitle: String) {
  Row(verticalAlignment = Alignment.Top) {
    Surface(
      color = SolarGold.copy(alpha = 0.16f),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.size(36.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column {
      Text(title, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun StatTile(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = color)
  }
}

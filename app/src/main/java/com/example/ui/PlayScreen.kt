package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdBannerBar
import com.example.ads.AdsManager
import com.example.data.OrbSkin
import com.example.data.UserProfile
import com.example.game.BlockKind
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.game.GameWorldState
import com.example.game.PickupKind
import com.example.game.PrismGameEngine
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceHigh
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.StarlightWhite
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PlayScreen(
  viewModel: GameViewModel,
  profile: UserProfile?,
  adsManager: AdsManager,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val worldState by viewModel.worldState.collectAsStateWithLifecycle()
  val rewardedReady by adsManager.rewardedReady.collectAsStateWithLifecycle()
  val haptic = LocalHapticFeedback.current
  val textMeasurer = rememberTextMeasurer()
  val equippedSkin = remember(profile?.selectedSkin) {
    OrbSkin.fromId(profile?.selectedSkin ?: OrbSkin.CYAN.id)
  }

  LaunchedEffect(profile?.proPass) {
    if (profile != null) {
      viewModel.syncProPassFlag(profile.proPass)
    }
  }

  // Trigger subtle haptic on new wave clear or block shatter milestone
  var prevWave by remember { mutableIntStateOf(worldState.wave) }
  LaunchedEffect(worldState.wave) {
    if (worldState.wave > prevWave) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    prevWave = worldState.wave
  }

  // 60fps simulation ticker
  LaunchedEffect(worldState.phase) {
    if (worldState.phase == GamePhase.FIRING ||
      worldState.particles.isNotEmpty() ||
      worldState.floatingTexts.isNotEmpty() ||
      worldState.beams.isNotEmpty()
    ) {
      var lastNanos = 0L
      while (true) {
        withFrameNanos { frameNanos ->
          if (lastNanos != 0L) {
            val dt = (frameNanos - lastNanos) / 1_000_000_000f
            viewModel.stepSimulation(dt)
          }
          lastNanos = frameNanos
        }
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Compact HUD bar
    ArcadeHudBar(
      worldState = worldState,
      highScore = maxOf(profile?.highScore ?: 0L, worldState.score.toLong()),
      walletGems = (profile?.gems ?: 0L) + worldState.gemsEarned,
      onToggleSpeed = { viewModel.toggleSpeed() },
      onRecall = { viewModel.recallVolley() },
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Main 60fps Playfield Arena
    BoxWithConstraints(
      modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 560.dp),
      contentAlignment = Alignment.Center,
    ) {
      val targetAspect = PrismGameEngine.COLS.toFloat() / (PrismGameEngine.FLOOR_Y + 0.25f)
      val availW = maxWidth
      val availH = maxHeight
      val arenaW: androidx.compose.ui.unit.Dp
      val arenaH: androidx.compose.ui.unit.Dp
      if (availW / availH > targetAspect) {
        arenaH = availH
        arenaW = availH * targetAspect
      } else {
        arenaW = availW
        arenaH = availW / targetAspect
      }

      Box(
        modifier =
          Modifier.size(width = arenaW, height = arenaH)
            .clip(RoundedCornerShape(20.dp))
            .background(
              Brush.verticalGradient(
                colors = listOf(MidnightVoid, CosmicSurface, MidnightVoid)
              )
            )
            .border(
              width = 1.5.dp,
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      NeonCyan.copy(alpha = 0.6f),
                      CosmicOutline,
                      Color(equippedSkin.primaryHex).copy(alpha = 0.6f),
                    )
                ),
              shape = RoundedCornerShape(20.dp),
            )
      ) {
        Canvas(
          modifier =
            Modifier.fillMaxSize()
              .testTag("game_arena_canvas")
              .pointerInput(worldState.phase, worldState.launchX) {
                detectDragGestures(
                  onDragStart = { offset ->
                    val cellSize = size.width / PrismGameEngine.COLS.toFloat()
                    viewModel.updateAim(offset.x / cellSize, offset.y / cellSize)
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    val cellSize = size.width / PrismGameEngine.COLS.toFloat()
                    viewModel.updateAim(
                      change.position.x / cellSize,
                      change.position.y / cellSize,
                    )
                  },
                  onDragEnd = {
                    if (viewModel.worldState.value.aimAngleRad != null) {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      viewModel.fireVolley()
                    }
                  },
                  onDragCancel = { viewModel.cancelAim() },
                )
              }
        ) {
          drawPrismArena(
            state = worldState,
            equippedSkin = equippedSkin,
            textMeasurer = textMeasurer,
          )
        }

        // Subtle drag prompt on wave 1 before first shot
        if (worldState.phase == GamePhase.AIMING &&
          worldState.wave == 1 &&
          worldState.aimAngleRad == null
        ) {
          Surface(
            color = CosmicSurfaceHigh.copy(alpha = 0.85f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
          ) {
            Text(
              text = "Drag anywhere & release to fire",
              style = MaterialTheme.typography.bodyMedium,
              color = NeonCyan,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
          }
        }

        // Revive Offer Overlay
        androidx.compose.animation.AnimatedVisibility(
          visible = worldState.phase == GamePhase.REVIVE_OFFER,
          enter = fadeIn() + scaleIn(initialScale = 0.92f),
          exit = fadeOut(),
          modifier = Modifier.align(Alignment.Center).padding(20.dp),
        ) {
          ReviveOfferDialog(
            worldState = worldState,
            walletGems = (profile?.gems ?: 0L).toInt(),
            rewardedAdReady = rewardedReady,
            onWatchRewardedAd = {
              adsManager.showRewardedAd(
                activity = activity,
                onRewardEarned = { viewModel.reviveWithRewardedAd() },
                onUnavailable = { msg -> viewModel.showStatusMessage(msg) },
              )
            },
            onUseProShield = { viewModel.reviveWithProShield() },
            onUseGems = { viewModel.reviveWithGems() },
            onDecline = { viewModel.declineRevive() },
          )
        }

        // Game Over Overlay
        androidx.compose.animation.AnimatedVisibility(
          visible = worldState.phase == GamePhase.GAME_OVER,
          enter = fadeIn() + scaleIn(initialScale = 0.92f),
          exit = fadeOut(),
          modifier = Modifier.align(Alignment.Center).padding(20.dp),
        ) {
          GameOverOverlay(
            worldState = worldState,
            previousHighScore = profile?.highScore ?: 0L,
            onPlayAgain = {
              val isPro = profile?.proPass ?: false
              adsManager.showInterstitialIfAllowed(activity, isPro) {
                viewModel.startNewRun(proPass = isPro)
              }
            },
          )
        }
      }
    }

    if (profile != null && !profile.proPass) {
      Spacer(modifier = Modifier.height(6.dp))
      AdBannerBar(modifier = Modifier.widthIn(max = 560.dp).testTag("banner_ad_bar"))
    }
  }
}

@Composable
private fun ArcadeHudBar(
  worldState: GameWorldState,
  highScore: Long,
  walletGems: Long,
  onToggleSpeed: () -> Unit,
  onRecall: () -> Unit,
) {
  Surface(
    color = CosmicSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      HudMetric(label = "SCORE", value = worldState.score.toString(), accent = NeonCyan)
      HudMetric(label = "WAVE", value = worldState.wave.toString(), accent = StarlightWhite)
      HudMetric(label = "BEST", value = highScore.toString(), accent = MaterialTheme.colorScheme.secondary)

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Diamond,
          contentDescription = "Prism Gems",
          tint = SolarGold,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = walletGems.toString(),
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
          color = SolarGold,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(
          onClick = onToggleSpeed,
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
          modifier = Modifier.height(36.dp).testTag("speed_toggle_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.FastForward,
            contentDescription = "Toggle speed",
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = if (worldState.speedMultiplier > 1.5f) "2x" else "1x",
            style = MaterialTheme.typography.labelSmall,
          )
        }

        if (worldState.phase == GamePhase.FIRING) {
          FilledTonalButton(
            onClick = onRecall,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            modifier = Modifier.height(36.dp).testTag("recall_orbs_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.VerticalAlignBottom,
              contentDescription = "Recall orbs",
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HudMetric(label: String, value: String, accent: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
      color = accent,
    )
  }
}

@Composable
private fun ReviveOfferDialog(
  worldState: GameWorldState,
  walletGems: Int,
  rewardedAdReady: Boolean,
  onWatchRewardedAd: () -> Unit,
  onUseProShield: () -> Unit,
  onUseGems: () -> Unit,
  onDecline: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = CosmicSurfaceHigh),
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth().border(1.5.dp, SolarGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
  ) {
    Column(
      modifier = Modifier.padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = SolarGold.copy(alpha = 0.16f),
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = SolarGold,
            modifier = Modifier.size(28.dp),
          )
        }
      }
      Text(
        text = "Critical Line Breached!",
        style = MaterialTheme.typography.titleLarge,
        color = StarlightWhite,
      )
      Text(
        text = "Clear the bottom 3 rows and keep your Wave ${worldState.wave} combo alive.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Button(
        onClick = onWatchRewardedAd,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = StarlightWhite),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revive_rewarded_ad_button"),
      ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          if (rewardedAdReady) "Watch Rewarded Ad (Free Continue)" else "Rewarded Ad Continue",
          style = MaterialTheme.typography.labelLarge,
        )
      }

      if (worldState.proShieldsRemaining > 0) {
        Button(
          onClick = onUseProShield,
          colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = MidnightVoid),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revive_pro_shield_button"),
        ) {
          Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            "Use Pro Shield (${worldState.proShieldsRemaining} left)",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      if (!worldState.freeGemReviveUsed) {
        val canAfford = walletGems >= GameViewModel.REVIVE_GEM_COST
        Button(
          onClick = onUseGems,
          enabled = canAfford,
          colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightVoid),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revive_gems_button"),
        ) {
          Icon(Icons.Filled.Diamond, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (canAfford) "Continue (${GameViewModel.REVIVE_GEM_COST} Gems)"
            else "Need ${GameViewModel.REVIVE_GEM_COST} Gems (Have $walletGems)",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      OutlinedButton(
        onClick = onDecline,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("decline_revive_button"),
      ) {
        Text("End Run", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun GameOverOverlay(
  worldState: GameWorldState,
  previousHighScore: Long,
  onPlayAgain: () -> Unit,
) {
  val isNewBest = worldState.score > 0 && worldState.score >= previousHighScore
  Card(
    colors = CardDefaults.cardColors(containerColor = CosmicSurfaceHigh),
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth().border(1.5.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
  ) {
    Column(
      modifier = Modifier.padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (isNewBest) {
        Surface(
          color = SolarGold.copy(alpha = 0.2f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "NEW HIGH SCORE!",
            style = MaterialTheme.typography.labelSmall,
            color = SolarGold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
      Text(
        text = "Run Complete",
        style = MaterialTheme.typography.headlineMedium,
        color = StarlightWhite,
      )
      Text(
        text = "${worldState.score}",
        style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFamily),
        color = NeonCyan,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        HudMetric("WAVE", "${worldState.wave}", StarlightWhite)
        HudMetric("BROKEN", "${worldState.blocksBroken}", MaterialTheme.colorScheme.secondary)
        HudMetric("MAX COMBO", "x${worldState.maxCombo}", NeonCyan)
        HudMetric("GEMS", "+${worldState.gemsEarned}", SolarGold)
      }

      Button(
        onClick = onPlayAgain,
        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightVoid),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("play_again_button"),
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Play Again", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
      }
    }
  }
}

private fun DrawScope.drawPrismArena(
  state: GameWorldState,
  equippedSkin: OrbSkin,
  textMeasurer: TextMeasurer,
) {
  val cell = size.width / PrismGameEngine.COLS.toFloat()
  val shakeX = if (state.shakeIntensity > 0f) (Random.nextFloat() - 0.5f) * state.shakeIntensity * cell else 0f
  val shakeY = if (state.shakeIntensity > 0f) (Random.nextFloat() - 0.5f) * state.shakeIntensity * cell else 0f

  // Subtle grid lines
  val gridColor = Color(0xFF1F2652)
  for (c in 1 until PrismGameEngine.COLS) {
    val x = c * cell
    drawLine(gridColor, Offset(x, 0f), Offset(x, PrismGameEngine.FLOOR_Y * cell), strokeWidth = 1f)
  }
  for (r in 1..PrismGameEngine.DANGER_ROW) {
    val y = r * cell
    val isDanger = r == PrismGameEngine.DANGER_ROW
    drawLine(
      color = if (isDanger) CoralAlert.copy(alpha = 0.6f) else gridColor,
      start = Offset(0f, y),
      end = Offset(size.width, y),
      strokeWidth = if (isDanger) 2.5f else 1f,
      pathEffect = if (isDanger) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null,
    )
  }

  // Floor rail
  val floorY = PrismGameEngine.FLOOR_Y * cell
  drawLine(
    color = NeonCyan.copy(alpha = 0.45f),
    start = Offset(0f, floorY),
    end = Offset(size.width, floorY),
    strokeWidth = 3f,
  )

  // Horizontal beam effects
  for (beam in state.beams) {
    val alpha = (beam.life / 0.35f).coerceIn(0f, 1f)
    val by = (beam.row + 0.5f) * cell + shakeY
    drawRect(
      color = NeonCyan.copy(alpha = alpha * 0.65f),
      topLeft = Offset(0f, by - cell * 0.22f),
      size = Size(size.width, cell * 0.44f),
    )
  }

  // Bricks
  for (brick in state.bricks) {
    val baseColor = Color(PrismGameEngine.brickColorHex(brick))
    val fill =
      if (brick.hitFlash > 0f) {
        Color(
          red = min(1f, baseColor.red + brick.hitFlash * 0.5f),
          green = min(1f, baseColor.green + brick.hitFlash * 0.5f),
          blue = min(1f, baseColor.blue + brick.hitFlash * 0.5f),
          alpha = 1f,
        )
      } else {
        baseColor
      }
    val left = (brick.col + 0.06f) * cell + shakeX
    val top = (brick.row + 0.06f) * cell + shakeY
    val boxSize = 0.88f * cell
    val radius = CornerRadius(cell * 0.16f, cell * 0.16f)

    drawRoundRect(
      color = fill.copy(alpha = 0.22f),
      topLeft = Offset(left, top),
      size = Size(boxSize, boxSize),
      cornerRadius = radius,
    )
    drawRoundRect(
      color = fill,
      topLeft = Offset(left, top),
      size = Size(boxSize, boxSize),
      cornerRadius = radius,
      style = Stroke(width = 3.2f),
    )

    val label =
      when (brick.kind) {
        BlockKind.H_BEAM -> "⚡${brick.hp}"
        BlockKind.NOVA_BOMB -> "✹${brick.hp}"
        BlockKind.NORMAL -> "${brick.hp}"
      }
    val measured =
      textMeasurer.measure(
        text = label,
        style =
          TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (label.length > 3) 12.sp else 14.sp,
            color = StarlightWhite,
          ),
      )
    drawText(
      textLayoutResult = measured,
      topLeft =
        Offset(
          left + (boxSize - measured.size.width) / 2f,
          top + (boxSize - measured.size.height) / 2f,
        ),
    )
  }

  // Pickups
  for (pickup in state.pickups) {
    val cx = (pickup.col + 0.5f) * cell + shakeX
    val cy = (pickup.row + 0.5f) * cell + shakeY
    when (pickup.kind) {
      PickupKind.ADD_ORB -> {
        drawCircle(color = NeonCyan.copy(alpha = 0.24f), radius = cell * 0.28f, center = Offset(cx, cy))
        drawCircle(
          color = NeonCyan,
          radius = cell * 0.28f,
          center = Offset(cx, cy),
          style = Stroke(width = 3f),
        )
        drawCircle(color = StarlightWhite, radius = cell * 0.11f, center = Offset(cx, cy))
      }
      PickupKind.PRISM_GEM -> {
        val r = cell * 0.24f
        val diamond =
          Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.85f, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.85f, cy)
            close()
          }
        drawPath(diamond, color = SolarGold)
        drawPath(diamond, color = StarlightWhite.copy(alpha = 0.7f), style = Stroke(width = 2f))
      }
    }
  }

  // Aim trajectory preview with 1 wall bounce
  val aimAngle = state.aimAngleRad
  if (state.phase == GamePhase.AIMING && aimAngle != null) {
    val startX = state.launchX * cell
    val startY = (PrismGameEngine.FLOOR_Y - PrismGameEngine.ORB_RADIUS) * cell
    val dx = cos(aimAngle)
    val dy = sin(aimAngle)
    val previewColor = Color(equippedSkin.primaryHex)

    // Raycast against left/right/top walls
    val maxDist = size.height * 0.9f
    var tHit = maxDist
    var hitWallX = false
    if (dx < -0.001f) {
      val tLeft = ((PrismGameEngine.ORB_RADIUS * cell) - startX) / dx
      if (tLeft in 1f..tHit) {
        tHit = tLeft
        hitWallX = true
      }
    } else if (dx > 0.001f) {
      val tRight = ((PrismGameEngine.COLS - PrismGameEngine.ORB_RADIUS) * cell - startX) / dx
      if (tRight in 1f..tHit) {
        tHit = tRight
        hitWallX = true
      }
    }
    if (dy < -0.001f) {
      val tTop = ((PrismGameEngine.ORB_RADIUS * cell) - startY) / dy
      if (tTop in 1f..tHit) {
        tHit = tTop
        hitWallX = false
      }
    }

    val p1 = Offset(startX + dx * tHit, startY + dy * tHit)
    drawLine(
      color = previewColor.copy(alpha = 0.8f),
      start = Offset(startX, startY),
      end = p1,
      strokeWidth = 3f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
    )
    if (hitWallX) {
      val bounceLen = cell * 2.2f
      drawLine(
        color = previewColor.copy(alpha = 0.45f),
        start = p1,
        end = Offset(p1.x - dx * bounceLen, p1.y + dy * bounceLen),
        strokeWidth = 2.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
      )
    }
  }

  // Launcher node & orb count badge
  val launcherCenter = Offset(state.launchX * cell, floorY - PrismGameEngine.ORB_RADIUS * cell)
  val skinPrimary = Color(equippedSkin.primaryHex)
  val skinTrail = Color(equippedSkin.trailHex)
  drawCircle(color = skinPrimary.copy(alpha = 0.25f), radius = cell * 0.28f, center = launcherCenter)
  drawCircle(color = skinPrimary, radius = cell * 0.16f, center = launcherCenter)

  if (state.phase == GamePhase.AIMING) {
    val orbBadge =
      textMeasurer.measure(
        text = "x${state.orbCount}",
        style =
          TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = skinPrimary,
          ),
      )
    drawText(
      orbBadge,
      topLeft =
        Offset(
          (launcherCenter.x - orbBadge.size.width / 2f).coerceIn(8f, size.width - orbBadge.size.width - 8f),
          launcherCenter.y - cell * 0.52f,
        ),
    )
  }

  // Active orbs and luminous trails
  for (orb in state.activeOrbs) {
    orb.trail.forEachIndexed { idx, (tx, ty) ->
      val frac = (idx + 1f) / (orb.trail.size + 1f)
      drawCircle(
        color = skinTrail.copy(alpha = frac * 0.45f),
        radius = PrismGameEngine.ORB_RADIUS * cell * frac,
        center = Offset(tx * cell + shakeX, ty * cell + shakeY),
      )
    }
    drawCircle(
      color = skinPrimary,
      radius = PrismGameEngine.ORB_RADIUS * cell,
      center = Offset(orb.x * cell + shakeX, orb.y * cell + shakeY),
    )
    drawCircle(
      color = StarlightWhite,
      radius = PrismGameEngine.ORB_RADIUS * cell * 0.45f,
      center = Offset(orb.x * cell + shakeX, orb.y * cell + shakeY),
    )
  }

  // Particles
  for (p in state.particles) {
    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
    drawCircle(
      color = Color(p.colorHex).copy(alpha = alpha),
      radius = p.radius * cell,
      center = Offset(p.x * cell + shakeX, p.y * cell + shakeY),
    )
  }

  // Floating Texts
  for (ft in state.floatingTexts) {
    val alpha = (ft.life / 0.8f).coerceIn(0f, 1f)
    val measured =
      textMeasurer.measure(
        text = ft.text,
        style =
          TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = Color(ft.colorHex).copy(alpha = alpha),
          ),
      )
    drawText(
      measured,
      topLeft =
        Offset(
          (ft.x * cell - measured.size.width / 2f).coerceIn(4f, size.width - measured.size.width - 4f),
          (ft.y * cell - measured.size.height / 2f).coerceAtLeast(4f),
        ),
    )
  }
}

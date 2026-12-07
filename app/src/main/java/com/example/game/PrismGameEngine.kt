package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class GamePhase {
  AIMING,
  FIRING,
  REVIVE_OFFER,
  GAME_OVER,
}

enum class BlockKind {
  NORMAL,
  H_BEAM,
  NOVA_BOMB,
}

enum class PickupKind {
  ADD_ORB,
  PRISM_GEM,
}

@Immutable
data class Brick(
  val id: Int,
  val row: Int,
  val col: Int,
  val hp: Int,
  val maxHp: Int,
  val kind: BlockKind = BlockKind.NORMAL,
  val colorSeed: Int = 0,
  val hitFlash: Float = 0f,
)

@Immutable
data class Pickup(
  val id: Int,
  val row: Int,
  val col: Int,
  val kind: PickupKind,
)

@Immutable
data class ActiveOrb(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val trail: List<Pair<Float, Float>> = emptyList(),
)

@Immutable
data class Particle(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val life: Float,
  val maxLife: Float,
  val colorHex: Long,
  val radius: Float,
)

@Immutable
data class FloatingText(
  val id: Int,
  val x: Float,
  val y: Float,
  val text: String,
  val colorHex: Long,
  val life: Float,
)

@Immutable
data class BeamEffect(
  val row: Int,
  val life: Float,
)

@Immutable
data class GameWorldState(
  val phase: GamePhase = GamePhase.AIMING,
  val wave: Int = 1,
  val score: Int = 0,
  val orbCount: Int = 4,
  val pendingExtraOrbs: Int = 0,
  val blocksBroken: Int = 0,
  val maxCombo: Int = 0,
  val currentCombo: Int = 0,
  val gemsEarned: Int = 0,
  val launchX: Float = 3.5f,
  val nextLaunchX: Float? = null,
  val aimAngleRad: Float? = null,
  val orbsToSpawn: Int = 0,
  val spawnCooldown: Float = 0f,
  val launchVx: Float = 0f,
  val launchVy: Float = 0f,
  val speedMultiplier: Float = 1f,
  val proPassActive: Boolean = false,
  val proShieldsRemaining: Int = 0,
  val freeGemReviveUsed: Boolean = false,
  val shakeIntensity: Float = 0f,
  val bricks: List<Brick> = emptyList(),
  val pickups: List<Pickup> = emptyList(),
  val activeOrbs: List<ActiveOrb> = emptyList(),
  val particles: List<Particle> = emptyList(),
  val floatingTexts: List<FloatingText> = emptyList(),
  val beams: List<BeamEffect> = emptyList(),
)

object PrismGameEngine {
  const val COLS = 7
  const val ROWS = 9
  const val FLOOR_Y = 9.15f
  const val DANGER_ROW = 8
  const val ORB_RADIUS = 0.14f
  const val ORB_SPEED = 11.8f
  private const val SPAWN_INTERVAL = 0.055f

  private var nextEntityId = 1

  fun createNewGame(proPass: Boolean): GameWorldState {
    nextEntityId = 1
    val initialState =
      GameWorldState(
        phase = GamePhase.AIMING,
        wave = 1,
        orbCount = 4,
        proPassActive = proPass,
        proShieldsRemaining = if (proPass) 2 else 0,
      )
    return spawnWave(initialState)
  }

  fun updateAim(state: GameWorldState, touchGridX: Float, touchGridY: Float): GameWorldState {
    if (state.phase != GamePhase.AIMING) return state
    val dx = touchGridX - state.launchX
    val dy = touchGridY - FLOOR_Y
    if (dy > -0.25f) return state.copy(aimAngleRad = null)
    val rawAngle = atan2(dy, dx)
    val minAngle = (-168f * PI / 180f).toFloat()
    val maxAngle = (-12f * PI / 180f).toFloat()
    val clamped = rawAngle.coerceIn(minAngle, maxAngle)
    return state.copy(aimAngleRad = clamped)
  }

  fun cancelAim(state: GameWorldState): GameWorldState {
    return if (state.phase == GamePhase.AIMING) state.copy(aimAngleRad = null) else state
  }

  fun fireVolley(state: GameWorldState): GameWorldState {
    val angle = state.aimAngleRad ?: return state
    if (state.phase != GamePhase.AIMING) return state
    val vx = cos(angle) * ORB_SPEED
    val vy = sin(angle) * ORB_SPEED
    return state.copy(
      phase = GamePhase.FIRING,
      aimAngleRad = null,
      orbsToSpawn = state.orbCount,
      spawnCooldown = 0f,
      launchVx = vx,
      launchVy = vy,
      nextLaunchX = null,
      currentCombo = 0,
      pendingExtraOrbs = 0,
    )
  }

  fun toggleSpeed(state: GameWorldState): GameWorldState {
    val next = if (state.speedMultiplier > 1.5f) 1f else 2f
    return state.copy(speedMultiplier = next)
  }

  fun recallVolley(state: GameWorldState): GameWorldState {
    if (state.phase != GamePhase.FIRING) return state
    return completeVolley(
      state.copy(
        activeOrbs = emptyList(),
        orbsToSpawn = 0,
      )
    )
  }

  fun applyRevive(state: GameWorldState, usedProShield: Boolean): GameWorldState {
    if (state.phase != GamePhase.REVIVE_OFFER) return state
    val clearedBricks = state.bricks.filter { it.row < 6 }
    val destroyedBricks = state.bricks.filter { it.row >= 6 }
    val burstParticles =
      destroyedBricks.flatMap { brick ->
        createBurst(brick.col + 0.5f, brick.row + 0.5f, 0xFF22E4FF, 8)
      }
    val nextState =
      state.copy(
        phase = GamePhase.AIMING,
        bricks = clearedBricks,
        particles = (state.particles + burstParticles).takeLast(140),
        beams = state.beams + listOf(BeamEffect(6, 0.35f), BeamEffect(7, 0.35f), BeamEffect(8, 0.35f)),
        shakeIntensity = 0.25f,
        proShieldsRemaining =
          if (usedProShield) max(0, state.proShieldsRemaining - 1) else state.proShieldsRemaining,
        freeGemReviveUsed = if (!usedProShield) true else state.freeGemReviveUsed,
      )
    return spawnWave(nextState.copy(wave = nextState.wave + 1))
  }

  fun declineRevive(state: GameWorldState): GameWorldState {
    return if (state.phase == GamePhase.REVIVE_OFFER) {
      state.copy(phase = GamePhase.GAME_OVER)
    } else {
      state
    }
  }

  fun stepFrame(state: GameWorldState, deltaSec: Float): GameWorldState {
    val dt = deltaSec.coerceIn(0.001f, 0.045f)

    // Decay visual effects regardless of phase
    val updatedParticles =
      state.particles.mapNotNull { p ->
        val nextLife = p.life - dt
        if (nextLife <= 0f) null
        else p.copy(x = p.x + p.vx * dt, y = p.y + p.vy * dt, life = nextLife)
      }
    val updatedTexts =
      state.floatingTexts.mapNotNull { t ->
        val nextLife = t.life - dt
        if (nextLife <= 0f) null else t.copy(y = t.y - 0.85f * dt, life = nextLife)
      }
    val updatedBeams =
      state.beams.mapNotNull { b ->
        val nextLife = b.life - dt
        if (nextLife <= 0f) null else b.copy(life = nextLife)
      }
    val cooledBricks =
      state.bricks.map { b ->
        if (b.hitFlash > 0f) b.copy(hitFlash = max(0f, b.hitFlash - dt * 6f)) else b
      }
    val nextShake = max(0f, state.shakeIntensity - dt * 1.8f)

    if (state.phase != GamePhase.FIRING) {
      return state.copy(
        bricks = cooledBricks,
        particles = updatedParticles,
        floatingTexts = updatedTexts,
        beams = updatedBeams,
        shakeIntensity = nextShake,
      )
    }

    var workingOrbsToSpawn = state.orbsToSpawn
    var workingCooldown = state.spawnCooldown - dt * state.speedMultiplier
    val mutableOrbs = state.activeOrbs.toMutableList()

    while (workingOrbsToSpawn > 0 && workingCooldown <= 0f) {
      mutableOrbs.add(
        ActiveOrb(
          x = state.launchX,
          y = FLOOR_Y - ORB_RADIUS,
          vx = state.launchVx,
          vy = state.launchVy,
          trail = listOf(state.launchX to (FLOOR_Y - ORB_RADIUS)),
        )
      )
      workingOrbsToSpawn--
      workingCooldown += SPAWN_INTERVAL
    }

    val mutableBricks = cooledBricks.associateBy { it.id }.toMutableMap()
    val mutablePickups = state.pickups.toMutableList()
    val newParticles = updatedParticles.toMutableList()
    val newTexts = updatedTexts.toMutableList()
    val newBeams = updatedBeams.toMutableList()

    var score = state.score
    var blocksBroken = state.blocksBroken
    var combo = state.currentCombo
    var maxCombo = state.maxCombo
    var extraOrbs = state.pendingExtraOrbs
    var gemsEarned = state.gemsEarned
    var nextLaunchX = state.nextLaunchX
    var shake = nextShake

    val totalAdvance = dt * state.speedMultiplier
    val subSteps = max(1, ((totalAdvance * ORB_SPEED) / 0.055f).toInt() + 1)
    val subDt = totalAdvance / subSteps

    val survivingOrbs = ArrayList<ActiveOrb>(mutableOrbs.size)

    for (orb in mutableOrbs) {
      var ox = orb.x
      var oy = orb.y
      var ovx = orb.vx
      var ovy = orb.vy
      var landed = false

      for (step in 0 until subSteps) {
        ox += ovx * subDt
        oy += ovy * subDt

        // Left & Right walls
        if (ox - ORB_RADIUS < 0f) {
          ox = ORB_RADIUS
          ovx = abs(ovx)
        } else if (ox + ORB_RADIUS > COLS.toFloat()) {
          ox = COLS.toFloat() - ORB_RADIUS
          ovx = -abs(ovx)
        }

        // Top ceiling
        if (oy - ORB_RADIUS < 0f) {
          oy = ORB_RADIUS
          ovy = abs(ovy)
        }

        // Bottom floor
        if (oy + ORB_RADIUS >= FLOOR_Y && ovy > 0f) {
          if (nextLaunchX == null) {
            nextLaunchX = ox.coerceIn(0.45f, COLS - 0.45f)
          }
          landed = true
          break
        }

        // Pickup collisions
        val pIter = mutablePickups.iterator()
        while (pIter.hasNext()) {
          val p = pIter.next()
          val px = p.col + 0.5f
          val py = p.row + 0.5f
          val dx = ox - px
          val dy = oy - py
          if (dx * dx + dy * dy <= (ORB_RADIUS + 0.27f) * (ORB_RADIUS + 0.27f)) {
            pIter.remove()
            when (p.kind) {
              PickupKind.ADD_ORB -> {
                extraOrbs++
                newParticles.addAll(createBurst(px, py, 0xFF22E4FF, 6))
                newTexts.add(FloatingText(nextEntityId++, px, py, "+1 ORB", 0xFF22E4FF, 0.7f))
              }
              PickupKind.PRISM_GEM -> {
                val gain = if (state.proPassActive) 2 else 1
                gemsEarned += gain
                newParticles.addAll(createBurst(px, py, 0xFFFFC83D, 7))
                newTexts.add(FloatingText(nextEntityId++, px, py, "+$gain GEM", 0xFFFFC83D, 0.75f))
              }
            }
          }
        }

        // Brick collisions
        var hitBrick: Brick? = null
        var hitClosestX = 0f
        var hitClosestY = 0f
        var bestDistSq = Float.MAX_VALUE

        for (b in mutableBricks.values) {
          val minX = b.col + 0.05f
          val maxX = b.col + 0.95f
          val minY = b.row + 0.05f
          val maxY = b.row + 0.95f
          val cx = ox.coerceIn(minX, maxX)
          val cy = oy.coerceIn(minY, maxY)
          val dx = ox - cx
          val dy = oy - cy
          val distSq = dx * dx + dy * dy
          if (distSq < ORB_RADIUS * ORB_RADIUS && distSq < bestDistSq) {
            bestDistSq = distSq
            hitBrick = b
            hitClosestX = cx
            hitClosestY = cy
          }
        }

        if (hitBrick != null) {
          val dx = ox - hitClosestX
          val dy = oy - hitClosestY
          val dist = sqrt(dx * dx + dy * dy)
          if (dist > 0.0001f) {
            val nx = dx / dist
            val ny = dy / dist
            val dot = ovx * nx + ovy * ny
            if (dot < 0f) {
              ovx -= 2f * dot * nx
              ovy -= 2f * dot * ny
            }
            val push = ORB_RADIUS - dist + 0.004f
            ox += nx * push
            oy += ny * push
          } else {
            ovy = -ovy
            oy += if (ovy > 0f) 0.05f else -0.05f
          }

          // Anti-horizontal trap guard
          val spd = sqrt(ovx * ovx + ovy * ovy).coerceAtLeast(0.01f)
          if (abs(ovy) < spd * 0.16f) {
            ovy = if (ovy >= 0f) spd * 0.18f else -spd * 0.18f
            val newSpd = sqrt(ovx * ovx + ovy * ovy)
            ovx = ovx / newSpd * ORB_SPEED
            ovy = ovy / newSpd * ORB_SPEED
          }

          combo++
          if (combo > maxCombo) maxCombo = combo
          val hitScore = 10 + state.wave * 2 + min(combo, 25)
          score += hitScore

          val remainingHp = hitBrick.hp - 1
          if (remainingHp <= 0) {
            mutableBricks.remove(hitBrick.id)
            blocksBroken++
            shake = max(shake, 0.08f)
            val colorHex = brickColorHex(hitBrick)
            newParticles.addAll(
              createBurst(hitBrick.col + 0.5f, hitBrick.row + 0.5f, colorHex, 9)
            )
            if (combo % 5 == 0) {
              newTexts.add(
                FloatingText(
                  nextEntityId++,
                  hitBrick.col + 0.5f,
                  hitBrick.row + 0.4f,
                  "x$combo COMBO!",
                  0xFFFF3B9A,
                  0.65f,
                )
              )
            }
            if (hitBrick.kind == BlockKind.NOVA_BOMB) {
              shake = max(shake, 0.22f)
              val blastDamage = max(2, state.wave)
              val neighbors =
                mutableBricks.values.filter {
                  abs(it.row - hitBrick.row) <= 1 && abs(it.col - hitBrick.col) <= 1
                }
              for (nb in neighbors) {
                val nHp = nb.hp - blastDamage
                if (nHp <= 0) {
                  mutableBricks.remove(nb.id)
                  blocksBroken++
                  score += 20 + state.wave * 3
                  newParticles.addAll(
                    createBurst(nb.col + 0.5f, nb.row + 0.5f, 0xFFFFC83D, 7)
                  )
                } else {
                  mutableBricks[nb.id] = nb.copy(hp = nHp, hitFlash = 1f)
                }
              }
              newTexts.add(
                FloatingText(
                  nextEntityId++,
                  hitBrick.col + 0.5f,
                  hitBrick.row + 0.5f,
                  "NOVA!",
                  0xFFFFC83D,
                  0.8f,
                )
              )
            }
          } else {
            mutableBricks[hitBrick.id] = hitBrick.copy(hp = remainingHp, hitFlash = 1f)
          }

          if (hitBrick.kind == BlockKind.H_BEAM) {
            newBeams.add(BeamEffect(hitBrick.row, 0.22f))
            val beamDmg = max(1, state.wave / 2)
            val rowTargets = mutableBricks.values.filter { it.row == hitBrick.row }
            for (rt in rowTargets) {
              if (rt.id == hitBrick.id) continue
              val rHp = rt.hp - beamDmg
              if (rHp <= 0) {
                mutableBricks.remove(rt.id)
                blocksBroken++
                score += 15 + state.wave * 2
                newParticles.addAll(
                  createBurst(rt.col + 0.5f, rt.row + 0.5f, 0xFF22E4FF, 6)
                )
              } else {
                mutableBricks[rt.id] = rt.copy(hp = rHp, hitFlash = 1f)
              }
            }
          }
        }
      }

      if (!landed) {
        val nextTrail = (orb.trail + (ox to oy)).takeLast(6)
        survivingOrbs.add(orb.copy(x = ox, y = oy, vx = ovx, vy = ovy, trail = nextTrail))
      }
    }

    val updatedState =
      state.copy(
        score = score,
        blocksBroken = blocksBroken,
        currentCombo = combo,
        maxCombo = maxCombo,
        pendingExtraOrbs = extraOrbs,
        gemsEarned = gemsEarned,
        nextLaunchX = nextLaunchX,
        orbsToSpawn = workingOrbsToSpawn,
        spawnCooldown = workingCooldown,
        bricks = mutableBricks.values.toList(),
        pickups = mutablePickups,
        activeOrbs = survivingOrbs,
        particles = newParticles.takeLast(140),
        floatingTexts = newTexts.takeLast(16),
        beams = newBeams,
        shakeIntensity = shake,
      )

    return if (survivingOrbs.isEmpty() && workingOrbsToSpawn == 0) {
      completeVolley(updatedState)
    } else {
      updatedState
    }
  }

  private fun completeVolley(state: GameWorldState): GameWorldState {
    val updatedOrbCount = state.orbCount + state.pendingExtraOrbs
    val updatedLaunchX = state.nextLaunchX ?: state.launchX
    val shiftedBricks = state.bricks.map { it.copy(row = it.row + 1) }
    val shiftedPickups = state.pickups.mapNotNull {
      val nextRow = it.row + 1
      if (nextRow >= DANGER_ROW) null else it.copy(row = nextRow)
    }

    val dangerHit = shiftedBricks.any { it.row >= DANGER_ROW }
    if (dangerHit) {
      val canRevive = state.proShieldsRemaining > 0 || !state.freeGemReviveUsed
      return state.copy(
        phase = if (canRevive) GamePhase.REVIVE_OFFER else GamePhase.GAME_OVER,
        orbCount = updatedOrbCount,
        pendingExtraOrbs = 0,
        launchX = updatedLaunchX,
        nextLaunchX = null,
        bricks = shiftedBricks,
        pickups = shiftedPickups,
        activeOrbs = emptyList(),
        orbsToSpawn = 0,
      )
    }

    return spawnWave(
      state.copy(
        phase = GamePhase.AIMING,
        wave = state.wave + 1,
        orbCount = updatedOrbCount,
        pendingExtraOrbs = 0,
        launchX = updatedLaunchX,
        nextLaunchX = null,
        bricks = shiftedBricks,
        pickups = shiftedPickups,
        activeOrbs = emptyList(),
        orbsToSpawn = 0,
      )
    )
  }

  private fun spawnWave(state: GameWorldState): GameWorldState {
    val cols = (0 until COLS).shuffled()
    val orbCol = cols.first()
    val newPickups = mutableListOf<Pickup>()
    newPickups.add(Pickup(nextEntityId++, row = 0, col = orbCol, kind = PickupKind.ADD_ORB))

    val occupied = mutableSetOf(orbCol)
    if (state.wave % 2 == 0 || Random.nextFloat() < 0.45f) {
      val gemCol = cols.firstOrNull { it !in occupied }
      if (gemCol != null) {
        occupied.add(gemCol)
        newPickups.add(Pickup(nextEntityId++, row = 0, col = gemCol, kind = PickupKind.PRISM_GEM))
      }
    }

    val blockTarget = min(5, 2 + (state.wave / 3) + Random.nextInt(0, 2))
    val baseHp = max(state.wave, (state.orbCount * 0.85f).toInt() + state.wave / 2)
    val newBricks = mutableListOf<Brick>()

    for (col in cols) {
      if (col in occupied) continue
      if (newBricks.size >= blockTarget) break
      val roll = Random.nextFloat()
      val kind =
        when {
          state.wave >= 3 && roll < 0.08f -> BlockKind.NOVA_BOMB
          state.wave >= 2 && roll < 0.17f -> BlockKind.H_BEAM
          else -> BlockKind.NORMAL
        }
      val hpVariance = Random.nextInt(0, max(2, baseHp / 3))
      val hp =
        when (kind) {
          BlockKind.NOVA_BOMB -> max(2, baseHp)
          BlockKind.H_BEAM -> max(1, (baseHp * 0.8f).toInt())
          BlockKind.NORMAL -> baseHp + hpVariance
        }
      newBricks.add(
        Brick(
          id = nextEntityId++,
          row = 0,
          col = col,
          hp = hp,
          maxHp = hp,
          kind = kind,
          colorSeed = (state.wave + col) % 5,
        )
      )
    }

    return state.copy(
      bricks = state.bricks + newBricks,
      pickups = state.pickups + newPickups,
    )
  }

  private fun createBurst(x: Float, y: Float, colorHex: Long, count: Int): List<Particle> {
    return List(count) {
      val angle = Random.nextFloat() * (2f * PI.toFloat())
      val speed = 1.4f + Random.nextFloat() * 3.2f
      val life = 0.25f + Random.nextFloat() * 0.25f
      Particle(
        x = x,
        y = y,
        vx = cos(angle) * speed,
        vy = sin(angle) * speed,
        life = life,
        maxLife = life,
        colorHex = colorHex,
        radius = 0.045f + Random.nextFloat() * 0.04f,
      )
    }
  }

  fun brickColorHex(brick: Brick): Long {
    return when (brick.kind) {
      BlockKind.H_BEAM -> 0xFF22E4FF
      BlockKind.NOVA_BOMB -> 0xFFFFC83D
      BlockKind.NORMAL ->
        when ((brick.hp + brick.colorSeed) % 5) {
          0 -> 0xFF22E4FF
          1 -> 0xFF9D5CFF
          2 -> 0xFFFF3B9A
          3 -> 0xFF10E89B
          else -> 0xFFFF8C24
        }
    }
  }
}

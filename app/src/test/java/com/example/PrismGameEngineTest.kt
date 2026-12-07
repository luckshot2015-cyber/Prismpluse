package com.example

import com.example.game.GamePhase
import com.example.game.PrismGameEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrismGameEngineTest {

  @Test
  fun `new game starts in aiming phase with initial wave and orbs`() {
    val state = PrismGameEngine.createNewGame(proPass = false)
    assertEquals(GamePhase.AIMING, state.phase)
    assertEquals(1, state.wave)
    assertEquals(4, state.orbCount)
    assertTrue(state.bricks.isNotEmpty())
    assertTrue(state.pickups.isNotEmpty())
  }

  @Test
  fun `pro pass grants 2 pro shields on new game`() {
    val state = PrismGameEngine.createNewGame(proPass = true)
    assertTrue(state.proPassActive)
    assertEquals(2, state.proShieldsRemaining)
  }

  @Test
  fun `aiming and firing transitions to firing phase and launches orbs`() {
    var state = PrismGameEngine.createNewGame(proPass = false)
    state = PrismGameEngine.updateAim(state, 5.0f, 3.0f)
    assertNotNull(state.aimAngleRad)

    state = PrismGameEngine.fireVolley(state)
    assertEquals(GamePhase.FIRING, state.phase)

    state = PrismGameEngine.stepFrame(state, 0.016f)
    assertTrue(state.activeOrbs.isNotEmpty())
  }
}

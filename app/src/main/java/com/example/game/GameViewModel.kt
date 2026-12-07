package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.data.GameRun
import com.example.data.OrbSkin
import com.example.data.RewardQuest
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

class GameViewModel(
  private val repository: GameRepository,
  val currentUserId: String,
) : ViewModel() {

  companion object {
    private const val TAG = "GameViewModel"
    private const val STOP_TIMEOUT_MILLIS = 5000L
    const val REVIVE_GEM_COST = 50
    const val BASE_DAILY_REWARD_GEMS = 40
    const val BASE_REWARDED_AD_GEMS = 35
  }

  val profileState: StateFlow<UiState<UserProfile?>> =
    repository
      .observeProfile(currentUserId)
      .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load player profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val runsState: StateFlow<UiState<List<GameRun>>> =
    repository
      .observeRecentRuns(currentUserId)
      .map<List<GameRun>, UiState<List<GameRun>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing runs", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load run history"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _worldState = MutableStateFlow(PrismGameEngine.createNewGame(proPass = false))
  val worldState: StateFlow<GameWorldState> = _worldState.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private var runRecordedForCurrentGameOver = false

  fun ensureProfileInitialized(displayName: String) {
    viewModelScope.launch {
      repository.ensureProfileExists(currentUserId, displayName).onFailure { err ->
        _statusBanner.value = err.localizedMessage ?: "Unable to initialize player profile"
      }
    }
  }

  fun syncProPassFlag(proPass: Boolean) {
    val current = _worldState.value
    if (current.proPassActive != proPass) {
      _worldState.value =
        current.copy(
          proPassActive = proPass,
          proShieldsRemaining =
            if (proPass && current.wave == 1 && current.phase == GamePhase.AIMING) 2
            else current.proShieldsRemaining,
        )
    }
  }

  fun startNewRun(proPass: Boolean) {
    runRecordedForCurrentGameOver = false
    _worldState.value = PrismGameEngine.createNewGame(proPass = proPass)
  }

  fun updateAim(gridX: Float, gridY: Float) {
    _worldState.value = PrismGameEngine.updateAim(_worldState.value, gridX, gridY)
  }

  fun cancelAim() {
    _worldState.value = PrismGameEngine.cancelAim(_worldState.value)
  }

  fun fireVolley() {
    _worldState.value = PrismGameEngine.fireVolley(_worldState.value)
  }

  fun toggleSpeed() {
    _worldState.value = PrismGameEngine.toggleSpeed(_worldState.value)
  }

  fun recallVolley() {
    val next = PrismGameEngine.recallVolley(_worldState.value)
    _worldState.value = next
    checkAndRecordGameOver(next)
  }

  fun stepSimulation(deltaSeconds: Float) {
    val prev = _worldState.value
    val next = PrismGameEngine.stepFrame(prev, deltaSeconds)
    _worldState.value = next
    if (prev.phase != GamePhase.GAME_OVER && next.phase == GamePhase.GAME_OVER) {
      checkAndRecordGameOver(next)
    }
  }

  fun reviveWithProShield() {
    val current = _worldState.value
    if (current.phase != GamePhase.REVIVE_OFFER || current.proShieldsRemaining <= 0) return
    _worldState.value = PrismGameEngine.applyRevive(current, usedProShield = true)
    _statusBanner.value = "Pro Shield activated! Bottom rows cleared."
  }

  fun reviveWithRewardedAd() {
    val current = _worldState.value
    if (current.phase != GamePhase.REVIVE_OFFER) return
    _worldState.value = PrismGameEngine.applyRevive(current, usedProShield = false)
    _statusBanner.value = "Rewarded Ad Revive! Bottom rows cleared."
  }

  fun grantRewardedAdGems(proPass: Boolean) {
    val reward = if (proPass) BASE_REWARDED_AD_GEMS * 2 else BASE_REWARDED_AD_GEMS
    viewModelScope.launch {
      repository
        .grantRewardedGems(currentUserId, reward)
        .onSuccess { _statusBanner.value = "Rewarded bonus claimed: +$reward Gems!" }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Failed to grant rewarded gems"
        }
    }
  }

  fun showStatusMessage(message: String) {
    _statusBanner.value = message
  }

  fun reviveWithGems() {
    val current = _worldState.value
    if (current.phase != GamePhase.REVIVE_OFFER || current.freeGemReviveUsed) return
    viewModelScope.launch {
      repository
        .spendGemsForRevive(currentUserId, REVIVE_GEM_COST)
        .onSuccess {
          _worldState.value = PrismGameEngine.applyRevive(_worldState.value, usedProShield = false)
          _statusBanner.value = "Second Chance! -$REVIVE_GEM_COST Gems"
        }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Not enough Prism Gems to revive"
        }
    }
  }

  fun declineRevive() {
    val next = PrismGameEngine.declineRevive(_worldState.value)
    _worldState.value = next
    checkAndRecordGameOver(next)
  }

  private fun checkAndRecordGameOver(state: GameWorldState) {
    if (state.phase != GamePhase.GAME_OVER || runRecordedForCurrentGameOver) return
    runRecordedForCurrentGameOver = true
    val profile = (profileState.value as? UiState.Success)?.data
    val skinId = profile?.selectedSkin ?: OrbSkin.CYAN.id
    val waveBonusGems = (state.wave / 2).coerceAtLeast(1)
    val totalGems =
      state.gemsEarned + if (state.proPassActive) waveBonusGems * 2 else waveBonusGems
    _worldState.value = state.copy(gemsEarned = totalGems)

    viewModelScope.launch {
      repository
        .recordCompletedRun(
          userId = currentUserId,
          score = state.score,
          wave = state.wave,
          blocksBroken = state.blocksBroken,
          maxCombo = state.maxCombo,
          gemsEarned = totalGems,
          skinUsed = skinId,
        )
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Failed to sync run results"
        }
    }
  }

  fun claimDailyReward(proPass: Boolean) {
    val epochDay = System.currentTimeMillis() / 86_400_000L
    val reward = if (proPass) BASE_DAILY_REWARD_GEMS * 2 else BASE_DAILY_REWARD_GEMS
    viewModelScope.launch {
      repository
        .claimDailyReward(currentUserId, epochDay, reward)
        .onSuccess { _statusBanner.value = "Daily Energy Drop claimed: +$reward Gems!" }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Daily drop already claimed today"
        }
    }
  }

  fun claimQuest(quest: RewardQuest, proPass: Boolean) {
    val reward = if (proPass) quest.rewardGems * 2 else quest.rewardGems
    viewModelScope.launch {
      repository
        .claimQuestReward(currentUserId, quest.id, reward)
        .onSuccess { _statusBanner.value = "${quest.title} claimed: +$reward Gems!" }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Could not claim quest reward"
        }
    }
  }

  fun selectOrUnlockSkin(skin: OrbSkin) {
    viewModelScope.launch {
      repository
        .unlockOrEquipSkin(currentUserId, skin)
        .onSuccess { _statusBanner.value = "${skin.displayName} equipped!" }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Unable to unlock ${skin.displayName}"
        }
    }
  }

  fun onProPassPurchased() {
    viewModelScope.launch {
      repository
        .activateProPass(currentUserId)
        .onSuccess {
          syncProPassFlag(true)
          _statusBanner.value = "PrismPass Pro activated! 2x Gems & Royal Prism unlocked."
        }
        .onFailure { err ->
          _statusBanner.value = err.localizedMessage ?: "Failed to sync Pro Pass"
        }
    }
  }

  fun clearBanner() {
    _statusBanner.value = null
  }
}

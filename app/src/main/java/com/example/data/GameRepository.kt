package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class GameRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val docRef = db.collection("users").document(uid)
    emitAll(
      docRef
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
          }
          throw error
        }
    )
  }

  fun observeRecentRuns(userId: String): Flow<List<GameRun>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/runs"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("runs")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(15)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            GameRun::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureProfileExists(userId: String, displayName: String): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val safeName = displayName.trim().ifBlank { "Player" }.take(40)
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to safeName,
            "highScore" to 0L,
            "bestWave" to 1L,
            "gems" to 100L,
            "totalBlocksBroken" to 0L,
            "gamesPlayed" to 0L,
            "proPass" to false,
            "selectedSkin" to OrbSkin.CYAN.id,
            "unlockedSkins" to listOf(OrbSkin.CYAN.id),
            "dailyClaimCount" to 0L,
            "lastDailyClaimEpochDay" to 0L,
            "claimedQuests" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordCompletedRun(
    userId: String,
    score: Int,
    wave: Int,
    blocksBroken: Int,
    maxCombo: Int,
    gemsEarned: Int,
    skinUsed: String,
  ): Result<Unit> {
    val userDocPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val safeScore = score.coerceAtLeast(0).toLong()
      val safeWave = wave.coerceAtLeast(1).toLong()
      val safeBlocks = blocksBroken.coerceAtLeast(0).toLong()
      val safeCombo = maxCombo.coerceAtLeast(0).toLong()
      val safeGems = gemsEarned.coerceAtLeast(0).toLong()
      val validSkin = OrbSkin.fromId(skinUsed).id

      val userRef = db.collection("users").document(uid)
      val runRef = userRef.collection("runs").document()

      db.runTransaction { tx ->
          val snapshot = tx.get(userRef)
          val prevHigh = snapshot.getLong("highScore") ?: 0L
          val prevWave = snapshot.getLong("bestWave") ?: 1L
          val prevGems = snapshot.getLong("gems") ?: 0L
          val prevBlocks = snapshot.getLong("totalBlocksBroken") ?: 0L
          val prevGames = snapshot.getLong("gamesPlayed") ?: 0L

          tx.update(
            userRef,
            mapOf(
              "highScore" to max(prevHigh, safeScore),
              "bestWave" to max(prevWave, safeWave),
              "gems" to (prevGems + safeGems),
              "totalBlocksBroken" to (prevBlocks + safeBlocks),
              "gamesPlayed" to (prevGames + 1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.set(
            runRef,
            mapOf(
              "userId" to uid,
              "score" to safeScore,
              "wave" to safeWave,
              "blocksBroken" to safeBlocks,
              "maxCombo" to safeCombo,
              "gemsEarned" to safeGems,
              "skinUsed" to validSkin,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userDocPath)
      Result.failure(e)
    }
  }

  suspend fun spendGemsForRevive(userId: String, costGems: Int): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(costGems > 0) { "Revive cost must be positive" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val currentGems = snap.getLong("gems") ?: 0L
          check(currentGems >= costGems) { "Not enough Prism Gems" }
          tx.update(
            userRef,
            mapOf(
              "gems" to (currentGems - costGems),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun claimDailyReward(
    userId: String,
    epochDay: Long,
    rewardGems: Int,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(rewardGems > 0) { "Reward must be positive" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val lastDay = snap.getLong("lastDailyClaimEpochDay") ?: 0L
          check(epochDay > lastDay) { "Daily reward already claimed today" }
          val currentGems = snap.getLong("gems") ?: 0L
          val currentClaims = snap.getLong("dailyClaimCount") ?: 0L
          tx.update(
            userRef,
            mapOf(
              "gems" to (currentGems + rewardGems),
              "dailyClaimCount" to (currentClaims + 1L),
              "lastDailyClaimEpochDay" to epochDay,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun claimQuestReward(
    userId: String,
    questId: String,
    rewardGems: Int,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(questId.isNotBlank()) { "Quest ID must not be blank" }
      require(rewardGems > 0) { "Reward must be positive" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val profile =
            snap.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: error("Profile not found")
          check(questId !in profile.claimedQuests) { "Quest already claimed" }
          val updatedQuests = (profile.claimedQuests + questId).take(20)
          tx.update(
            userRef,
            mapOf(
              "gems" to (profile.gems + rewardGems),
              "claimedQuests" to updatedQuests,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun unlockOrEquipSkin(userId: String, skin: OrbSkin): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val profile =
            snap.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: error("Profile not found")

          val alreadyUnlocked = skin.id in profile.unlockedSkins || (skin.proOnly && profile.proPass)
          if (alreadyUnlocked) {
            val nextUnlocked =
              if (skin.id in profile.unlockedSkins) profile.unlockedSkins
              else (profile.unlockedSkins + skin.id).distinct().take(10)
            tx.update(
              userRef,
              mapOf(
                "selectedSkin" to skin.id,
                "unlockedSkins" to nextUnlocked,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            check(!skin.proOnly) { "Requires PrismPass Pro" }
            check(profile.gems >= skin.costGems) { "Not enough Prism Gems" }
            val nextUnlocked = (profile.unlockedSkins + skin.id).distinct().take(10)
            tx.update(
              userRef,
              mapOf(
                "gems" to (profile.gems - skin.costGems),
                "unlockedSkins" to nextUnlocked,
                "selectedSkin" to skin.id,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun grantRewardedGems(userId: String, amount: Int): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(amount > 0) { "Rewarded gem amount must be positive" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val currentGems = snap.getLong("gems") ?: 0L
          tx.update(
            userRef,
            mapOf(
              "gems" to (currentGems + amount),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun activateProPass(userId: String): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          val profile =
            snap.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: error("Profile not found")
          val nextUnlocked = (profile.unlockedSkins + OrbSkin.GOLD.id).distinct().take(10)
          tx.update(
            userRef,
            mapOf(
              "proPass" to true,
              "unlockedSkins" to nextUnlocked,
              "selectedSkin" to OrbSkin.GOLD.id,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }
}

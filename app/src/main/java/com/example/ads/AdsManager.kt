package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdsManager(context: Context) {
  companion object {
    private const val TAG = "AdsManager"
  }

  private val appContext = context.applicationContext
  private val interstitialUnitId = appContext.getString(R.string.admob_interstitial_unit_id)
  private val rewardedUnitId = appContext.getString(R.string.admob_rewarded_unit_id)
  private var initialized = false
  private var interstitialAd: InterstitialAd? = null
  private var rewardedAd: RewardedAd? = null
  private var completedRunsSinceInterstitial = 0

  private val _rewardedReady = MutableStateFlow(false)
  val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

  private val _rewardedLoading = MutableStateFlow(false)
  val rewardedLoading: StateFlow<Boolean> = _rewardedLoading.asStateFlow()

  fun initialize(proPassActive: Boolean) {
    if (!initialized) {
      initialized = true
      MobileAds.initialize(appContext) {
        if (!proPassActive) {
          preloadInterstitial()
        }
        preloadRewardedAd()
      }
    } else {
      if (!proPassActive && interstitialAd == null) {
        preloadInterstitial()
      }
      if (rewardedAd == null) {
        preloadRewardedAd()
      }
    }
  }

  fun onProPassChanged(proPassActive: Boolean) {
    if (proPassActive) {
      // Remove non-rewarded ads immediately while keeping rewarded ads active
      interstitialAd = null
    } else {
      preloadInterstitial()
    }
  }

  fun preloadInterstitial() {
    val request = AdRequest.Builder().build()
    InterstitialAd.load(
      appContext,
      interstitialUnitId,
      request,
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          interstitialAd = ad
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          Log.w(TAG, "Interstitial failed to load: ${error.message}")
          interstitialAd = null
        }
      },
    )
  }

  fun preloadRewardedAd() {
    if (_rewardedLoading.value || rewardedAd != null) return
    _rewardedLoading.value = true
    val request = AdRequest.Builder().build()
    RewardedAd.load(
      appContext,
      rewardedUnitId,
      request,
      object : RewardedAdLoadCallback() {
        override fun onAdLoaded(ad: RewardedAd) {
          _rewardedLoading.value = false
          rewardedAd = ad
          _rewardedReady.value = true
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          _rewardedLoading.value = false
          rewardedAd = null
          _rewardedReady.value = false
          Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
        }
      },
    )
  }

  fun showInterstitialIfAllowed(
    activity: Activity?,
    proPassActive: Boolean,
    onContinue: () -> Unit,
  ) {
    // $5.99 Pro Pass disables all interstitial ads
    if (proPassActive || activity == null) {
      onContinue()
      return
    }
    completedRunsSinceInterstitial++
    val ad = interstitialAd
    if (ad != null && completedRunsSinceInterstitial >= 2) {
      completedRunsSinceInterstitial = 0
      interstitialAd = null
      ad.fullScreenContentCallback =
        object : FullScreenContentCallback() {
          override fun onAdDismissedFullScreenContent() {
            preloadInterstitial()
            onContinue()
          }

          override fun onAdFailedToShowFullScreenContent(error: AdError) {
            preloadInterstitial()
            onContinue()
          }
        }
      ad.show(activity)
    } else {
      if (ad == null) preloadInterstitial()
      onContinue()
    }
  }

  /**
   * Rewarded ads stay enabled even after the $5.99 Pro Pass purchase ("take out ads except rewards").
   */
  fun showRewardedAd(
    activity: Activity?,
    onRewardEarned: () -> Unit,
    onUnavailable: (String) -> Unit,
  ) {
    if (activity == null) {
      onUnavailable("Activity unavailable for rewarded video")
      return
    }
    val ad = rewardedAd
    if (ad == null) {
      preloadRewardedAd()
      onUnavailable("Rewarded video is loading. Try again in a moment.")
      return
    }
    rewardedAd = null
    _rewardedReady.value = false
    var earned = false
    ad.fullScreenContentCallback =
      object : FullScreenContentCallback() {
        override fun onAdDismissedFullScreenContent() {
          preloadRewardedAd()
          if (!earned) {
            onUnavailable("Watch the full rewarded video to claim your reward.")
          }
        }

        override fun onAdFailedToShowFullScreenContent(error: AdError) {
          preloadRewardedAd()
          onUnavailable(error.message)
        }
      }
    ad.show(activity) {
      earned = true
      onRewardEarned()
    }
  }
}

@Composable
fun AdBannerBar(modifier: Modifier = Modifier) {
  AndroidView(
    modifier = modifier.fillMaxWidth(),
    factory = { ctx ->
      AdView(ctx).apply {
        setAdSize(AdSize.BANNER)
        adUnitId = ctx.getString(R.string.admob_banner_unit_id)
        loadAd(AdRequest.Builder().build())
      }
    },
  )
}

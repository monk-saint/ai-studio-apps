package com.nonogram.logicpuzzle.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.nonogram.logicpuzzle.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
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
import kotlinx.coroutines.flow.update

data class AdAvailabilityState(
    val isInitialized: Boolean = false,
    val isInterstitialReady: Boolean = false,
    val isReviveAdReady: Boolean = false,
    val isHintAdReady: Boolean = false,
    val isLoadingReviveAd: Boolean = false,
    val isLoadingHintAd: Boolean = false,
)

/**
 * Offline-safe Google AdMob manager handling:
 * - After-game Interstitial with natural pacing
 * - Rewarded Video for Revive (+1 Heart)
 * - Rewarded Video for Free Hint
 *
 * Uses Google's official test ad unit IDs automatically in DEBUG builds to stay
 * compliant with AdMob invalid-traffic policies, and the publisher's real production
 * ad unit IDs in RELEASE builds.
 */
class NonogramAdManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        // Production AdMob Ad Unit IDs
        private const val PROD_INTERSTITIAL_AFTER_GAME =
            "ca-app-pub-8557764165565608/2491127381"
        private const val PROD_REWARDED_REVIVE =
            "ca-app-pub-8557764165565608/7205619200"
        private const val PROD_REWARDED_HINT =
            "ca-app-pub-8557764165565608/6818927196"

        // Official Google Mobile Ads Test Unit IDs for Debug builds
        private const val TEST_INTERSTITIAL_ID =
            "ca-app-pub-3940256099942544/1033173712"
        private const val TEST_REWARDED_ID =
            "ca-app-pub-3940256099942544/5224354917"

        // Gentle frequency cap: at most 1 after-game interstitial every 90s (and skip very first win)
        private const val INTERSTITIAL_COOLDOWN_MS = 90_000L
    }

    private val interstitialUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_INTERSTITIAL_ID else PROD_INTERSTITIAL_AFTER_GAME

    private val reviveRewardedUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_ID else PROD_REWARDED_REVIVE

    private val hintRewardedUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_ID else PROD_REWARDED_HINT

    private val _availability = MutableStateFlow(AdAvailabilityState())
    val availability: StateFlow<AdAvailabilityState> = _availability.asStateFlow()

    private var interstitialAd: InterstitialAd? = null
    private var reviveRewardedAd: RewardedAd? = null
    private var hintRewardedAd: RewardedAd? = null

    private var isLoadingInterstitial = false
    private var completedPuzzlesSessionCount = 0
    private var lastInterstitialShownMs = 0L

    fun initialize() {
        if (_availability.value.isInitialized) return
        Thread {
            try {
                MobileAds.initialize(appContext) {
                    _availability.update { it.copy(isInitialized = true) }
                    preloadAll()
                }
            } catch (_: Throwable) {
                // Safely stay offline-only if Play Services / WebView is unavailable
            }
        }.start()
    }

    fun preloadAll() {
        loadInterstitial()
        loadReviveRewarded()
        loadHintRewarded()
    }

    fun loadInterstitial() {
        if (interstitialAd != null || isLoadingInterstitial) return
        isLoadingInterstitial = true
        mainHandler.post {
            try {
                InterstitialAd.load(
                    appContext,
                    interstitialUnitId,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            isLoadingInterstitial = false
                            interstitialAd = ad
                            _availability.update { it.copy(isInterstitialReady = true) }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isLoadingInterstitial = false
                            interstitialAd = null
                            _availability.update { it.copy(isInterstitialReady = false) }
                        }
                    },
                )
            } catch (_: Throwable) {
                isLoadingInterstitial = false
                _availability.update { it.copy(isInterstitialReady = false) }
            }
        }
    }

    fun loadReviveRewarded() {
        if (reviveRewardedAd != null || _availability.value.isLoadingReviveAd) return
        _availability.update { it.copy(isLoadingReviveAd = true) }
        mainHandler.post {
            try {
                RewardedAd.load(
                    appContext,
                    reviveRewardedUnitId,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            reviveRewardedAd = ad
                            _availability.update {
                                it.copy(isReviveAdReady = true, isLoadingReviveAd = false)
                            }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            reviveRewardedAd = null
                            _availability.update {
                                it.copy(isReviveAdReady = false, isLoadingReviveAd = false)
                            }
                        }
                    },
                )
            } catch (_: Throwable) {
                _availability.update {
                    it.copy(isReviveAdReady = false, isLoadingReviveAd = false)
                }
            }
        }
    }

    fun loadHintRewarded() {
        if (hintRewardedAd != null || _availability.value.isLoadingHintAd) return
        _availability.update { it.copy(isLoadingHintAd = true) }
        mainHandler.post {
            try {
                RewardedAd.load(
                    appContext,
                    hintRewardedUnitId,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            hintRewardedAd = ad
                            _availability.update {
                                it.copy(isHintAdReady = true, isLoadingHintAd = false)
                            }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            hintRewardedAd = null
                            _availability.update {
                                it.copy(isHintAdReady = false, isLoadingHintAd = false)
                            }
                        }
                    },
                )
            } catch (_: Throwable) {
                _availability.update {
                    it.copy(isHintAdReady = false, isLoadingHintAd = false)
                }
            }
        }
    }

    /**
     * Shows the after-game interstitial when appropriate (skipped on first win or within cooldown,
     * and gracefully bypassed immediately when offline or not loaded).
     */
    fun showAfterGameInterstitialIfReady(
        activity: Activity?,
        onFinished: () -> Unit,
    ) {
        completedPuzzlesSessionCount++
        val now = System.currentTimeMillis()
        val cooledDown = (now - lastInterstitialShownMs) >= INTERSTITIAL_COOLDOWN_MS
        val shouldShow = completedPuzzlesSessionCount >= 2 && cooledDown
        val ad = interstitialAd

        if (!shouldShow || activity == null || ad == null) {
            if (ad == null) loadInterstitial()
            onFinished()
            return
        }

        interstitialAd = null
        _availability.update { it.copy(isInterstitialReady = false) }
        lastInterstitialShownMs = now

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial()
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                loadInterstitial()
                onFinished()
            }
        }

        try {
            ad.show(activity)
        } catch (_: Throwable) {
            loadInterstitial()
            onFinished()
        }
    }

    /**
     * Shows the Rewarded Video Ad for reviving (+1 heart) in 3-Lives mode.
     * Invokes [onRewardEarned] only when the user completes the reward criteria.
     */
    fun showReviveRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit,
    ) {
        val ad = reviveRewardedAd
        if (activity == null || ad == null) {
            loadReviveRewarded()
            onUnavailable()
            return
        }

        reviveRewardedAd = null
        _availability.update { it.copy(isReviveAdReady = false) }
        var earned = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadReviveRewarded()
                if (!earned) onUnavailable()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                loadReviveRewarded()
                onUnavailable()
            }
        }

        try {
            ad.show(activity) {
                earned = true
                onRewardEarned()
            }
        } catch (_: Throwable) {
            loadReviveRewarded()
            onUnavailable()
        }
    }

    /**
     * Shows the Rewarded Video Ad for unlocking a free hint.
     * Invokes [onRewardEarned] only when the user completes the reward criteria.
     */
    fun showHintRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit,
    ) {
        val ad = hintRewardedAd
        if (activity == null || ad == null) {
            loadHintRewarded()
            onUnavailable()
            return
        }

        hintRewardedAd = null
        _availability.update { it.copy(isHintAdReady = false) }
        var earned = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadHintRewarded()
                if (!earned) onUnavailable()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                loadHintRewarded()
                onUnavailable()
            }
        }

        try {
            ad.show(activity) {
                earned = true
                onRewardEarned()
            }
        } catch (_: Throwable) {
            loadHintRewarded()
            onUnavailable()
        }
    }
}

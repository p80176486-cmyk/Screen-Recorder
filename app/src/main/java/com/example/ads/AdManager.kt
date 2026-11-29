package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class AdManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val interstitialUnitId = appContext.getString(R.string.admob_interstitial_unit_id)
    private val rewardedUnitId = appContext.getString(R.string.admob_rewarded_unit_id)

    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null

    private var isInitializing = false
    private var isLoadingInterstitial = false
    private var isLoadingRewarded = false
    private var interstitialRetryCount = 0
    private var rewardedRetryCount = 0
    private var lastInterstitialShownAtMs = 0L

    private var pendingRewardedActivityRef: WeakReference<Activity>? = null
    private var pendingRewardedCallbacks: Triple<() -> Unit, () -> Unit, () -> Unit>? = null

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _isInterstitialReady = MutableStateFlow(false)
    val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    private val _isRewardedLoading = MutableStateFlow(false)
    val isRewardedLoading: StateFlow<Boolean> = _isRewardedLoading.asStateFlow()

    companion object {
        private const val TAG = "FrameFlowAds"
        private const val INTERSTITIAL_COOLDOWN_MS = 30_000L
        private const val MAX_RETRIES = 3
        private const val RETRY_DELAY_MS = 3_000L
    }

    fun initializeAndPreload() {
        if (_isInitialized.value) {
            preloadAll()
            return
        }
        if (isInitializing) return
        isInitializing = true

        val config = RequestConfiguration.Builder()
            .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
            .build()
        MobileAds.setRequestConfiguration(config)

        MobileAds.initialize(appContext) { status ->
            mainHandler.post {
                isInitializing = false
                _isInitialized.value = true
                Log.d(TAG, "MobileAds initialized: ${status.adapterStatusMap.keys}")
                preloadAll()
            }
        }
    }

    fun preloadAll() {
        if (!_isInitialized.value) return
        loadInterstitial()
        loadRewarded()
    }

    fun loadInterstitial() {
        if (!_isInitialized.value || interstitialAd != null || isLoadingInterstitial) return
        isLoadingInterstitial = true
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            interstitialUnitId,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial test ad loaded")
                    interstitialAd = ad
                    isLoadingInterstitial = false
                    interstitialRetryCount = 0
                    _isInterstitialReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed to load: ${error.code} - ${error.message}")
                    interstitialAd = null
                    isLoadingInterstitial = false
                    _isInterstitialReady.value = false
                    if (interstitialRetryCount < MAX_RETRIES) {
                        interstitialRetryCount++
                        mainHandler.postDelayed({ loadInterstitial() }, RETRY_DELAY_MS * interstitialRetryCount)
                    }
                }
            },
        )
    }

    fun loadRewarded() {
        if (!_isInitialized.value || rewardedAd != null || isLoadingRewarded) return
        isLoadingRewarded = true
        _isRewardedLoading.value = true
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            rewardedUnitId,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded test ad loaded")
                    rewardedAd = ad
                    isLoadingRewarded = false
                    _isRewardedLoading.value = false
                    rewardedRetryCount = 0
                    _isRewardedReady.value = true

                    // If user already tapped Unlock while ad was loading, show immediately
                    val pendingActivity = pendingRewardedActivityRef?.get()
                    val callbacks = pendingRewardedCallbacks
                    pendingRewardedActivityRef = null
                    pendingRewardedCallbacks = null
                    if (pendingActivity != null && !pendingActivity.isFinishing && !pendingActivity.isDestroyed && callbacks != null) {
                        showRewardedAd(
                            activity = pendingActivity,
                            onRewardEarned = callbacks.first,
                            onFailed = callbacks.second,
                            onDismissedWithoutReward = callbacks.third,
                        )
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded failed to load: ${error.code} - ${error.message}")
                    rewardedAd = null
                    isLoadingRewarded = false
                    _isRewardedLoading.value = false
                    _isRewardedReady.value = false

                    val callbacks = pendingRewardedCallbacks
                    pendingRewardedActivityRef = null
                    pendingRewardedCallbacks = null
                    callbacks?.second?.invoke()

                    if (rewardedRetryCount < MAX_RETRIES) {
                        rewardedRetryCount++
                        mainHandler.postDelayed({ loadRewarded() }, RETRY_DELAY_MS * rewardedRetryCount)
                    }
                }
            },
        )
    }

    fun showInterstitialAfterAction(
        activity: Activity,
        bypassIfBoostActive: Boolean,
        onComplete: () -> Unit,
    ) {
        if (bypassIfBoostActive || activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAtMs < INTERSTITIAL_COOLDOWN_MS) {
            onComplete()
            return
        }
        val ad = interstitialAd
        if (ad == null) {
            interstitialRetryCount = 0
            loadInterstitial()
            onComplete()
            return
        }
        interstitialAd = null
        _isInterstitialReady.value = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastInterstitialShownAtMs = System.currentTimeMillis()
                interstitialRetryCount = 0
                loadInterstitial()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${error.message}")
                interstitialRetryCount = 0
                loadInterstitial()
                onComplete()
            }
        }
        ad.show(activity)
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onFailed: () -> Unit,
        onDismissedWithoutReward: () -> Unit = {},
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        val ad = rewardedAd
        if (ad == null) {
            pendingRewardedActivityRef = WeakReference(activity)
            pendingRewardedCallbacks = Triple(onRewardEarned, onFailed, onDismissedWithoutReward)
            rewardedRetryCount = 0
            if (!_isInitialized.value) {
                initializeAndPreload()
            } else {
                loadRewarded()
            }
            return
        }
        rewardedAd = null
        _isRewardedReady.value = false
        var earned = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedRetryCount = 0
                loadRewarded()
                if (!earned) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded failed to show: ${error.message}")
                rewardedRetryCount = 0
                loadRewarded()
                if (!earned) {
                    onFailed()
                }
            }
        }

        ad.show(activity) {
            earned = true
            onRewardEarned()
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

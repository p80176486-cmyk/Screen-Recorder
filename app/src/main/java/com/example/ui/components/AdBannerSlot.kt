package com.example.ui.components

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.InkMuted
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

@Composable
fun AdBannerSlot(
    isAdsInitialized: Boolean,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    if (isPreview) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(StudioSurface),
        ) {
            HorizontalDivider(color = StudioBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "AdMob Banner",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val bannerAdUnitId = remember { context.getString(R.string.admob_banner_unit_id) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var isAdLoaded by remember { mutableStateOf(false) }
    var hasFailedPermanently by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }

    val adView = remember(bannerAdUnitId) {
        AdView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            adUnitId = bannerAdUnitId
            // Matches ca-app-pub-3940256099942544/6300978111 (Fixed Size Banner 320x50)
            setAdSize(AdSize.BANNER)
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    Log.d("FrameFlowAds", "Banner test ad loaded")
                    isAdLoaded = true
                    hasFailedPermanently = false
                    retryCount = 0
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("FrameFlowAds", "Banner failed to load: ${error.code} - ${error.message}")
                    isAdLoaded = false
                    if (retryCount < 3) {
                        val nextDelay = 3000L * (retryCount + 1)
                        retryCount++
                        mainHandler.postDelayed({
                            runCatching { loadAd(AdRequest.Builder().build()) }
                        }, nextDelay)
                    } else {
                        hasFailedPermanently = true
                    }
                }
            }
        }
    }

    LaunchedEffect(isAdsInitialized, adView) {
        if (isAdsInitialized && !isAdLoaded) {
            adView.loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { adView.destroy() }
        }
    }

    if (!hasFailedPermanently) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(StudioSurface)
                .testTag("admob_banner_container"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalDivider(color = StudioBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(50.dp),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.testTag("admob_banner_view"),
                )
            }
        }
    }
}

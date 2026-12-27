package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.BuildConfig
import com.example.R
import com.example.model.GameMilestone
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class InterstitialAdManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var interstitialAd: InterstitialAd? = null
    private var isLoading: Boolean = false
    private var isShowing: Boolean = false
    private var lastAdShownAtMs: Long = 0L
    private var lastFailedLoadAtMs: Long = 0L

    fun initializeAndPreload(context: Context) {
        if (shouldSkipOnDebugEmulator()) return
        val appContext = context.applicationContext
        runCatching {
            if (BuildConfig.DEBUG) {
                MobileAds.setRequestConfiguration(
                    RequestConfiguration.Builder()
                        .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                        .build()
                )
            }
            MobileAds.initialize(appContext) {
                preload(appContext)
            }
        }
    }

    fun preload(context: Context) {
        if (shouldSkipOnDebugEmulator()) return
        val appContext = context.applicationContext
        val adUnitId = appContext.getString(R.string.admob_interstitial_unit_id)
        runOnMain {
            if (interstitialAd != null || isLoading) return@runOnMain
            val now = SystemClock.elapsedRealtime()
            if (lastFailedLoadAtMs > 0L && now - lastFailedLoadAtMs < LOAD_FAILURE_BACKOFF_MS) {
                return@runOnMain
            }
            isLoading = true
            runCatching {
                InterstitialAd.load(
                    appContext,
                    adUnitId,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            interstitialAd = ad
                            isLoading = false
                            lastFailedLoadAtMs = 0L
                        }

                        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                            interstitialAd = null
                            isLoading = false
                            lastFailedLoadAtMs = SystemClock.elapsedRealtime()
                        }
                    }
                )
            }.onFailure {
                interstitialAd = null
                isLoading = false
                lastFailedLoadAtMs = SystemClock.elapsedRealtime()
            }
        }
    }

    fun showForMilestone(
        context: Context,
        milestone: GameMilestone,
        onAdVisibilityChanged: (Boolean) -> Unit
    ) {
        if (shouldSkipOnDebugEmulator()) return
        val activity = context.findActivity() ?: return
        runOnMain {
            if (activity.isFinishing || activity.isDestroyed || isShowing) return@runOnMain

            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastAdShownAtMs
            if (lastAdShownAtMs > 0L) {
                val minWait = if (milestone.bypassCooldown) {
                    WIN_DEBOUNCE_MS
                } else {
                    GAMEPLAY_MILESTONE_COOLDOWN_MS
                }
                if (elapsed < minWait) {
                    return@runOnMain
                }
            }

            val ad = interstitialAd
            if (ad == null) {
                preload(activity)
                return@runOnMain
            }

            interstitialAd = null
            isShowing = true

            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    lastAdShownAtMs = SystemClock.elapsedRealtime()
                    onAdVisibilityChanged(true)
                }

                override fun onAdDismissedFullScreenContent() {
                    isShowing = false
                    onAdVisibilityChanged(false)
                    preload(activity)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    isShowing = false
                    onAdVisibilityChanged(false)
                    preload(activity)
                }
            }

            runCatching {
                ad.show(activity)
            }.onFailure {
                isShowing = false
                onAdVisibilityChanged(false)
                preload(activity)
            }
        }
    }

    private fun shouldSkipOnDebugEmulator(): Boolean =
        BuildConfig.DEBUG && isEmulatorEnvironment()

    private fun isEmulatorEnvironment(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        val model = Build.MODEL.orEmpty()
        val product = Build.PRODUCT.orEmpty()
        val hardware = Build.HARDWARE.orEmpty()
        val brand = Build.BRAND.orEmpty()
        val device = Build.DEVICE.orEmpty()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk", ignoreCase = true) ||
            model.contains("Emulator", ignoreCase = true) ||
            model.contains("Android SDK built for", ignoreCase = true) ||
            hardware.contains("goldfish", ignoreCase = true) ||
            hardware.contains("ranchu", ignoreCase = true) ||
            hardware.contains("cutf", ignoreCase = true) ||
            product.contains("sdk", ignoreCase = true) ||
            product.contains("emulator", ignoreCase = true) ||
            product.contains("simulator", ignoreCase = true) ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    companion object {
        private const val GAMEPLAY_MILESTONE_COOLDOWN_MS = 60_000L
        private const val WIN_DEBOUNCE_MS = 5_000L
        private const val LOAD_FAILURE_BACKOFF_MS = 30_000L
    }
}

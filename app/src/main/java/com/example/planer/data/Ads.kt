package com.example.planer.data

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.planer.BuildConfig
import com.yandex.mobile.ads.appopenad.AppOpenAd
import com.yandex.mobile.ads.appopenad.AppOpenAdEventListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoadListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoader
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.common.YandexAds
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader
import com.yandex.mobile.ads.nativeads.NativeAd
import com.yandex.mobile.ads.nativeads.NativeAdLoadListener
import com.yandex.mobile.ads.nativeads.NativeAdLoader
import java.lang.ref.WeakReference

/**
 * Реклама Яндекса (Yandex Mobile Ads SDK 8).
 *
 * - Межстраничная: после создания задачи, когда их количество кратно трём.
 * - Нативная: карточка в стиле приложения на «Сегодня», «Расписании» и «Здоровье».
 *
 * В отладочной сборке (Run из Android Studio) используются демо-блоки Яндекса —
 * так реклама видна сразу, а показы не засчитываются как накрутка.
 * В релизной сборке — настоящие блоки.
 */
object Ads {
    /** Рекламные блоки берутся из версии сборки (rustore / huawei), см. app/build.gradle.kts. */
    private val INTERSTITIAL_ID = BuildConfig.ADS_INTERSTITIAL_ID
    private val NATIVE_ID = BuildConfig.ADS_NATIVE_ID
    private const val DEMO_INTERSTITIAL_ID = "demo-interstitial-yandex"
    private const val DEMO_NATIVE_ID = "demo-native-content-yandex"

    /** Не повторяем неудачную загрузку бесконечно. */
    private const val MAX_FAILURES = 3
    /** Через сколько нативную рекламу можно обновить при возврате на экран. */
    private const val NATIVE_REFRESH_MS = 90_000L

    /** SDK готов к загрузке рекламы. */
    var ready by mutableStateOf(false)
        private set
    private var initStarted = false

    private fun interstitialId() = if (BuildConfig.DEBUG) DEMO_INTERSTITIAL_ID else INTERSTITIAL_ID
    private fun nativeId() = if (BuildConfig.DEBUG) DEMO_NATIVE_ID else NATIVE_ID

    /** Вызывается один раз при запуске (MainActivity.onCreate). */
    fun init(ctx: Context) {
        if (initStarted) return
        initStarted = true
        val app = ctx.applicationContext
        YandexAds.initialize(app) {
            ready = true
            preloadAppOpen(app)
            preloadInterstitial(app)
        }
    }

    private const val COLD_START_WINDOW_MS = 1_000L
    private const val APP_OPEN_BACKGROUND_MS = 30_000L
    private val appOpenIds = if (BuildConfig.DEBUG && BuildConfig.ADS_APP_OPEN_IDS.isNotEmpty()) {
        arrayOf("demo-appopenad-yandex")
    } else {
        BuildConfig.ADS_APP_OPEN_IDS
    }
    private var appOpenAd: AppOpenAd? = null
    private var appOpenLoader: AppOpenAdLoader? = null
    private var appOpenShowing = false
    private var appOpenActivity = WeakReference<Activity>(null)
    private var coldStartDeadline: Long? = null
    private var appOpenActivitySeen = false
    private var stoppedAt: Long? = null

    fun onActivityResumed(activity: Activity) {
        if (appOpenIds.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        appOpenActivity = WeakReference(activity)
        if (!appOpenActivitySeen) {
            appOpenActivitySeen = true
            coldStartDeadline = now + COLD_START_WINDOW_MS
        }
        val returnedFromBackground = stoppedAt?.let { now - it >= APP_OPEN_BACKGROUND_MS } == true
        stoppedAt = null
        if (returnedFromBackground || coldStartDeadline?.let { now <= it } == true) {
            showAppOpen(activity)
        }
        preloadAppOpen(activity.applicationContext)
    }

    fun onActivityPaused(activity: Activity) {
        if (appOpenActivity.get() === activity) coldStartDeadline = null
    }

    fun onActivityStopped(activity: Activity) {
        if (appOpenActivity.get() !== activity) return
        appOpenActivity.clear()
        coldStartDeadline = null
        if (!activity.isChangingConfigurations && !appOpenShowing && !interstitialShowing) {
            stoppedAt = SystemClock.elapsedRealtime()
        }
    }

    private fun preloadAppOpen(app: Context) {
        if (!ready || appOpenIds.isEmpty() || appOpenAd != null || appOpenLoader != null || appOpenShowing) return
        val loader = AppOpenAdLoader(app)
        appOpenLoader = loader
        var index = 0
        val listener = object : AppOpenAdLoadListener {
            override fun onAdLoaded(ad: AppOpenAd) {
                appOpenLoader = null
                appOpenAd = ad
                if (coldStartDeadline?.let { SystemClock.elapsedRealtime() <= it } == true) {
                    appOpenActivity.get()?.let(::showAppOpen)
                }
            }

            override fun onAdFailedToLoad(error: AdRequestError) {
                index++
                val fallbackId = appOpenIds.getOrNull(index)
                if (fallbackId == null) {
                    appOpenLoader = null
                } else {
                    loader.loadAd(AdRequest.Builder(fallbackId).build(), this)
                }
            }
        }
        loader.loadAd(AdRequest.Builder(appOpenIds.first()).build(), listener)
    }

    private fun showAppOpen(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed || appOpenShowing || interstitialShowing
        ) return
        val ad = appOpenAd ?: return
        appOpenAd = null
        coldStartDeadline = null
        appOpenShowing = true
        val app = activity.applicationContext
        ad.setAdEventListener(object : AppOpenAdEventListener {
            override fun onAdShown() {}
            override fun onAdClicked() {}
            override fun onAdImpression(impressionData: ImpressionData?) {}
            override fun onAdFailedToShow(adError: AdError) = finish()
            override fun onAdDismissed() = finish()

            private fun finish() {
                ad.setAdEventListener(null)
                appOpenShowing = false
                preloadAppOpen(app)
            }
        })
        ad.show(activity)
    }

    // ---------- Межстраничная ----------

    private var interstitialLoader: InterstitialAdLoader? = null
    private var interstitial: InterstitialAd? = null
    private var interstitialShowing = false
    private var interstitialLoading = false
    private var interstitialFailures = 0

    /** Загружаем заранее, чтобы показать мгновенно, без ожидания. */
    fun preloadInterstitial(ctx: Context) {
        if (!ready || interstitial != null || interstitialLoading || interstitialFailures >= MAX_FAILURES) return
        val app = ctx.applicationContext
        val loader = interstitialLoader ?: InterstitialAdLoader(app).also { interstitialLoader = it }
        interstitialLoading = true
        loader.loadAd(
            AdRequest.Builder(interstitialId()).build(),
            object : InterstitialAdLoadListener {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialLoading = false
                    interstitialFailures = 0
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: AdRequestError) {
                    interstitialLoading = false
                    interstitialFailures++
                }
            }
        )
    }

    /** Показать межстраничную рекламу, если она уже загружена. */
    fun showInterstitial(activity: Activity) {
        if (appOpenShowing || interstitialShowing) return
        val ad = interstitial
        if (ad == null) {
            interstitialFailures = 0
            preloadInterstitial(activity)
            return
        }
        interstitial = null
        interstitialShowing = true
        val app = activity.applicationContext
        ad.setAdEventListener(object : InterstitialAdEventListener {
            override fun onAdShown() {}

            override fun onAdFailedToShow(adError: AdError) {
                finish()
            }

            override fun onAdDismissed() {
                finish()
            }

            private fun finish() {
                ad.setAdEventListener(null)
                interstitialShowing = false
                preloadInterstitial(app)
            }

            override fun onAdClicked() {}

            override fun onAdImpression(impressionData: ImpressionData?) {}
        })
        ad.show(activity)
    }

    // ---------- Нативная ----------

    /** Отдельное объявление для каждого места: одно объявление нельзя показывать в двух местах сразу. */
    class NativeSlot {
        var ad by mutableStateOf<NativeAd?>(null)
            internal set
        internal var loadedAt = 0L
        internal var loading = false
        internal var failures = 0
        internal var loader: NativeAdLoader? = null
    }

    private val slots = HashMap<String, NativeSlot>()

    fun slot(key: String): NativeSlot = slots.getOrPut(key) { NativeSlot() }

    /** Загрузить объявление для места [slot] (или обновить, если старое висит давно). */
    fun loadNative(ctx: Context, slot: NativeSlot) {
        if (!ready || slot.loading || slot.failures >= MAX_FAILURES) return
        if (slot.ad != null && System.currentTimeMillis() - slot.loadedAt < NATIVE_REFRESH_MS) return
        val loader = NativeAdLoader(ctx)
        slot.loader = loader // держим ссылку, пока идёт загрузка
        slot.loading = true
        loader.loadAd(
            AdRequest.Builder(nativeId()).build(),
            object : NativeAdLoadListener {
                override fun onAdLoaded(nativeAd: NativeAd) {
                    slot.loading = false
                    slot.loader = null
                    slot.failures = 0
                    slot.loadedAt = System.currentTimeMillis()
                    slot.ad = nativeAd
                }

                override fun onAdFailedToLoad(error: AdRequestError) {
                    slot.loading = false
                    slot.loader = null
                    slot.failures++
                }
            }
        )
    }
}

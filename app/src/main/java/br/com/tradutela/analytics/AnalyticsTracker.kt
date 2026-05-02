package br.com.tradutela.analytics

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

interface AnalyticsTracker {
    fun setEnabled(enabled: Boolean)
    fun track(event: AnalyticsEvent)
    fun recordNonFatal(tag: String, throwable: Throwable)
}

class SafeAnalyticsTracker(context: Context) : AnalyticsTracker {
    private val appContext = context.applicationContext
    private var enabled = true
    private val firebaseAnalytics: FirebaseAnalytics? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                null
            } else {
                FirebaseAnalytics.getInstance(appContext)
            }
        }.getOrNull()
    }
    private val crashlytics: FirebaseCrashlytics? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                null
            } else {
                FirebaseCrashlytics.getInstance()
            }
        }.getOrNull()
    }

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        firebaseAnalytics?.setAnalyticsCollectionEnabled(enabled)
        crashlytics?.setCrashlyticsCollectionEnabled(enabled)
    }

    override fun track(event: AnalyticsEvent) {
        if (!enabled) return
        Log.d("TraduTelaAnalytics", event.key)
        firebaseAnalytics?.logEvent(event.key, null)
    }

    override fun recordNonFatal(tag: String, throwable: Throwable) {
        Log.e("TraduTelaAnalytics", tag, throwable)
        if (!enabled) return
        crashlytics?.recordException(
            IllegalStateException("$tag: ${throwable.message}", throwable),
        )
    }
}

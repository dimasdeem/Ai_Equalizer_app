package com.arshilgenius.aiequilizer

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Application class.
 * Observed: original class extended rolling.hunters.farryvht2 and had 1 field
 * (b: android.app.Activity) plus onCreate() (25 code units). It kept a reference
 * to the current activity; the exact registration mechanism is not recovered.
 *
 * The original manifest declared com.pairip.application.Application as the
 * application name (PairIP wrapper). Rebuild uses this class directly.
 */
class AIEqualizerApp : Application() {

    var currentActivity: Activity? = null
        private set

    override fun onCreate() {
        super.onCreate()
        AudioProcessingManager.attachContext(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                currentActivity = activity
            }

            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (currentActivity === activity) currentActivity = null
            }
        })
    }
}

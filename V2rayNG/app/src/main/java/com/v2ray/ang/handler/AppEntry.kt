package com.v2ray.ang.handler

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Counts how many times the app came to the screen. Moving between its own screens and turning
 * the device do not count.
 */
object AppEntry : Application.ActivityLifecycleCallbacks {
    val count = MutableStateFlow(0)

    /** The entry during which the update window was closed. */
    val noticeClosed = MutableStateFlow(0)

    private var started = 0
    private var recreating = false

    override fun onActivityStarted(activity: Activity) {
        if (started++ == 0 && !recreating) count.value++
        recreating = false
    }

    override fun onActivityStopped(activity: Activity) {
        recreating = activity.isChangingConfigurations
        started--
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

package com.stroexd.hsdecktracker.overlay

import android.content.Context

/** Compatibility shim for legacy UI. Background accessibility capture is unavailable. */
object BackgroundTracker {
    val isSupported: Boolean get() = false
    fun isEnabled(context: Context): Boolean = false
    fun openAccessibilitySettings(context: Context) = Unit
    fun openAppInfo(context: Context) = Unit
}

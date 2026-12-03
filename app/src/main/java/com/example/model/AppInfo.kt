package com.example.model

import android.graphics.drawable.Drawable

/**
 * Represents an installed launchable application.
 */
data class AppInfo(
    val appName: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable? = null,
    val isSystemApp: Boolean = false,
    val isFavorite: Boolean = false
)

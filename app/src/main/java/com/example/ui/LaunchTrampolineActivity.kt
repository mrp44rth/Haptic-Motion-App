package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

class LaunchTrampolineActivity : Activity() {

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"

        fun launch(context: Context, targetPackage: String) {
            val intent = Intent(context, LaunchTrampolineActivity::class.java).apply {
                putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE)
        if (!targetPackage.isNullOrBlank()) {
            val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                try {
                    startActivity(launchIntent)
                } catch (e: Exception) {
                    // Safe fallback
                }
            }
        }
        finish()
    }
}

package com.minimalist.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast

class AboutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        findViewById<TextView>(R.id.appVersion).text =
            getString(R.string.version_format, versionName())
        findViewById<View>(R.id.backButton).setOnClickListener { finish() }
        findViewById<View>(R.id.instagram).setOnClickListener {
            open("https://instagram.com/shamil.saleem")
        }
        findViewById<View>(R.id.github).setOnClickListener {
            open("https://github.com/shamilsaleem")
        }

        val typeface = UiUtil.loadTypeface(this, Prefs.uiFontId(this))
        UiUtil.applyTypeface(findViewById(android.R.id.content), typeface)
    }

    private fun versionName(): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            info.versionName.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }
}

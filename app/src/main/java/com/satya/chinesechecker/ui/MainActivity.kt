package com.satya.chinesechecker.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.satya.chinesechecker.R
import com.satya.chinesechecker.util.Prefs

class MainActivity : BaseActivity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        findViewById<View>(R.id.btnOffline).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<View>(R.id.btnOnline).setOnClickListener {
            startActivity(Intent(this, OnlineActivity::class.java))
        }
        findViewById<View>(R.id.btnGuide).setOnClickListener { openGuide() }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnContinue).setOnClickListener {
            startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.EXTRA_RESUME, true))
        }
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
        findViewById<TextView>(R.id.version).text = getString(R.string.app_name) + "  •  v" + version

        // Gentle floating logo
        findViewById<View>(R.id.logo).animate().rotationBy(0f).setDuration(0).start()
        floatLogo(true)

        if (prefs.firstLaunch) {
            prefs.firstLaunch = false
            MaterialAlertDialogBuilder(this)
                .setTitle("Welcome!")
                .setMessage("New to Chinese Checkers? The guide explains the rules in two minutes. You can open it any time with the ? button.")
                .setPositiveButton("Read the guide") { _, _ -> openGuide() }
                .setNegativeButton("Later", null)
                .show()
        }
    }

    private fun floatLogo(up: Boolean) {
        val logo = findViewById<View>(R.id.logo)
        logo.animate().translationY(if (up) -14f else 0f).rotation(if (up) 4f else -4f)
            .setDuration(2600).setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction { if (!isFinishing) floatLogo(!up) }.start()
    }

    override fun onResume() {
        super.onResume()
        findViewById<View>(R.id.btnContinue).visibility = if (prefs.savedGame != null) View.VISIBLE else View.GONE
    }
}

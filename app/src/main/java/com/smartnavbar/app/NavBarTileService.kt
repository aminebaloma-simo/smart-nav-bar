package com.smartnavbar.app

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.TextUtils

/**
 * Quick Settings Tile that lets the user toggle the bottom bar on/off
 * from the notification shade without opening the app.
 */
class NavBarTileService : TileService() {

    private lateinit var prefs: NavBarPrefs

    override fun onCreate() {
        super.onCreate()
        prefs = NavBarPrefs(this)
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!isAccessibilityServiceEnabled() && !NavBarAccessibilityService.isServiceRunning) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }

        prefs.isBarEnabled = !prefs.isBarEnabled
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val serviceActive = isAccessibilityServiceEnabled() || NavBarAccessibilityService.isServiceRunning

        if (!serviceActive) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_subtitle_disabled)
            }
        } else if (prefs.isBarEnabled) {
            tile.state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_subtitle_on)
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_subtitle_off)
            }
        }
        tile.label = getString(R.string.tile_label)
        tile.updateTile()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, NavBarAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            val component = ComponentName.unflattenFromString(splitter.next())
            if (component != null && component == expected) {
                return true
            }
        }
        return false
    }
}

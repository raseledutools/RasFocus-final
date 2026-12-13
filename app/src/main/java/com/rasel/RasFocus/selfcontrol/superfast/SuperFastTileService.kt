package com.rasel.RasFocus.selfcontrol.superfast

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi

/**
 * Quick Settings tile — Super Fast।
 *
 * বন্ধ থাকলে ট্যাপ → SuperFastModeActivity (৩টি option)
 * চালু থাকলে ট্যাপ → সরাসরি বন্ধ হয়ে আগের অবস্থায় ফেরে
 */
@RequiresApi(Build.VERSION_CODES.N)
class SuperFastTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (SuperFastManager.isActive(applicationContext)) {
            SuperFastManager.deactivate(applicationContext)
            refreshTile()
            return
        }
        if (!SuperFastManager.hasPermission(applicationContext)) {
            Toast.makeText(
                applicationContext,
                "একবার ADB দিয়ে permission দিন:\n" +
                    "adb shell pm grant com.rasel.RasFocus android.permission.WRITE_SECURE_SETTINGS",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val intent = Intent(applicationContext, SuperFastModeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    applicationContext, 7002, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        qsTile?.apply {
            val on = SuperFastManager.isActive(applicationContext)
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Super Fast"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (on) {
                    when (SuperFastManager.getMode(applicationContext)) {
                        SuperFastManager.Mode.GRAYSCALE -> "Grayscale"
                        SuperFastManager.Mode.ULTRA -> "Ultra"
                        else -> "চালু"
                    }
                } else "বন্ধ"
            }
            updateTile()
        }
    }
}

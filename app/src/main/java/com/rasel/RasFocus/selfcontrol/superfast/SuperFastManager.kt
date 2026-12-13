package com.rasel.RasFocus.selfcontrol.superfast

import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.File

/**
 * SuperFastManager — Quick Settings "Super Fast" tile এর logic।
 *
 * দুইটি mode:
 *  NORMAL    — সব animation বন্ধ + background apps বন্ধ + bg process limit + Battery Saver (রঙ যেমন আছে তেমন)
 *  GRAYSCALE — উপরেরটা + পুরো ডিসপ্লে grayscale (B&W)
 *  ULTRA     — NORMAL + Sync বন্ধ, Haptic বন্ধ, Fast DNS, Screen timeout ১৫s, Cache clear (রঙ স্বাভাবিক)
 *
 * একবার ADB দিয়ে permission দিতে হবে:
 *   adb shell pm grant com.rasel.RasFocus android.permission.WRITE_SECURE_SETTINGS
 */
object SuperFastManager {

    enum class Mode { NORMAL, GRAYSCALE, ULTRA }

    private const val PREFS = "super_fast_prefs"
    private const val KEY_ACTIVE = "active"
    private const val KEY_MODE = "mode"
    private const val KEY_SAVED = "saved"
    private const val KEY_OLD_WIN = "old_window_anim"
    private const val KEY_OLD_TRN = "old_transition_anim"
    private const val KEY_OLD_ANM = "old_animator_scale"
    private const val KEY_OLD_DALT_EN = "old_daltonizer_enabled"
    private const val KEY_OLD_DALT_MODE = "old_daltonizer_mode"
    private const val KEY_OLD_BG_LIMIT = "old_bg_limit"
    private const val KEY_OLD_LOW_POWER = "old_low_power"
    private const val KEY_ULTRA_APPLIED = "ultra_applied"
    private const val KEY_OLD_SYNC = "old_sync"
    private const val KEY_OLD_HAPTIC = "old_haptic"
    private const val KEY_OLD_TIMEOUT = "old_screen_timeout"
    private const val KEY_OLD_DNS_MODE = "old_dns_mode"
    private const val KEY_OLD_DNS_HOST = "old_dns_host"

    private const val WINDOW_ANIM = "window_animation_scale"
    private const val TRANSITION_ANIM = "transition_animation_scale"
    private const val ANIMATOR_SCALE = "animator_duration_scale"
    private const val DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled"
    private const val DALTONIZER_MODE = "accessibility_display_daltonizer"
    private const val BG_PROCESS_LIMIT = "background_app_limit"   // 0 = standard, 2 = সর্বোচ্চ ২টি
    private const val LOW_POWER = "low_power"                     // Battery Saver

    fun isActive(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ACTIVE, false)

    fun getMode(ctx: Context): Mode = try {
        Mode.valueOf(
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_MODE, Mode.NORMAL.name) ?: Mode.NORMAL.name
        )
    } catch (_: Exception) { Mode.NORMAL }

    /** WRITE_SECURE_SETTINGS grant আছে কিনা। */
    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /**
     * চালু করো। Permission না থাকলে false return করে (কিছুই বদলায় না)।
     */
    fun activate(ctx: Context, mode: Mode): Boolean {
        if (!hasPermission(ctx)) return false
        val cr = ctx.contentResolver
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        try {
            // আগের মান একবারই save করি (আবার activate করলে original হারাবে না)
            if (!prefs.getBoolean(KEY_SAVED, false)) {
                prefs.edit().apply {
                    putFloat(KEY_OLD_WIN, Settings.Global.getFloat(cr, WINDOW_ANIM, 1f))
                    putFloat(KEY_OLD_TRN, Settings.Global.getFloat(cr, TRANSITION_ANIM, 1f))
                    putFloat(KEY_OLD_ANM, Settings.Global.getFloat(cr, ANIMATOR_SCALE, 1f))
                    putInt(KEY_OLD_DALT_EN, Settings.Secure.getInt(cr, DALTONIZER_ENABLED, 0))
                    putInt(KEY_OLD_DALT_MODE, Settings.Secure.getInt(cr, DALTONIZER_MODE, -1))
                    putInt(KEY_OLD_BG_LIMIT, Settings.Global.getInt(cr, BG_PROCESS_LIMIT, 0))
                    putInt(KEY_OLD_LOW_POWER, Settings.Global.getInt(cr, LOW_POWER, 0))
                    putBoolean(KEY_SAVED, true)
                    apply()
                }
            }

            // ① সব animation বন্ধ
            Settings.Global.putFloat(cr, WINDOW_ANIM, 0f)
            Settings.Global.putFloat(cr, TRANSITION_ANIM, 0f)
            Settings.Global.putFloat(cr, ANIMATOR_SCALE, 0f)

            // ①b Background process limit = 2, Battery Saver চালু
            Settings.Global.putInt(cr, BG_PROCESS_LIMIT, 2)
            Settings.Global.putInt(cr, LOW_POWER, 1)

            // ② Grayscale (শুধু GRAYSCALE mode এ)
            if (mode == Mode.GRAYSCALE) {
                Settings.Secure.putInt(cr, DALTONIZER_MODE, 0)
                Settings.Secure.putInt(cr, DALTONIZER_ENABLED, 1)
            } else {
                // NORMAL mode এ আগের grayscale থেকে switch করলে রঙ ফেরাই
                Settings.Secure.putInt(cr, DALTONIZER_ENABLED, 0)
            }
        } catch (_: SecurityException) {
            return false
        }

        prefs.edit().putBoolean(KEY_ACTIVE, true).putString(KEY_MODE, mode.name).apply()

        // ③ Background apps বন্ধ
        killBackgroundApps(ctx)

        // ④ ULTRA extras
        if (mode == Mode.ULTRA) applyUltraExtras(ctx)
        return true
    }

    /** বন্ধ করো — সব আগের অবস্থায় ফেরে। */
    fun deactivate(ctx: Context) {
        val cr = ctx.contentResolver
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        try {
            Settings.Global.putFloat(cr, WINDOW_ANIM, prefs.getFloat(KEY_OLD_WIN, 1f).coerceAtLeast(0f))
            Settings.Global.putFloat(cr, TRANSITION_ANIM, prefs.getFloat(KEY_OLD_TRN, 1f).coerceAtLeast(0f))
            Settings.Global.putFloat(cr, ANIMATOR_SCALE, prefs.getFloat(KEY_OLD_ANM, 1f).coerceAtLeast(0f))

            Settings.Global.putInt(cr, BG_PROCESS_LIMIT, prefs.getInt(KEY_OLD_BG_LIMIT, 0))
            Settings.Global.putInt(cr, LOW_POWER, prefs.getInt(KEY_OLD_LOW_POWER, 0))

            val oldEnabled = prefs.getInt(KEY_OLD_DALT_EN, 0)
            val oldMode = prefs.getInt(KEY_OLD_DALT_MODE, -1)
            if (oldMode != -1) Settings.Secure.putInt(cr, DALTONIZER_MODE, oldMode)
            Settings.Secure.putInt(cr, DALTONIZER_ENABLED, oldEnabled)
        } catch (_: SecurityException) {
            // permission চলে গেলে অন্তত state clear করি
        }
        restoreUltraExtras(ctx)
        prefs.edit().putBoolean(KEY_ACTIVE, false).putBoolean(KEY_SAVED, false).apply()
    }

    // ─── ULTRA extras ────────────────────────────────────────────────────

    private fun applyUltraExtras(ctx: Context) {
        val cr = ctx.contentResolver
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ULTRA_APPLIED, true).apply()

        // Auto-sync বন্ধ
        try {
            prefs.edit().putBoolean(KEY_OLD_SYNC, ContentResolver.getMasterSyncAutomatically()).apply()
            ContentResolver.setMasterSyncAutomatically(false)
        } catch (_: Exception) {}

        // Fast DNS (Private DNS — Cloudflare)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                prefs.edit()
                    .putString(KEY_OLD_DNS_MODE, Settings.Global.getString(cr, "private_dns_mode") ?: "")
                    .putString(KEY_OLD_DNS_HOST, Settings.Global.getString(cr, "private_dns_specifier") ?: "")
                    .apply()
                Settings.Global.putString(cr, "private_dns_mode", "hostname")
                Settings.Global.putString(cr, "private_dns_specifier", "one.one.one.one")
            } catch (_: Exception) {}
        }

        // Haptic বন্ধ + Screen timeout ১৫s (Settings.System — WRITE_SETTINGS access লাগে)
        if (Settings.System.canWrite(ctx)) {
            try {
                prefs.edit()
                    .putInt(KEY_OLD_HAPTIC, Settings.System.getInt(cr, "haptic_feedback_enabled", 1))
                    .putInt(KEY_OLD_TIMEOUT, Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60_000))
                    .apply()
                Settings.System.putInt(cr, "haptic_feedback_enabled", 0)
                Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 15_000)
            } catch (_: Exception) {}
        }

        // RasFocus এর নিজের cache মুছি
        try {
            deleteRecursive(ctx.cacheDir)
            ctx.externalCacheDir?.let { deleteRecursive(it) }
        } catch (_: Exception) {}
    }

    private fun restoreUltraExtras(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ULTRA_APPLIED, false)) return
        val cr = ctx.contentResolver

        try { ContentResolver.setMasterSyncAutomatically(prefs.getBoolean(KEY_OLD_SYNC, true)) } catch (_: Exception) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val oldMode = prefs.getString(KEY_OLD_DNS_MODE, "").orEmpty().ifEmpty { "opportunistic" }
                Settings.Global.putString(cr, "private_dns_mode", oldMode)
                Settings.Global.putString(cr, "private_dns_specifier", prefs.getString(KEY_OLD_DNS_HOST, "").orEmpty())
            } catch (_: Exception) {}
        }

        if (Settings.System.canWrite(ctx)) {
            try {
                Settings.System.putInt(cr, "haptic_feedback_enabled", prefs.getInt(KEY_OLD_HAPTIC, 1))
                Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, prefs.getInt(KEY_OLD_TIMEOUT, 60_000))
            } catch (_: Exception) {}
        }

        prefs.edit().putBoolean(KEY_ULTRA_APPLIED, false).apply()
    }

    private fun deleteRecursive(f: File) {
        if (f.isDirectory) f.listFiles()?.forEach { deleteRecursive(it) }
        f.delete()
    }

    /** Background এ থাকা অন্য সব app kill (KILL_BACKGROUND_PROCESSES — normal permission)। */
    fun killBackgroundApps(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val own = ctx.packageName
            val pm = ctx.packageManager
            val launcherPkg = try {
                val i = android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME)
                pm.resolveActivity(i, 0)?.activityInfo?.packageName
            } catch (_: Exception) { null }

            val pkgs = mutableSetOf<String>()
            am.runningAppProcesses
                ?.filter { it.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE }
                ?.forEach { p -> p.pkgList?.let { pkgs.addAll(it) } }

            // Android 10+ এ runningAppProcesses সীমিত — installed app গুলোতেও চেষ্টা করি
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                pm.getInstalledApplications(0)
                    .filter { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
                    .forEach { pkgs.add(it.packageName) }
            }

            pkgs.filter { it != own && it != launcherPkg && !it.startsWith("com.android.") }
                .forEach { pkg ->
                    try { am.killBackgroundProcesses(pkg) } catch (_: Exception) {}
                }
        } catch (_: Exception) {}
    }
}

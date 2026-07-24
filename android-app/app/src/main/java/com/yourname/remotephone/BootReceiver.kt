package com.yourname.remotephone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires on device boot. We CANNOT silently resume screen capture here -
 * Android requires a fresh, user-visible MediaProjection consent dialog
 * every time (this is intentional OS-level anti-stalkerware protection,
 * not a limitation of this app, and there's no permission or API that
 * bypasses it).
 *
 * What this receiver CAN do: bring up a lightweight prompt/notification
 * so you just tap once to resume, instead of having to remember to open
 * the app manually and re-enter the relay URL/token.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // Re-launch MainActivity so you just tap the on-screen "Start" button -
        // it already remembers the relay URL/token (see SavedConfig below),
        // so this is a single tap, not manual re-entry.
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("auto_resume_after_boot", true)
        }
        context.startActivity(launchIntent)
    }
}

/*
 * Add to AndroidManifest.xml:
 *
 * <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
 *
 * <receiver android:name=".BootReceiver" android:exported="false">
 *     <intent-filter>
 *         <action android:name="android.intent.action.BOOT_COMPLETED" />
 *     </intent-filter>
 * </receiver>
 *
 * Note: many OEMs (Samsung, Xiaomi, Huawei, OnePlus...) restrict
 * BOOT_COMPLETED auto-launch behind an "autostart" toggle buried in their
 * own battery/security settings, separate from stock Android. You'll likely
 * need to manually enable "autostart" or disable battery optimization for
 * this app once, in your phone's settings, or the boot receiver won't fire
 * reliably.
 */

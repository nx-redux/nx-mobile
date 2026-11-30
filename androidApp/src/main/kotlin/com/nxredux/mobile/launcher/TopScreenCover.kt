package com.nxredux.mobile.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import com.swordfish.libretrodroid.NxLog
import java.lang.ref.WeakReference

/**
 * The cover in front of an app the top screen no longer holds: cleared ([TopScreenHost.reclaim]), displaced by another
 * app ([TopScreenHost.start]) or under a game that took the top screen. The menu's or the game's window there hides the
 * app but leaves it resumed (a video plays on, it shows again whenever that window goes down, and Recents could move it
 * to the other display without a new resume for Kids Mode's guard to see); this opaque activity in front of it on that
 * display stops it. A host started later goes above it, so an app that leaves by itself lands on the cover, not on the
 * one it displaced. One cover per display; they all stay until the top screen is let go of ([uncover]).
 */
class TopScreenCover : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The system has one focused display: the pad stays with the menu or the game on the other one.
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        val display = currentDisplayId()
        covers.mapNotNull { it.get() }.filter { it !== this && it.currentDisplayId() == display }.forEach { it.finishAndRemoveTask() }
        covers += WeakReference(this)
    }

    override fun onDestroy() {
        covers.removeAll { it.get() == null || it.get() === this }
        super.onDestroy()
    }

    companion object {
        /** Main thread only. */
        private val covers = mutableListOf<WeakReference<TopScreenCover>>()

        fun cover(context: Context, display: Int) {
            val intent = Intent(context, TopScreenCover::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            runCatching { context.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle()) }
                .onFailure { NxLog.w("NXAPP", "top screen cover on display $display: ${it::class.java.simpleName}") }
        }

        fun uncover() {
            covers.mapNotNull { it.get() }.forEach { it.finishAndRemoveTask() }
            covers.clear()
        }
    }
}

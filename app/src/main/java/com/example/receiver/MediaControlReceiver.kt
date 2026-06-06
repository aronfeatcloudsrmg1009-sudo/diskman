package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MediaControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != null) {
            actionListener?.invoke(action)
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.diskman.PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.diskman.NEXT"
        const val ACTION_PREV = "com.example.diskman.PREV"

        var actionListener: ((String) -> Unit)? = null
    }
}

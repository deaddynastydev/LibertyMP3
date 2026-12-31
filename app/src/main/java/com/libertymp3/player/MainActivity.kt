package com.libertymp3.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.libertymp3.player.ui.HarmoniaRoot

class MainActivity : AppCompatActivity() {

    private var deepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only handle the launch intent on a fresh start. On configuration/locale
        // recreation the old intent must not replay the shared track.
        deepLink = if (savedInstanceState == null) extractTrackLink(intent) else null
        setContent {
            HarmoniaRoot(
                deepLink = deepLink,
                onDeepLinkConsumed = { deepLink = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTrackLink(intent)?.let { deepLink = it }
    }

    private fun extractTrackLink(intent: Intent?): String? {
        val data = intent?.dataString ?: return null
        return data.takeIf {
            it.startsWith("libertymp3://", ignoreCase = true) ||
                it.contains("/LibertyMP3/share", ignoreCase = true)
        }
    }
}

package com.boxstream.player

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.boxstream.player.ui.BoxColors
import com.boxstream.player.ui.BoxStreamAppRoot
import com.boxstream.player.ui.BoxStreamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BoxStreamTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BoxColors.BgBlack
                ) {
                    BoxStreamAppRoot()
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Normalize Bluetooth / Xiaomi / AirMouse / Gamepad Back keys (ESCAPE, BUTTON_B, NAVIGATE_OUT)
        // into the standard Android Back dispatcher so every remote works identically across all screens.
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE ||
            event.keyCode == KeyEvent.KEYCODE_BUTTON_B ||
            event.keyCode == KeyEvent.KEYCODE_NAVIGATE_OUT
        ) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                onBackPressedDispatcher.onBackPressed()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

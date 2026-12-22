package com.boxstream.player.ui

import android.view.KeyEvent

/**
 * Universal Android TV / Fire TV / Xiaomi Mi Box / Nvidia Shield / Google TV / Bluetooth Remote key mapper.
 * Normalizes keycodes across manufacturers so Back, OK, Media, Zap, and Menu keys work identically everywhere.
 */
object RemoteKeyMapper {
    fun isBackKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_ESCAPE,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_NAVIGATE_OUT -> true
        else -> false
    }

    fun isConfirmKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> true
        else -> false
    }

    fun isPlayPauseKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_SPACE,
        KeyEvent.KEYCODE_HEADSETHOOK -> true
        else -> false
    }

    fun isPlayKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
    fun isPauseKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE
    fun isStopKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_MEDIA_STOP

    fun isRewindKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_REWIND,
        KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD,
        KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> true
        else -> false
    }

    fun isFastForwardKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_MEDIA_STEP_FORWARD,
        KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD,
        KeyEvent.KEYCODE_MEDIA_NEXT -> true
        else -> false
    }

    fun isChannelUpKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_CHANNEL_UP,
        KeyEvent.KEYCODE_PAGE_UP -> true
        else -> false
    }

    fun isChannelDownKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_CHANNEL_DOWN,
        KeyEvent.KEYCODE_PAGE_DOWN -> true
        else -> false
    }

    fun isMenuOrInfoKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_INFO,
        KeyEvent.KEYCODE_GUIDE,
        KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BOOKMARK -> true
        else -> false
    }
}

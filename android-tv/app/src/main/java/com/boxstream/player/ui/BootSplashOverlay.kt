package com.boxstream.player.ui

import android.graphics.drawable.Animatable
import android.view.KeyEvent
import android.widget.ImageView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.boxstream.player.R
import kotlinx.coroutines.delay

/**
 * Official BoxStream 4K AnimatedVectorDrawable startup splash (boxstream_logo.xml + boxstream_intro.xml).
 * Smooth 60fps vector animation: tile scale -> white frame draw -> gold play pop -> broadcast bars -> gold glow.
 */
@Composable
internal fun BootSplashOverlay(onFinished: () -> Unit) {
    var showWordmark by remember { mutableStateOf(false) }
    var fadeOut by remember { mutableStateOf(false) }

    val wordmarkAlpha by animateFloatAsState(
        targetValue = if (showWordmark) 1f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "wordmarkAlpha"
    )
    val screenAlpha by animateFloatAsState(
        targetValue = if (fadeOut) 0f else 1f,
        animationSpec = tween(durationMillis = 320),
        label = "screenAlpha"
    )

    LaunchedEffect(Unit) {
        delay(850L)
        showWordmark = true
        delay(1250L)
        fadeOut = true
        delay(320L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(screenAlpha)
            .background(Color(0xFF06070A))
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    onFinished()
                    true
                } else false
            }
            .clickable { onFinished() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        val drawable = ContextCompat.getDrawable(ctx, R.drawable.boxstream_intro)
                        setImageDrawable(drawable)
                        (drawable as? Animatable)?.start()
                    }
                },
                modifier = Modifier.size(210.dp)
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.alpha(wordmarkAlpha),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "BOX",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    "STREAM",
                    color = BoxColors.Gold,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

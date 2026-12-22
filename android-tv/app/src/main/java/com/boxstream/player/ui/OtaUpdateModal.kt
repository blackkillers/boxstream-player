package com.boxstream.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boxstream.player.BuildConfig
import com.boxstream.player.data.AppLanguage
import com.boxstream.player.data.AppUpdateManifest

/** Global D-Pad + Touch modal overlay for verified HTTPS OTA APK updates. */
@Composable
internal fun OtaUpdateModal(
    manifest: AppUpdateManifest,
    language: AppLanguage,
    strings: AppStrings,
    downloadPct: Int?,
    verifying: Boolean,
    needsUnknownSources: Boolean,
    error: String?,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val changelogText = when (language) {
        AppLanguage.FR -> manifest.changelog.fr
        AppLanguage.EN -> manifest.changelog.en
        AppLanguage.HE -> manifest.changelog.he
    }.ifBlank { manifest.changelog.fr }

    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(manifest.versionCode, needsUnknownSources) {
        delay(120)
        runCatching { primaryFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = { if (!manifest.mandatory && downloadPct == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !manifest.mandatory, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(24.dp)
                .background(BoxColors.BgSurface, RoundedCornerShape(18.dp))
                .border(2.dp, BoxColors.Gold, RoundedCornerShape(18.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(28.dp))
                Column {
                    Text(strings.otaAvailableTitle, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    Text(
                        "v${BuildConfig.VERSION_NAME} → v${manifest.versionName} (build ${manifest.versionCode})",
                        color = BoxColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (changelogText.isNotBlank()) {
                Text(changelogText, color = BoxColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            }

            Text(
                "SHA-256 : ${manifest.sha256.take(18)}…  •  ${String.format("%.1f", manifest.sizeBytes / (1024f * 1024f))} Mo",
                color = BoxColors.TextSecondary,
                fontSize = 12.sp
            )

            if (downloadPct != null) {
                val totalMb = manifest.sizeBytes / (1024f * 1024f)
                val doneMb = totalMb * (downloadPct / 100f)
                Text(
                    if (verifying) strings.otaVerifying
                    else "${strings.otaDownloading} ${String.format("%.1f", doneMb)} / ${String.format("%.1f", totalMb)} Mo (${downloadPct}%)",
                    color = BoxColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { downloadPct / 100f },
                    color = BoxColors.Gold,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
            }

            if (needsUnknownSources) {
                Text(strings.otaUnknownSourcesMsg, color = BoxColors.Gold, fontSize = 13.sp)
            }
            if (!error.isNullOrBlank()) {
                Text(
                    "${strings.errorPrefix} $error",
                    color = BoxColors.DangerRed,
                    fontSize = 12.5.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(primaryFocus)
                        .tvFocusableCard(normalBg = BoxColors.Gold, focusedBg = Color(0xFFFFD54F), onClick = onPrimaryAction)
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (needsUnknownSources) strings.otaAllowBtn else strings.otaInstallBtn,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }

                if (!manifest.mandatory && downloadPct == null) {
                    Row(
                        modifier = Modifier
                            .tvFocusableCard(onClick = onDismiss)
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.otaLaterBtn, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
    }
}

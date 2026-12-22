package com.boxstream.player.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxstream.player.BuildConfig
import com.boxstream.player.R
import com.boxstream.player.data.AccountMode
import com.boxstream.player.data.AccountProfile

@Composable
fun LoginScreen(
    strings: AppStrings,
    savedProfiles: List<AccountProfile>,
    isLoading: Boolean,
    errorText: String?,
    onConnectXtream: (serverUrl: String, username: String, password: String, label: String) -> Unit,
    onConnectM3u: (m3uUrl: String, label: String) -> Unit,
    onSelectSavedProfile: (AccountProfile) -> Unit,
    onDeleteSavedProfile: (String) -> Unit
) {
    var mode by remember { mutableStateOf(AccountMode.XTREAM) }
    var serverUrl by remember { mutableStateOf(BuildConfig.DEFAULT_SERVER_URL) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var profileLabel by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    fun submitForm() {
        if (isLoading) return
        localValidationError = null
        if (mode == AccountMode.XTREAM) {
            if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                localValidationError = "Serveur, utilisateur et mot de passe requis."
                return
            }
            onConnectXtream(serverUrl.trim(), username.trim(), password.trim(), profileLabel.trim())
        } else {
            if (m3uUrl.isBlank()) {
                localValidationError = "Veuillez saisir le lien M3U / M3U8."
                return
            }
            onConnectM3u(m3uUrl.trim(), profileLabel.trim())
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF241705), BoxColors.BgBlack, Color(0xFF070A12))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(BoxColors.Gold.copy(alpha = 0.20f), Color.Transparent),
                        radius = 860f
                    )
                )
        )
        val isWide = maxWidth >= 520.dp

        Column(
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(28.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                .padding(horizontal = 28.dp, vertical = 22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BoxStreamWordmarkRow(fontSize = 26)
                Text(
                    "APPLE TV EDITION · MEDIA3 + LIBVLC 4K ALL-CODECS",
                    color = BoxColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (savedProfiles.isNotEmpty()) {
                Text(strings.savedProfiles, color = BoxColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    savedProfiles.forEach { prof ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusableCard(onClick = { if (!isLoading) onSelectSavedProfile(prof) })
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Tv, contentDescription = null, tint = BoxColors.Gold)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prof.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = if (prof.mode == AccountMode.XTREAM) prof.serverUrl else "M3U Playlist"
                                    Text(meta, color = BoxColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .tvFocusableCard(onClick = { onDeleteSavedProfile(prof.id) }),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = BoxColors.DangerRed)
                            }
                        }
                    }
                }
            }

            // Provider Mode Tabs (single-line ellipsized labels so both tabs stay equal height)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusableCard(selected = mode == AccountMode.XTREAM, onClick = {
                            mode = AccountMode.XTREAM
                            localValidationError = null
                        })
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.tabXtream, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusableCard(selected = mode == AccountMode.M3U, onClick = {
                            mode = AccountMode.M3U
                            localValidationError = null
                        })
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.tabM3u, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BoxColors.Gold,
                unfocusedBorderColor = BoxColors.BorderSubtle,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = BoxColors.Gold,
                unfocusedLabelColor = BoxColors.TextSecondary,
                cursorColor = BoxColors.Gold
            )

            if (mode == AccountMode.XTREAM) {
                if (!BuildConfig.IS_STORE_BUILD) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .tvFocusableCard(selected = serverUrl.contains("boxstream.stream"), onClick = {
                                    serverUrl = "https://boxstream.stream"
                                })
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("⚡ ${strings.presetBoxStream}", color = BoxColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val effectiveServerLabel = if (BuildConfig.IS_STORE_BUILD) {
                    "URL du serveur (ex: https://votre-serveur.com)"
                } else {
                    strings.serverUrlLabel
                }

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text(effectiveServerLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text(strings.usernameLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(strings.passwordLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitForm() }),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(strings.usernameLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(strings.passwordLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitForm() }),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = profileLabel,
                    onValueChange = { profileLabel = it },
                    label = { Text(strings.accountLabelOptional, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitForm() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = m3uUrl,
                    onValueChange = { m3uUrl = it },
                    label = { Text(strings.m3uUrlLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = profileLabel,
                    onValueChange = { profileLabel = it },
                    label = { Text(strings.accountLabelOptional, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitForm() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val shownError = localValidationError ?: errorText
            if (!shownError.isNullOrBlank()) {
                Text(
                    text = "${strings.errorPrefix} $shownError",
                    color = BoxColors.DangerRed,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BoxColors.DangerRed.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusableCard(
                        normalBg = BoxColors.Gold,
                        focusedBg = Color(0xFFFFD54F),
                        onClick = { submitForm() }
                    )
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = Color.Black, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                        Text(strings.loadingCatalog, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else {
                    Text(strings.connectBtn, color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            }

            if (BuildConfig.IS_STORE_BUILD) {
                Text(
                    text = "Lecteur multimédia neutre — aucun contenu, chaîne ni serveur n'est fourni par l'application.",
                    color = BoxColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

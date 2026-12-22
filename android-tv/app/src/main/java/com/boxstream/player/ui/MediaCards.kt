package com.boxstream.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.boxstream.player.data.LiveChannel

internal enum class NavTab {
    HOME, LIVE, GUIDE, MOVIES, SERIES, REPLAY, MULTIVIEW, FAVORITES, SEARCH, SETTINGS
}

@Composable
internal fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                color = BoxColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .tvFocusableCard(normalBg = Color.Transparent, onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun LiveCard(ch: LiveChannel, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(150.dp)
            .tvFocusableCard(onLongClick = onLongClick, onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AsyncImage(
            model = ch.icon,
            contentDescription = ch.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BoxColors.BgElevated)
                .padding(6.dp)
        )
        Text(ch.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun LiveGridTile(ch: LiveChannel, isFav: Boolean, indexNum: Int = 0, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableCard(
                shape = RoundedCornerShape(16.dp),
                normalBg = Color.White.copy(alpha = 0.06f),
                focusedBg = Color(0x33FFC107),
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = ch.icon,
            contentDescription = ch.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(5.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                if (indexNum > 0) "#$indexNum ${ch.name}" else ch.name,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(6.dp).background(BoxColors.DangerRed, CircleShape))
                Text("DIRECT", color = BoxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (isFav) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(12.dp))
                }
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(BoxColors.Gold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun PosterCard(
    title: String,
    imageUrl: String?,
    rating: String?,
    fillWidth: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(134.dp))
            .tvFocusableCard(
                shape = RoundedCornerShape(16.dp),
                normalBg = Color.Transparent,
                focusedBg = Color.White.copy(alpha = 0.08f),
                onLongClick = onLongClick,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.06f))
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (!rating.isNullOrBlank() && rating != "0") {
                Text(
                    "★ $rating",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            title,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
        )
    }
}

internal fun categoryEmojiPrefix(name: String): String {
    val u = name.uppercase()
    return when {
        u.contains("TOUTES") || u.contains("ALL") -> "🌍 "
        u.contains("[IL]") || u.contains("IL|") || u.startsWith("IL ") || u.contains("ISRAEL") || u.contains("HEBREW") -> "🇮🇱 "
        u.contains("[FR]") || u.contains("FR|") || u.startsWith("FR ") || u.contains("FRANCE") || u.contains("FRANÇAIS") -> "🇫🇷 "
        u.contains("[UK]") || u.contains("UK|") || u.contains("UNITED KINGDOM") -> "🇬🇧 "
        u.contains("[US]") || u.contains("US|") || u.contains("USA") -> "🇺🇸 "
        u.contains("[ES]") || u.contains("ES|") || u.contains("SPAIN") -> "🇪🇸 "
        u.contains("[DE]") || u.contains("DE|") || u.contains("GERMAN") -> "🇩🇪 "
        u.contains("[IT]") || u.contains("IT|") || u.contains("ITALY") -> "🇮🇹 "
        u.contains("SPORT") || u.contains("FOOT") || u.contains("BEIN") || u.contains("DAZN") -> "⚽ "
        u.contains("ENFANT") || u.contains("FAMILLE") || u.contains("ANIME") || u.contains("MANGA") -> "🧸 "
        u.contains("FILM") || u.contains("CINEMA") || u.contains("4K") -> "🎬 "
        else -> "🌍 "
    }
}

@Composable
internal fun CategoryChipRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableCard(
                shape = RoundedCornerShape(12.dp),
                selected = selected,
                normalBg = if (selected) BoxColors.Gold else Color.Transparent,
                focusedBg = if (selected) BoxColors.Gold else Color.White.copy(alpha = 0.12f),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun CategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .tvFocusableCard(selected = selected, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (selected) BoxColors.Gold else Color.White,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
internal fun SearchFieldCompact(query: String, placeholder: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BoxColors.Gold,
            unfocusedBorderColor = BoxColors.BorderSubtle,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = BoxColors.Gold
        ),
        modifier = Modifier.width(240.dp)
    )
}

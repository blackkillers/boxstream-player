package com.boxstream.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxstream.player.data.CategoryItem
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.SeriesItem
import com.boxstream.player.data.VodMovie

private fun sortCategoriesMacStyle(categories: List<CategoryItem>): List<CategoryItem> {
    return categories.sortedBy { cat ->
        val n = cat.name.lowercase()
        when {
            n.contains("récent") || n.contains("recent") || n.contains("nouveaut") || n.contains("2027") || n.contains("2026") -> 0
            n.contains("fr") || n.contains("france") || n.contains("français") -> 1
            n.contains("il") || n.contains("israel") || n.contains("hebrew") -> 2
            else -> 3
        }
    }
}

/**
 * Exact macOS Left Glass Category Panel (rounded translucent container + gold uppercase header + flags + gold active pill).
 */
@Composable
private fun MacGlassCategorySidebar(
    headerTitle: String,
    allLabel: String,
    categories: List<CategoryItem>,
    selectedCatId: String,
    onSelect: (String) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .width(260.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
            .padding(12.dp)
    ) {
        Text(
            headerTitle.uppercase(),
            color = BoxColors.Gold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Spacer(Modifier.height(4.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item {
                CategoryChipRow(
                    label = "🌍  $allLabel",
                    selected = selectedCatId == "ALL"
                ) { onSelect("ALL") }
            }
            items(categories, key = { it.id }) { cat ->
                CategoryChipRow(
                    label = "${categoryEmojiPrefix(cat.name)} ${cat.name}",
                    selected = selectedCatId == cat.id
                ) { onSelect(cat.id) }
            }
        }
    }
}

@Composable
internal fun LiveScreen(
    strings: AppStrings,
    categories: List<CategoryItem>,
    channels: List<LiveChannel>,
    favorites: Set<String>,
    isTv: Boolean,
    initialFocusId: String? = null,
    onLongClickChannel: (LiveChannel) -> Unit = {},
    onPlayChannel: (LiveChannel, List<LiveChannel>) -> Unit
) {
    val orderedCategories = remember(categories) { sortCategoriesMacStyle(categories) }
    var selectedCatId by remember(orderedCategories) {
        mutableStateOf(orderedCategories.firstOrNull()?.id ?: "ALL")
    }
    val restoreFocus = remember { FocusRequester() }

    val filtered = remember(selectedCatId, channels, favorites) {
        when (selectedCatId) {
            "ALL" -> channels
            "FAV" -> channels.filter { favorites.contains("live:${it.id}") }
            else -> channels.filter { it.categoryId == selectedCatId }
        }
    }
    val targetFocusId = remember(filtered, initialFocusId) {
        if (initialFocusId != null && filtered.any { it.id == initialFocusId }) initialFocusId
        else filtered.firstOrNull()?.id
    }
    LaunchedEffect(targetFocusId) {
        delay(100)
        runCatching { restoreFocus.requestFocus() }
    }

    if (isTv) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            MacGlassCategorySidebar(
                headerTitle = "Pays & Catégories TV",
                allLabel = strings.allCategories,
                categories = orderedCategories,
                selectedCatId = selectedCatId,
                onSelect = { selectedCatId = it }
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, ch ->
                    Box(modifier = if (ch.id == targetFocusId) Modifier.focusRequester(restoreFocus) else Modifier) {
                        LiveGridTile(
                            ch = ch,
                            isFav = favorites.contains("live:${ch.id}"),
                            indexNum = idx + 1,
                            onLongClick = { onLongClickChannel(ch) }
                        ) { onPlayChannel(ch, filtered) }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryPill(strings.allCategories, selectedCatId == "ALL") { selectedCatId = "ALL" } }
                items(orderedCategories, key = { it.id }) { cat ->
                    CategoryPill("${categoryEmojiPrefix(cat.name)}${cat.name}", selectedCatId == cat.id) { selectedCatId = cat.id }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, ch ->
                    LiveGridTile(ch, favorites.contains("live:${ch.id}"), indexNum = idx + 1, onLongClick = { onLongClickChannel(ch) }) { onPlayChannel(ch, filtered) }
                }
            }
        }
    }
}

@Composable
internal fun MoviesScreen(
    strings: AppStrings,
    categories: List<CategoryItem>,
    movies: List<VodMovie>,
    isTv: Boolean,
    initialFocusId: String? = null,
    onLongClickMovie: (VodMovie) -> Unit = {},
    onSelectMovie: (VodMovie) -> Unit
) {
    val orderedCategories = remember(categories) { sortCategoriesMacStyle(categories) }
    var selectedCatId by remember(orderedCategories) {
        mutableStateOf(orderedCategories.firstOrNull()?.id ?: "ALL")
    }
    val restoreFocus = remember { FocusRequester() }

    val filtered = remember(selectedCatId, movies) {
        if (selectedCatId == "ALL") movies else movies.filter { it.categoryId == selectedCatId }
    }
    val targetFocusId = remember(filtered, initialFocusId) {
        if (initialFocusId != null && filtered.any { it.id == initialFocusId }) initialFocusId
        else filtered.firstOrNull()?.id
    }
    LaunchedEffect(targetFocusId) {
        delay(100)
        runCatching { restoreFocus.requestFocus() }
    }

    if (isTv) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            MacGlassCategorySidebar(
                headerTitle = "Catégories Films",
                allLabel = strings.allCategories,
                categories = orderedCategories,
                selectedCatId = selectedCatId,
                onSelect = { selectedCatId = it }
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filtered, key = { it.id }) { movie ->
                    Box(modifier = if (movie.id == targetFocusId) Modifier.focusRequester(restoreFocus) else Modifier) {
                        PosterCard(
                            title = movie.name,
                            imageUrl = movie.poster,
                            rating = movie.rating,
                            fillWidth = true,
                            onLongClick = { onLongClickMovie(movie) }
                        ) { onSelectMovie(movie) }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryPill(strings.allCategories, selectedCatId == "ALL") { selectedCatId = "ALL" } }
                items(orderedCategories, key = { it.id }) { cat ->
                    CategoryPill("${categoryEmojiPrefix(cat.name)}${cat.name}", selectedCatId == cat.id) { selectedCatId = cat.id }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 120.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { movie ->
                    PosterCard(title = movie.name, imageUrl = movie.poster, rating = movie.rating, fillWidth = true, onLongClick = { onLongClickMovie(movie) }) {
                        onSelectMovie(movie)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeriesScreen(
    strings: AppStrings,
    categories: List<CategoryItem>,
    seriesList: List<SeriesItem>,
    isTv: Boolean,
    initialFocusId: String? = null,
    onLongClickSeries: (SeriesItem) -> Unit = {},
    onSelectSeries: (SeriesItem) -> Unit
) {
    val orderedCategories = remember(categories) { sortCategoriesMacStyle(categories) }
    var selectedCatId by remember(orderedCategories) {
        mutableStateOf(orderedCategories.firstOrNull()?.id ?: "ALL")
    }
    val restoreFocus = remember { FocusRequester() }

    val filtered = remember(selectedCatId, seriesList) {
        if (selectedCatId == "ALL") seriesList else seriesList.filter { it.categoryId == selectedCatId }
    }
    val targetFocusId = remember(filtered, initialFocusId) {
        if (initialFocusId != null && filtered.any { it.id == initialFocusId }) initialFocusId
        else filtered.firstOrNull()?.id
    }
    LaunchedEffect(targetFocusId) {
        delay(100)
        runCatching { restoreFocus.requestFocus() }
    }

    if (isTv) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            MacGlassCategorySidebar(
                headerTitle = "Catégories Séries",
                allLabel = strings.allCategories,
                categories = orderedCategories,
                selectedCatId = selectedCatId,
                onSelect = { selectedCatId = it }
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filtered, key = { it.id }) { s ->
                    Box(modifier = if (s.id == targetFocusId) Modifier.focusRequester(restoreFocus) else Modifier) {
                        PosterCard(
                            title = s.name,
                            imageUrl = s.cover,
                            rating = s.rating,
                            fillWidth = true,
                            onLongClick = { onLongClickSeries(s) }
                        ) { onSelectSeries(s) }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryPill(strings.allCategories, selectedCatId == "ALL") { selectedCatId = "ALL" } }
                items(orderedCategories, key = { it.id }) { cat ->
                    CategoryPill("${categoryEmojiPrefix(cat.name)}${cat.name}", selectedCatId == cat.id) { selectedCatId = cat.id }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 120.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { s ->
                    PosterCard(title = s.name, imageUrl = s.cover, rating = s.rating, fillWidth = true, onLongClick = { onLongClickSeries(s) }) {
                        onSelectSeries(s)
                    }
                }
            }
        }
    }
}

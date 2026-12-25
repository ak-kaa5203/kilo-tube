package com.kilotube.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import com.kilotube.app.ui.components.ChompCatMood
import com.kilotube.app.ui.components.FekaMascot
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.WatchHistoryStore
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.YouTubeRepository
import com.kilotube.app.ui.components.AnimatedPopIcon
import com.kilotube.app.ui.components.VideoCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QUICK_SUGGESTIONS = listOf(
    "GadgetIn",
    "Windah Basudara",
    "Lofi hip hop",
    "Kotlin Jetpack Compose",
    "Rust programming",
    "Musik akustik Indonesia"
)

private enum class SearchFilter(val label: String) {
    ALL("Semua"),
    LIVE("Live"),
    SHORT("Pendek"),
    LONG("Panjang")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onVideoClick: (VideoCardItem) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val history by WatchHistoryStore.searchHistory.collectAsState()

    var query by rememberSaveable { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<VideoCardItem>>(emptyList()) }
    var activeFilter by remember { mutableStateOf(SearchFilter.ALL) }
    var hasSearched by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Live YouTube autocomplete suggestions (debounced)
    LaunchedEffect(query, hasSearched) {
        if (hasSearched) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        suggestions = YouTubeExtrasApi.fetchSearchSuggestions(trimmed)
    }

    fun performSearch(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return
        query = trimmed
        suggestions = emptyList()
        WatchHistoryStore.addSearchQuery(trimmed)
        activeFilter = SearchFilter.ALL
        keyboard?.hide()
        scope.launch {
            isLoading = true
            hasSearched = true
            errorMessage = null
            YouTubeRepository.searchVideos(trimmed)
                .onSuccess { list ->
                    results = list
                    isLoading = false
                }
                .onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Search failed"
                    isLoading = false
                }
        }
    }

    val filteredResults = remember(results, activeFilter) {
        when (activeFilter) {
            SearchFilter.ALL -> results
            SearchFilter.LIVE -> results.filter { it.isLive }
            SearchFilter.SHORT -> results.filter { !it.isLive && it.durationSeconds in 1L..240L }
            SearchFilter.LONG -> results.filter { !it.isLive && it.durationSeconds >= 900L }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasSearched) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    AnimatedPopIcon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = s.back,
                        size = 22.dp
                    )
                }

                TextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (hasSearched && it.isEmpty()) hasSearched = false
                    },
                    placeholder = { Text(s.searchVideos) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { performSearch(query) }),
                    trailingIcon = {
                        Row {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    query = ""
                                    hasSearched = false
                                    suggestions = emptyList()
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = s.close)
                                }
                            }
                            IconButton(onClick = { performSearch(query) }) {
                                AnimatedPopIcon(Icons.Rounded.Search, contentDescription = s.searchVideos, size = 22.dp)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                        .focusRequester(focusRequester)
                )
            }

            if (hasSearched && results.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SearchFilter.entries) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FekaMascot(size = 82.dp, mood = ChompCatMood.LOADING)
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                !hasSearched && suggestions.isNotEmpty() -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(suggestions, key = { it }) { sug ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { performSearch(sug) }
                                    .padding(horizontal = 18.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(text = sug, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { query = sug },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NorthWest,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                !hasSearched -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (history.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.libHistory,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = { WatchHistoryStore.clearSearchHistory() }) {
                                        Text(s.delete, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            items(history, key = { "hist_$it" }) { h ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { performSearch(h) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(text = h, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = { WatchHistoryStore.removeSearchQuery(h) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = s.delete,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(10.dp)) }
                        }

                        item {
                            Text(
                                text = s.searchVideos,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                QUICK_SUGGESTIONS.forEach { tag ->
                                    AssistChip(
                                        onClick = { performSearch(tag) },
                                        label = { Text(tag) }
                                    )
                                }
                            }
                        }
                    }
                }

                filteredResults.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No results for \"$query\"",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredResults, key = { it.url }) { item ->
                            VideoCard(
                                item = item,
                                onClick = { onVideoClick(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

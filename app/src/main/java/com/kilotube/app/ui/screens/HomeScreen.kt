package com.kilotube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kilotube.app.data.InnerTubeClient
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.VideoCardItem
import com.kilotube.app.data.YouTubeRepository
import com.kilotube.app.ui.components.VideoCard
import kotlinx.coroutines.launch

private const val CATEGORY_HOME_PERSONAL = "Untuk Kamu"
private const val CATEGORY_TRENDING = "Trending"

private val GUEST_CATEGORIES = listOf(
    CATEGORY_TRENDING to null,
    "Musik" to "musik indonesia terbaru",
    "Gaming" to "gaming indonesia",
    "Tech" to "review gadget indonesia",
    "Podcast" to "podcast indonesia"
)

private val LOGGED_IN_CATEGORIES = listOf(
    CATEGORY_HOME_PERSONAL to null
) + GUEST_CATEGORIES

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onVideoClick: (VideoCardItem) -> Unit
) {
    val scope = rememberCoroutineScope()
    val session by SessionManager.session.collectAsState()
    val categories = if (session.isLoggedIn) LOGGED_IN_CATEGORIES else GUEST_CATEGORIES

    var selectedCategory by rememberSaveable {
        mutableStateOf(if (session.isLoggedIn) CATEGORY_HOME_PERSONAL else CATEGORY_TRENDING)
    }
    var videos by remember { mutableStateOf<List<VideoCardItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }

    // Keep selected category synced when login/logout state toggles
    LaunchedEffect(session.isLoggedIn) {
        selectedCategory = if (session.isLoggedIn) {
            CATEGORY_HOME_PERSONAL
        } else if (selectedCategory == CATEGORY_HOME_PERSONAL) {
            CATEGORY_TRENDING
        } else {
            selectedCategory
        }
    }

    // Refresh profile details in background if logged in and profile name is empty
    LaunchedEffect(session.isLoggedIn, session.cookies) {
        if (session.isLoggedIn && session.accountName.isBlank()) {
            InnerTubeClient.fetchAccountProfile(session)
                .onSuccess { profile ->
                    SessionManager.updateProfile(
                        name = profile.name,
                        handle = profile.handle,
                        avatarUrl = profile.avatarUrl
                    )
                }
        }
    }

    fun loadCategory(category: String) {
        val query = categories.firstOrNull { it.first == category }?.second
        scope.launch {
            isLoading = true
            errorMessage = null
            val result = when {
                category == CATEGORY_HOME_PERSONAL && session.isLoggedIn -> {
                    InnerTubeClient.fetchHomeFeed(session)
                }
                query == null -> YouTubeRepository.getTrending()
                else -> YouTubeRepository.searchVideos(query)
            }
            result
                .onSuccess { list ->
                    videos = list
                    isLoading = false
                }
                .onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Gagal memuat feed"
                    isLoading = false
                }
        }
    }

    LaunchedEffect(selectedCategory, session.isLoggedIn, session.cookies) {
        loadCategory(selectedCategory)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "KiloTube",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { loadCategory(selectedCategory) }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang"
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari video"
                        )
                    }
                    if (session.isLoggedIn) {
                        Box(
                            modifier = Modifier
                                .padding(end = 10.dp, start = 4.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { showAccountSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            if (!session.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = session.avatarUrl,
                                    contentDescription = "Akun",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = session.accountName.ifBlank { "Y" }.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = onOpenLogin) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Login"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { (label, _) ->
                    FilterChip(
                        selected = selectedCategory == label,
                        onClick = {
                            if (selectedCategory != label) {
                                selectedCategory = label
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Memuat $selectedCategory...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Waduh, gagal memuat video",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { loadCategory(selectedCategory) }) {
                                    Text("Coba lagi")
                                }
                                if (selectedCategory == CATEGORY_HOME_PERSONAL) {
                                    OutlinedButton(onClick = onOpenLogin) {
                                        Text("Login ulang")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(videos, key = { it.url }) { item ->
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

    if (showAccountSheet) {
        ModalBottomSheet(onDismissRequest = { showAccountSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!session.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = session.avatarUrl,
                                contentDescription = session.accountName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = session.accountName.ifBlank { "Y" }.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.accountName.ifBlank { "Akun YouTube" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (session.accountHandle.isNotBlank()) {
                            Text(
                                text = session.accountHandle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tersambung • Sesi terenkripsi lokal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        onOpenLogin()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Login ulang / Ganti akun")
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        showAccountSheet = false
                        SessionManager.logout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Logout")
                }
            }
        }
    }
}

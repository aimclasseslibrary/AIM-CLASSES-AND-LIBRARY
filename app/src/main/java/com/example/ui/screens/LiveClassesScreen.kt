package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.data.LiveSessionResolution
import com.example.model.LiveClass
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveBadge
import com.example.ui.theme.*

@Composable
fun LiveClassesScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    liveClassesState: UiState<List<LiveClass>>,
    liveResolution: LiveSessionResolution.NeedsProviderSetup?,
    onDismissLiveResolution: () -> Unit,
    cartCount: Int,
    onOpenCart: () -> Unit,
    onJoinLiveClass: (LiveClass) -> Unit
) {
    val strings = LocalAppStrings.current
    var filter by remember { mutableStateOf("all") }

    if (liveResolution != null) {
        AlertDialog(
            onDismissRequest = onDismissLiveResolution,
            title = { Text("${liveResolution.providerName} Credentials Required") },
            text = {
                Text(
                    "${liveResolution.message}\n\n" +
                        "Live sessions configured with ${liveResolution.providerName} request short-lived host/student tokens from the backend server (`/api/v1/live/token`). " +
                        "Configure the provider keys on your backend and in AI Studio Secrets, or switch the class provider to HLS in Teacher Studio."
                )
            },
            confirmButton = {
                Button(onClick = onDismissLiveResolution) { Text("OK") }
            }
        )
    }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.liveClassesNow,
                language = language,
                onToggleLanguage = onToggleLanguage,
                cartCount = cartCount,
                onCartClick = onOpenCart
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_live_classroom_1797524894045),
                            contentDescription = strings.liveClassesNow,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Navy950.copy(alpha = 0.88f), Navy900.copy(alpha = 0.45f), Color.Transparent)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            LiveBadge("AIM LIVE STUDIO")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Interactive Live Classes",
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                            Text(
                                text = "HLS, Agora & Zoom Adapter Architecture • Attendance Logged",
                                style = MaterialTheme.typography.bodySmall,
                                color = IceBlueContainer
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("All") })
                    FilterChip(selected = filter == "live", onClick = { filter = "live" }, label = { Text("Live Now") })
                    FilterChip(selected = filter == "upcoming", onClick = { filter = "upcoming" }, label = { Text("Upcoming") })
                    FilterChip(selected = filter == "ended", onClick = { filter = "ended" }, label = { Text("Recorded") })
                }
            }

            when (liveClassesState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(liveClassesState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val list = liveClassesState.data.filter { filter == "all" || it.status == filter }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.LiveTv,
                                title = "No Live Sessions",
                                subtitle = "Upcoming educator classes and recordings will appear here."
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { live ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (live.status == "live") LiveBadge("LIVE NOW")
                                            else Surface(color = IceBlueContainer, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    live.status.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Navy900,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    live.provider.ifBlank { "hls" }.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(live.scheduledAtLabel, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Text(live.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${live.courseTitle} • ${live.teacherName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(
                                        onClick = { onJoinLiveClass(live) },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (live.status == "live") LiveRed else MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (live.status == "ended") Icons.Default.VideoLibrary else Icons.Default.PlayCircle,
                                            contentDescription = null
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (live.status == "ended") "Watch Session Recording" else strings.joinLive)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

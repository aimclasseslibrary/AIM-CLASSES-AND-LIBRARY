package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.CartItem
import com.example.model.Course
import com.example.model.CourseBundle
import com.example.model.CourseLesson
import com.example.model.Enrollment
import com.example.model.VideoProgress
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.net.URLEncoder

@Composable
fun BatchesCatalogScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    coursesState: UiState<List<Course>>,
    bundlesState: UiState<List<CourseBundle>>,
    enrollments: List<Enrollment>,
    cartItems: List<CartItem>,
    wishlistIds: Set<String>,
    onOpenCourseDetail: (String) -> Unit,
    onEnrollFree: (Course) -> Unit,
    onAddToCart: (Course) -> Unit,
    onAddBundleToCart: (CourseBundle) -> Unit,
    onToggleWishlist: (Course) -> Unit,
    onOpenCart: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedCategory by remember { mutableStateOf("All") }
    var pricingFilter by remember { mutableStateOf("All") } // All, Free, Paid
    val categories = listOf("All", "JEE", "NEET", "SSC", "UPSC", "Foundation", "Library")
    val enrolledIds = remember(enrollments) { enrollments.map { it.courseId }.toSet() }
    val cartIds = remember(cartItems) { cartItems.map { it.courseId }.toSet() }
    val bundles = (bundlesState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.batches,
                language = language,
                onToggleLanguage = onToggleLanguage,
                cartCount = cartItems.size,
                onCartClick = onOpenCart
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("All" to strings.allCategories, "Free" to strings.freeOnly, "Paid" to strings.paidOnly).forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = pricingFilter == key,
                            onClick = { pricingFilter = key },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(if (cat == "All") strings.allCategories else cat) }
                        )
                    }
                }
            }

            when (coursesState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(coursesState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val list = coursesState.data.filter { c ->
                        val catOk = selectedCategory == "All" || c.category.equals(selectedCategory, ignoreCase = true)
                        val priceOk = when (pricingFilter) {
                            "Free" -> c.freeCourse || c.priceInr == 0L
                            "Paid" -> !c.freeCourse && c.priceInr > 0L
                            else -> true
                        }
                        catOk && priceOk
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.School,
                                title = strings.noDataYet,
                                subtitle = "Adjust category or pricing filters to browse more batches."
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { course ->
                            val isEnrolled = enrolledIds.contains(course.id)
                            val inCart = cartIds.contains(course.id)
                            CourseCard(
                                course = course,
                                language = language,
                                isEnrolled = isEnrolled,
                                inCart = inCart,
                                onOpenDetail = { onOpenCourseDetail(course.id) },
                                onPrimaryAction = {
                                    when {
                                        isEnrolled -> onOpenCourseDetail(course.id)
                                        course.priceInr == 0L || course.freeCourse -> onEnrollFree(course)
                                        inCart -> onOpenCart()
                                        else -> onAddToCart(course)
                                    }
                                },
                                isWishlisted = wishlistIds.contains(course.id),
                                onToggleWishlist = { onToggleWishlist(course) }
                            )
                        }
                        if (bundles.isNotEmpty()) {
                            item {
                                Text(strings.bundles, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                            }
                            items(bundles, key = { "b_${it.id}" }) { bundle ->
                                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(bundle.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(bundle.courseTitles.joinToString(" + "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("₹${bundle.priceInr} (MRP ₹${bundle.originalPriceInr})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Button(onClick = { onAddBundleToCart(bundle) }) { Text("Add Bundle") }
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
}

@Composable
fun CourseDetailScreen(
    course: Course?,
    lessonsState: UiState<List<CourseLesson>>,
    videoProgressList: List<VideoProgress>,
    enrollment: Enrollment?,
    inCart: Boolean,
    isWishlisted: Boolean,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit,
    onEnrollFree: (Course) -> Unit,
    onAddToCart: (Course) -> Unit,
    onToggleWishlist: (Course) -> Unit,
    onOpenCart: () -> Unit,
    onPlayLessonVideo: (CourseLesson, Int) -> Unit,
    onOpenLessonPdf: (CourseLesson) -> Unit,
    onAskDoubt: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Videos, 1 = PDF Notes, 2 = DPP
    val isEnrolled = enrollment != null

    Scaffold(
        topBar = {
            AimTopBar(
                title = course?.batchName ?: "Course Details",
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage,
                onCartClick = onOpenCart
            )
        }
    ) { padding ->
        if (course == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val lessons = (lessonsState as? UiState.Success)?.data ?: emptyList()
        val videos = lessons.filter { it.lessonType == "video" }
        val notes = lessons.filter { it.lessonType == "pdf_note" }
        val dpps = lessons.filter { it.lessonType == "dpp" }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = IceBlueContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "${course.category} • ${course.language}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Navy900,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (isEnrolled) {
                                Surface(color = SuccessGreenBg, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        strings.enrolledBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (language == AppLanguage.HI && course.titleHi.isNotBlank()) course.titleHi else course.title,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(course.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Educator: ${course.teacherName} • Duration: ${course.durationLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

                        if (enrollment != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Course Progress", style = MaterialTheme.typography.labelMedium)
                                    Text("${enrollment.progressPercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                LinearProgressIndicator(
                                    progress = { (enrollment.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                )
                                if (enrollment.certificateIssued) {
                                    Surface(color = AmberGoldBg, shape = RoundedCornerShape(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = AmberGold)
                                            Text("Certificate Unlocked! Code: ${enrollment.certificateCode}", style = MaterialTheme.typography.labelMedium, color = Navy950)
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isEnrolled) {
                                Button(
                                    onClick = {
                                        when {
                                            course.priceInr == 0L || course.freeCourse -> onEnrollFree(course)
                                            inCart -> onOpenCart()
                                            else -> onAddToCart(course)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("detail_enroll_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        when {
                                            course.priceInr == 0L || course.freeCourse -> strings.enrollFree
                                            inCart -> strings.goToCart
                                            else -> "${strings.addToCart} • ₹${course.priceInr}"
                                        }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onToggleWishlist(course) },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isWishlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = strings.wishlist,
                                    tint = if (isWishlisted) LiveRed else MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedButton(
                                onClick = onAskDoubt,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.doubtsSupport)
                            }
                        }
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Videos (${videos.size})") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("${strings.pdfNotes} (${notes.size})") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("DPP (${dpps.size})") })
                }
            }

            when (lessonsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(lessonsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val activeList = when (selectedTab) {
                        0 -> videos
                        1 -> notes
                        else -> dpps
                    }
                    if (activeList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.VideoLibrary,
                                title = "No Materials in This Tab",
                                subtitle = "Educators will upload chapter lessons and materials here."
                            )
                        }
                    } else {
                        items(activeList, key = { it.id }) { lesson ->
                            val unlocked = isEnrolled || lesson.freePreview || course.priceInr == 0L || course.freeCourse
                            val isDone = enrollment?.completedLessonIds?.contains(lesson.id) == true
                            val savedProgress = videoProgressList.firstOrNull { it.lessonId == lesson.id }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = unlocked) {
                                        if (lesson.lessonType == "video") onPlayLessonVideo(lesson, lessons.size)
                                        else onOpenLessonPdf(lesson)
                                    },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (unlocked) MaterialTheme.colorScheme.primaryContainer else SlateBorder
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when {
                                                    !unlocked -> Icons.Default.Lock
                                                    lesson.lessonType == "video" -> Icons.Default.PlayArrow
                                                    lesson.lessonType == "pdf_note" -> Icons.Default.PictureAsPdf
                                                    else -> Icons.AutoMirrored.Filled.Assignment
                                                },
                                                contentDescription = null,
                                                tint = if (unlocked) MaterialTheme.colorScheme.primary else SlateTextSecondary
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Ch ${lesson.chapterNumber}: ${lesson.chapterTitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(lesson.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("${lesson.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (lesson.freePreview) {
                                                Text("• Free Preview", style = MaterialTheme.typography.bodySmall, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (lesson.lessonType == "video" && lesson.processingStatus != "ready") {
                                                Text("• ${lesson.processingStatus.replace('_', ' ').uppercase()}", style = MaterialTheme.typography.bodySmall, color = AmberGold, fontWeight = FontWeight.SemiBold)
                                            } else if (lesson.lessonType == "video" && lesson.videoProvider != "direct" && lesson.providerPlaybackId.isNotBlank()) {
                                                Text("• Signed ${lesson.videoProvider.uppercase()}", style = MaterialTheme.typography.bodySmall, color = Navy900)
                                            }
                                            if (savedProgress != null && savedProgress.positionSeconds > 5L && lesson.lessonType == "video") {
                                                Text("• Resume @ ${savedProgress.positionSeconds / 60}m", style = MaterialTheme.typography.bodySmall, color = RoyalBlue600, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                    if (isDone) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = SuccessGreen)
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

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    title: String,
    videoUrl: String,
    isLive: Boolean,
    courseId: String,
    lessonId: String,
    totalLessons: Int,
    startPositionSeconds: Long = 0L,
    onSaveVideoProgress: (posSec: Long, durSec: Long, completed: Boolean) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    onMarkCompleted: () -> Unit
) {
    val context = LocalContext.current
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember(videoUrl, startPositionSeconds) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = if (isLive) {
                MediaItem.Builder()
                    .setUri(videoUrl)
                    .setLiveConfiguration(
                        MediaItem.LiveConfiguration.Builder().setMaxPlaybackSpeed(1.04f).build()
                    )
                    .build()
            } else {
                MediaItem.fromUri(videoUrl)
            }
            setMediaItem(mediaItem)
            prepare()
            if (!isLive && startPositionSeconds > 3L) {
                seekTo(startPositionSeconds * 1000L)
            }
            playWhenReady = true
        }
    }

    LaunchedEffect(exoPlayer, courseId, lessonId) {
        if (!isLive && courseId.isNotBlank() && lessonId.isNotBlank()) {
            while (true) {
                delay(10_000L)
                val posSec = (exoPlayer.currentPosition / 1000L).coerceAtLeast(0L)
                val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(0L)
                if (posSec > 0L) {
                    val done = durSec > 0L && posSec >= (durSec * 0.9).toLong()
                    onSaveVideoProgress(posSec, durSec, done)
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                } else {
                    playerError = error.localizedMessage ?: "Unable to stream video"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            if (!isLive && courseId.isNotBlank() && lessonId.isNotBlank()) {
                val posSec = (exoPlayer.currentPosition / 1000L).coerceAtLeast(0L)
                val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(0L)
                if (posSec > 0L) {
                    onSaveVideoProgress(posSec, durSec, durSec > 0L && posSec >= (durSec * 0.9).toLong())
                }
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isLive) {
                        Box(Modifier.padding(end = 12.dp)) { LiveBadge("LIVE") }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Navy950)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (playerError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Stream error: $playerError",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)

                if (!isLive) {
                    Text("Playback Speed", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            FilterChip(
                                selected = playbackSpeed == speed,
                                onClick = {
                                    playbackSpeed = speed
                                    exoPlayer.setPlaybackSpeed(speed)
                                },
                                label = { Text("${speed}x") }
                            )
                        }
                    }
                }

                if (courseId.isNotBlank() && lessonId.isNotBlank()) {
                    Button(
                        onClick = onMarkCompleted,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Mark Lesson Completed ($totalLessons total)")
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    title: String,
    pdfUrl: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewerUrl = remember(pdfUrl) {
        if (pdfUrl.startsWith("http://") || pdfUrl.startsWith("https://")) {
            "https://docs.google.com/gview?embedded=true&url=${URLEncoder.encode(pdfUrl, "UTF-8")}"
        } else {
            pdfUrl
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pdfUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open externally")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (pdfUrl.startsWith("http")) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webViewClient = WebViewClient()
                            loadUrl(viewerUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Default.PictureAsPdf,
                        title = title,
                        subtitle = "Selected local/content PDF URI: $pdfUrl",
                        actionLabel = "Open in System PDF Viewer",
                        onAction = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pdfUrl)).apply {
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        }
                    )
                }
            }
        }
    }
}

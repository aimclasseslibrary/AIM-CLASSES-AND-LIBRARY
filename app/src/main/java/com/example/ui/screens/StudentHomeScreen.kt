package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun StudentHomeScreen(
    profile: UserProfile?,
    role: UserRole,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    coursesState: UiState<List<Course>>,
    bundlesState: UiState<List<CourseBundle>>,
    liveClassesState: UiState<List<LiveClass>>,
    enrollmentsState: UiState<List<Enrollment>>,
    cartItems: List<CartItem>,
    wishlistIds: Set<String>,
    announcementsState: UiState<List<Announcement>>,
    onOpenCourseDetail: (String) -> Unit,
    onEnrollFree: (Course) -> Unit,
    onAddToCart: (Course) -> Unit,
    onAddBundleToCart: (CourseBundle) -> Unit,
    onToggleWishlist: (Course) -> Unit,
    onOpenCart: () -> Unit,
    onOpenWishlist: () -> Unit,
    onOpenAssignments: () -> Unit,
    onOpenNotifications: () -> Unit,
    onJoinLiveClass: (LiveClass) -> Unit,
    onOpenBatches: () -> Unit,
    onOpenTests: () -> Unit,
    onOpenRankings: () -> Unit,
    onOpenDoubts: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenMyCourses: () -> Unit,
    onOpenTeacherDashboard: () -> Unit,
    onOpenSuperAdminDashboard: () -> Unit,
    onSeedCatalog: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "JEE", "NEET", "SSC", "UPSC", "Foundation", "Library")

    val enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
    val enrolledIds = remember(enrollments) { enrollments.map { it.courseId }.toSet() }
    val cartIds = remember(cartItems) { cartItems.map { it.courseId }.toSet() }
    val bundles = (bundlesState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Navy950, Navy900))
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_aim_logo_1797524893334),
                                contentDescription = strings.brandName,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column {
                                Text(
                                    text = "${strings.welcomeBack} ${profile?.name?.ifBlank { "Learner" } ?: "Learner"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "AIM CLASSES & LIBRARY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyAccent400
                                    )
                                    RoleBadge(role = role, language = language)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("home_notifications_btn")
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = strings.notifications, tint = PureWhite)
                            }
                            IconButton(
                                onClick = onOpenCart,
                                modifier = Modifier.testTag("home_cart_btn")
                            ) {
                                BadgedBox(badge = { if (cartItems.isNotEmpty()) Badge { Text(cartItems.size.toString()) } }) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = strings.cartTitle, tint = PureWhite)
                                }
                            }
                        }
                    }

                    // Role-based quick switcher for Teachers and Super Admins
                    if (role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenTeacherDashboard,
                                modifier = Modifier.weight(1f).testTag("open_teacher_studio_btn"),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = RoyalBlue600,
                                    contentColor = PureWhite
                                )
                            ) {
                                Icon(Icons.Default.CoPresent, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.teacherDashboardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (role == UserRole.SUPER_ADMIN) {
                                FilledTonalButton(
                                    onClick = onOpenSuperAdminDashboard,
                                    modifier = Modifier.weight(1f).testTag("open_super_admin_btn"),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = AmberGold,
                                        contentColor = PureWhite
                                    )
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.superAdminPortal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchCoursesHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedTextColor = SlateTextPrimary,
                            unfocusedTextColor = SlateTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("home_search_input")
                    )
                }
            }
        }

        // Priority Announcement Strip
        val announcements = (announcementsState as? UiState.Success)?.data ?: emptyList()
        if (announcements.isNotEmpty()) {
            item {
                val topAnn = announcements.first()
                Surface(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = AmberGoldBg,
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = AmberGold)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topAnn.title, style = MaterialTheme.typography.titleSmall, color = Navy950, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(topAnn.message, style = MaterialTheme.typography.bodySmall, color = SlateTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Navy950)
                    }
                }
            }
        }

        // Hero Banner Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Navy900)
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_learning_1797524892286),
                        contentDescription = strings.brandName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Navy950.copy(alpha = 0.92f), Navy900.copy(alpha = 0.45f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(color = SkyAccent400, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "AIM • 2027 TARGET",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Navy950,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = if (language == AppLanguage.HI) "सफलता की नई उड़ान" else "Crack JEE, NEET, UPSC & SSC",
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                            Text(
                                text = if (language == AppLanguage.HI) "लाइव क्लास + PDF लाइब्रेरी + मॉक टेस्ट" else "Live Classes • PDF Notes • DPP • Mock Series",
                                style = MaterialTheme.typography.bodySmall,
                                color = IceBlueContainer
                            )
                        }
                        Button(
                            onClick = onOpenBatches,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = Navy900),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(if (language == AppLanguage.HI) "बैच देखें" else "Explore Batches", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Student Quick Stats + Continue Learning
        if (enrollments.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.continueLearning, style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = onOpenMyCourses) { Text(strings.myCourses) }
                    }
                    val active = enrollments.first()
                    ElevatedCard(
                        onClick = { onOpenCourseDetail(active.courseId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(active.courseTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text("${active.progressPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { (active.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "${active.batchName} • ${active.completedLessonIds.size} lessons completed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Digital Library & Tools Grid (8 actions)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.quickLibraryAccess, style = MaterialTheme.typography.titleLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile(Icons.Default.PictureAsPdf, strings.pdfNotes, RoyalBlue600, onOpenBatches, Modifier.weight(1f))
                    QuickTile(Icons.AutoMirrored.Filled.Assignment, strings.assignments, Navy800, onOpenAssignments, Modifier.weight(1f))
                    QuickTile(Icons.Default.Quiz, strings.mockTests, SuccessGreen, onOpenTests, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile(Icons.Default.Leaderboard, strings.rankings, AmberGold, onOpenRankings, Modifier.weight(1f))
                    QuickTile(Icons.Default.Forum, strings.doubtsSupport, RoyalBlue500, onOpenDoubts, Modifier.weight(1f))
                    QuickTile(Icons.Default.Favorite, strings.wishlist, LiveRed, onOpenWishlist, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile(Icons.Default.WorkspacePremium, strings.certificates, Navy900, onOpenCertificates, Modifier.weight(1f))
                    QuickTile(Icons.Default.School, strings.myCourses, RoyalBlue600, onOpenMyCourses, Modifier.weight(1f))
                    QuickTile(Icons.Default.ShoppingCart, strings.cartTitle, AmberGold, onOpenCart, Modifier.weight(1f))
                }
            }
        }

        // Value Course Bundles Carousel
        if (bundles.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.bundles,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(bundles, key = { it.id }) { bundle ->
                            ElevatedCard(
                                modifier = Modifier.width(280.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.elevatedCardColors(containerColor = Navy900)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(color = AmberGold, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "${bundle.courseIds.size} BATCH COMBO",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PureWhite,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(bundle.title, style = MaterialTheme.typography.titleMedium, color = PureWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(bundle.subtitle, style = MaterialTheme.typography.bodySmall, color = IceBlueContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("₹${bundle.priceInr}", style = MaterialTheme.typography.titleLarge, color = SkyAccent400, fontWeight = FontWeight.Bold)
                                        Button(
                                            onClick = { onAddBundleToCart(bundle) },
                                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = Navy900),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Add Combo", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Online Classes Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.liveClassesNow,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                when (liveClassesState) {
                    is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> Text(
                        liveClassesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    is UiState.Success -> {
                        if (liveClassesState.data.isEmpty()) {
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                EmptyStateCard(
                                    icon = Icons.Default.LiveTv,
                                    title = "No Live Classes Scheduled",
                                    subtitle = "Check back soon for upcoming educator live marathons."
                                )
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(liveClassesState.data, key = { it.id }) { live ->
                                    ElevatedCard(
                                        modifier = Modifier.width(280.dp),
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (live.status == "live") LiveBadge("LIVE NOW")
                                                else Surface(color = IceBlueContainer, shape = RoundedCornerShape(6.dp)) {
                                                    Text(
                                                        live.status.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Navy900,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Text(live.scheduledAtLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(live.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text("${live.courseTitle} • ${live.teacherName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Button(
                                                onClick = { onJoinLiveClass(live) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (live.status == "live") LiveRed else MaterialTheme.colorScheme.primary
                                                )
                                            ) {
                                                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(strings.joinLive)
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

        // Category Chips + Featured Courses
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.popularBatches,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(if (cat == "All") strings.allCategories else cat) }
                        )
                    }
                }
            }
        }

        when (coursesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(
                    coursesState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            is UiState.Success -> {
                val filtered = coursesState.data.filter { course ->
                    val matchesCat = selectedCategory == "All" || course.category.equals(selectedCategory, ignoreCase = true)
                    val q = searchQuery.trim()
                    val matchesQuery = q.isBlank() ||
                        course.title.contains(q, ignoreCase = true) ||
                        course.titleHi.contains(q, ignoreCase = true) ||
                        course.batchName.contains(q, ignoreCase = true) ||
                        course.category.contains(q, ignoreCase = true)
                    matchesCat && matchesQuery
                }
                if (filtered.isEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                title = "No Batches Found",
                                subtitle = if (role == UserRole.SUPER_ADMIN || role == UserRole.TEACHER)
                                    "Initialize the academy catalog with starter JEE, NEET, SSC batches, PDFs & Mock Tests."
                                else "Try clearing filters or wait for faculty to publish batches.",
                                actionLabel = if (role == UserRole.SUPER_ADMIN || role == UserRole.TEACHER) strings.seedCatalogButton else null,
                                onAction = if (role == UserRole.SUPER_ADMIN || role == UserRole.TEACHER) onSeedCatalog else null
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { course ->
                        val isEnrolled = enrolledIds.contains(course.id)
                        val inCart = cartIds.contains(course.id)
                        val isWishlisted = wishlistIds.contains(course.id)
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
                            modifier = Modifier.padding(horizontal = 16.dp),
                            isWishlisted = isWishlisted,
                            onToggleWishlist = { onToggleWishlist(course) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(84.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.*
import com.example.data.*
import com.example.model.UserRole
import com.example.ui.navigation.AimRoute
import com.example.ui.screens.*
import com.example.ui.theme.AimTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        Firebase.appCheck.installAppCheckProviderFactory(
            if (BuildConfig.DEBUG) DebugAppCheckProviderFactory.getInstance()
            else PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        AimFirebaseMessagingService.ensureNotificationChannels(this)
        enableEdgeToEdge()
        setContent {
            AimAppRoot()
        }
    }
}

@Composable
fun AimAppRoot() {
    val context = LocalContext.current
    val preferencesManager = remember(context) { PreferencesManager(context.applicationContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val language by preferencesManager.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val darkMode by preferencesManager.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)

    var showSplash by remember { mutableStateOf(true) }
    var selectedPortalTab by remember { mutableStateOf(AuthPortalTab.STUDENT) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
        delay(1100L)
        showSplash = false
    }

    AimTheme(darkTheme = darkMode) {
        CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
            if (showSplash) {
                SplashScreen()
            } else {
                val user = currentUser
                if (user == null) {
                    AuthPortalScreen(
                        selectedTab = selectedPortalTab,
                        onSelectTab = { selectedPortalTab = it },
                        language = language,
                        onToggleLanguage = {
                            val next = if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
                            scope.launch { preferencesManager.setLanguage(next) }
                        },
                        onAuthSuccess = { tab ->
                            selectedPortalTab = tab
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(user.uid) {
                        AuthenticatedAimApp(
                            user = user,
                            initialPortalTab = selectedPortalTab,
                            preferencesManager = preferencesManager,
                            onSignOut = {
                                signOutUser(credentialManager, scope) {
                                    currentUser = null
                                    selectedPortalTab = AuthPortalTab.STUDENT
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAimApp(
    user: FirebaseUser,
    initialPortalTab: AuthPortalTab,
    preferencesManager: PreferencesManager,
    onSignOut: () -> Unit
) {
    val uid = user.uid
    val context = LocalContext.current
    val vm: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(
                    repository = AimRepository(db),
                    paymentRepository = PaymentRepository(),
                    storageRepository = StorageRepository(app),
                    preferencesManager = preferencesManager,
                    currentUserId = uid,
                    currentUserEmail = user.email ?: "",
                    currentUserName = user.displayName ?: "",
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }
    LaunchedEffect(uid) {
        AimFirebaseMessagingService.syncTokenAndSubscribeTopics(context, uid)
    }

    val language by vm.language.collectAsStateWithLifecycle()
    val darkMode by vm.darkMode.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val coursesState by vm.coursesState.collectAsStateWithLifecycle()
    val bundlesState by vm.bundlesState.collectAsStateWithLifecycle()
    val liveClassesState by vm.liveClassesState.collectAsStateWithLifecycle()
    val cartState by vm.cartState.collectAsStateWithLifecycle()
    val wishlistState by vm.wishlistState.collectAsStateWithLifecycle()
    val videoProgressState by vm.videoProgressState.collectAsStateWithLifecycle()
    val enrollmentsState by vm.enrollmentsState.collectAsStateWithLifecycle()
    val ordersState by vm.ordersState.collectAsStateWithLifecycle()
    val couponsState by vm.couponsState.collectAsStateWithLifecycle()
    val refundRequestsState by vm.refundRequestsState.collectAsStateWithLifecycle()
    val assignmentsState by vm.assignmentsState.collectAsStateWithLifecycle()
    val testsState by vm.testsState.collectAsStateWithLifecycle()
    val attemptsState by vm.testAttemptsState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val doubtsState by vm.doubtsState.collectAsStateWithLifecycle()
    val announcementsState by vm.announcementsState.collectAsStateWithLifecycle()
    val integrationConfigsState by vm.integrationConfigsState.collectAsStateWithLifecycle()
    val myTeacherRequestState by vm.myTeacherRequestState.collectAsStateWithLifecycle()
    val adminTeacherRequestsState by vm.adminTeacherRequestsState.collectAsStateWithLifecycle()
    val adminUsersState by vm.adminUsersState.collectAsStateWithLifecycle()
    val adminAuditLogsState by vm.adminAuditLogsState.collectAsStateWithLifecycle()
    val adminErrorLogsState by vm.adminErrorLogsState.collectAsStateWithLifecycle()
    val adminBackendHealth by vm.adminBackendHealth.collectAsStateWithLifecycle()
    val lessonsState by vm.selectedCourseLessons.collectAsStateWithLifecycle()
    val questionsState by vm.selectedTestQuestions.collectAsStateWithLifecycle()
    val selectedMySubmission by vm.selectedMySubmission.collectAsStateWithLifecycle()
    val selectedAssignmentSubmissions by vm.selectedAssignmentSubmissions.collectAsStateWithLifecycle()
    val lastTestAttempt by vm.lastTestAttempt.collectAsStateWithLifecycle()
    val razorpayState by vm.razorpayState.collectAsStateWithLifecycle()
    val appliedCoupon by vm.appliedCoupon.collectAsStateWithLifecycle()
    val liveResolution by vm.liveResolution.collectAsStateWithLifecycle()
    val emailVerifiedNow by vm.emailVerifiedNow.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    var bypassTeacherGateToStudent by remember(uid) { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    // Auto-seed starter academy catalog when Super Admin signs in to an empty database
    LaunchedEffect(role, coursesState) {
        if (role == UserRole.SUPER_ADMIN && coursesState is UiState.Success && (coursesState as UiState.Success).data.isEmpty()) {
            vm.seedStarterCurriculum()
        }
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    val needsRegistration = profileState is UiState.Success && loadedProfile == null && initialPortalTab != AuthPortalTab.TEACHER
    val needsTeacherVerification = initialPortalTab == AuthPortalTab.TEACHER &&
        !bypassTeacherGateToStudent &&
        role == UserRole.STUDENT

    if (profileState is UiState.Loading) {
        SplashScreen()
        return
    }

    if (needsTeacherVerification) {
        TeacherVerificationScreen(
            email = vm.currentUserEmail,
            existingRequest = (myTeacherRequestState as? UiState.Success)?.data,
            isBusy = isBusy,
            onSubmitRequest = vm::submitTeacherApplication,
            onContinueAsStudent = { bypassTeacherGateToStudent = true },
            onSignOut = onSignOut
        )
        return
    }

    if (needsRegistration) {
        StudentRegistrationOnboardingScreen(
            defaultName = vm.currentUserName,
            email = vm.currentUserEmail,
            isBusy = isBusy,
            language = language,
            onSave = vm::saveStudentProfile
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val strings = LocalAppStrings.current

    val startRoute: AimRoute = remember(initialPortalTab, role) {
        when {
            initialPortalTab == AuthPortalTab.SUPER_ADMIN && role == UserRole.SUPER_ADMIN -> AimRoute.SuperAdminDashboard
            initialPortalTab == AuthPortalTab.TEACHER && (role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN) -> AimRoute.TeacherDashboard
            else -> AimRoute.Home
        }
    }

    val topLevelRoutes = remember {
        listOf(AimRoute.Home, AimRoute.Batches, AimRoute.LiveClasses, AimRoute.Tests, AimRoute.Profile)
    }
    val showBottomBar = topLevelRoutes.any { route -> currentDest?.hasRoute(route::class) == true }

    val cartItems = (cartState as? UiState.Success)?.data ?: emptyList()
    val wishlistItems = (wishlistState as? UiState.Success)?.data ?: emptyList()
    val wishlistIds = remember(wishlistItems) { wishlistItems.map { it.courseId }.toSet() }
    val videoProgressList = (videoProgressState as? UiState.Success)?.data ?: emptyList()
    val enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
    val enrolledIds = remember(enrollments) { enrollments.map { it.courseId }.toSet() }
    val cartIds = remember(cartItems) { cartItems.map { it.courseId }.toSet() }
    val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
    val tests = (testsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val items = listOf(
                        Triple(AimRoute.Home, strings.home, Icons.Default.Home),
                        Triple(AimRoute.Batches, strings.batches, Icons.Default.MenuBook),
                        Triple(AimRoute.LiveClasses, strings.live, Icons.Default.LiveTv),
                        Triple(AimRoute.Tests, strings.tests, Icons.Default.Quiz),
                        Triple(AimRoute.Profile, strings.profile, Icons.Default.Person)
                    )
                    items.forEach { (route, label, icon) ->
                        val selected = currentDest?.hasRoute(route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(AimRoute.Home) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable<AimRoute.Home> {
                StudentHomeScreen(
                    profile = loadedProfile,
                    role = role,
                    language = language,
                    onToggleLanguage = {
                        vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN)
                    },
                    coursesState = coursesState,
                    bundlesState = bundlesState,
                    liveClassesState = liveClassesState,
                    enrollmentsState = enrollmentsState,
                    cartItems = cartItems,
                    wishlistIds = wishlistIds,
                    announcementsState = announcementsState,
                    onOpenCourseDetail = { cid ->
                        vm.loadCourseLessons(cid)
                        navController.navigate(AimRoute.CourseDetail(cid))
                    },
                    onEnrollFree = vm::enrollFreeCourse,
                    onAddToCart = vm::addToCart,
                    onAddBundleToCart = vm::addBundleToCart,
                    onToggleWishlist = vm::toggleWishlist,
                    onOpenCart = { navController.navigate(AimRoute.Cart) },
                    onOpenWishlist = { navController.navigate(AimRoute.Wishlist) },
                    onOpenAssignments = { navController.navigate(AimRoute.Assignments) },
                    onOpenNotifications = { navController.navigate(AimRoute.Notifications) },
                    onJoinLiveClass = { live ->
                        vm.joinLiveSession(live) { url, isLive ->
                            navController.navigate(
                                AimRoute.VideoPlayer(
                                    title = live.title,
                                    videoUrl = url,
                                    isLive = isLive
                                )
                            )
                        }
                    },
                    onOpenBatches = { navController.navigate(AimRoute.Batches) },
                    onOpenTests = { navController.navigate(AimRoute.Tests) },
                    onOpenRankings = { navController.navigate(AimRoute.Rankings) },
                    onOpenDoubts = { navController.navigate(AimRoute.Doubts) },
                    onOpenCertificates = { navController.navigate(AimRoute.Certificates) },
                    onOpenMyCourses = { navController.navigate(AimRoute.MyCourses) },
                    onOpenTeacherDashboard = { navController.navigate(AimRoute.TeacherDashboard) },
                    onOpenSuperAdminDashboard = { navController.navigate(AimRoute.SuperAdminDashboard) },
                    onSeedCatalog = vm::seedStarterCurriculum
                )
            }

            composable<AimRoute.Batches> {
                BatchesCatalogScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    coursesState = coursesState,
                    bundlesState = bundlesState,
                    enrollments = enrollments,
                    cartItems = cartItems,
                    wishlistIds = wishlistIds,
                    onOpenCourseDetail = { cid ->
                        vm.loadCourseLessons(cid)
                        navController.navigate(AimRoute.CourseDetail(cid))
                    },
                    onEnrollFree = vm::enrollFreeCourse,
                    onAddToCart = vm::addToCart,
                    onAddBundleToCart = vm::addBundleToCart,
                    onToggleWishlist = vm::toggleWishlist,
                    onOpenCart = { navController.navigate(AimRoute.Cart) }
                )
            }

            composable<AimRoute.LiveClasses> {
                LiveClassesScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    liveClassesState = liveClassesState,
                    liveResolution = liveResolution as? LiveSessionResolution.NeedsProviderSetup,
                    onDismissLiveResolution = vm::clearLiveResolution,
                    cartCount = cartItems.size,
                    onOpenCart = { navController.navigate(AimRoute.Cart) },
                    onJoinLiveClass = { live ->
                        vm.joinLiveSession(live) { url, isLive ->
                            navController.navigate(
                                AimRoute.VideoPlayer(
                                    title = live.title,
                                    videoUrl = url,
                                    isLive = isLive
                                )
                            )
                        }
                    }
                )
            }

            composable<AimRoute.Tests> {
                TestsHubScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    testsState = testsState,
                    attemptsState = attemptsState,
                    leaderboardState = leaderboardState,
                    currentUserId = uid,
                    initialTab = 0,
                    cartCount = cartItems.size,
                    onOpenCart = { navController.navigate(AimRoute.Cart) },
                    onStartTest = { testId ->
                        vm.loadTestQuestions(testId)
                        navController.navigate(AimRoute.TestRunner(testId))
                    }
                )
            }

            composable<AimRoute.Rankings> {
                TestsHubScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    testsState = testsState,
                    attemptsState = attemptsState,
                    leaderboardState = leaderboardState,
                    currentUserId = uid,
                    initialTab = 2,
                    cartCount = cartItems.size,
                    onOpenCart = { navController.navigate(AimRoute.Cart) },
                    onStartTest = { testId ->
                        vm.loadTestQuestions(testId)
                        navController.navigate(AimRoute.TestRunner(testId))
                    }
                )
            }

            composable<AimRoute.CourseDetail> { entry ->
                val args = entry.toRoute<AimRoute.CourseDetail>()
                LaunchedEffect(args.courseId) { vm.loadCourseLessons(args.courseId) }
                val course = courses.firstOrNull { it.id == args.courseId }
                val enrollment = enrollments.firstOrNull { it.courseId == args.courseId }
                val inCart = cartItems.any { it.courseId == args.courseId }
                CourseDetailScreen(
                    course = course,
                    lessonsState = lessonsState,
                    videoProgressList = videoProgressList,
                    enrollment = enrollment,
                    inCart = inCart,
                    isWishlisted = wishlistIds.contains(args.courseId),
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    onBack = { navController.popBackStack() },
                    onEnrollFree = vm::enrollFreeCourse,
                    onAddToCart = vm::addToCart,
                    onToggleWishlist = vm::toggleWishlist,
                    onOpenCart = { navController.navigate(AimRoute.Cart) },
                    onPlayLessonVideo = { lesson, total ->
                        vm.openLessonVideoWithSigning(lesson, total) { resolvedUrl, startPos ->
                            navController.navigate(
                                AimRoute.VideoPlayer(
                                    title = lesson.title,
                                    videoUrl = resolvedUrl,
                                    isLive = false,
                                    courseId = args.courseId,
                                    lessonId = lesson.id,
                                    totalLessons = total,
                                    startPositionSeconds = startPos
                                )
                            )
                        }
                    },
                    onOpenLessonPdf = { lesson ->
                        if (enrollment != null) {
                            vm.markLessonCompleted(args.courseId, lesson.id, (lessonsState as? UiState.Success)?.data?.size ?: 1)
                        }
                        navController.navigate(AimRoute.PdfViewer(lesson.title, lesson.pdfUrl))
                    },
                    onAskDoubt = { navController.navigate(AimRoute.Doubts) }
                )
            }

            composable<AimRoute.VideoPlayer> { entry ->
                val args = entry.toRoute<AimRoute.VideoPlayer>()
                VideoPlayerScreen(
                    title = args.title,
                    videoUrl = args.videoUrl,
                    isLive = args.isLive,
                    courseId = args.courseId,
                    lessonId = args.lessonId,
                    totalLessons = args.totalLessons,
                    startPositionSeconds = args.startPositionSeconds,
                    onSaveVideoProgress = { pos, dur, done ->
                        vm.saveVideoCheckpoint(args.courseId, args.lessonId, pos, dur, done)
                    },
                    onBack = { navController.popBackStack() },
                    onMarkCompleted = {
                        vm.markLessonCompleted(args.courseId, args.lessonId, args.totalLessons)
                    }
                )
            }

            composable<AimRoute.PdfViewer> { entry ->
                val args = entry.toRoute<AimRoute.PdfViewer>()
                PdfReaderScreen(
                    title = args.title,
                    pdfUrl = args.pdfUrl,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<AimRoute.TestRunner> { entry ->
                val args = entry.toRoute<AimRoute.TestRunner>()
                LaunchedEffect(args.testId) { vm.loadTestQuestions(args.testId) }
                val test = tests.firstOrNull { it.id == args.testId }
                TestRunnerScreen(
                    test = test,
                    questionsState = questionsState,
                    lastResult = lastTestAttempt,
                    isBusy = isBusy,
                    onBack = { navController.popBackStack() },
                    onSubmitTest = vm::submitTest
                )
            }

            composable<AimRoute.Cart> {
                CartAndCheckoutScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    cartState = cartState,
                    appliedCoupon = appliedCoupon,
                    razorpayState = razorpayState,
                    isBusy = isBusy,
                    onBack = { navController.popBackStack() },
                    onRemoveFromCart = vm::removeFromCart,
                    onApplyCoupon = vm::applyCouponCode,
                    onClearCoupon = vm::clearCoupon,
                    onInitiateCheckout = vm::initiateRazorpayCheckout,
                    onVerifyPayment = vm::verifyRazorpayPayment,
                    onDismissRazorpayDialog = vm::clearRazorpayDialog
                )
            }

            composable<AimRoute.Wishlist> {
                WishlistScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    wishlistState = wishlistState,
                    courses = courses,
                    enrolledIds = enrolledIds,
                    cartIds = cartIds,
                    onBack = { navController.popBackStack() },
                    onOpenCourseDetail = { cid ->
                        vm.loadCourseLessons(cid)
                        navController.navigate(AimRoute.CourseDetail(cid))
                    },
                    onToggleWishlist = vm::toggleWishlist,
                    onEnrollFree = vm::enrollFreeCourse,
                    onAddToCart = vm::addToCart,
                    onOpenCart = { navController.navigate(AimRoute.Cart) }
                )
            }

            composable<AimRoute.Assignments> {
                AssignmentsScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    assignmentsState = assignmentsState,
                    selectedSubmission = selectedMySubmission,
                    isBusy = isBusy,
                    onBack = { navController.popBackStack() },
                    onSelectAssignment = vm::loadAssignmentDetails,
                    onOpenAttachmentPdf = { title, url ->
                        navController.navigate(AimRoute.PdfViewer(title, url))
                    },
                    onSubmitAssignment = vm::submitAssignmentFile
                )
            }

            composable<AimRoute.MyCourses> {
                MyCoursesAndPurchasesScreen(
                    showPurchasesTabInitially = false,
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    enrollmentsState = enrollmentsState,
                    ordersState = ordersState,
                    refundRequestsState = refundRequestsState,
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { cid ->
                        vm.loadCourseLessons(cid)
                        navController.navigate(AimRoute.CourseDetail(cid))
                    },
                    onRequestRefund = vm::requestOrderRefund
                )
            }

            composable<AimRoute.Purchases> {
                MyCoursesAndPurchasesScreen(
                    showPurchasesTabInitially = true,
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    enrollmentsState = enrollmentsState,
                    ordersState = ordersState,
                    refundRequestsState = refundRequestsState,
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { cid ->
                        vm.loadCourseLessons(cid)
                        navController.navigate(AimRoute.CourseDetail(cid))
                    },
                    onRequestRefund = vm::requestOrderRefund
                )
            }

            composable<AimRoute.Doubts> {
                DoubtsSupportScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    doubtsState = doubtsState,
                    courses = courses,
                    isBusy = isBusy,
                    onBack = { navController.popBackStack() },
                    onSubmitDoubt = vm::submitDoubt
                )
            }

            composable<AimRoute.Certificates> {
                CertificatesScreen(
                    studentName = loadedProfile?.name?.ifBlank { vm.currentUserName } ?: vm.currentUserName.ifBlank { "Student" },
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    enrollmentsState = enrollmentsState,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<AimRoute.Notifications> {
                NotificationsScreen(
                    language = language,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    announcementsState = announcementsState,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<AimRoute.Profile> {
                ProfileAndSettingsScreen(
                    profile = loadedProfile,
                    role = role,
                    email = vm.currentUserEmail,
                    emailVerified = emailVerifiedNow,
                    notificationsGranted = notificationsGranted,
                    language = language,
                    darkMode = darkMode,
                    onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                    onToggleDarkMode = vm::setDarkMode,
                    onRequestNotificationsPermission = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onSendEmailVerification = vm::sendEmailVerification,
                    onRefreshEmailVerification = vm::refreshEmailVerification,
                    onRequestPasswordReset = vm::requestPasswordReset,
                    onLinkPassword = vm::linkAccountPassword,
                    onOpenMyCourses = { navController.navigate(AimRoute.MyCourses) },
                    onOpenPurchases = { navController.navigate(AimRoute.Purchases) },
                    onOpenWishlist = { navController.navigate(AimRoute.Wishlist) },
                    onOpenAssignments = { navController.navigate(AimRoute.Assignments) },
                    onOpenDoubts = { navController.navigate(AimRoute.Doubts) },
                    onOpenCertificates = { navController.navigate(AimRoute.Certificates) },
                    onOpenNotifications = { navController.navigate(AimRoute.Notifications) },
                    onOpenSettings = { navController.navigate(AimRoute.Settings) },
                    onOpenTeacherDashboard = { navController.navigate(AimRoute.TeacherDashboard) },
                    onOpenSuperAdminDashboard = { navController.navigate(AimRoute.SuperAdminDashboard) },
                    onSignOut = onSignOut
                )
            }

            composable<AimRoute.Settings> {
                if (role == UserRole.SUPER_ADMIN) {
                    AdminSettingsScreen(
                        language = language,
                        onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                        configsState = integrationConfigsState,
                        backendHealth = adminBackendHealth,
                        isBusy = isBusy,
                        onBack = { navController.popBackStack() },
                        onRefreshBackendHealth = vm::refreshAdminBackendHealth,
                        onUpdateConfig = vm::updateIntegrationConfig
                    )
                } else {
                    AccountSettingsScreen(
                        language = language,
                        darkMode = darkMode,
                        notificationsGranted = notificationsGranted,
                        onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                        onToggleDarkMode = vm::setDarkMode,
                        onRequestNotificationsPermission = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable<AimRoute.TeacherDashboard> {
                if (role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN) {
                    TeacherDashboardScreen(
                        language = language,
                        onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                        coursesState = coursesState,
                        assignmentsState = assignmentsState,
                        selectedAssignmentSubmissions = selectedAssignmentSubmissions,
                        doubtsState = doubtsState,
                        isBusy = isBusy,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(AimRoute.Home) { popUpTo(0) }
                            }
                        },
                        onCreateCourse = vm::createCourse,
                        onCreateBundle = vm::createBundle,
                        onAddLesson = vm::addLesson,
                        onUploadMaterialToStorage = vm::uploadMaterialToStorage,
                        onRequestVideoUploadUrl = vm::requestVideoUploadUrl,
                        onScheduleLiveClass = vm::scheduleLiveClass,
                        onCreateTest = vm::createMcqTest,
                        onCreateAssignment = vm::createAssignment,
                        onSelectAssignmentForGrading = vm::loadAssignmentDetails,
                        onGradeSubmission = vm::gradeSubmission,
                        onResolveDoubt = vm::resolveDoubt,
                        onPublishAnnouncement = vm::publishAnnouncement
                    )
                } else {
                    LaunchedEffect(Unit) { navController.navigate(AimRoute.Home) { popUpTo(0) } }
                }
            }

            composable<AimRoute.SuperAdminDashboard> {
                if (role == UserRole.SUPER_ADMIN) {
                    SuperAdminDashboardScreen(
                        language = language,
                        onToggleLanguage = { vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN) },
                        usersState = adminUsersState,
                        teacherRequestsState = adminTeacherRequestsState,
                        coursesState = coursesState,
                        ordersState = ordersState,
                        couponsState = couponsState,
                        refundRequestsState = refundRequestsState,
                        integrationConfigsState = integrationConfigsState,
                        auditLogsState = adminAuditLogsState,
                        errorLogsState = adminErrorLogsState,
                        backendHealth = adminBackendHealth,
                        isBusy = isBusy,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(AimRoute.Home) { popUpTo(0) }
                            }
                        },
                        onApproveTeacher = vm::approveTeacher,
                        onRejectTeacher = vm::rejectTeacher,
                        onChangeUserRole = vm::changeUserRole,
                        onSaveCoupon = vm::saveCoupon,
                        onProcessRefund = vm::processRefundAsAdmin,
                        onUpdateIntegrationConfig = vm::updateIntegrationConfig,
                        onRefreshBackendHealth = vm::refreshAdminBackendHealth,
                        onSeedCurriculum = vm::seedStarterCurriculum,
                        onOpenTeacherStudio = { navController.navigate(AimRoute.TeacherDashboard) }
                    )
                } else {
                    LaunchedEffect(Unit) { navController.navigate(AimRoute.Home) { popUpTo(0) } }
                }
            }
        }
    }
}

package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.PreferencesManager
import com.example.core.UiState
import com.example.core.asUiState
import com.example.data.*
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: AimRepository,
    private val paymentRepository: PaymentRepository,
    private val storageRepository: StorageRepository,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isSuperAdminBootstrap: Boolean =
        isEmailVerified && currentUserEmail.equals("niteshkushwah0912@gmail.com", ignoreCase = true)

    val language: StateFlow<AppLanguage> = preferencesManager.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val darkMode: StateFlow<Boolean> = preferencesManager.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("MainVM", "Failed to load user profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val currentRole: StateFlow<UserRole> = profileState
        .map { state ->
            val roleFromDoc = (state as? UiState.Success)?.data?.parsedRole
            when {
                isSuperAdminBootstrap -> UserRole.SUPER_ADMIN
                roleFromDoc != null -> roleFromDoc
                else -> UserRole.STUDENT
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), if (isSuperAdminBootstrap) UserRole.SUPER_ADMIN else UserRole.STUDENT)

    val coursesState: StateFlow<UiState<List<Course>>> = repository.observePublishedCourses()
        .asUiState("MainVM", "Failed to load courses")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val bundlesState: StateFlow<UiState<List<CourseBundle>>> = repository.observeBundles()
        .asUiState("MainVM", "Failed to load bundles")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val liveClassesState: StateFlow<UiState<List<LiveClass>>> = repository.observeLiveClasses()
        .asUiState("MainVM", "Failed to load live classes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cartState: StateFlow<UiState<List<CartItem>>> = repository.observeCart(currentUserId)
        .asUiState("MainVM", "Failed to load cart")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val wishlistState: StateFlow<UiState<List<WishlistItem>>> = repository.observeWishlist(currentUserId)
        .asUiState("MainVM", "Failed to load wishlist")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val videoProgressState: StateFlow<UiState<List<VideoProgress>>> = repository.observeVideoProgress(currentUserId)
        .asUiState("MainVM", "Failed to load video progress")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val enrollmentsState: StateFlow<UiState<List<Enrollment>>> = repository.observeEnrollments(currentUserId)
        .asUiState("MainVM", "Failed to load enrollments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ordersState: StateFlow<UiState<List<PurchaseOrder>>> = currentRole
        .flatMapLatest { role ->
            repository.observeOrders(currentUserId, isAdmin = role == UserRole.SUPER_ADMIN)
                .asUiState("MainVM", "Failed to load purchase orders")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val couponsState: StateFlow<UiState<List<CouponCode>>> = currentRole
        .flatMapLatest { role ->
            repository.observeCoupons(isAdmin = role == UserRole.SUPER_ADMIN)
                .asUiState("MainVM", "Failed to load coupons")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val refundRequestsState: StateFlow<UiState<List<RefundRequest>>> = currentRole
        .flatMapLatest { role ->
            repository.observeRefundRequests(currentUserId, isAdmin = role == UserRole.SUPER_ADMIN)
                .asUiState("MainVM", "Failed to load refund requests")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val assignmentsState: StateFlow<UiState<List<Assignment>>> = repository.observeAssignments()
        .asUiState("MainVM", "Failed to load assignments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val testsState: StateFlow<UiState<List<OnlineTest>>> = repository.observeTests()
        .asUiState("MainVM", "Failed to load online tests")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val testAttemptsState: StateFlow<UiState<List<TestAttempt>>> = repository.observeMyTestAttempts(currentUserId)
        .asUiState("MainVM", "Failed to load test attempts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<StudentRanking>>> = repository.observeLeaderboard()
        .asUiState("MainVM", "Failed to load student rankings")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val doubtsState: StateFlow<UiState<List<DoubtTicket>>> = currentRole
        .flatMapLatest { role ->
            val isStaff = role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN
            repository.observeDoubts(currentUserId, isStaff = isStaff)
                .asUiState("MainVM", "Failed to load doubts")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcementsState: StateFlow<UiState<List<Announcement>>> = repository.observeAnnouncements()
        .asUiState("MainVM", "Failed to load announcements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val integrationConfigsState: StateFlow<UiState<List<IntegrationConfig>>> = repository.observeIntegrationConfigs()
        .asUiState("MainVM", "Failed to load integration settings")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myTeacherRequestState: StateFlow<UiState<TeacherRequest?>> = repository.observeMyTeacherRequest(currentUserId)
        .asUiState("MainVM", "Failed to load teacher request status")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    // Strictly Admin-only streams gated behind SUPER_ADMIN role
    val adminTeacherRequestsState: StateFlow<UiState<List<TeacherRequest>>> = currentRole
        .flatMapLatest { role ->
            if (role == UserRole.SUPER_ADMIN) {
                repository.observeAllTeacherRequests().asUiState("MainVM", "Failed to load teacher requests")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = currentRole
        .flatMapLatest { role ->
            if (role == UserRole.SUPER_ADMIN) {
                repository.observeAllUsersForAdmin().asUiState("MainVM", "Failed to load users")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminAuditLogsState: StateFlow<UiState<List<AuditLog>>> = currentRole
        .flatMapLatest { role ->
            if (role == UserRole.SUPER_ADMIN) {
                repository.observeAuditLogsForAdmin().asUiState("MainVM", "Failed to load audit logs")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val adminErrorLogsState: StateFlow<UiState<List<ErrorLog>>> = currentRole
        .flatMapLatest { role ->
            if (role == UserRole.SUPER_ADMIN) {
                repository.observeErrorLogsForAdmin().asUiState("MainVM", "Failed to load error logs")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _adminBackendHealth = MutableStateFlow<AdminBackendHealthResponse?>(null)
    val adminBackendHealth: StateFlow<AdminBackendHealthResponse?> = _adminBackendHealth.asStateFlow()

    private val _selectedCourseLessons = MutableStateFlow<UiState<List<CourseLesson>>>(UiState.Loading)
    val selectedCourseLessons: StateFlow<UiState<List<CourseLesson>>> = _selectedCourseLessons.asStateFlow()

    private val _selectedTestQuestions = MutableStateFlow<UiState<List<TestQuestion>>>(UiState.Loading)
    val selectedTestQuestions: StateFlow<UiState<List<TestQuestion>>> = _selectedTestQuestions.asStateFlow()

    private val _selectedMySubmission = MutableStateFlow<AssignmentSubmission?>(null)
    val selectedMySubmission: StateFlow<AssignmentSubmission?> = _selectedMySubmission.asStateFlow()

    private val _selectedAssignmentSubmissions = MutableStateFlow<UiState<List<AssignmentSubmission>>>(UiState.Success(emptyList()))
    val selectedAssignmentSubmissions: StateFlow<UiState<List<AssignmentSubmission>>> = _selectedAssignmentSubmissions.asStateFlow()

    private val _lastTestAttempt = MutableStateFlow<TestAttempt?>(null)
    val lastTestAttempt: StateFlow<TestAttempt?> = _lastTestAttempt.asStateFlow()

    private val _razorpayState = MutableStateFlow<RazorpayInitResult?>(null)
    val razorpayState: StateFlow<RazorpayInitResult?> = _razorpayState.asStateFlow()

    private val _appliedCoupon = MutableStateFlow<CouponCode?>(null)
    val appliedCoupon: StateFlow<CouponCode?> = _appliedCoupon.asStateFlow()

    private val _liveResolution = MutableStateFlow<LiveSessionResolution?>(null)
    val liveResolution: StateFlow<LiveSessionResolution?> = _liveResolution.asStateFlow()

    private val _uploadedMaterialState = MutableStateFlow<StorageUploadResult?>(null)
    val uploadedMaterialState: StateFlow<StorageUploadResult?> = _uploadedMaterialState.asStateFlow()

    private val _emailVerifiedNow = MutableStateFlow(isEmailVerified)
    val emailVerifiedNow: StateFlow<Boolean> = _emailVerifiedNow.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var lessonJob: kotlinx.coroutines.Job? = null
    private var testQuestionJob: kotlinx.coroutines.Job? = null
    private var mySubmissionJob: kotlinx.coroutines.Job? = null
    private var staffSubmissionsJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            currentRole.collect { r ->
                if ((r == UserRole.TEACHER || r == UserRole.SUPER_ADMIN) && paymentRepository.isBackendConfigured()) {
                    val token = fetchFirebaseIdToken()
                    if (token.isNotBlank()) {
                        paymentRepository.syncRoleClaims(token)
                    }
                }
            }
        }
    }

    private suspend fun fetchFirebaseIdToken(): String = try {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token ?: ""
    } catch (_: Exception) {
        ""
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearRazorpayDialog() {
        _razorpayState.value = null
    }

    fun clearLiveResolution() {
        _liveResolution.value = null
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferencesManager.setLanguage(lang)
            repository.updatePreferredLanguage(lang.code)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setDarkMode(enabled)
        }
    }

    fun loadCourseLessons(courseId: String) {
        lessonJob?.cancel()
        _selectedCourseLessons.value = UiState.Loading
        lessonJob = viewModelScope.launch {
            repository.observeCourseLessons(courseId)
                .asUiState("MainVM", "Failed to load lessons")
                .collect { _selectedCourseLessons.value = it }
        }
    }

    fun loadTestQuestions(testId: String) {
        testQuestionJob?.cancel()
        _lastTestAttempt.value = null
        _selectedTestQuestions.value = UiState.Loading
        testQuestionJob = viewModelScope.launch {
            repository.observeTestQuestions(testId)
                .asUiState("MainVM", "Failed to load questions")
                .collect { _selectedTestQuestions.value = it }
        }
    }

    fun loadAssignmentDetails(assignmentId: String) {
        mySubmissionJob?.cancel()
        mySubmissionJob = viewModelScope.launch {
            repository.observeMySubmission(assignmentId, currentUserId).collect {
                _selectedMySubmission.value = it
            }
        }
        val role = currentRole.value
        if (role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN) {
            staffSubmissionsJob?.cancel()
            _selectedAssignmentSubmissions.value = UiState.Loading
            staffSubmissionsJob = viewModelScope.launch {
                repository.observeSubmissionsForAssignment(assignmentId)
                    .asUiState("MainVM", "Failed to load assignment submissions")
                    .collect { _selectedAssignmentSubmissions.value = it }
            }
        }
    }

    // ---- PROFILE, EMAIL VERIFICATION & PASSWORD RESET ----

    fun saveStudentProfile(name: String, phone: String?, targetExam: String, languageCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createOrUpdateStudentProfile(
                name = name,
                email = currentUserEmail,
                phone = phone,
                targetExam = targetExam,
                preferredLanguage = languageCode,
                isSuperAdminEmail = isSuperAdminBootstrap
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Profile saved!" else res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile"
        }
    }

    fun sendEmailVerification() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = sendVerificationEmail()
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Verification email sent via Firebase Auth."
            else res.exceptionOrNull()?.localizedMessage ?: "Unable to send verification email"
        }
    }

    fun refreshEmailVerification() {
        viewModelScope.launch {
            val res = reloadUserVerification()
            if (res.isSuccess) {
                val verified = res.getOrDefault(false)
                _emailVerifiedNow.value = verified
                _toastMessage.value = if (verified) "Email verified!" else "Email still pending verification."
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Unable to refresh auth status"
            }
        }
    }

    fun requestPasswordReset(email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = sendPasswordReset(email)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Password reset link dispatched (if an Email/Password account exists)."
            else res.exceptionOrNull()?.localizedMessage ?: "Password reset failed"
        }
    }

    fun linkAccountPassword(newPassword: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = linkEmailPasswordCredential(newPassword)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Password linked to your Firebase Auth account!" },
                onFailure = { err ->
                    val raw = err.localizedMessage ?: "Could not link password."
                    if (raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) || raw.contains("not allowed", ignoreCase = true)) {
                        "Enable Email/Password sign-in provider in Firebase Console -> Authentication -> Sign-in method."
                    } else raw
                }
            )
        }
    }

    // ---- TEACHER VERIFICATION & ADMIN ROLES ----

    fun submitTeacherApplication(subject: String, qualification: String, experienceYears: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitTeacherRequest(
                name = currentUserName.ifBlank { "Educator" },
                email = currentUserEmail,
                subject = subject,
                qualification = qualification,
                experienceYears = experienceYears
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Teacher verification request submitted to Super Admin."
            else res.exceptionOrNull()?.localizedMessage ?: "Unable to submit request"
        }
    }

    fun approveTeacher(request: TeacherRequest) {
        viewModelScope.launch {
            val res = repository.approveTeacherRequest(request)
            if (res.isSuccess) {
                repository.appendAuditLog("super_admin", "APPROVE_TEACHER", "teachers/${request.userId}", "Approved ${request.name}")
            }
            _toastMessage.value = if (res.isSuccess) "${request.name} approved as Teacher"
            else res.exceptionOrNull()?.localizedMessage ?: "Approval failed"
        }
    }

    fun rejectTeacher(request: TeacherRequest) {
        viewModelScope.launch {
            val res = repository.rejectTeacherRequest(request)
            _toastMessage.value = if (res.isSuccess) "Request rejected" else res.exceptionOrNull()?.localizedMessage ?: "Action failed"
        }
    }

    fun changeUserRole(user: UserProfile, role: UserRole) {
        viewModelScope.launch {
            val res = repository.grantRoleToUser(user, role)
            if (res.isSuccess) {
                repository.appendAuditLog("super_admin", "CHANGE_ROLE", "users/${user.userId}", "Set role to ${role.wireValue}")
            }
            _toastMessage.value = if (res.isSuccess) "${user.name} role updated to ${role.labelEn}"
            else res.exceptionOrNull()?.localizedMessage ?: "Role update failed"
        }
    }

    // ---- CART, WISHLIST, BUNDLES, COUPONS & RAZORPAY ----

    fun toggleWishlist(course: Course) {
        viewModelScope.launch {
            val currentList = (wishlistState.value as? UiState.Success)?.data ?: emptyList()
            val exists = currentList.any { it.courseId == course.id }
            val res = repository.toggleWishlist(course, exists)
            _toastMessage.value = res.fold(
                onSuccess = { added -> if (added) "${course.title} saved to Wishlist" else "Removed from Wishlist" },
                onFailure = { it.localizedMessage ?: "Wishlist update failed" }
            )
        }
    }

    fun addToCart(course: Course) {
        viewModelScope.launch {
            val res = repository.addToCart(course)
            _toastMessage.value = if (res.isSuccess) "${course.title} added to cart"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not add to cart"
        }
    }

    fun addBundleToCart(bundle: CourseBundle) {
        viewModelScope.launch {
            val courses = (coursesState.value as? UiState.Success)?.data ?: emptyList()
            var addedCount = 0
            bundle.courseIds.forEach { cid ->
                val c = courses.firstOrNull { it.id == cid }
                if (c != null && repository.addToCart(c).isSuccess) addedCount++
            }
            _toastMessage.value = if (addedCount > 0) "Added $addedCount bundle courses to cart!"
            else "Courses in this bundle could not be found in catalog."
        }
    }

    fun removeFromCart(courseId: String) {
        viewModelScope.launch {
            repository.removeFromCart(courseId)
        }
    }

    fun applyCouponCode(rawCode: String, subtotalInr: Long) {
        val clean = rawCode.trim().uppercase()
        if (clean.isBlank()) {
            _appliedCoupon.value = null
            return
        }
        val coupons = (couponsState.value as? UiState.Success)?.data ?: emptyList()
        val found = coupons.firstOrNull { it.code.equals(clean, ignoreCase = true) && it.active }
        if (found == null) {
            _toastMessage.value = "Coupon '$clean' not found or inactive."
            return
        }
        if (subtotalInr < found.minOrderInr) {
            _toastMessage.value = "Minimum cart value ₹${found.minOrderInr} required for ${found.code}."
            return
        }
        _appliedCoupon.value = found
        _toastMessage.value = "Coupon ${found.code} (${found.discountPercent}% off) applied!"
    }

    fun clearCoupon() {
        _appliedCoupon.value = null
    }

    fun enrollFreeCourse(course: Course) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.enrollFreeCourse(course)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Enrolled in ${course.title}!"
            else res.exceptionOrNull()?.localizedMessage ?: "Enrollment failed"
        }
    }

    fun initiateRazorpayCheckout(cartItems: List<CartItem>, payableInr: Long) {
        if (cartItems.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val receipt = "aim_${UUID.randomUUID().toString().take(8)}"
            val idToken = fetchFirebaseIdToken()
            val coupon = _appliedCoupon.value?.code
            val result = paymentRepository.initiateOrder(
                firebaseIdToken = idToken,
                userId = currentUserId,
                courseIds = cartItems.map { it.courseId },
                amountInr = payableInr,
                couponCode = coupon,
                receipt = receipt
            )
            if (result is RazorpayInitResult.Failure) {
                repository.appendErrorLog("RazorpayCheckout", result.message)
            }
            _isBusy.value = false
            _razorpayState.value = result
        }
    }

    fun verifyRazorpayPayment(
        internalOrderId: String,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String,
        courseIds: List<String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = paymentRepository.verifyOrderPayment(
                firebaseIdToken = fetchFirebaseIdToken(),
                request = RazorpayVerifyRequest(
                    userId = currentUserId,
                    internalOrderId = internalOrderId,
                    razorpayOrderId = razorpayOrderId,
                    razorpayPaymentId = razorpayPaymentId,
                    razorpaySignature = razorpaySignature,
                    courseIds = courseIds
                )
            )
            _isBusy.value = false
            if (res.isSuccess) {
                _razorpayState.value = null
                _appliedCoupon.value = null
                _toastMessage.value = "Payment verified & courses unlocked!"
            } else {
                val msg = res.exceptionOrNull()?.localizedMessage ?: "Signature verification failed"
                repository.appendErrorLog("RazorpayVerify", msg)
                _toastMessage.value = msg
            }
        }
    }

    fun requestOrderRefund(order: PurchaseOrder, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitRefundRequest(order, reason)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Refund request submitted for Super Admin review."
            else res.exceptionOrNull()?.localizedMessage ?: "Could not submit refund request"
        }
    }

    fun processRefundAsAdmin(refund: RefundRequest, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            if (!approve) {
                val res = repository.updateRefundStatus(refund.id, "REJECTED")
                _isBusy.value = false
                _toastMessage.value = if (res.isSuccess) "Refund request rejected." else "Update failed"
                return@launch
            }
            val apiRes = paymentRepository.executeRefund(
                firebaseIdToken = fetchFirebaseIdToken(),
                refundRequestId = refund.id,
                orderId = refund.orderId,
                reason = refund.reason
            )
            _isBusy.value = false
            _toastMessage.value = apiRes.fold(
                onSuccess = { "Razorpay refund processed (${it.refundId})" },
                onFailure = { err ->
                    viewModelScope.launch { repository.appendErrorLog("AdminRefund", err.localizedMessage ?: "Refund API error") }
                    err.localizedMessage ?: "Backend refund failed (configure Razorpay backend keys)."
                }
            )
        }
    }

    // ---- VIDEO PROGRESS, LIVE TOKENS & ATTENDANCE ----

    fun saveVideoCheckpoint(courseId: String, lessonId: String, positionSeconds: Long, durationSeconds: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.saveVideoProgress(courseId, lessonId, positionSeconds, durationSeconds, completed)
        }
    }

    fun markLessonCompleted(courseId: String, lessonId: String, totalLessons: Int) {
        viewModelScope.launch {
            val res = repository.markLessonCompleted(courseId, lessonId, totalLessons)
            _toastMessage.value = if (res.isSuccess) "Lesson marked completed!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not update progress"
        }
    }

    fun joinLiveSession(live: LiveClass, onReady: (String, Boolean) -> Unit) {
        viewModelScope.launch {
            val name = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "Learner" }
            val isStaff = currentRole.value == UserRole.TEACHER || currentRole.value == UserRole.SUPER_ADMIN
            repository.recordLiveAttendance(live.id, name, if (isStaff) "host" else "audience")

            if (live.provider.equals("hls", ignoreCase = true) || live.provider.isBlank()) {
                val url = if (live.status == "ended" && live.recordingUrl.isNotBlank()) live.recordingUrl else live.streamUrl
                onReady(url, live.status == "live")
                return@launch
            }

            _isBusy.value = true
            val res = ProviderAdapterRegistry.resolveLiveSession(
                liveClass = live,
                backendRepository = paymentRepository,
                firebaseIdToken = fetchFirebaseIdToken()
            )
            _isBusy.value = false
            when (res) {
                is LiveSessionResolution.StreamReady -> {
                    onReady(res.streamUrl.ifBlank { live.streamUrl }, live.status == "live")
                }
                is LiveSessionResolution.NeedsProviderSetup -> {
                    repository.appendErrorLog("LiveSession:${live.provider}", res.message)
                    _liveResolution.value = res
                }
            }
        }
    }

    fun openLessonVideoWithSigning(lesson: CourseLesson, totalLessons: Int, onReady: (String, Long) -> Unit) {
        viewModelScope.launch {
            val progressList = (videoProgressState.value as? UiState.Success)?.data ?: emptyList()
            val savedPos = progressList.firstOrNull { it.lessonId == lesson.id }?.positionSeconds ?: 0L

            if (lesson.videoProvider == "direct" || lesson.providerPlaybackId.isBlank()) {
                onReady(lesson.videoUrl, savedPos)
                return@launch
            }
            _isBusy.value = true
            val res = ProviderAdapterRegistry.resolveLessonVideo(lesson, paymentRepository, fetchFirebaseIdToken())
            _isBusy.value = false
            when (res) {
                is VideoPlaybackResolution.Ready -> onReady(res.playbackUrl, savedPos)
                is VideoPlaybackResolution.NeedsProviderSetup -> {
                    repository.appendErrorLog("VideoSigning:${lesson.videoProvider}", res.message)
                    _toastMessage.value = "${res.providerName}: ${res.message}"
                }
            }
        }
    }

    // ---- ASSIGNMENTS & STORAGE UPLOAD ----

    fun uploadMaterialToStorage(courseId: String, uri: Uri, onUploaded: (StorageUploadResult.Success) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = storageRepository.uploadStudyMaterial(courseId.ifBlank { "general" }, uri)
            _isBusy.value = false
            _uploadedMaterialState.value = res
            when (res) {
                is StorageUploadResult.Success -> {
                    _toastMessage.value = "Uploaded ${res.fileName} to Firebase Storage!"
                    onUploaded(res)
                }
                is StorageUploadResult.Failure -> {
                    repository.appendErrorLog("StorageUpload", res.message)
                    _toastMessage.value = res.message
                }
            }
        }
    }

    fun submitAssignmentFile(assignmentId: String, uri: Uri?, manualUrl: String, notes: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val fileUrl = if (uri != null) {
                when (val upload = storageRepository.uploadAssignmentSubmission(assignmentId, currentUserId, uri)) {
                    is StorageUploadResult.Success -> upload.downloadUrl
                    is StorageUploadResult.Failure -> {
                        _isBusy.value = false
                        repository.appendErrorLog("AssignmentUpload", upload.message)
                        _toastMessage.value = upload.message
                        return@launch
                    }
                }
            } else {
                manualUrl.trim()
            }
            if (fileUrl.isBlank()) {
                _isBusy.value = false
                _toastMessage.value = "Select a PDF/image file or provide a document link."
                return@launch
            }
            val studentName = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "Student" }
            val res = repository.submitAssignment(assignmentId, studentName, fileUrl, notes)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Assignment submitted for faculty grading!"
            else res.exceptionOrNull()?.localizedMessage ?: "Submission failed"
        }
    }

    fun createAssignment(courseId: String, courseTitle: String, title: String, instructions: String, attachmentUrl: String, dueDateLabel: String, maxMarks: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createAssignment(courseId, courseTitle, title, instructions, attachmentUrl, dueDateLabel, maxMarks)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Assignment published!"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to publish assignment"
        }
    }

    fun gradeSubmission(assignmentId: String, studentUid: String, score: Long, feedback: String) {
        viewModelScope.launch {
            val res = repository.gradeSubmission(assignmentId, studentUid, score, feedback)
            _toastMessage.value = if (res.isSuccess) "Submission graded ($score marks)!"
            else res.exceptionOrNull()?.localizedMessage ?: "Grading failed"
        }
    }

    // ---- TESTS, DOUBTS, TEACHER & ADMIN OPERATIONS ----

    fun submitTest(test: OnlineTest, questions: List<TestQuestion>, selected: Map<String, Int>, elapsedSeconds: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (profileState.value as? UiState.Success)?.data
            val name = profile?.name?.ifBlank { currentUserName } ?: currentUserName.ifBlank { "Student" }
            val exam = profile?.targetExam ?: "JEE"
            val res = repository.submitTestAttempt(name, exam, test, questions, selected, elapsedSeconds)
            _isBusy.value = false
            if (res.isSuccess) {
                _lastTestAttempt.value = res.getOrNull()
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Test submission failed"
            }
        }
    }

    fun submitDoubt(courseId: String, courseTitle: String, subject: String, question: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val name = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "Student" }
            val res = repository.submitDoubt(name, courseId, courseTitle, subject, question)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Doubt submitted! Faculty will reply shortly."
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to post doubt"
        }
    }

    fun resolveDoubt(doubtId: String, replyText: String) {
        viewModelScope.launch {
            val name = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "Educator" }
            val res = repository.resolveDoubt(doubtId, replyText, name)
            _toastMessage.value = if (res.isSuccess) "Doubt resolved & sent to student"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to reply"
        }
    }

    fun createCourse(
        title: String,
        titleHi: String,
        subtitle: String,
        category: String,
        batchName: String,
        priceInr: Long,
        originalPriceInr: Long,
        language: String,
        durationLabel: String,
        description: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val teacherName = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "AIM Faculty" }
            val res = repository.createCourse(
                title, titleHi, subtitle, category, batchName, teacherName,
                priceInr, originalPriceInr, language, durationLabel, description
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Course published to catalog!"
            else res.exceptionOrNull()?.localizedMessage ?: "Course creation failed"
        }
    }

    fun createBundle(title: String, subtitle: String, courses: List<Course>, priceInr: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createBundle(title, subtitle, courses, priceInr)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Course Bundle published!"
            else res.exceptionOrNull()?.localizedMessage ?: "Bundle creation failed"
        }
    }

    fun addLesson(
        courseId: String,
        chapterNumber: Long,
        chapterTitle: String,
        title: String,
        lessonType: String,
        videoUrl: String,
        pdfUrl: String,
        durationMinutes: Long,
        freePreview: Boolean,
        videoProvider: String = "direct",
        providerPlaybackId: String = "",
        storagePath: String = "",
        fileSizeBytes: Long = 0L
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addLessonToCourse(
                courseId = courseId,
                chapterNumber = chapterNumber,
                chapterTitle = chapterTitle,
                title = title,
                lessonType = lessonType,
                videoUrl = videoUrl,
                pdfUrl = pdfUrl,
                durationMinutes = durationMinutes,
                freePreview = freePreview,
                videoProvider = videoProvider,
                providerPlaybackId = providerPlaybackId,
                processingStatus = if (videoProvider == "direct") "ready" else "processing",
                storagePath = storagePath,
                fileSizeBytes = fileSizeBytes
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Lesson / material uploaded!"
            else res.exceptionOrNull()?.localizedMessage ?: "Upload failed"
        }
    }

    fun requestVideoUploadUrl(title: String, provider: String, onResult: (VideoUploadUrlResponse) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = paymentRepository.createVideoUploadUrl(fetchFirebaseIdToken(), title, provider)
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _toastMessage.value = "Generated ${provider.uppercase()} direct upload URL!"
                    onResult(it)
                },
                onFailure = {
                    repository.appendErrorLog("VideoUpload:$provider", it.localizedMessage ?: "Backend error")
                    _toastMessage.value = it.localizedMessage ?: "Configure ${provider.uppercase()} keys on backend."
                }
            )
        }
    }

    fun scheduleLiveClass(
        courseId: String,
        courseTitle: String,
        title: String,
        scheduledAtLabel: String,
        streamUrl: String,
        status: String,
        provider: String = "hls",
        channelName: String = "",
        recordingUrl: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val teacherName = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "AIM Faculty" }
            val res = repository.scheduleLiveClass(
                courseId = courseId,
                courseTitle = courseTitle,
                title = title,
                teacherName = teacherName,
                scheduledAtLabel = scheduledAtLabel,
                streamUrl = streamUrl,
                status = status,
                provider = provider,
                channelName = channelName,
                recordingUrl = recordingUrl
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Live class scheduled!"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to schedule live class"
        }
    }

    fun createMcqTest(
        courseId: String,
        title: String,
        category: String,
        testType: String,
        durationMinutes: Long,
        questions: List<TestQuestion>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createTestWithQuestions(courseId, title, category, testType, durationMinutes, questions)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "MCQ Test published!"
            else res.exceptionOrNull()?.localizedMessage ?: "Test creation failed"
        }
    }

    fun publishAnnouncement(
        title: String,
        message: String,
        audience: String,
        priority: String,
        sendPushNotification: Boolean = false
    ) {
        viewModelScope.launch {
            val authorName = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "AIM Admin" }
            val res = repository.publishAnnouncement(title, message, audience, priority, authorName)
            if (res.isSuccess && sendPushNotification) {
                val pushRes = paymentRepository.sendPushNotification(
                    firebaseIdToken = fetchFirebaseIdToken(),
                    topic = "aim_all",
                    title = title,
                    body = message
                )
                _toastMessage.value = if (pushRes.isSuccess) "Announcement posted + FCM Push dispatched!"
                else "Announcement saved in Firestore (FCM push skipped: ${pushRes.exceptionOrNull()?.localizedMessage ?: "backend not configured"})."
            } else {
                _toastMessage.value = if (res.isSuccess) "Announcement posted!"
                else res.exceptionOrNull()?.localizedMessage ?: "Failed to post announcement"
            }
        }
    }

    fun saveCoupon(code: String, discountPercent: Long, maxDiscountInr: Long, minOrderInr: Long, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertCoupon(code, discountPercent, maxDiscountInr, minOrderInr, active)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Coupon ${code.uppercase()} saved!"
            else res.exceptionOrNull()?.localizedMessage ?: "Coupon save failed"
        }
    }

    fun updateIntegrationConfig(providerId: String, providerName: String, enabled: Boolean, envMode: String, notes: String) {
        viewModelScope.launch {
            val res = repository.updateIntegrationConfig(providerId, providerName, enabled, envMode, notes)
            if (res.isSuccess) {
                repository.appendAuditLog("super_admin", "UPDATE_INTEGRATION", "integration_configs/$providerId", "$providerName enabled=$enabled mode=$envMode")
            }
            _toastMessage.value = if (res.isSuccess) "$providerName settings updated ($envMode)"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to update settings"
        }
    }

    fun refreshAdminBackendHealth() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = paymentRepository.getAdminBackendHealth(fetchFirebaseIdToken())
            _isBusy.value = false
            if (res.isSuccess) {
                _adminBackendHealth.value = res.getOrNull()
                _toastMessage.value = "Backend provider health refreshed."
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Backend server unreachable or unconfigured."
            }
        }
    }

    fun seedStarterCurriculum() {
        viewModelScope.launch {
            _isBusy.value = true
            val author = (profileState.value as? UiState.Success)?.data?.name ?: currentUserName.ifBlank { "AIM Academic Team" }
            val res = repository.seedStarterCurriculumIfEmpty(author)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Academy courses, bundles, coupons, assignments, live classes & mock tests ready!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not initialize catalog"
        }
    }
}

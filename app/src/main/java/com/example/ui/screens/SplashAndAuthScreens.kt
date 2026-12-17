package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.data.onGoogleSignInClicked
import com.example.model.TeacherRequest
import com.example.ui.components.LanguageTogglePill
import com.example.ui.theme.*
import kotlinx.coroutines.launch

enum class AuthPortalTab {
    STUDENT, TEACHER, SUPER_ADMIN
}

@Composable
fun SplashScreen() {
    val strings = LocalAppStrings.current
    var startAnim by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.86f,
        animationSpec = tween(550),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(550),
        label = "splash_alpha"
    )
    LaunchedEffect(Unit) { startAnim = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Navy950, Navy900, RoyalBlue600))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .scale(scale)
                .alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(104.dp),
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 12.dp,
                border = BorderStroke(2.dp, SkyAccent400.copy(alpha = 0.5f))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_aim_logo_1797524893334),
                    contentDescription = strings.brandName,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = strings.brandName,
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.brandTagline,
                style = MaterialTheme.typography.bodyMedium,
                color = IceBlueContainer,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            CircularProgressIndicator(
                color = SkyAccent400,
                strokeWidth = 3.dp,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
fun AuthPortalScreen(
    selectedTab: AuthPortalTab,
    onSelectTab: (AuthPortalTab) -> Unit,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: (AuthPortalTab) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        // Branded Navy Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Navy950, Navy900, RoyalBlue600)))
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_aim_logo_1797524893334),
                            contentDescription = strings.brandName,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column {
                            Text(
                                text = strings.brandName,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "India's Learning & Digital Library",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyAccent400
                            )
                        }
                    }
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                }

                Text(
                    text = when (selectedTab) {
                        AuthPortalTab.STUDENT -> if (language == AppLanguage.HI) "छात्र पंजीकरण और लॉगिन" else "Student Registration & Login"
                        AuthPortalTab.TEACHER -> if (language == AppLanguage.HI) "शिक्षक लॉगिन पोर्टल" else "Dedicated Teacher Login"
                        AuthPortalTab.SUPER_ADMIN -> if (language == AppLanguage.HI) "सुपर एडमिन सुरक्षा पोर्टल" else "Super Admin Secure Access"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = PureWhite
                )
                Text(
                    text = when (selectedTab) {
                        AuthPortalTab.STUDENT -> if (language == AppLanguage.HI) "लाइव क्लास, नोट्स, DPP और मॉक टेस्ट से जुड़ें।" else "Access Live Classes, Recorded Batches, PDF Library, DPP & All-India Mock Tests."
                        AuthPortalTab.TEACHER -> if (language == AppLanguage.HI) "बैच बनाएं, लाइव पढ़ाएं, नोट्स और टेस्ट अपलोड करें।" else "Educator portal to publish batches, schedule live classes, upload notes & grade doubts."
                        AuthPortalTab.SUPER_ADMIN -> if (language == AppLanguage.HI) "रोल, पेमेंट, शिक्षक सत्यापन और पाठ्यक्रम प्रबंधित करें।" else "Role-protected control center for approvals, curriculum, analytics & orders."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceBlueContainer
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Portal Role Switcher (Student / Teacher Login / Super Admin)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == AuthPortalTab.STUDENT,
                    onClick = { onSelectTab(AuthPortalTab.STUDENT); errorMessage = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    modifier = Modifier.testTag("tab_student_login")
                ) {
                    Text(strings.studentPortal, maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == AuthPortalTab.TEACHER,
                    onClick = { onSelectTab(AuthPortalTab.TEACHER); errorMessage = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    modifier = Modifier.testTag("tab_teacher_login")
                ) {
                    Text(strings.teacherPortal, maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == AuthPortalTab.SUPER_ADMIN,
                    onClick = { onSelectTab(AuthPortalTab.SUPER_ADMIN); errorMessage = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    modifier = Modifier.testTag("tab_admin_login")
                ) {
                    Text(strings.superAdminPortal, maxLines = 1)
                }
            }

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val icon = when (selectedTab) {
                        AuthPortalTab.STUDENT -> Icons.Default.School
                        AuthPortalTab.TEACHER -> Icons.Default.CoPresent
                        AuthPortalTab.SUPER_ADMIN -> Icons.Default.AdminPanelSettings
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column {
                            Text(
                                text = when (selectedTab) {
                                    AuthPortalTab.STUDENT -> "Student Account"
                                    AuthPortalTab.TEACHER -> "Educator Account"
                                    AuthPortalTab.SUPER_ADMIN -> "Administrator Account"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Verified Google OAuth 2.0 via Credential Manager",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val bullets = when (selectedTab) {
                        AuthPortalTab.STUDENT -> listOf(
                            "Free & Paid Batches with Razorpay secure checkout",
                            "Chapter-wise HD Video Lectures, PDF Notes & DPPs",
                            "Live Online Classes, Mock Test Series & All-India Rank"
                        )
                        AuthPortalTab.TEACHER -> listOf(
                            "Separate verified Teacher Login & Educator Studio",
                            "Create courses, schedule live classes & upload PDFs/videos",
                            "Build MCQ tests and resolve student doubts"
                        )
                        AuthPortalTab.SUPER_ADMIN -> listOf(
                            "Verify & approve Teacher Portal onboarding requests",
                            "Manage user roles, academy catalog & purchase orders",
                            "Publish academy-wide priority announcements"
                        )
                    }
                    bullets.forEach { line ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val showResetDialog = remember { mutableStateOf(false) }
                    var resetEmail by remember { mutableStateOf("") }
                    var resetStatusMsg by remember { mutableStateOf<String?>(null) }

                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess(selectedTab)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = PureWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.signInWithGoogle, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            resetStatusMsg = null
                            showResetDialog.value = true
                        }) {
                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Password Reset", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = "App Check Protected",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen
                        )
                    }

                    Surface(
                        color = IceBlueSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, RoyalBlue500.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "Security Note: Active sign-in uses verified Google OAuth 2.0 via Credential Manager. To enable direct Email/Password sign-in, activate the Email/Password provider in Firebase Console Authentication.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    if (showResetDialog.value) {
                        AlertDialog(
                            onDismissRequest = { showResetDialog.value = false },
                            title = { Text("Reset Password via Firebase Auth") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Enter your registered Email/Password account email to receive a Firebase password reset link.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    OutlinedTextField(
                                        value = resetEmail,
                                        onValueChange = { resetEmail = it },
                                        label = { Text("Email Address") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    resetStatusMsg?.let { msg ->
                                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    scope.launch {
                                        val res = com.example.data.sendPasswordReset(resetEmail)
                                        resetStatusMsg = res.fold(
                                            onSuccess = { "Password reset email dispatched (if account exists)." },
                                            onFailure = { it.localizedMessage ?: "Failed to send reset email." }
                                        )
                                    }
                                }) {
                                    Text("Send Reset Link")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showResetDialog.value = false }) { Text("Close") }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StudentRegistrationOnboardingScreen(
    defaultName: String,
    email: String,
    isBusy: Boolean,
    language: AppLanguage,
    onSave: (name: String, phone: String, targetExam: String, langCode: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember(defaultName) { mutableStateOf(defaultName.ifBlank { "AIM Learner" }) }
    var phone by remember { mutableStateOf("") }
    val exams = listOf("JEE", "NEET", "UPSC", "SSC", "CBSE", "Library")
    var selectedExam by remember { mutableStateOf("JEE") }
    var selectedLang by remember(language) { mutableStateOf(language.code) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(strings.completeProfileTitle, style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Signed in as $email. Personalize your batches, library notes, and language.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_phone_input")
                )

                Text(strings.targetExamLabel, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    exams.take(3).forEach { exam ->
                        FilterChip(
                            selected = selectedExam == exam,
                            onClick = { selectedExam = exam },
                            label = { Text(exam) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    exams.drop(3).forEach { exam ->
                        FilterChip(
                            selected = selectedExam == exam,
                            onClick = { selectedExam = exam },
                            label = { Text(exam) }
                        )
                    }
                }

                Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(
                        selected = selectedLang == "en",
                        onClick = { selectedLang = "en" },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = selectedLang == "hi",
                        onClick = { selectedLang = "hi" },
                        label = { Text("हिन्दी (Hindi)") }
                    )
                }

                Button(
                    onClick = { onSave(name, phone, selectedExam, selectedLang) },
                    enabled = !isBusy && name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reg_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = PureWhite, strokeWidth = 2.dp)
                    else Text(strings.saveContinue)
                }
            }
        }
    }
}

@Composable
fun TeacherVerificationScreen(
    email: String,
    existingRequest: TeacherRequest?,
    isBusy: Boolean,
    onSubmitRequest: (subject: String, qualification: String, experienceYears: Long) -> Unit,
    onContinueAsStudent: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var subject by remember { mutableStateOf("Physics / Mathematics") }
    var qualification by remember { mutableStateOf("M.Sc. / B.Tech") }
    var experience by remember { mutableStateOf("3") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.teacherPortal, style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onSignOut) {
                Text(strings.signOut)
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Account: $email",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (existingRequest != null) {
                    Surface(
                        color = when (existingRequest.status) {
                            "approved" -> SuccessGreenBg
                            "rejected" -> LiveRedBg
                            else -> AmberGoldBg
                        },
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Verification Status: ${existingRequest.status.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Subject: ${existingRequest.subject} • ${existingRequest.qualification}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "A Super Admin must approve Educator accounts before course creation and live streaming unlock.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    Text(strings.applyTeacherTitle, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Teaching Subject") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = qualification,
                        onValueChange = { qualification = it },
                        label = { Text("Highest Qualification") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = experience,
                        onValueChange = { experience = it.filter(Char::isDigit) },
                        label = { Text("Experience (Years)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSubmitRequest(subject, qualification, experience.toLongOrNull() ?: 1L)
                        },
                        enabled = !isBusy && subject.isNotBlank() && qualification.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Submit Teacher Verification")
                    }
                }

                OutlinedButton(
                    onClick = onContinueAsStudent,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Continue to Student Dashboard Instead")
                }
            }
        }
    }
}

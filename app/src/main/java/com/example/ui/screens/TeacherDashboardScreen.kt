package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.data.StorageUploadResult
import com.example.data.VideoUploadUrlResponse
import com.example.model.*
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*

@Composable
fun TeacherDashboardScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    coursesState: UiState<List<Course>>,
    assignmentsState: UiState<List<Assignment>>,
    selectedAssignmentSubmissions: UiState<List<AssignmentSubmission>>,
    doubtsState: UiState<List<DoubtTicket>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateCourse: (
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
    ) -> Unit,
    onCreateBundle: (title: String, subtitle: String, courses: List<Course>, priceInr: Long) -> Unit,
    onAddLesson: (
        courseId: String,
        chapterNumber: Long,
        chapterTitle: String,
        title: String,
        lessonType: String,
        videoUrl: String,
        pdfUrl: String,
        durationMinutes: Long,
        freePreview: Boolean,
        videoProvider: String,
        providerPlaybackId: String,
        storagePath: String,
        fileSizeBytes: Long
    ) -> Unit,
    onUploadMaterialToStorage: (courseId: String, uri: Uri, onUploaded: (StorageUploadResult.Success) -> Unit) -> Unit,
    onRequestVideoUploadUrl: (title: String, provider: String, onResult: (VideoUploadUrlResponse) -> Unit) -> Unit,
    onScheduleLiveClass: (
        courseId: String,
        courseTitle: String,
        title: String,
        scheduledAtLabel: String,
        streamUrl: String,
        status: String,
        provider: String,
        channelName: String,
        recordingUrl: String
    ) -> Unit,
    onCreateTest: (
        courseId: String,
        title: String,
        category: String,
        testType: String,
        durationMinutes: Long,
        questions: List<TestQuestion>
    ) -> Unit,
    onCreateAssignment: (courseId: String, courseTitle: String, title: String, instructions: String, attachmentUrl: String, dueDateLabel: String, maxMarks: Long) -> Unit,
    onSelectAssignmentForGrading: (String) -> Unit,
    onGradeSubmission: (assignmentId: String, studentUid: String, score: Long, feedback: String) -> Unit,
    onResolveDoubt: (doubtId: String, replyText: String) -> Unit,
    onPublishAnnouncement: (title: String, message: String, audience: String, priority: String, sendPushNotification: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
    val doubts = (doubtsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.teacherDashboardTitle,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Courses") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Bundles") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Videos & PDF") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Live Class") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("MCQ Tests") })
                Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text("Assignments") })
                Tab(selected = selectedTab == 6, onClick = { selectedTab = 6 }, text = { Text("Doubts (${doubts.count { it.status == "open" }})") })
                Tab(selected = selectedTab == 7, onClick = { selectedTab = 7 }, text = { Text("Announce") })
            }

            when (selectedTab) {
                0 -> TeacherCreateCourseTab(isBusy, onCreateCourse)
                1 -> TeacherBundlesTab(courses, isBusy, onCreateBundle)
                2 -> TeacherUploadMaterialTab(courses, isBusy, onAddLesson, onUploadMaterialToStorage, onRequestVideoUploadUrl)
                3 -> TeacherScheduleLiveTab(courses, isBusy, onScheduleLiveClass)
                4 -> TeacherCreateTestTab(courses, isBusy, onCreateTest)
                5 -> TeacherAssignmentsTab(
                    courses = courses,
                    assignmentsState = assignmentsState,
                    selectedSubmissionsState = selectedAssignmentSubmissions,
                    isBusy = isBusy,
                    onUploadMaterialToStorage = onUploadMaterialToStorage,
                    onCreateAssignment = onCreateAssignment,
                    onSelectAssignmentForGrading = onSelectAssignmentForGrading,
                    onGradeSubmission = onGradeSubmission
                )
                6 -> TeacherDoubtsTab(doubts, onResolveDoubt)
                else -> TeacherAnnouncementTab(onPublishAnnouncement)
            }
        }
    }
}

@Composable
private fun TeacherCreateCourseTab(
    isBusy: Boolean,
    onCreateCourse: (String, String, String, String, String, Long, Long, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var titleHi by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("JEE") }
    var batchName by remember { mutableStateOf("Lakshya 2027") }
    var price by remember { mutableStateOf("0") }
    var originalPrice by remember { mutableStateOf("2999") }
    var duration by remember { mutableStateOf("12 Months") }
    var description by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create New Course / Batch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(title, { title = it }, label = { Text("Course Title (English)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(titleHi, { titleHi = it }, label = { Text("Course Title (Hindi)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(subtitle, { subtitle = it }, label = { Text("Subtitle") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("JEE", "NEET", "SSC", "UPSC", "Library").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(batchName, { batchName = it }, label = { Text("Batch Name") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("Price ₹ (0=Free)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(originalPrice, { originalPrice = it.filter(Char::isDigit) }, label = { Text("MRP ₹") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(duration, { duration = it }, label = { Text("Duration (e.g., 12 Months)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it }, label = { Text("Syllabus Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onCreateCourse(
                                title, titleHi, subtitle, category, batchName,
                                price.toLongOrNull() ?: 0L, originalPrice.toLongOrNull() ?: 0L,
                                "EN+HI", duration, description.ifBlank { subtitle }
                            )
                            title = ""; titleHi = ""; subtitle = ""; description = ""
                        },
                        enabled = !isBusy && title.length >= 2 && subtitle.length >= 2,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("teacher_publish_course_btn")
                    ) {
                        Text("Publish Course")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherUploadMaterialTab(
    courses: List<Course>,
    isBusy: Boolean,
    onAddLesson: (String, Long, String, String, String, String, String, Long, Boolean, String, String, String, Long) -> Unit,
    onUploadMaterialToStorage: (courseId: String, uri: Uri, onUploaded: (StorageUploadResult.Success) -> Unit) -> Unit,
    onRequestVideoUploadUrl: (title: String, provider: String, onResult: (VideoUploadUrlResponse) -> Unit) -> Unit
) {
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.id ?: "") }
    var chapterNumber by remember { mutableStateOf("1") }
    var chapterTitle by remember { mutableStateOf("Chapter 1") }
    var title by remember { mutableStateOf("") }
    var lessonType by remember { mutableStateOf("video") } // video, pdf_note, dpp
    var videoProvider by remember { mutableStateOf("direct") } // direct, mux, cloudflare_stream
    var providerPlaybackId by remember { mutableStateOf("") }
    var directUploadInfo by remember { mutableStateOf<String?>(null) }
    var videoUrl by remember { mutableStateOf("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4") }
    var pdfUrl by remember { mutableStateOf("https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf") }
    var pickedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var storagePath by remember { mutableStateOf("") }
    var fileSizeBytes by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf("40") }
    var freePreview by remember { mutableStateOf(true) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) videoUrl = uri.toString()
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedPdfUri = uri
            pdfUrl = uri.toString()
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            if (courses.isEmpty()) {
                EmptyStateCard(Icons.Default.VideoLibrary, "Create a Course First", "Add a course before uploading chapter videos or PDF notes.")
            } else {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Upload Chapter Video / PDF Notes / DPP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Select Course", style = MaterialTheme.typography.labelMedium)
                        courses.take(6).forEach { c ->
                            FilterChip(
                                selected = selectedCourseId == c.id,
                                onClick = { selectedCourseId = c.id },
                                label = { Text(c.title, maxLines = 1) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = lessonType == "video", onClick = { lessonType = "video" }, label = { Text("Video Lecture") })
                            FilterChip(selected = lessonType == "pdf_note", onClick = { lessonType = "pdf_note" }, label = { Text("PDF Notes") })
                            FilterChip(selected = lessonType == "dpp", onClick = { lessonType = "dpp" }, label = { Text("DPP Sheet") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(chapterNumber, { chapterNumber = it.filter(Char::isDigit) }, label = { Text("Ch #") }, modifier = Modifier.weight(0.35f))
                            OutlinedTextField(chapterTitle, { chapterTitle = it }, label = { Text("Chapter Title") }, modifier = Modifier.weight(0.65f))
                        }
                        OutlinedTextField(title, { title = it }, label = { Text("Lesson / Material Title") }, modifier = Modifier.fillMaxWidth())
                        if (lessonType == "video") {
                            Text("Video Hosting Provider", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = videoProvider == "direct", onClick = { videoProvider = "direct" }, label = { Text("Direct MP4/HLS") })
                                FilterChip(selected = videoProvider == "mux", onClick = { videoProvider = "mux" }, label = { Text("Mux") })
                                FilterChip(selected = videoProvider == "cloudflare_stream", onClick = { videoProvider = "cloudflare_stream" }, label = { Text("Cloudflare") })
                            }
                            if (videoProvider != "direct") {
                                OutlinedTextField(providerPlaybackId, { providerPlaybackId = it }, label = { Text("Mux / Cloudflare Playback ID") }, modifier = Modifier.fillMaxWidth())
                                OutlinedButton(
                                    onClick = {
                                        onRequestVideoUploadUrl(title.ifBlank { "AIM Lecture" }, videoProvider) { res ->
                                            res.playbackId?.let { providerPlaybackId = it }
                                            directUploadInfo = "Upload ID: ${res.uploadId}\nURL: ${res.uploadUrl}"
                                        }
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Request ${videoProvider.uppercase()} Direct Upload URL")
                                }
                                directUploadInfo?.let { info ->
                                    Text(info, style = MaterialTheme.typography.bodySmall, color = RoyalBlue600)
                                }
                            }
                            OutlinedTextField(videoUrl, { videoUrl = it }, label = { Text("Hosted HLS/MP4 Fallback URL") }, modifier = Modifier.fillMaxWidth())
                            OutlinedButton(
                                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.VideoFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pick Video via Android Photo Picker")
                            }
                        } else {
                            OutlinedTextField(pdfUrl, { pdfUrl = it }, label = { Text("PDF Document URL") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Select PDF")
                                }
                                Button(
                                    onClick = {
                                        val uri = pickedPdfUri
                                        if (uri != null) {
                                            onUploadMaterialToStorage(selectedCourseId, uri) { uploaded ->
                                                pdfUrl = uploaded.downloadUrl
                                                storagePath = uploaded.storagePath
                                                fileSizeBytes = uploaded.fileSizeBytes
                                            }
                                        }
                                    },
                                    enabled = !isBusy && pickedPdfUri != null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Upload Storage")
                                }
                            }
                            if (storagePath.isNotBlank()) {
                                Text("Stored: $storagePath (${fileSizeBytes / 1024} KB)", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                            }
                        }
                        OutlinedTextField(duration, { duration = it.filter(Char::isDigit) }, label = { Text("Duration (Minutes)") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Free Preview Lesson", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = freePreview, onCheckedChange = { freePreview = it })
                        }
                        Button(
                            onClick = {
                                onAddLesson(
                                    selectedCourseId,
                                    chapterNumber.toLongOrNull() ?: 1L,
                                    chapterTitle,
                                    title,
                                    lessonType,
                                    if (lessonType == "video") videoUrl else "",
                                    if (lessonType != "video") pdfUrl else "",
                                    duration.toLongOrNull() ?: 30L,
                                    freePreview,
                                    if (lessonType == "video") videoProvider else "direct",
                                    providerPlaybackId.trim(),
                                    storagePath,
                                    fileSizeBytes
                                )
                                title = ""; storagePath = ""; fileSizeBytes = 0L; providerPlaybackId = ""; directUploadInfo = null
                            },
                            enabled = !isBusy && selectedCourseId.isNotBlank() && title.length >= 2,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Publish Lesson Material")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherScheduleLiveTab(
    courses: List<Course>,
    isBusy: Boolean,
    onScheduleLiveClass: (String, String, String, String, String, String, String, String, String) -> Unit
) {
    var selectedCourse by remember(courses) { mutableStateOf(courses.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var scheduledAt by remember { mutableStateOf("Today • 7:00 PM IST") }
    var streamUrl by remember { mutableStateOf("https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8") }
    var status by remember { mutableStateOf("live") }
    var provider by remember { mutableStateOf("hls") } // hls, agora, zoom
    var channelName by remember { mutableStateOf("") }
    var recordingUrl by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Schedule / Go Live Online Class", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    courses.take(5).forEach { c ->
                        FilterChip(
                            selected = selectedCourse?.id == c.id,
                            onClick = { selectedCourse = c },
                            label = { Text(c.title, maxLines = 1) }
                        )
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Live Session Topic") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(scheduledAt, { scheduledAt = it }, label = { Text("Schedule Label") }, modifier = Modifier.fillMaxWidth())
                    Text("Live Streaming Provider", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = provider == "hls", onClick = { provider = "hls" }, label = { Text("HLS Stream") })
                        FilterChip(selected = provider == "agora", onClick = { provider = "agora" }, label = { Text("Agora SDK") })
                        FilterChip(selected = provider == "zoom", onClick = { provider = "zoom" }, label = { Text("Zoom SDK") })
                    }
                    if (provider != "hls") {
                        OutlinedTextField(channelName, { channelName = it }, label = { Text("${provider.uppercase()} Channel / Session Name") }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(streamUrl, { streamUrl = it }, label = { Text("HLS (.m3u8) / Stream URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(recordingUrl, { recordingUrl = it }, label = { Text("Recording Replay URL (optional)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = status == "live", onClick = { status = "live" }, label = { Text("LIVE NOW") })
                        FilterChip(selected = status == "upcoming", onClick = { status = "upcoming" }, label = { Text("Upcoming") })
                        FilterChip(selected = status == "ended", onClick = { status = "ended" }, label = { Text("Ended/Recorded") })
                    }
                    Button(
                        onClick = {
                            val c = selectedCourse
                            onScheduleLiveClass(
                                c?.id ?: "general",
                                c?.title ?: "AIM Open Live",
                                title,
                                scheduledAt,
                                streamUrl,
                                status,
                                provider,
                                channelName.trim(),
                                recordingUrl.trim()
                            )
                            title = ""; channelName = ""; recordingUrl = ""
                        },
                        enabled = !isBusy && title.length >= 2 && (streamUrl.isNotBlank() || provider != "hls"),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish Live Class")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherCreateTestTab(
    courses: List<Course>,
    isBusy: Boolean,
    onCreateTest: (String, String, String, String, Long, List<TestQuestion>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("JEE") }
    var duration by remember { mutableStateOf("15") }
    var prompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }
    val draftQuestions = remember { mutableStateListOf<TestQuestion>() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Test Management (${draftQuestions.size} Questions Staged)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(title, { title = it }, label = { Text("Test Title") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(category, { category = it }, label = { Text("Category") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(duration, { duration = it.filter(Char::isDigit) }, label = { Text("Minutes") }, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    Text("Add MCQ Question", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(prompt, { prompt = it }, label = { Text("Question Prompt") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optA, { optA = it }, label = { Text("Option A") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optB, { optB = it }, label = { Text("Option B") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optC, { optC = it }, label = { Text("Option C") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optD, { optD = it }, label = { Text("Option D") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("A", "B", "C", "D").forEachIndexed { idx, lbl ->
                            FilterChip(selected = correctIdx == idx, onClick = { correctIdx = idx }, label = { Text("Ans: $lbl") })
                        }
                    }
                    OutlinedTextField(explanation, { explanation = it }, label = { Text("Solution Explanation") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            draftQuestions.add(
                                TestQuestion(
                                    questionNumber = (draftQuestions.size + 1).toLong(),
                                    prompt = prompt,
                                    optionA = optA,
                                    optionB = optB,
                                    optionC = optC,
                                    optionD = optD,
                                    correctIndex = correctIdx.toLong(),
                                    marks = 4L,
                                    negativeMarks = 1.0,
                                    explanation = explanation
                                )
                            )
                            prompt = ""; optA = ""; optB = ""; optC = ""; optD = ""; explanation = ""
                        },
                        enabled = prompt.length >= 2 && optA.isNotBlank() && optB.isNotBlank() && optC.isNotBlank() && optD.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Question to Test")
                    }
                    Button(
                        onClick = {
                            onCreateTest(
                                courses.firstOrNull()?.id ?: "general",
                                title,
                                category,
                                "mock_series",
                                duration.toLongOrNull() ?: 15L,
                                draftQuestions.toList()
                            )
                            title = ""; draftQuestions.clear()
                        },
                        enabled = !isBusy && title.length >= 2 && draftQuestions.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish MCQ Test (${draftQuestions.size} Qs)")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherDoubtsTab(
    doubts: List<DoubtTicket>,
    onResolveDoubt: (String, String) -> Unit
) {
    if (doubts.isEmpty()) {
        Box(Modifier.padding(16.dp)) {
            EmptyStateCard(Icons.Default.Forum, "No Student Doubts", "Student questions from courses will appear here.")
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(doubts, key = { it.id }) { doubt ->
                var reply by remember(doubt.id) { mutableStateOf(doubt.replyText) }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${doubt.studentName} • ${doubt.subject} (${doubt.status.uppercase()})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(doubt.question, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            label = { Text("Educator Solution / Reply") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onResolveDoubt(doubt.id, reply) },
                            enabled = reply.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send & Mark Resolved")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherAnnouncementTab(
    onPublishAnnouncement: (String, String, String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("important") }
    var sendPush by remember { mutableStateOf(true) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Post Batch / Academy Announcement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(title, { title = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(message, { message = it }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = priority == "normal", onClick = { priority = "normal" }, label = { Text("Normal") })
                        FilterChip(selected = priority == "important", onClick = { priority = "important" }, label = { Text("Important") })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Also Send FCM Push Alert (aim_all)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = sendPush, onCheckedChange = { sendPush = it })
                    }
                    Button(
                        onClick = {
                            onPublishAnnouncement(title, message, "all", priority, sendPush)
                            title = ""; message = ""
                        },
                        enabled = title.length >= 2 && message.length >= 2,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish Announcement")
                    }
                }
            }
        }
    }
}

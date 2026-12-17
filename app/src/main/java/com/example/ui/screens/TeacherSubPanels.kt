package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.data.StorageUploadResult
import com.example.model.Assignment
import com.example.model.AssignmentSubmission
import com.example.model.Course
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*

@Composable
internal fun TeacherBundlesTab(
    courses: List<Course>,
    isBusy: Boolean,
    onCreateBundle: (title: String, subtitle: String, courses: List<Course>, priceInr: Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var bundlePrice by remember { mutableStateOf("2499") }
    val selectedCourseIds = remember { mutableStateListOf<String>() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create Course Combo Bundle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(title, { title = it }, label = { Text("Bundle Title (e.g., JEE + Library Combo)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(subtitle, { subtitle = it }, label = { Text("Subtitle / Benefits") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bundlePrice, { bundlePrice = it.filter(Char::isDigit) }, label = { Text("Bundle Combo Price ₹") }, modifier = Modifier.fillMaxWidth())
                    Text("Select Included Courses (${selectedCourseIds.size} selected)", style = MaterialTheme.typography.labelMedium)
                    courses.forEach { c ->
                        val checked = selectedCourseIds.contains(c.id)
                        FilterChip(
                            selected = checked,
                            onClick = {
                                if (checked) selectedCourseIds.remove(c.id) else selectedCourseIds.add(c.id)
                            },
                            label = { Text("${c.title} (₹${c.priceInr})", maxLines = 1) }
                        )
                    }
                    Button(
                        onClick = {
                            val picked = courses.filter { selectedCourseIds.contains(it.id) }
                            onCreateBundle(title, subtitle.ifBlank { "Multi-batch value combo" }, picked, bundlePrice.toLongOrNull() ?: 999L)
                            title = ""; subtitle = ""; selectedCourseIds.clear()
                        },
                        enabled = !isBusy && title.length >= 2 && selectedCourseIds.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish Course Bundle")
                    }
                }
            }
        }
    }
}

@Composable
internal fun TeacherAssignmentsTab(
    courses: List<Course>,
    assignmentsState: UiState<List<Assignment>>,
    selectedSubmissionsState: UiState<List<AssignmentSubmission>>,
    isBusy: Boolean,
    onUploadMaterialToStorage: (courseId: String, uri: Uri, onUploaded: (StorageUploadResult.Success) -> Unit) -> Unit,
    onCreateAssignment: (courseId: String, courseTitle: String, title: String, instructions: String, attachmentUrl: String, dueDateLabel: String, maxMarks: Long) -> Unit,
    onSelectAssignmentForGrading: (String) -> Unit,
    onGradeSubmission: (assignmentId: String, studentUid: String, score: Long, feedback: String) -> Unit
) {
    var selectedCourse by remember(courses) { mutableStateOf(courses.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var attachmentUrl by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("Next Sunday • 11:59 PM") }
    var maxMarks by remember { mutableStateOf("50") }
    var pickedAttachmentUri by remember { mutableStateOf<Uri?>(null) }
    var gradingAssignmentId by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedAttachmentUri = uri
    }

    val assignments = (assignmentsState as? UiState.Success)?.data ?: emptyList()
    val submissions = (selectedSubmissionsState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Publish Course Assignment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    courses.take(5).forEach { c ->
                        FilterChip(
                            selected = selectedCourse?.id == c.id,
                            onClick = { selectedCourse = c },
                            label = { Text(c.title, maxLines = 1) }
                        )
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Assignment Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(instructions, { instructions = it }, label = { Text("Instructions & Questions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due Date") }, modifier = Modifier.weight(0.65f))
                        OutlinedTextField(maxMarks, { maxMarks = it.filter(Char::isDigit) }, label = { Text("Max Marks") }, modifier = Modifier.weight(0.35f))
                    }
                    OutlinedTextField(attachmentUrl, { attachmentUrl = it }, label = { Text("Question Sheet PDF URL (optional)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f)) {
                            Text("Pick PDF")
                        }
                        Button(
                            onClick = {
                                val u = pickedAttachmentUri
                                if (u != null) {
                                    onUploadMaterialToStorage(selectedCourse?.id ?: "general", u) { res ->
                                        attachmentUrl = res.downloadUrl
                                    }
                                }
                            },
                            enabled = !isBusy && pickedAttachmentUri != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Upload to Storage")
                        }
                    }
                    Button(
                        onClick = {
                            val c = selectedCourse
                            onCreateAssignment(
                                c?.id ?: "general",
                                c?.title ?: "AIM General",
                                title,
                                instructions,
                                attachmentUrl,
                                dueDate,
                                maxMarks.toLongOrNull() ?: 50L
                            )
                            title = ""; instructions = ""; attachmentUrl = ""; pickedAttachmentUri = null
                        },
                        enabled = !isBusy && title.length >= 2 && instructions.length >= 2,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish Assignment")
                    }
                }
            }
        }

        item {
            Text("Published Assignments & Submissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (assignments.isEmpty()) {
            item { EmptyStateCard(Icons.Default.Assignment, "No Assignments Yet", "Create an assignment above.") }
        } else {
            items(assignments, key = { it.id }) { asg ->
                val isSelected = gradingAssignmentId == asg.id
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(asg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${asg.courseTitle} • Max ${asg.maxMarks} Marks • ${asg.dueDateLabel}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = {
                                if (isSelected) {
                                    gradingAssignmentId = null
                                } else {
                                    gradingAssignmentId = asg.id
                                    onSelectAssignmentForGrading(asg.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isSelected) "Hide Submissions" else "Load & Grade Submissions")
                        }
                        if (isSelected) {
                            if (submissions.isEmpty()) {
                                Text("No student submissions yet.", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            } else {
                                submissions.forEach { sub ->
                                    var scoreInput by remember(sub.id) { mutableStateOf(sub.score.toString()) }
                                    var feedbackInput by remember(sub.id) { mutableStateOf(sub.feedback) }
                                    Surface(color = IceBlueSurface, shape = MaterialTheme.shapes.small) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(sub.studentName, style = MaterialTheme.typography.labelLarge)
                                                Text(sub.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sub.status == "graded") SuccessGreen else AmberGold)
                                            }
                                            Text("File: ${sub.fileUrl}", style = MaterialTheme.typography.bodySmall)
                                            if (sub.notes.isNotBlank()) Text("Notes: ${sub.notes}", style = MaterialTheme.typography.bodySmall)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(scoreInput, { scoreInput = it.filter(Char::isDigit) }, label = { Text("Marks") }, modifier = Modifier.weight(0.35f))
                                                OutlinedTextField(feedbackInput, { feedbackInput = it }, label = { Text("Feedback") }, modifier = Modifier.weight(0.65f))
                                            }
                                            Button(
                                                onClick = { onGradeSubmission(asg.id, sub.userId, scoreInput.toLongOrNull() ?: 0L, feedbackInput) },
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text("Save Grade") }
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

package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.Assignment
import com.example.model.AssignmentSubmission
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*

@Composable
fun AssignmentsScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    assignmentsState: UiState<List<Assignment>>,
    selectedSubmission: AssignmentSubmission?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSelectAssignment: (String) -> Unit,
    onOpenAttachmentPdf: (title: String, url: String) -> Unit,
    onSubmitAssignment: (assignmentId: String, fileUri: Uri?, manualUrl: String, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var activeAssignment by remember { mutableStateOf<Assignment?>(null) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var manualUrl by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) selectedUri = uri
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedUri = uri
    }

    if (activeAssignment != null) {
        val asg = activeAssignment!!
        AlertDialog(
            onDismissRequest = { activeAssignment = null },
            title = { Text(asg.title, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(asg.instructions, style = MaterialTheme.typography.bodySmall)
                    if (selectedSubmission != null) {
                        Surface(
                            color = if (selectedSubmission.status == "graded") SuccessGreenBg else AmberGoldBg,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Status: ${selectedSubmission.status.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedSubmission.status == "graded") {
                                    Text("Score: ${selectedSubmission.score}/${asg.maxMarks}", style = MaterialTheme.typography.bodySmall)
                                    if (selectedSubmission.feedback.isNotBlank()) {
                                        Text("Feedback: ${selectedSubmission.feedback}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Photo")
                        }
                    }
                    selectedUri?.let {
                        Text("Selected file: ${it.lastPathSegment ?: it}", style = MaterialTheme.typography.labelSmall, color = RoyalBlue600)
                    }
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        label = { Text("Or Answer PDF URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes for Faculty") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitAssignment(asg.id, selectedUri, manualUrl, notes)
                        activeAssignment = null
                    },
                    enabled = !isBusy && (selectedUri != null || manualUrl.isNotBlank())
                ) {
                    Text("Upload & Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeAssignment = null }) { Text("Close") }
            }
        )
    }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.assignments,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        when (assignmentsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text(assignmentsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val list = assignmentsState.data
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            title = "No Assignments Published",
                            subtitle = "Course assignments and DPP answer-sheet uploads will appear here."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(list, key = { it.id }) { asg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(asg.courseTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Text("Max ${asg.maxMarks} Marks • Due: ${asg.dueDateLabel}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(asg.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(asg.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (asg.attachmentUrl.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { onOpenAttachmentPdf(asg.title, asg.attachmentUrl) },
                                                modifier = Modifier.weight(1f).height(48.dp),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("View Sheet")
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                selectedUri = null; manualUrl = ""; notes = ""
                                                onSelectAssignment(asg.id)
                                                activeAssignment = asg
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Submit Work")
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

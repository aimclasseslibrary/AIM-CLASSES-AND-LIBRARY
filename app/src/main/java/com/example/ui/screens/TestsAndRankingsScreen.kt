package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.OnlineTest
import com.example.model.StudentRanking
import com.example.model.TestAttempt
import com.example.model.TestQuestion
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun TestsHubScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    testsState: UiState<List<OnlineTest>>,
    attemptsState: UiState<List<TestAttempt>>,
    leaderboardState: UiState<List<StudentRanking>>,
    currentUserId: String,
    initialTab: Int = 0,
    cartCount: Int,
    onOpenCart: () -> Unit,
    onStartTest: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.tests,
                language = language,
                onToggleLanguage = onToggleLanguage,
                cartCount = cartCount,
                onCartClick = onOpenCart
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.mockTests) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Results") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.rankings) })
            }

            when (selectedTab) {
                0 -> {
                    when (testsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        is UiState.Error -> Text(testsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                        is UiState.Success -> {
                            if (testsState.data.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Default.Quiz,
                                        title = "No Online Tests Yet",
                                        subtitle = "Mock test series and DPP quizzes will appear here once published."
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(testsState.data, key = { it.id }) { test ->
                                        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(color = IceBlueContainer, shape = RoundedCornerShape(8.dp)) {
                                                        Text(
                                                            "${test.category} • ${test.testType.replace('_', ' ').uppercase()}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Navy900,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    Text("${test.durationMinutes} min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                                Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${test.questionCount} Questions • ${test.totalMarks} Marks",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Button(
                                                    onClick = { onStartTest(test.id) },
                                                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("start_test_${test.id}"),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(strings.startTest)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    when (attemptsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        is UiState.Error -> Text(attemptsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                        is UiState.Success -> {
                            if (attemptsState.data.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Default.Analytics,
                                        title = "No Test Attempts Yet",
                                        subtitle = "Complete a mock test or DPP quiz to generate your automated performance scorecard."
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(attemptsState.data, key = { it.id }) { att ->
                                        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(att.testTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    StatMetricCard(
                                                        icon = Icons.Default.Score,
                                                        label = "Score",
                                                        value = "${att.score}/${att.totalMarks}",
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    StatMetricCard(
                                                        icon = Icons.Default.TrackChanges,
                                                        label = "Accuracy",
                                                        value = "${att.accuracyPercent}%",
                                                        accentColor = SuccessGreen,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                Text(
                                                    "Correct: ${att.correctCount}  •  Wrong: ${att.wrongCount}  •  Skipped: ${att.unansweredCount}  •  Time: ${att.timeTakenSeconds}s",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    when (leaderboardState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        is UiState.Error -> Text(leaderboardState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                        is UiState.Success -> {
                            if (leaderboardState.data.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Default.Leaderboard,
                                        title = strings.leaderboardTitle,
                                        subtitle = "Attempt tests to earn points and climb the AIM leaderboard."
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        Text(strings.leaderboardTitle, style = MaterialTheme.typography.titleLarge)
                                    }
                                    itemsIndexed(leaderboardState.data, key = { _, item -> item.id }) { idx, rank ->
                                        val isMe = rank.userId == currentUserId
                                        val rankNum = idx + 1
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = MaterialTheme.shapes.medium,
                                            color = if (isMe) IceBlueContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                width = if (isMe) 1.5.dp else 1.dp,
                                                color = if (isMe) RoyalBlue600 else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when (rankNum) {
                                                                1 -> AmberGold
                                                                2 -> SlateTextSecondary
                                                                3 -> AmberGold.copy(alpha = 0.65f)
                                                                else -> Navy900.copy(alpha = 0.1f)
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "#$rankNum",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (rankNum <= 3) PureWhite else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isMe) "${rank.studentName} (You)" else rank.studentName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "${rank.targetExam} • ${rank.testsCompleted} tests • ${rank.bestAccuracy}% best accuracy",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "${rank.totalPoints} pts",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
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
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestRunnerScreen(
    test: OnlineTest?,
    questionsState: UiState<List<TestQuestion>>,
    lastResult: TestAttempt?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitTest: (OnlineTest, List<TestQuestion>, Map<String, Int>, Long) -> Unit
) {
    val strings = LocalAppStrings.current
    var currentIndex by remember { mutableIntStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<String, Int>() }
    var remainingSeconds by remember(test?.id) { mutableLongStateOf((test?.durationMinutes ?: 15L) * 60L) }
    val totalSeconds = (test?.durationMinutes ?: 15L) * 60L

    val questions = (questionsState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(test?.id, questions.isNotEmpty(), lastResult == null) {
        if (test != null && questions.isNotEmpty() && lastResult == null) {
            while (remainingSeconds > 0L) {
                delay(1000L)
                remainingSeconds--
            }
            onSubmitTest(test, questions, selectedAnswers.toMap(), totalSeconds)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(test?.title ?: "Online Test", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (lastResult == null && test != null) {
                        val mins = remainingSeconds / 60L
                        val secs = remainingSeconds % 60L
                        Surface(
                            color = if (remainingSeconds < 60L) LiveRedBg else IceBlueContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingSeconds < 60L) LiveRed else Navy900,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (test == null || questionsState is UiState.Loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (lastResult != null) {
            // Automated Test Results Scorecard + Solutions
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(containerColor = Navy900)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(strings.testResultTitle, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                            Text(
                                text = "${lastResult.score} / ${lastResult.totalMarks}",
                                style = MaterialTheme.typography.displaySmall,
                                color = SkyAccent400
                            )
                            Text(
                                text = "Accuracy: ${lastResult.accuracyPercent}% • Correct: ${lastResult.correctCount} • Wrong: ${lastResult.wrongCount} • Skipped: ${lastResult.unansweredCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = IceBlueContainer
                            )
                        }
                    }
                }

                item {
                    Text("Detailed Solutions", style = MaterialTheme.typography.titleLarge)
                }

                items(questions, key = { it.id }) { q ->
                    val chosen = selectedAnswers[q.id]
                    val isCorrect = chosen?.toLong() == q.correctIndex
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isCorrect) SuccessGreen else LiveRed.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Q${q.questionNumber}. ${q.prompt}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Correct Answer: ${q.options.getOrNull(q.correctIndex.toInt()) ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold
                            )
                            if (chosen != null && !isCorrect) {
                                Text(
                                    "Your Answer: ${q.options.getOrNull(chosen) ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LiveRed
                                )
                            }
                            if (q.explanation.isNotBlank()) {
                                Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item {
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Back to Tests & Rankings")
                    }
                }
            }
            return@Scaffold
        }

        if (questions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.Quiz,
                    title = "No Questions Available",
                    subtitle = "This test does not have published questions yet."
                )
            }
            return@Scaffold
        }

        val currentQ = questions[currentIndex.coerceIn(0, questions.lastIndex)]
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(questions) { idx, q ->
                        val answered = selectedAnswers.containsKey(q.id)
                        Surface(
                            onClick = { currentIndex = idx },
                            shape = CircleShape,
                            color = when {
                                idx == currentIndex -> RoyalBlue600
                                answered -> SuccessGreen
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "${idx + 1}",
                                    color = if (idx == currentIndex || answered) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Question ${currentIndex + 1} of ${questions.size} • +${currentQ.marks} / -${currentQ.negativeMarks}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(currentQ.prompt, style = MaterialTheme.typography.titleMedium)

                        currentQ.options.forEachIndexed { optIdx, optText ->
                            val isSelected = selectedAnswers[currentQ.id] == optIdx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAnswers[currentQ.id] = optIdx },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) IceBlueContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) RoyalBlue600 else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RadioButton(selected = isSelected, onClick = { selectedAnswers[currentQ.id] = optIdx })
                                    Text(optText, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex-- },
                    enabled = currentIndex > 0,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Previous")
                }
                if (currentIndex < questions.lastIndex) {
                    Button(
                        onClick = { currentIndex++ },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Next")
                    }
                } else {
                    Button(
                        onClick = {
                            val elapsed = (totalSeconds - remainingSeconds).coerceAtLeast(1L)
                            onSubmitTest(test, questions, selectedAnswers.toMap(), elapsed)
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("submit_test_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Text(strings.submitTest)
                    }
                }
            }
        }
    }
}

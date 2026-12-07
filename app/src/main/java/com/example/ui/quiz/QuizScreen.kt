package com.example.ui.quiz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AudioPlaybackState
import com.example.data.VocabWordEntity
import com.example.domain.QuizDirection
import com.example.ui.components.ChoiceVisualState
import com.example.ui.components.DuoChoiceCard
import com.example.ui.components.DuoListenPill
import com.example.ui.components.DuoPrimaryButton
import com.example.ui.components.DuoStreakBadge
import com.example.ui.components.DuoXpBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenDark
import com.example.ui.theme.NotoSansBangla
import com.example.ui.theme.NotoSansJp
import com.example.ui.theme.OnAmberGoldContainer
import com.example.ui.theme.SakuraCoral
import com.example.ui.theme.SakuraCoralDark

@Composable
fun QuizScreen(
    viewModel: QuizViewModel,
    onClose: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val state = uiState) {
                is QuizUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = DuoGreen)
                    }
                }

                is QuizUiState.Empty -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        DuoPrimaryButton(
                            text = stringResource(R.string.quiz_back_to_deck),
                            onClick = onClose,
                            modifier = Modifier.widthIn(max = 260.dp)
                        )
                    }
                }

                is QuizUiState.Active -> {
                    ActiveQuizContent(
                        state = state,
                        audioState = audioState,
                        wordAudioKey = viewModel.wordAudioKey(state.currentQuestion.targetWord),
                        onClose = onClose,
                        onListen = { viewModel.playWordAudio(state.currentQuestion.targetWord) },
                        onSelectOption = { idx, opt -> viewModel.selectOption(idx, opt) },
                        onContinue = viewModel::continueToNext
                    )
                }

                is QuizUiState.Summary -> {
                    QuizSummaryContent(
                        state = state,
                        audioState = audioState,
                        wordAudioKeyProvider = viewModel::wordAudioKey,
                        onListenWord = viewModel::playWordAudio,
                        onStartNextLesson = { nextIdx -> viewModel.startNextLesson(nextIdx) },
                        onPracticeMistakes = viewModel::practiceMissedWordsAgain,
                        onQuizAgain = viewModel::restartCurrentSession,
                        onBackToDeck = onClose
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveQuizContent(
    state: QuizUiState.Active,
    audioState: AudioPlaybackState,
    wordAudioKey: String,
    onClose: () -> Unit,
    onListen: () -> Unit,
    onSelectOption: (Int, com.example.domain.QuizOption) -> Unit,
    onContinue: () -> Unit
) {
    val question = state.currentQuestion
    val word = question.targetWord
    val feedback = state.feedback

    val rawProgress = if (state.totalQuestions > 0) {
        (state.currentIndex + if (feedback != null) 1 else 0).toFloat() / state.totalQuestions.toFloat()
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        label = "quizProgress"
    )

    val isLoadingAudio = (audioState as? AudioPlaybackState.Loading)?.wordKey == wordAudioKey
    val isPlayingAudio = (audioState as? AudioPlaybackState.Playing)?.wordKey == wordAudioKey

    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("quiz_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Exit quiz"
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = DuoGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .testTag("quiz_progress_bar")
                )

                DuoStreakBadge(streak = state.streak)
                DuoXpBadge(xp = state.xp)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (feedback != null) 210.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.lessonLabel?.let { label ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (question.wordTotalTarget > 1 && !question.isRetry) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Drill ${question.wordAttemptNumber}/${question.wordTotalTarget}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DuoGreenDark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (question.isRetry) {
                            Surface(
                                shape = CircleShape,
                                color = AmberGoldContainer,
                                contentColor = OnAmberGoldContainer
                            ) {
                                Text(
                                    text = "Review",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${state.currentIndex + 1}/${state.totalQuestions}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = if (question.direction == QuizDirection.JAPANESE_TO_BANGLA) {
                        stringResource(R.string.quiz_mode_jp_to_bn)
                    } else {
                        stringResource(R.string.quiz_mode_bn_to_jp)
                    },
                    style = MaterialTheme.typography.titleLarge
                )

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_prompt_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (question.direction == QuizDirection.JAPANESE_TO_BANGLA) {
                            Text(
                                text = word.japanese,
                                fontFamily = NotoSansJp,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val readingText = buildString {
                                if (word.kana.isNotBlank() && word.kana != word.japanese) {
                                    append(word.kana)
                                }
                                if (word.romaji.isNotBlank()) {
                                    if (isNotEmpty()) append("  •  ")
                                    append(word.romaji)
                                }
                            }
                            if (readingText.isNotEmpty()) {
                                Text(
                                    text = readingText,
                                    fontFamily = NotoSansJp,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            DuoListenPill(
                                isLoading = isLoadingAudio,
                                isPlaying = isPlayingAudio,
                                label = if (isPlayingAudio) "Playing…" else stringResource(R.string.quiz_replay),
                                onClick = onListen,
                                testTag = "quiz_listen_button"
                            )
                        } else {
                            Text(
                                text = word.bangla,
                                fontFamily = NotoSansBangla,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Choose the matching Japanese word",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    question.options.forEachIndexed { index, option ->
                        val visualState = when {
                            feedback == null -> ChoiceVisualState.DEFAULT
                            option.isCorrect -> ChoiceVisualState.CORRECT
                            feedback.selectedOptionIndex == index && !option.isCorrect -> ChoiceVisualState.INCORRECT
                            else -> ChoiceVisualState.DIMMED
                        }

                        DuoChoiceCard(
                            primaryText = option.primaryText,
                            secondaryText = option.secondaryText,
                            tertiaryText = option.tertiaryText,
                            isJapanesePrimary = question.direction == QuizDirection.BANGLA_TO_JAPANESE,
                            visualState = visualState,
                            enabled = feedback == null,
                            onClick = { onSelectOption(index, option) },
                            testTag = "quiz_option_$index"
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = feedback != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (feedback != null) {
                FeedbackBottomPanel(
                    word = word,
                    isCorrect = feedback.isCorrect,
                    xpAwarded = feedback.xpAwarded,
                    isLoadingAudio = isLoadingAudio,
                    isPlayingAudio = isPlayingAudio,
                    onListen = onListen,
                    onContinue = onContinue
                )
            }
        }
    }
}

@Composable
private fun FeedbackBottomPanel(
    word: VocabWordEntity,
    isCorrect: Boolean,
    xpAwarded: Int,
    isLoadingAudio: Boolean,
    isPlayingAudio: Boolean,
    onListen: () -> Unit,
    onContinue: () -> Unit
) {
    val containerColor = if (isCorrect) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isCorrect) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    val accentColor = if (isCorrect) DuoGreen else SakuraCoral
    val lipColor = if (isCorrect) DuoGreenDark else SakuraCoralDark

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_feedback_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (isCorrect) "Correct! +$xpAwarded XP" else "Not quite right",
                            style = MaterialTheme.typography.titleLarge,
                            color = contentColor
                        )
                        if (!isCorrect) {
                            Text(
                                text = "Queued again for review later in this lesson",
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                DuoListenPill(
                    isLoading = isLoadingAudio,
                    isPlaying = isPlayingAudio,
                    label = stringResource(R.string.quiz_listen),
                    onClick = onListen,
                    testTag = "feedback_listen_button"
                )
            }

            if (!isCorrect) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Correct Answer:",
                            style = MaterialTheme.typography.labelMedium,
                            color = SakuraCoralDark
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${word.japanese} (${word.kana}${if (word.romaji.isNotBlank()) " • ${word.romaji}" else ""})",
                            fontFamily = NotoSansJp,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = word.bangla,
                            fontFamily = NotoSansBangla,
                            style = MaterialTheme.typography.titleMedium,
                            color = DuoGreenDark
                        )
                    }
                }
            }

            DuoPrimaryButton(
                text = stringResource(R.string.quiz_continue),
                onClick = onContinue,
                containerColor = accentColor,
                lipColor = lipColor,
                testTag = "quiz_continue_button"
            )
        }
    }
}

@Composable
private fun QuizSummaryContent(
    state: QuizUiState.Summary,
    audioState: AudioPlaybackState,
    wordAudioKeyProvider: (VocabWordEntity) -> String,
    onListenWord: (VocabWordEntity) -> Unit,
    onStartNextLesson: (Int) -> Unit,
    onPracticeMistakes: () -> Unit,
    onQuizAgain: () -> Unit,
    onBackToDeck: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("quiz_summary_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AmberGoldContainer,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Session complete",
                                tint = AmberGold,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            state.completedLessonNumber != null -> "Lesson ${state.completedLessonNumber} Complete!"
                            state.missedWords.isEmpty() -> "Perfect Round!"
                            else -> "Session Complete!"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = state.deckTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.nextLessonIndex != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Lesson ${state.nextLessonIndex + 1} Unlocked! (${state.nextLessonWordRange.orEmpty()})",
                                style = MaterialTheme.typography.labelLarge,
                                color = DuoGreenDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryStatBox(
                            label = "Accuracy",
                            value = "${state.accuracyPercent}%",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatBox(
                            label = "Earned",
                            value = "${state.xpEarned} XP",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatBox(
                            label = "Best Streak",
                            value = "${state.bestStreak}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (state.missedWords.isNotEmpty()) {
            item {
                Text(
                    text = "Words to Review (${state.missedWords.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            items(state.missedWords, key = { it.id }) { word ->
                val key = wordAudioKeyProvider(word)
                val isPlaying = (audioState as? AudioPlaybackState.Playing)?.wordKey == key
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, SakuraCoral.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${word.japanese}  (${word.kana})",
                                fontFamily = NotoSansJp,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${word.romaji} — ${word.bangla}",
                                fontFamily = NotoSansBangla,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onListenWord(word) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Listen to ${word.japanese}",
                                tint = if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.nextLessonIndex?.let { nextIdx ->
                    DuoPrimaryButton(
                        text = "Start Lesson ${nextIdx + 1} (${state.nextLessonWordRange.orEmpty()})",
                        onClick = { onStartNextLesson(nextIdx) },
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        testTag = "start_next_lesson_button"
                    )
                }

                if (state.missedWords.isNotEmpty()) {
                    DuoPrimaryButton(
                        text = stringResource(R.string.quiz_practice_mistakes_again),
                        onClick = onPracticeMistakes,
                        containerColor = SakuraCoral,
                        lipColor = SakuraCoralDark,
                        icon = Icons.Rounded.Refresh,
                        testTag = "practice_mistakes_again_button"
                    )
                }

                OutlinedButton(
                    onClick = onQuizAgain,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("quiz_again_button")
                ) {
                    Text(
                        text = if (state.completedLessonNumber != null) {
                            "Repeat Lesson ${state.completedLessonNumber}"
                        } else {
                            stringResource(R.string.quiz_again)
                        }
                    )
                }

                OutlinedButton(
                    onClick = onBackToDeck,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("back_to_deck_button")
                ) {
                    Text(stringResource(R.string.quiz_back_to_deck))
                }
            }
        }
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

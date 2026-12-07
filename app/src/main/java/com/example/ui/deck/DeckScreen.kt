package com.example.ui.deck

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AudioPlaybackState
import com.example.data.VocabWordEntity
import com.example.domain.LessonChunk
import com.example.domain.QuizEngine
import com.example.ui.components.DuoPrimaryButton
import com.example.ui.components.WordEditorDialog
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenDark
import com.example.ui.theme.NotoSansBangla
import com.example.ui.theme.NotoSansJp
import com.example.ui.theme.OnAmberGoldContainer
import com.example.ui.theme.SakuraCoral

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckScreen(
    viewModel: DeckViewModel,
    onBack: () -> Unit,
    onStartLesson: (lessonIndex: Int) -> Unit,
    onStartFullQuiz: (mistakesOnly: Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingWord by remember { mutableStateOf<VocabWordEntity?>(null) }

    val deck = uiState.deckWithWords?.deck
    val allWords = uiState.deckWithWords?.words.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("deck_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to library"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = deck?.title ?: "Vocabulary Deck",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (deck != null) {
                            Text(
                                text = "${allWords.size} ${if (allWords.size == 1) "word" else "words"} • ${uiState.lessons.size} lessons",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (deck != null) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.deck_add_word)) },
                    modifier = Modifier.testTag("add_word_fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = DuoGreen)
                    }
                }

                deck == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "This vocabulary deck could not be found.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (uiState.lessons.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Step-by-Step Lessons",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "5 words per step • ${QuizEngine.DEFAULT_DRILL_REPETITIONS}x mixed JP↔BN drill",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${uiState.completedLessonsCount}/${uiState.lessons.size}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            items(uiState.lessons, key = { "lesson_${it.lessonIndex}" }) { lesson ->
                                val isCompleted = lesson.lessonIndex < uiState.completedLessonsCount
                                val isCurrent = lesson.lessonIndex == uiState.completedLessonsCount
                                val isUnlocked = lesson.lessonIndex <= uiState.completedLessonsCount

                                LessonStepCard(
                                    lesson = lesson,
                                    isCompleted = isCompleted,
                                    isCurrent = isCurrent,
                                    isUnlocked = isUnlocked,
                                    canStart = allWords.size >= 2,
                                    onStart = { onStartLesson(lesson.lessonIndex) }
                                )
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (allWords.size >= 2) {
                                    OutlinedButton(
                                        onClick = { onStartFullQuiz(false) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("start_quiz_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Full Deck Mixed Quiz (${allWords.size} words)")
                                    }
                                }

                                if (uiState.missedWordCount >= 1 && allWords.size >= 2) {
                                    OutlinedButton(
                                        onClick = { onStartFullQuiz(true) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, SakuraCoral.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("practice_mistakes_deck_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = SakuraCoral,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.deck_practice_mistakes,
                                                uiState.missedWordCount
                                            ),
                                            color = SakuraCoral
                                        )
                                    }
                                }

                                if (allWords.size < 4) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = AmberGoldContainer,
                                        contentColor = OnAmberGoldContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = if (allWords.size < 2) {
                                                    "Add at least 2 words to start a lesson, or 4+ words for full 4-option multiple choice."
                                                } else {
                                                    "This set has ${allWords.size} words. Quizzes adapt automatically; add ${4 - allWords.size} more for 4-option rounds."
                                                },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (allWords.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "All Vocabulary (${allWords.size})",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = viewModel::updateSearchQuery,
                                    placeholder = { Text(stringResource(R.string.deck_search_hint)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (uiState.searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("deck_search_input")
                                )
                            }
                        }

                        if (uiState.filteredWords.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (allWords.isEmpty()) "No words yet" else "No matching words",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (allWords.isEmpty()) {
                                                "Tap \"Add Word\" below to build your Japanese vocabulary list."
                                            } else {
                                                "Try a different Japanese, romaji, or Bangla keyword."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(uiState.filteredWords, key = { it.id }) { word ->
                                val key = viewModel.wordAudioKey(word)
                                val isLoadingAudio = (audioState as? AudioPlaybackState.Loading)?.wordKey == key
                                val isPlayingAudio = (audioState as? AudioPlaybackState.Playing)?.wordKey == key

                                VocabWordCard(
                                    word = word,
                                    isLoadingAudio = isLoadingAudio,
                                    isPlayingAudio = isPlayingAudio,
                                    onListen = { viewModel.playWord(word) },
                                    onEdit = { editingWord = word },
                                    onDelete = { viewModel.deleteWord(word.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        WordEditorDialog(
            initialWord = null,
            onDismiss = { showAddDialog = false },
            onSave = { japanese, kana, romaji, bangla ->
                viewModel.saveWord(null, japanese, kana, romaji, bangla)
                showAddDialog = false
            }
        )
    }

    editingWord?.let { target ->
        WordEditorDialog(
            initialWord = target,
            onDismiss = { editingWord = null },
            onSave = { japanese, kana, romaji, bangla ->
                viewModel.saveWord(target, japanese, kana, romaji, bangla)
                editingWord = null
            }
        )
    }
}

@Composable
private fun LessonStepCard(
    lesson: LessonChunk,
    isCompleted: Boolean,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    canStart: Boolean,
    onStart: () -> Unit
) {
    val lessonNumber = lesson.lessonIndex + 1
    val borderColor = when {
        isCurrent -> DuoGreen
        isCompleted -> DuoGreen.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline
    }
    val containerColor = when {
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        isUnlocked -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isCurrent) 2.dp else 1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lesson_card_${lesson.lessonIndex}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isCompleted || isCurrent -> DuoGreen
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isCompleted -> Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                !isUnlocked -> Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                else -> Text(
                                    text = "$lessonNumber",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Lesson $lessonNumber  •  Words ${lesson.startWordNumber}–${lesson.endWordNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${lesson.words.size} words × ${QuizEngine.DEFAULT_DRILL_REPETITIONS} mixed drills",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isCompleted) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium,
                            color = DuoGreenDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else if (isCurrent) {
                    Surface(
                        shape = CircleShape,
                        color = AmberGoldContainer
                    ) {
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnAmberGoldContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = lesson.words.joinToString("  •  ") { it.japanese },
                fontFamily = NotoSansJp,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (isCurrent) {
                DuoPrimaryButton(
                    text = "Start Lesson $lessonNumber",
                    onClick = onStart,
                    enabled = canStart,
                    icon = Icons.Rounded.PlayArrow,
                    testTag = "start_lesson_${lesson.lessonIndex}"
                )
            } else if (isCompleted) {
                OutlinedButton(
                    onClick = onStart,
                    enabled = canStart,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, DuoGreen.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("practice_lesson_${lesson.lessonIndex}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = DuoGreenDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Practice Lesson $lessonNumber Again", color = DuoGreenDark)
                }
            } else {
                Button(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Complete Lesson ${lessonNumber - 1} to unlock")
                }
            }
        }
    }
}

@Composable
private fun VocabWordCard(
    word: VocabWordEntity,
    isLoadingAudio: Boolean,
    isPlayingAudio: Boolean,
    onListen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vocab_word_card_${word.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onListen,
                shape = CircleShape,
                color = if (isPlayingAudio) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (isPlayingAudio) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("listen_word_${word.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoadingAudio) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Listen to ${word.japanese}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = word.japanese,
                    fontFamily = NotoSansJp,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val readingLine = buildString {
                    if (word.kana.isNotBlank() && word.kana != word.japanese) {
                        append(word.kana)
                    }
                    if (word.romaji.isNotBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append(word.romaji)
                    }
                }
                if (readingLine.isNotEmpty()) {
                    Text(
                        text = readingLine,
                        fontFamily = NotoSansJp,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = word.bangla,
                    fontFamily = NotoSansBangla,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DuoGreen
                )
            }

            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_word_${word.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit word",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_word_${word.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete word",
                        tint = SakuraCoral
                    )
                }
            }
        }
    }
}

package com.example.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AudioPlaybackState
import com.example.ai.JapaneseAudioPlayer
import com.example.data.VocabRepository
import com.example.data.VocabWordEntity
import com.example.domain.QuizDirection
import com.example.domain.QuizEngine
import com.example.domain.QuizOption
import com.example.domain.QuizQuestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AnswerFeedback(
    val selectedOptionIndex: Int,
    val isCorrect: Boolean,
    val xpAwarded: Int
)

sealed interface QuizUiState {
    data object Loading : QuizUiState
    data class Empty(val message: String) : QuizUiState
    data class Active(
        val deckTitle: String,
        val lessonLabel: String?,
        val currentQuestion: QuizQuestion,
        val currentIndex: Int,
        val totalQuestions: Int,
        val xp: Int,
        val streak: Int,
        val bestStreak: Int,
        val feedback: AnswerFeedback?
    ) : QuizUiState

    data class Summary(
        val deckTitle: String,
        val completedLessonNumber: Int?,
        val nextLessonIndex: Int?,
        val nextLessonWordRange: String?,
        val totalAnswered: Int,
        val correctCount: Int,
        val accuracyPercent: Int,
        val xpEarned: Int,
        val bestStreak: Int,
        val missedWords: List<VocabWordEntity>
    ) : QuizUiState
}

class QuizViewModel(
    private val deckId: Long,
    private val initialMistakesOnly: Boolean,
    private val initialLessonIndex: Int,
    private val repository: VocabRepository,
    private val audioPlayer: JapaneseAudioPlayer
) : ViewModel() {

    private val _uiState = MutableStateFlow<QuizUiState>(QuizUiState.Loading)
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    private var deckTitle: String = ""
    private var allDeckWords: List<VocabWordEntity> = emptyList()
    private var activeLessonIndex: Int = initialLessonIndex
    private var totalLessonsCount: Int = 0
    private var nextLessonRangeLabel: String? = null
    private var currentLessonLabel: String? = null

    private val queue = ArrayDeque<QuizQuestion>()
    private var completedCount = 0
    private var initialTotal = 0
    private var xp = 0
    private var streak = 0
    private var bestStreak = 0
    private var firstTryCorrect = 0
    private val missedWordsMap = LinkedHashMap<Long, VocabWordEntity>()
    private val reQueuedWordIds = HashSet<Long>()
    private var retryCounter = 0

    init {
        loadSession(
            mistakesOnly = initialMistakesOnly,
            lessonIndex = initialLessonIndex,
            explicitWords = null
        )
    }

    fun startNextLesson(nextIdx: Int) {
        loadSession(mistakesOnly = false, lessonIndex = nextIdx, explicitWords = null)
    }

    fun restartCurrentSession() {
        loadSession(mistakesOnly = false, lessonIndex = activeLessonIndex, explicitWords = null)
    }

    fun practiceMissedWordsAgain() {
        val missed = missedWordsMap.values.toList()
        if (missed.isNotEmpty()) {
            loadSession(mistakesOnly = true, lessonIndex = -1, explicitWords = missed)
        }
    }

    private fun loadSession(
        mistakesOnly: Boolean,
        lessonIndex: Int,
        explicitWords: List<VocabWordEntity>?
    ) {
        viewModelScope.launch {
            _uiState.value = QuizUiState.Loading
            val deckWithWords = repository.getDeckOnce(deckId)
            if (deckWithWords == null || deckWithWords.words.size < 2) {
                _uiState.value = QuizUiState.Empty(
                    "Add at least 2 words to this deck to start a quiz."
                )
                return@launch
            }

            deckTitle = deckWithWords.deck.title
            allDeckWords = deckWithWords.words
            val lessons = QuizEngine.splitIntoLessons(allDeckWords, QuizEngine.DEFAULT_LESSON_SIZE)
            totalLessonsCount = lessons.size
            activeLessonIndex = lessonIndex

            val questions: List<QuizQuestion> = when {
                !explicitWords.isNullOrEmpty() -> {
                    currentLessonLabel = "Mistake Review"
                    nextLessonRangeLabel = null
                    QuizEngine.buildIntensiveLessonQuestions(
                        lessonWords = explicitWords,
                        allDeckWords = allDeckWords,
                        repetitionsPerWord = 4
                    )
                }

                lessonIndex in lessons.indices -> {
                    val chunk = lessons[lessonIndex]
                    currentLessonLabel = "Lesson ${lessonIndex + 1} (${chunk.startWordNumber}–${chunk.endWordNumber})"
                    val nextChunk = lessons.getOrNull(lessonIndex + 1)
                    nextLessonRangeLabel = nextChunk?.let {
                        "Words ${it.startWordNumber}–${it.endWordNumber}"
                    }
                    QuizEngine.buildIntensiveLessonQuestions(
                        lessonWords = chunk.words,
                        allDeckWords = allDeckWords,
                        repetitionsPerWord = QuizEngine.DEFAULT_DRILL_REPETITIONS
                    )
                }

                mistakesOnly -> {
                    currentLessonLabel = "Mistake Review"
                    nextLessonRangeLabel = null
                    val missed = allDeckWords.filter { it.timesMissed > 0 }.ifEmpty { allDeckWords }
                    QuizEngine.buildSessionQuestions(missed, allDeckWords)
                }

                else -> {
                    currentLessonLabel = null
                    nextLessonRangeLabel = null
                    QuizEngine.buildSessionQuestions(allDeckWords, allDeckWords)
                }
            }

            queue.clear()
            queue.addAll(questions)
            completedCount = 0
            initialTotal = queue.size
            xp = 0
            streak = 0
            bestStreak = 0
            firstTryCorrect = 0
            missedWordsMap.clear()
            reQueuedWordIds.clear()
            retryCounter = 0

            emitCurrentQuestion()
        }
    }

    private fun emitCurrentQuestion() {
        val current = queue.firstOrNull()
        if (current == null) {
            val totalFirstPass = initialTotal.coerceAtLeast(1)
            val accuracy = ((firstTryCorrect.toFloat() / totalFirstPass) * 100f).toInt().coerceIn(0, 100)
            val completedLessonNum = if (activeLessonIndex >= 0) activeLessonIndex + 1 else null
            val nextIdx = if (activeLessonIndex >= 0 && activeLessonIndex + 1 < totalLessonsCount) {
                activeLessonIndex + 1
            } else {
                null
            }

            viewModelScope.launch {
                repository.updateDeckStudyStats(deckId, accuracy)
                if (completedLessonNum != null) {
                    repository.markLessonCompleted(deckId, completedLessonNum)
                }
            }

            _uiState.value = QuizUiState.Summary(
                deckTitle = deckTitle,
                completedLessonNumber = completedLessonNum,
                nextLessonIndex = nextIdx,
                nextLessonWordRange = nextLessonRangeLabel,
                totalAnswered = completedCount,
                correctCount = firstTryCorrect,
                accuracyPercent = accuracy,
                xpEarned = xp,
                bestStreak = bestStreak,
                missedWords = missedWordsMap.values.toList()
            )
            return
        }

        val totalSteps = completedCount + queue.size
        _uiState.value = QuizUiState.Active(
            deckTitle = deckTitle,
            lessonLabel = currentLessonLabel,
            currentQuestion = current,
            currentIndex = completedCount,
            totalQuestions = totalSteps,
            xp = xp,
            streak = streak,
            bestStreak = bestStreak,
            feedback = null
        )

        if (current.direction == QuizDirection.JAPANESE_TO_BANGLA) {
            audioPlayer.playPronunciation(
                current.targetWord.japanese,
                current.targetWord.kana
            )
        }
    }

    fun selectOption(optionIndex: Int, option: QuizOption) {
        val active = _uiState.value as? QuizUiState.Active ?: return
        if (active.feedback != null) return

        val question = active.currentQuestion
        val word = question.targetWord
        val isCorrect = option.isCorrect

        if (isCorrect) {
            streak += 1
            bestStreak = maxOf(bestStreak, streak)
            val bonus = if (streak >= 3) 5 else 0
            val awarded = 10 + bonus
            xp += awarded
            if (!question.isRetry) {
                firstTryCorrect += 1
            }
            _uiState.value = active.copy(
                xp = xp,
                streak = streak,
                bestStreak = bestStreak,
                feedback = AnswerFeedback(
                    selectedOptionIndex = optionIndex,
                    isCorrect = true,
                    xpAwarded = awarded
                )
            )
        } else {
            streak = 0
            missedWordsMap[word.id] = word
            _uiState.value = active.copy(
                streak = 0,
                feedback = AnswerFeedback(
                    selectedOptionIndex = optionIndex,
                    isCorrect = false,
                    xpAwarded = 0
                )
            )

            if (reQueuedWordIds.add(word.id)) {
                retryCounter += 1
                val retryQuestion = QuizEngine.createRetryQuestion(
                    targetWord = word,
                    previousDirection = question.direction,
                    allWords = allDeckWords,
                    retryIndex = retryCounter
                )
                val insertPos = minOf(queue.size, 3)
                val temp = queue.toMutableList()
                temp.add(insertPos, retryQuestion)
                queue.clear()
                queue.addAll(temp)
            }
        }

        if (question.direction == QuizDirection.BANGLA_TO_JAPANESE) {
            audioPlayer.playPronunciation(word.japanese, word.kana)
        }

        viewModelScope.launch {
            repository.recordWordAttempt(word.id, isCorrect)
        }
    }

    fun continueToNext() {
        val active = _uiState.value as? QuizUiState.Active ?: return
        if (active.feedback == null) return
        if (queue.isNotEmpty()) {
            queue.removeFirst()
            completedCount += 1
        }
        emitCurrentQuestion()
    }

    fun playWordAudio(word: VocabWordEntity) {
        audioPlayer.playPronunciation(word.japanese, word.kana)
    }

    fun wordAudioKey(word: VocabWordEntity): String =
        audioPlayer.wordKey(word.japanese, word.kana)

    override fun onCleared() {
        audioPlayer.stop()
        super.onCleared()
    }
}

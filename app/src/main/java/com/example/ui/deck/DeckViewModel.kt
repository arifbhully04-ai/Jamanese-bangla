package com.example.ui.deck

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AudioPlaybackState
import com.example.ai.JapaneseAudioPlayer
import com.example.data.DeckWithWords
import com.example.data.VocabRepository
import com.example.data.VocabWordEntity
import com.example.domain.LessonChunk
import com.example.domain.QuizEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeckUiState(
    val isLoading: Boolean = true,
    val deckWithWords: DeckWithWords? = null,
    val lessons: List<LessonChunk> = emptyList(),
    val completedLessonsCount: Int = 0,
    val searchQuery: String = "",
    val filteredWords: List<VocabWordEntity> = emptyList(),
    val missedWordCount: Int = 0
)

class DeckViewModel(
    private val deckId: Long,
    private val repository: VocabRepository,
    private val audioPlayer: JapaneseAudioPlayer
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")

    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    val uiState: StateFlow<DeckUiState> = combine(
        repository.observeDeck(deckId),
        searchQueryFlow
    ) { deckWithWords, query ->
        if (deckWithWords == null) {
            DeckUiState(isLoading = false, deckWithWords = null)
        } else {
            val trimmed = query.trim().lowercase()
            val filtered = if (trimmed.isEmpty()) {
                deckWithWords.words
            } else {
                deckWithWords.words.filter { word ->
                    word.japanese.lowercase().contains(trimmed) ||
                        word.kana.lowercase().contains(trimmed) ||
                        word.romaji.lowercase().contains(trimmed) ||
                        word.bangla.lowercase().contains(trimmed)
                }
            }
            val lessons = QuizEngine.splitIntoLessons(
                words = deckWithWords.words,
                lessonSize = QuizEngine.DEFAULT_LESSON_SIZE
            )
            val missedCount = deckWithWords.words.count { it.timesMissed > 0 }
            DeckUiState(
                isLoading = false,
                deckWithWords = deckWithWords,
                lessons = lessons,
                completedLessonsCount = deckWithWords.deck.completedLessonsCount.coerceIn(0, lessons.size),
                searchQuery = query,
                filteredWords = filtered,
                missedWordCount = missedCount
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DeckUiState(isLoading = true)
    )

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun playWord(word: VocabWordEntity) {
        audioPlayer.playPronunciation(word.japanese, word.kana)
    }

    fun wordAudioKey(word: VocabWordEntity): String =
        audioPlayer.wordKey(word.japanese, word.kana)

    fun saveWord(
        existingWord: VocabWordEntity?,
        japanese: String,
        kana: String,
        romaji: String,
        bangla: String
    ) {
        viewModelScope.launch {
            repository.addOrUpdateWord(
                deckId = deckId,
                existingWord = existingWord,
                japanese = japanese,
                kana = kana,
                romaji = romaji,
                bangla = bangla
            )
        }
    }

    fun deleteWord(wordId: Long) {
        viewModelScope.launch {
            repository.deleteWord(wordId)
        }
    }
}

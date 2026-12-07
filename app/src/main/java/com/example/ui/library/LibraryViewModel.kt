package com.example.ui.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeckWithWords
import com.example.data.VocabRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PdfImportState {
    data object Idle : PdfImportState
    data class Extracting(val fileName: String) : PdfImportState
    data class Error(val message: String) : PdfImportState
}

class LibraryViewModel(
    private val repository: VocabRepository,
    appContext: Context
) : ViewModel() {

    val decks: StateFlow<List<DeckWithWords>> = repository.allDecks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _importState = MutableStateFlow<PdfImportState>(PdfImportState.Idle)
    val importState: StateFlow<PdfImportState> = _importState.asStateFlow()

    private val _newlyCreatedDeckId = MutableStateFlow<Long?>(null)
    val newlyCreatedDeckId: StateFlow<Long?> = _newlyCreatedDeckId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedN5Lesson1DeckIfNeeded(appContext)
        }
    }

    fun importPdf(uri: Uri, contentResolver: ContentResolver, displayNameHint: String) {
        if (_importState.value is PdfImportState.Extracting) return
        viewModelScope.launch {
            _importState.value = PdfImportState.Extracting(displayNameHint)
            try {
                val newDeckId = repository.importDeckFromPdf(uri, contentResolver)
                _importState.value = PdfImportState.Idle
                _newlyCreatedDeckId.value = newDeckId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _importState.value = PdfImportState.Error(
                    e.message ?: "Failed to extract Japanese vocabulary from this PDF."
                )
            }
        }
    }

    fun importImage(uri: Uri, contentResolver: ContentResolver, displayNameHint: String) {
        if (_importState.value is PdfImportState.Extracting) return
        viewModelScope.launch {
            _importState.value = PdfImportState.Extracting(displayNameHint)
            try {
                val newDeckId = repository.importDeckFromImage(uri, contentResolver)
                _importState.value = PdfImportState.Idle
                _newlyCreatedDeckId.value = newDeckId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _importState.value = PdfImportState.Error(
                    e.message ?: "Failed to extract Japanese vocabulary from this image."
                )
            }
        }
    }

    fun consumeNewlyCreatedDeckId() {
        _newlyCreatedDeckId.value = null
    }

    fun clearImportError() {
        if (_importState.value is PdfImportState.Error) {
            _importState.value = PdfImportState.Idle
        }
    }

    fun renameDeck(deckId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameDeck(deckId, newTitle)
        }
    }

    fun deleteDeck(deckId: Long) {
        viewModelScope.launch {
            repository.deleteDeck(deckId)
        }
    }
}

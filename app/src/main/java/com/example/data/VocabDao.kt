package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabDao {
    @Transaction
    @Query("SELECT * FROM vocab_decks ORDER BY createdAtMillis DESC")
    fun observeAllDecksWithWords(): Flow<List<DeckWithWords>>

    @Transaction
    @Query("SELECT * FROM vocab_decks WHERE id = :deckId")
    fun observeDeckWithWords(deckId: Long): Flow<DeckWithWords?>

    @Transaction
    @Query("SELECT * FROM vocab_decks WHERE id = :deckId")
    suspend fun getDeckWithWordsOnce(deckId: Long): DeckWithWords?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: VocabDeckEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(words: List<VocabWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: VocabWordEntity): Long

    @Update
    suspend fun updateDeck(deck: VocabDeckEntity)

    @Query("UPDATE vocab_decks SET title = :title WHERE id = :deckId")
    suspend fun renameDeck(deckId: Long, title: String)

    @Query("DELETE FROM vocab_decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: Long)

    @Query("DELETE FROM vocab_words WHERE id = :wordId")
    suspend fun deleteWordById(wordId: Long)

    @Query(
        """
        UPDATE vocab_words
        SET timesCorrect = timesCorrect + CASE WHEN :isCorrect THEN 1 ELSE 0 END,
            timesMissed = timesMissed + CASE WHEN :isCorrect THEN 0 ELSE 1 END
        WHERE id = :wordId
        """
    )
    suspend fun recordWordAttempt(wordId: Long, isCorrect: Boolean)

    @Query(
        """
        UPDATE vocab_decks
        SET lastStudiedAtMillis = :timestamp,
            bestAccuracyPercent = CASE
                WHEN bestAccuracyPercent IS NULL OR :accuracy > bestAccuracyPercent THEN :accuracy
                ELSE bestAccuracyPercent
            END
        WHERE id = :deckId
        """
    )
    suspend fun updateDeckStudyStats(deckId: Long, timestamp: Long, accuracy: Int)

    @Query(
        """
        UPDATE vocab_decks
        SET completedLessonsCount = CASE
            WHEN completedLessonsCount < :completedCount THEN :completedCount
            ELSE completedLessonsCount
        END
        WHERE id = :deckId
        """
    )
    suspend fun markLessonCompleted(deckId: Long, completedCount: Int)

    @Transaction
    suspend fun insertDeckWithWords(deck: VocabDeckEntity, words: List<VocabWordEntity>): Long {
        val deckId = insertDeck(deck)
        if (words.isNotEmpty()) {
            insertWords(words.map { it.copy(deckId = deckId) })
        }
        return deckId
    }
}

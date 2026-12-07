package com.example

import com.example.data.VocabWordEntity
import com.example.domain.QuizDirection
import com.example.domain.QuizEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizEngineTest {

    private fun sampleWords(count: Int): List<VocabWordEntity> =
        (1..count).map { i ->
            VocabWordEntity(
                id = i.toLong(),
                deckId = 1L,
                externalId = "w$i",
                japanese = "単語$i",
                kana = "たんご$i",
                romaji = "tango$i",
                bangla = "শব্দ $i"
            )
        }

    @Test
    fun splitIntoLessons_chunksWordsIntoGroupsOfFive() {
        val words = sampleWords(13)
        val lessons = QuizEngine.splitIntoLessons(words, lessonSize = 5)

        assertEquals(3, lessons.size)
        assertEquals(5, lessons[0].words.size)
        assertEquals(1, lessons[0].startWordNumber)
        assertEquals(5, lessons[0].endWordNumber)

        assertEquals(5, lessons[1].words.size)
        assertEquals(6, lessons[1].startWordNumber)
        assertEquals(10, lessons[1].endWordNumber)

        assertEquals(3, lessons[2].words.size)
        assertEquals(11, lessons[2].startWordNumber)
        assertEquals(13, lessons[2].endWordNumber)
    }

    @Test
    fun buildIntensiveLessonQuestions_drillsEachWordEightTimesInMixedDirections() {
        val allWords = sampleWords(12)
        val lessonWords = allWords.take(5)
        val questions = QuizEngine.buildIntensiveLessonQuestions(
            lessonWords = lessonWords,
            allDeckWords = allWords,
            repetitionsPerWord = 8,
            random = Random(2026)
        )

        assertEquals(40, questions.size)

        // Every word appears exactly 8 times (4 JP->BN, 4 BN->JP)
        lessonWords.forEach { word ->
            val wordQuestions = questions.filter { it.targetWord.id == word.id }
            assertEquals(8, wordQuestions.size)
            assertEquals(4, wordQuestions.count { it.direction == QuizDirection.JAPANESE_TO_BANGLA })
            assertEquals(4, wordQuestions.count { it.direction == QuizDirection.BANGLA_TO_JAPANESE })
        }

        // No identical word back-to-back
        for (i in 1 until questions.size) {
            assertNotEquals(questions[i - 1].targetWord.id, questions[i].targetWord.id)
        }
    }

    @Test
    fun buildSessionQuestions_generatesFourUniqueOptionsWhenEnoughWordsExist() {
        val words = sampleWords(6)
        val questions = QuizEngine.buildSessionQuestions(words, words, Random(42))

        assertEquals(6, questions.size)
        questions.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(1, q.options.count { it.isCorrect })
            assertEquals(4, q.options.map { it.primaryText }.distinct().size)
        }
    }

    @Test
    fun buildSessionQuestions_adaptsGracefullyWhenFewerThanFourWordsExist() {
        val words = sampleWords(2)
        val questions = QuizEngine.buildSessionQuestions(words, words, Random(7))

        assertEquals(2, questions.size)
        questions.forEach { q ->
            assertEquals(2, q.options.size)
            assertEquals(1, q.options.count { it.isCorrect })
        }
    }

    @Test
    fun createRetryQuestion_flipsDirectionAndMarksRetry() {
        val words = sampleWords(5)
        val retry = QuizEngine.createRetryQuestion(
            targetWord = words.first(),
            previousDirection = QuizDirection.JAPANESE_TO_BANGLA,
            allWords = words,
            retryIndex = 1,
            random = Random(99)
        )

        assertTrue(retry.isRetry)
        assertEquals(QuizDirection.BANGLA_TO_JAPANESE, retry.direction)
        assertEquals(4, retry.options.size)
        assertEquals(1, retry.options.count { it.isCorrect && it.wordId == words.first().id })
    }
}

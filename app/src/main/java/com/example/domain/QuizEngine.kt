package com.example.domain

import com.example.data.VocabWordEntity
import kotlin.random.Random

enum class QuizDirection {
    JAPANESE_TO_BANGLA,
    BANGLA_TO_JAPANESE
}

data class QuizOption(
    val wordId: Long,
    val primaryText: String,
    val secondaryText: String? = null,
    val tertiaryText: String? = null,
    val isCorrect: Boolean
)

data class QuizQuestion(
    val questionId: String,
    val targetWord: VocabWordEntity,
    val direction: QuizDirection,
    val options: List<QuizOption>,
    val isRetry: Boolean = false,
    val wordAttemptNumber: Int = 1,
    val wordTotalTarget: Int = 1
)

data class LessonChunk(
    val lessonIndex: Int,
    val words: List<VocabWordEntity>,
    val startWordNumber: Int,
    val endWordNumber: Int
)

object QuizEngine {

    const val DEFAULT_LESSON_SIZE = 5
    const val DEFAULT_DRILL_REPETITIONS = 8

    fun splitIntoLessons(
        words: List<VocabWordEntity>,
        lessonSize: Int = DEFAULT_LESSON_SIZE
    ): List<LessonChunk> {
        if (words.isEmpty()) return emptyList()
        val safeSize = lessonSize.coerceAtLeast(1)
        return words.chunked(safeSize).mapIndexed { idx, chunk ->
            val start = idx * safeSize + 1
            val end = start + chunk.size - 1
            LessonChunk(
                lessonIndex = idx,
                words = chunk,
                startWordNumber = start,
                endWordNumber = end
            )
        }
    }

    /**
     * Builds an intensive drill session where each word in [lessonWords] is quizzed
     * [repetitionsPerWord] times (e.g., 8 times, within 7-10), randomly mixing
     * Japanese->Bangla and Bangla->Japanese directions while avoiding back-to-back repeats
     * of the same word whenever possible.
     */
    fun buildIntensiveLessonQuestions(
        lessonWords: List<VocabWordEntity>,
        allDeckWords: List<VocabWordEntity>,
        repetitionsPerWord: Int = DEFAULT_DRILL_REPETITIONS,
        random: Random = Random.Default
    ): List<QuizQuestion> {
        if (lessonWords.isEmpty()) return emptyList()
        val reps = repetitionsPerWord.coerceAtLeast(1)
        val pool = if (allDeckWords.size >= lessonWords.size) allDeckWords else lessonWords

        // Prepare a balanced randomized direction list (half JP->BN, half BN->JP) per word
        val wordDirections = lessonWords.associate { word ->
            val dirs = (0 until reps).map { step ->
                if (step % 2 == 0) QuizDirection.JAPANESE_TO_BANGLA else QuizDirection.BANGLA_TO_JAPANESE
            }.shuffled(random)
            word.id to dirs
        }

        val result = ArrayList<QuizQuestion>(lessonWords.size * reps)
        var lastWordId: Long? = null

        for (round in 0 until reps) {
            val roundWords = lessonWords.shuffled(random).toMutableList()
            if (roundWords.size > 1 && roundWords.first().id == lastWordId) {
                val swapIdx = (1 until roundWords.size).random(random)
                val tmp = roundWords[0]
                roundWords[0] = roundWords[swapIdx]
                roundWords[swapIdx] = tmp
            }

            for (word in roundWords) {
                val direction = wordDirections[word.id]?.get(round) ?: QuizDirection.JAPANESE_TO_BANGLA
                result.add(
                    createQuestion(
                        questionId = "lesson_r${round}_${word.id}",
                        targetWord = word,
                        allWords = pool,
                        direction = direction,
                        isRetry = false,
                        wordAttemptNumber = round + 1,
                        wordTotalTarget = reps,
                        random = random
                    )
                )
                lastWordId = word.id
            }
        }

        return result
    }

    fun buildSessionQuestions(
        wordsToQuiz: List<VocabWordEntity>,
        allDeckWords: List<VocabWordEntity>,
        random: Random = Random.Default
    ): List<QuizQuestion> {
        if (wordsToQuiz.isEmpty()) return emptyList()
        val pool = if (allDeckWords.size >= wordsToQuiz.size) allDeckWords else wordsToQuiz
        return wordsToQuiz.shuffled(random).mapIndexed { index, word ->
            val direction = if (random.nextBoolean()) {
                QuizDirection.JAPANESE_TO_BANGLA
            } else {
                QuizDirection.BANGLA_TO_JAPANESE
            }
            createQuestion(
                questionId = "q_${index}_${word.id}",
                targetWord = word,
                allWords = pool,
                direction = direction,
                isRetry = false,
                random = random
            )
        }
    }

    fun createRetryQuestion(
        targetWord: VocabWordEntity,
        previousDirection: QuizDirection,
        allWords: List<VocabWordEntity>,
        retryIndex: Int,
        random: Random = Random.Default
    ): QuizQuestion {
        val nextDirection = if (previousDirection == QuizDirection.JAPANESE_TO_BANGLA) {
            QuizDirection.BANGLA_TO_JAPANESE
        } else {
            QuizDirection.JAPANESE_TO_BANGLA
        }
        return createQuestion(
            questionId = "retry_${retryIndex}_${targetWord.id}",
            targetWord = targetWord,
            allWords = allWords,
            direction = nextDirection,
            isRetry = true,
            random = random
        )
    }

    fun createQuestion(
        questionId: String,
        targetWord: VocabWordEntity,
        allWords: List<VocabWordEntity>,
        direction: QuizDirection,
        isRetry: Boolean = false,
        wordAttemptNumber: Int = 1,
        wordTotalTarget: Int = 1,
        random: Random = Random.Default
    ): QuizQuestion {
        val distractors = pickDistractors(targetWord, allWords, direction, maxCount = 3, random = random)
        val combined = (listOf(targetWord) + distractors).shuffled(random)

        val options = combined.map { word ->
            when (direction) {
                QuizDirection.JAPANESE_TO_BANGLA -> QuizOption(
                    wordId = word.id,
                    primaryText = word.bangla,
                    secondaryText = null,
                    tertiaryText = null,
                    isCorrect = word.id == targetWord.id
                )

                QuizDirection.BANGLA_TO_JAPANESE -> QuizOption(
                    wordId = word.id,
                    primaryText = word.japanese,
                    secondaryText = word.kana,
                    tertiaryText = word.romaji.ifBlank { null },
                    isCorrect = word.id == targetWord.id
                )
            }
        }

        return QuizQuestion(
            questionId = questionId,
            targetWord = targetWord,
            direction = direction,
            options = options,
            isRetry = isRetry,
            wordAttemptNumber = wordAttemptNumber,
            wordTotalTarget = wordTotalTarget
        )
    }

    private fun pickDistractors(
        target: VocabWordEntity,
        allWords: List<VocabWordEntity>,
        direction: QuizDirection,
        maxCount: Int,
        random: Random
    ): List<VocabWordEntity> {
        val seenKeys = HashSet<String>()
        seenKeys.add(optionKey(target, direction))

        val candidates = allWords
            .filter { it.id != target.id }
            .shuffled(random)

        val selected = ArrayList<VocabWordEntity>(maxCount)
        for (candidate in candidates) {
            val key = optionKey(candidate, direction)
            if (seenKeys.add(key)) {
                selected.add(candidate)
                if (selected.size == maxCount) break
            }
        }
        return selected
    }

    private fun optionKey(word: VocabWordEntity, direction: QuizDirection): String {
        return when (direction) {
            QuizDirection.JAPANESE_TO_BANGLA -> word.bangla.trim().lowercase()
            QuizDirection.BANGLA_TO_JAPANESE -> "${word.japanese.trim()}|${word.kana.trim()}"
        }
    }
}

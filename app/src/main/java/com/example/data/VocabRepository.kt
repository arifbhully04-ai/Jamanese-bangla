package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.example.ai.ExtractedDeckDto
import com.example.ai.GeminiVocabService
import kotlinx.coroutines.flow.Flow
import java.util.UUID

private const val PREFS_SEED = "kotoba_seed_prefs"
private const val KEY_SEEDED_N5_L1 = "seeded_n5_lesson_01_v1"

class VocabRepository(
    private val vocabDao: VocabDao,
    private val geminiVocabService: GeminiVocabService
) {
    val allDecks: Flow<List<DeckWithWords>> = vocabDao.observeAllDecksWithWords()

    fun observeDeck(deckId: Long): Flow<DeckWithWords?> = vocabDao.observeDeckWithWords(deckId)

    suspend fun getDeckOnce(deckId: Long): DeckWithWords? = vocabDao.getDeckWithWordsOnce(deckId)

    suspend fun importDeckFromPdf(uri: Uri, contentResolver: ContentResolver): Long {
        val extracted = geminiVocabService.extractVocabularyFromPdf(uri, contentResolver)
        return saveExtractedDeck(extracted)
    }

    suspend fun importDeckFromImage(uri: Uri, contentResolver: ContentResolver): Long {
        val extracted = geminiVocabService.extractVocabularyFromImage(uri, contentResolver)
        return saveExtractedDeck(extracted)
    }

    private suspend fun saveExtractedDeck(extracted: ExtractedDeckDto): Long {
        val now = System.currentTimeMillis()
        val deck = VocabDeckEntity(
            title = extracted.deckTitle,
            sourceFileName = extracted.sourceFileName,
            createdAtMillis = now
        )
        val entities = extracted.words.map { dto ->
            VocabWordEntity(
                deckId = 0L,
                externalId = dto.id,
                japanese = dto.japanese,
                kana = dto.kana,
                romaji = dto.romaji,
                bangla = dto.bangla,
                createdAtMillis = now
            )
        }
        return vocabDao.insertDeckWithWords(deck, entities)
    }

    suspend fun seedN5Lesson1DeckIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_SEED, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEDED_N5_L1, false)) return

        val now = System.currentTimeMillis()
        val deck = VocabDeckEntity(
            title = "N5 Lesson 01 - Vocabulary",
            sourceFileName = "N5_Lesson_01_Vocabulary.jpg",
            createdAtMillis = now
        )
        val rawRows = listOf(
            Triple("おはようございます", "ohayou gozaimasu", "শুভ সকাল"),
            Triple("こんにちは", "konnichiwa", "শুভ অপরাহ্ন, হ্যালো"),
            Triple("こんばんは", "konbanwa", "শুভ সন্ধ্যা"),
            Triple("おやすみなさい", "oyasuminasai", "শুভরাত্রি"),
            Triple("どうもありがとうございます", "doumo arigatou gozaimasu", "অনেক অনেক ধন্যবাদ"),
            Triple("どういたしまして", "douitashimashite", "আপনাকে স্বাগতম"),
            Triple("いただきます", "itadakimasu", "খাওয়ার শুরুতে বলতে হয়"),
            Triple("ごちそうさまでした", "gochisousama deshita", "খাওয়ার শেষে বলতে হয়"),
            Triple("では／じゃ、おげんきで", "dewa / ja, ogenki de", "তাহলে ভালো থেকো"),
            Triple("おだいじに", "odaijini", "যত্ন নিয়ো"),
            Triple("きをつけてください", "ki o tsukete kudasai", "সতর্ক থেকো (গাড়ি, মানুষ, বস্তু সম্পর্কে)"),
            Triple("おねがいします", "onegaishimasu", "দয়া করে"),
            Triple("ただいま", "tadaima", "আমি বাড়ি আসছি"),
            Triple("おかえりなさい", "okaerinasai", "বাড়িতে স্বাগতম"),
            Triple("いってらっしゃい", "itterasshai", "যাও এবং ফিরে এসো"),
            Triple("いってきます／いってまいります", "ittekimasu / ittemairimasu", "আমি যাবো এবং ফিরে আসবো"),
            Triple("しつれいですが", "shitsurei desu ga", "দুঃখিত, বিরক্ত করার জন্য"),
            Triple("さよなら", "sayonara", "শুভবিদায়"),
            Triple("すみません", "sumimasen", "দুঃখিত / হ্যালো"),
            Triple("ごめんなさい", "gomennasai", "দুঃখিত (বড় ভুল করলে)"),
            Triple("はじめまして", "hajimemashite", "অপরিচিত কারো সাথে প্রথম দেখায় বলতে হয়"),
            Triple("いらっしゃい", "irasshai", "স্বাগতম (কারো বাড়িতে বেড়াতে গেলে বলবে)"),
            Triple("いらっしゃいませ", "irasshaimase", "স্বাগতম (দোকান বা রেস্টুরেন্টে)"),
            Triple("がんばってください", "ganbatte kudasai", "সর্বোচ্চ চেষ্টা করে যাও"),
            Triple("はい、がんばります", "hai, ganbarimasu", "হ্যাঁ, সর্বোচ্চ চেষ্টা করতেছি"),
            Triple("じゃまたあした", "ja mata ashita", "পরে আবার দেখা হবে (আগামীকাল)"),
            Triple("ごめんください", "gomen kudasai", "ভেতরে আসতে পারি / বাড়িতে কেউ আছেন?"),
            Triple("どうぞおあがりください", "douzo oagari kudasai", "দয়া করে ভেতরে আসুন")
        )

        val words = rawRows.mapIndexed { idx, (jp, romaji, bn) ->
            VocabWordEntity(
                deckId = 0L,
                externalId = "n5_l1_${idx + 1}",
                japanese = jp,
                kana = jp,
                romaji = romaji,
                bangla = bn,
                createdAtMillis = now + idx
            )
        }
        vocabDao.insertDeckWithWords(deck, words)
        prefs.edit().putBoolean(KEY_SEEDED_N5_L1, true).apply()
    }

    suspend fun addOrUpdateWord(
        deckId: Long,
        existingWord: VocabWordEntity?,
        japanese: String,
        kana: String,
        romaji: String,
        bangla: String
    ) {
        val entity = existingWord?.copy(
            japanese = japanese.trim(),
            kana = kana.trim().ifBlank { japanese.trim() },
            romaji = romaji.trim(),
            bangla = bangla.trim()
        ) ?: VocabWordEntity(
            deckId = deckId,
            externalId = UUID.randomUUID().toString(),
            japanese = japanese.trim(),
            kana = kana.trim().ifBlank { japanese.trim() },
            romaji = romaji.trim(),
            bangla = bangla.trim()
        )
        vocabDao.upsertWord(entity)
    }

    suspend fun deleteWord(wordId: Long) = vocabDao.deleteWordById(wordId)

    suspend fun renameDeck(deckId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            vocabDao.renameDeck(deckId, trimmed)
        }
    }

    suspend fun deleteDeck(deckId: Long) = vocabDao.deleteDeckById(deckId)

    suspend fun recordWordAttempt(wordId: Long, isCorrect: Boolean) =
        vocabDao.recordWordAttempt(wordId, isCorrect)

    suspend fun updateDeckStudyStats(deckId: Long, accuracyPercent: Int) =
        vocabDao.updateDeckStudyStats(deckId, System.currentTimeMillis(), accuracyPercent)

    suspend fun markLessonCompleted(deckId: Long, completedLessonNumber: Int) =
        vocabDao.markLessonCompleted(deckId, completedLessonNumber)
}

package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "vocab_decks")
data class VocabDeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceFileName: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastStudiedAtMillis: Long? = null,
    val bestAccuracyPercent: Int? = null,
    val completedLessonsCount: Int = 0
)

@Entity(
    tableName = "vocab_words",
    foreignKeys = [
        ForeignKey(
            entity = VocabDeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["deckId"])]
)
data class VocabWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val deckId: Long,
    val externalId: String,
    val japanese: String,
    val kana: String,
    val romaji: String,
    val bangla: String,
    val timesCorrect: Int = 0,
    val timesMissed: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class DeckWithWords(
    @Embedded val deck: VocabDeckEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "deckId"
    )
    val words: List<VocabWordEntity>
)

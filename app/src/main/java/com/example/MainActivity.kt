package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.GeminiVocabService
import com.example.ai.JapaneseAudioPlayer
import com.example.ai.configureAppCheck
import com.example.data.AppDatabase
import com.example.data.VocabRepository
import com.example.domain.QuizEngine
import com.example.ui.deck.DeckScreen
import com.example.ui.deck.DeckViewModel
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.quiz.QuizScreen
import com.example.ui.quiz.QuizViewModel
import com.example.ui.theme.KotobaTheme

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_DECK = "deck/{deckId}"
private const val ROUTE_QUIZ = "quiz/{deckId}?mistakesOnly={mistakesOnly}&lessonIndex={lessonIndex}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val vocabService = GeminiVocabService()
        val repository = VocabRepository(database.vocabDao(), vocabService)

        setContent {
            val audioPlayer = remember { JapaneseAudioPlayer(applicationContext) }
            DisposableEffect(Unit) {
                onDispose {
                    audioPlayer.release()
                }
            }

            KotobaTheme {
                KotobaAppNavigation(
                    repository = repository,
                    audioPlayer = audioPlayer
                )
            }
        }
    }
}

@Composable
private fun KotobaAppNavigation(
    repository: VocabRepository,
    audioPlayer: JapaneseAudioPlayer
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_LIBRARY
    ) {
        composable(ROUTE_LIBRARY) {
            val appContext = LocalContext.current.applicationContext
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { LibraryViewModel(repository, appContext) }
                }
            )
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenDeck = { deckId ->
                    navController.navigate("deck/$deckId")
                },
                onStartQuiz = { deckId, activeLessonIndex ->
                    navController.navigate("quiz/$deckId?mistakesOnly=false&lessonIndex=$activeLessonIndex")
                }
            )
        }

        composable(
            route = ROUTE_DECK,
            arguments = listOf(navArgument("deckId") { type = NavType.LongType })
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getLong("deckId") ?: 0L
            val deckViewModel: DeckViewModel = viewModel(
                key = "deck_$deckId",
                factory = viewModelFactory {
                    initializer { DeckViewModel(deckId, repository, audioPlayer) }
                }
            )
            DeckScreen(
                viewModel = deckViewModel,
                onBack = { navController.popBackStack() },
                onStartLesson = { lessonIdx ->
                    navController.navigate("quiz/$deckId?mistakesOnly=false&lessonIndex=$lessonIdx")
                },
                onStartFullQuiz = { mistakesOnly ->
                    navController.navigate("quiz/$deckId?mistakesOnly=$mistakesOnly&lessonIndex=-1")
                }
            )
        }

        composable(
            route = ROUTE_QUIZ,
            arguments = listOf(
                navArgument("deckId") { type = NavType.LongType },
                navArgument("mistakesOnly") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("lessonIndex") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getLong("deckId") ?: 0L
            val mistakesOnly = backStackEntry.arguments?.getBoolean("mistakesOnly") ?: false
            val lessonIndex = backStackEntry.arguments?.getInt("lessonIndex") ?: -1
            val quizViewModel: QuizViewModel = viewModel(
                key = "quiz_${deckId}_${mistakesOnly}_$lessonIndex",
                factory = viewModelFactory {
                    initializer {
                        QuizViewModel(
                            deckId = deckId,
                            initialMistakesOnly = mistakesOnly,
                            initialLessonIndex = lessonIndex,
                            repository = repository,
                            audioPlayer = audioPlayer
                        )
                    }
                }
            )
            QuizScreen(
                viewModel = quizViewModel,
                onClose = { navController.popBackStack() }
            )
        }
    }
}

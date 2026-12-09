package com.rus07.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rus07.app.ui.screens.alphabet.AlphabetScreen
import com.rus07.app.ui.screens.caselab.CaseLabScreen
import com.rus07.app.ui.screens.crossroads.CrossroadsScreen
import com.rus07.app.ui.screens.exam.ExamScreen
import com.rus07.app.ui.screens.expansion.ExpansionScreen
import com.rus07.app.ui.screens.grammar.GrammarScreen
import com.rus07.app.ui.screens.home.HomeScreen
import com.rus07.app.ui.screens.lesson.LessonPlayerScreen
import com.rus07.app.ui.screens.lessons.LessonsScreen
import com.rus07.app.ui.screens.quiz.QuizScreen
import com.rus07.app.ui.screens.reader.ReaderScreen
import com.rus07.app.ui.screens.review.ReviewScreen
import com.rus07.app.ui.screens.settings.SettingsScreen
import com.rus07.app.ui.screens.vocab.VocabScreen

object Routes {
    const val HOME = "home"
    const val LESSONS = "lessons?level={level}"
    const val VOCAB = "vocab"
    const val SETTINGS = "settings"
    const val LESSON_PLAYER = "lesson/{lessonId}"
    const val EXPANSION = "expansion"
    const val QUIZ = "quiz?lessonId={lessonId}&dictLevel={dictLevel}"
    const val GRAMMAR = "grammar?sectionId={sectionId}"
    const val ALPHABET = "alphabet"
    const val REVIEW = "review"
    const val CASE_LAB = "case_lab"
    const val READER = "reader"
    const val EXAM = "exam"
    const val CROSSROADS = "crossroads?id={id}&targetLevel={targetLevel}"

    fun lesson(id: String): String = "lesson/$id"
    fun lessons(level: String? = null): String = if (level == null) "lessons" else "lessons?level=$level"
    fun quiz(lessonId: String? = null, dictLevel: String? = null): String = when {
        lessonId != null -> "quiz?lessonId=$lessonId"
        dictLevel != null -> "quiz?dictLevel=$dictLevel"
        else -> "quiz"
    }
    fun grammar(sectionId: String? = null): String = if (sectionId == null) "grammar" else "grammar?sectionId=$sectionId"
    fun crossroads(id: String? = null, targetLevel: String? = null): String = when {
        id != null && targetLevel != null -> "crossroads?id=$id&targetLevel=$targetLevel"
        id != null -> "crossroads?id=$id"
        targetLevel != null -> "crossroads?targetLevel=$targetLevel"
        else -> "crossroads"
    }
}

private data class BottomNavTab(
    val routePattern: String,
    val navigateRoute: String,
    val icon: ImageVector,
    val label: String
)

private val TopLevelTabs = listOf(
    BottomNavTab(Routes.HOME, Routes.HOME, Icons.Filled.Home, "Home"),
    BottomNavTab(Routes.LESSONS, Routes.lessons(), Icons.AutoMirrored.Filled.FormatListBulleted, "Topics"),
    BottomNavTab(Routes.VOCAB, Routes.VOCAB, Icons.Filled.Translate, "Practice"),
    BottomNavTab(Routes.SETTINGS, Routes.SETTINGS, Icons.Filled.Settings, "Settings")
)

private val TopLevelRouteSet = TopLevelTabs.map { it.routePattern }.toSet()

@Composable
fun Rus07App() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in TopLevelRouteSet

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    TopLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.routePattern
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    nav.navigate(tab.navigateRoute) {
                                        popUpTo(nav.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onLevelClick = { level ->
                        nav.navigate(Routes.lessons(level)) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onLessonClick = { lessonId -> nav.navigate(Routes.lesson(lessonId)) },
                    onPracticeClick = {
                        nav.navigate(Routes.VOCAB) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onExpansionClick = { nav.navigate(Routes.EXPANSION) },
                    onQuizClick = { nav.navigate(Routes.quiz()) },
                    onGrammarClick = { nav.navigate(Routes.grammar()) },
                    onAlphabetClick = { nav.navigate(Routes.ALPHABET) },
                    onReviewClick = { nav.navigate(Routes.REVIEW) },
                    onCaseLabClick = { nav.navigate(Routes.CASE_LAB) },
                    onReaderClick = { nav.navigate(Routes.READER) },
                    onExamClick = { nav.navigate(Routes.EXAM) },
                    onCrossroadsClick = { id, targetLevel ->
                        nav.navigate(Routes.crossroads(id = id, targetLevel = targetLevel))
                    }
                )
            }
            composable(
                route = Routes.LESSONS,
                arguments = listOf(
                    navArgument("level") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                LessonsScreen(
                    initialLevel = entry.arguments?.getString("level"),
                    onLessonClick = { nav.navigate(Routes.lesson(it)) },
                    onOpenCrossroads = { id, targetLevel ->
                        nav.navigate(Routes.crossroads(id = id, targetLevel = targetLevel))
                    }
                )
            }
            composable(Routes.VOCAB) {
                VocabScreen()
            }
            composable(Routes.SETTINGS) {
                SettingsScreen()
            }
            composable(Routes.LESSON_PLAYER) { entry ->
                LessonPlayerScreen(
                    lessonId = entry.arguments?.getString("lessonId").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onQuizLesson = { id -> nav.navigate(Routes.quiz(id)) },
                    onOpenGrammarSection = { secId -> nav.navigate(Routes.grammar(secId)) },
                    onOpenLesson = { nextId ->
                        nav.navigate(Routes.lesson(nextId)) {
                            popUpTo(Routes.LESSON_PLAYER) { inclusive = true }
                        }
                    },
                    onOpenCrossroad = { crId ->
                        nav.navigate(Routes.crossroads(id = crId)) {
                            popUpTo(Routes.LESSON_PLAYER) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.EXPANSION) {
                ExpansionScreen(
                    onBack = { nav.popBackStack() },
                    onQuizDictionaryLevel = { lvl -> nav.navigate(Routes.quiz(dictLevel = lvl)) }
                )
            }
            composable(
                route = Routes.QUIZ,
                arguments = listOf(
                    navArgument("lessonId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("dictLevel") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                QuizScreen(
                    initialLessonId = entry.arguments?.getString("lessonId"),
                    initialDictLevel = entry.arguments?.getString("dictLevel"),
                    onBack = { nav.popBackStack() },
                    onOpenLesson = { nextId ->
                        nav.navigate(Routes.lesson(nextId)) {
                            popUpTo(Routes.LESSON_PLAYER) { inclusive = true }
                        }
                    },
                    onOpenCrossroad = { crId ->
                        nav.navigate(Routes.crossroads(id = crId)) {
                            popUpTo(Routes.LESSON_PLAYER) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                route = Routes.GRAMMAR,
                arguments = listOf(
                    navArgument("sectionId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                GrammarScreen(
                    initialSectionId = entry.arguments?.getString("sectionId"),
                    onOpenAlphabet = { nav.navigate(Routes.ALPHABET) },
                    onOpenCaseLab = { nav.navigate(Routes.CASE_LAB) },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.ALPHABET) {
                AlphabetScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.REVIEW) {
                ReviewScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.CASE_LAB) {
                CaseLabScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.READER) {
                ReaderScreen(
                    onBack = { nav.popBackStack() },
                    onOpenCrossroads = { targetLevel ->
                        nav.navigate(Routes.crossroads(targetLevel = targetLevel))
                    }
                )
            }
            composable(Routes.EXAM) {
                ExamScreen(
                    onBack = { nav.popBackStack() },
                    onOpenCrossroads = { targetLevel ->
                        nav.navigate(Routes.crossroads(targetLevel = targetLevel))
                    }
                )
            }
            composable(
                route = Routes.CROSSROADS,
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("targetLevel") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                CrossroadsScreen(
                    initialCrossroadId = entry.arguments?.getString("id"),
                    targetLevelCode = entry.arguments?.getString("targetLevel"),
                    onBack = { nav.popBackStack() },
                    onOpenLevelTopics = { level ->
                        nav.navigate(Routes.lessons(level)) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onOpenLesson = { lessonId -> nav.navigate(Routes.lesson(lessonId)) },
                    onOpenGrammar = { grammarId -> nav.navigate(Routes.grammar(grammarId)) }
                )
            }
        }
    }
}

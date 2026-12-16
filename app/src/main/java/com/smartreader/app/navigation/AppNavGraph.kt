package com.smartreader.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.activity.ComponentActivity
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.screens.annotations.AnnotationsScreen
import com.smartreader.app.ui.screens.detail.BookDetailScreen
import com.smartreader.app.ui.screens.detail.readerRouteFor
import com.smartreader.app.ui.screens.home.HomeScreen
import com.smartreader.app.ui.screens.library.LibraryScreen
import com.smartreader.app.ui.screens.reader.PdfReaderScreen
import com.smartreader.app.ui.screens.reader.ReaderScreen

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val BOTTOM_TABS = listOf(
    BottomTab(Routes.HOME, "Início", Icons.Filled.Home),
    BottomTab(Routes.LIBRARY, "Biblioteca", Icons.Filled.Book),
    BottomTab(Routes.MUSIC, "Música", Icons.Filled.MusicNote),
    BottomTab(Routes.DRIVE, "Drive", Icons.Filled.Cloud),
    BottomTab(Routes.SETTINGS, "Configurações", Icons.Filled.Settings),
)

/**
 * Grafo de navegação principal com barra inferior.
 */
@Composable
fun AppNavGraph() {
    val nav = rememberNavController()
    val activity = LocalContext.current as ComponentActivity
    val appContext = LocalContext.current.applicationContext
    val vm: LibraryViewModel = viewModel(viewModelStoreOwner = activity)

    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isTopLevel = BOTTOM_TABS.any { it.route == currentRoute }

    fun openBook(book: BookEntity) {
        nav.navigate(Routes.bookDetail(book.id))
    }

    fun openReader(book: BookEntity) {
        // Música ambiente deste livro (se houver), iniciada junto com a leitura
        if (book.musicTrackUri != null) {
            appContext.startForegroundService(
                android.content.Intent(appContext, com.smartreader.app.audio.music.MusicService::class.java)
                    .setAction(com.smartreader.app.audio.music.MusicService.ACTION_PLAY)
                    .putExtra(com.smartreader.app.audio.music.MusicService.EXTRA_URI, book.musicTrackUri)
                    .putExtra(com.smartreader.app.audio.music.MusicService.EXTRA_VOLUME, book.musicVolume ?: 0.5f)
                    .putExtra(com.smartreader.app.audio.music.MusicService.EXTRA_TITLE, book.title)
            )
        }
        when (book.format) {
            "PDF" -> nav.navigate(Routes.readerPdf(book.id))
            "PPT", "PPTX", "XLS", "XLSX" -> nav.navigate(Routes.viewer(book.id))
            else -> nav.navigate(Routes.readerText(book.id))
        }
    }

    Scaffold(
        bottomBar = {
            if (isTopLevel) {
                NavigationBar {
                    BOTTOM_TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    vm = vm,
                    onOpenBook = { openBook(it) },
                    onContinueReading = { openReader(it) },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenSearch = { nav.navigate(Routes.SEARCH) },
                    onOpenLibrary = { nav.navigate(Routes.LIBRARY) },
                )
            }
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    vm = vm,
                    onOpenBook = { openBook(it) },
                )
            }
            composable(Routes.IMPORT) {
                LibraryScreen(vm = vm, onOpenBook = { openBook(it) })
            }
            composable(
                route = Routes.BOOK_DETAIL,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                BookDetailScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                    onOpenReader = { openReader(it) },
                    onOpenAnnotations = { nav.navigate(Routes.annotations(it)) },
                )
            }
            composable(Routes.MUSIC) {
                com.smartreader.app.ui.screens.music.MusicScreen(vm = vm)
            }
            composable(
                route = Routes.DYNAMIC_READING,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                com.smartreader.app.ui.screens.dynamic.DynamicReadingScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.DRIVE) {
                com.smartreader.app.ui.screens.drive.DriveScreen(vm = vm)
            }
            composable(Routes.HISTORY) {
                com.smartreader.app.ui.screens.history.HistoryScreen(
                    vm = vm,
                    onOpenBook = { openBook(it) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.SETTINGS) {
                com.smartreader.app.ui.screens.settings.SettingsScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onOpenDrive = { nav.navigate(Routes.DRIVE) },
                )
            }
            composable(Routes.SEARCH) {
                com.smartreader.app.ui.screens.search.SearchScreen(
                    vm = vm,
                    onOpenBook = { openBook(it) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                route = Routes.READER_TEXT,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                ReaderScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                    onOpenAnnotations = { nav.navigate(Routes.annotations(bookId)) },
                    onOpenDynamic = { nav.navigate(Routes.dynamic(bookId)) },
                    onStartTts = { chapter, para, charOffset ->
                        appContext.startForegroundService(
                            android.content.Intent(appContext, com.smartreader.app.audio.tts.TtsService::class.java)
                                .setAction(com.smartreader.app.audio.tts.TtsService.ACTION_PLAY)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_BOOK_ID, bookId)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_MODE, "text")
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_CHAPTER, chapter)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_PARAGRAPH, para)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_CHAR_OFFSET, charOffset)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_EXPLICIT_START, true)
                        )
                        vm.recordEvent(bookId, "TTS")
                    },
                )
            }
            composable(
                route = Routes.READER_PDF,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                PdfReaderScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                    onOpenAnnotations = { nav.navigate(Routes.annotations(bookId)) },
                    onStartTtsPage = { page ->
                        appContext.startForegroundService(
                            android.content.Intent(appContext, com.smartreader.app.audio.tts.TtsService::class.java)
                                .setAction(com.smartreader.app.audio.tts.TtsService.ACTION_PLAY)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_BOOK_ID, bookId)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_MODE, "pdf")
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_CHAPTER, page)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_CHAR_OFFSET, 0)
                                .putExtra(com.smartreader.app.audio.tts.TtsService.EXTRA_EXPLICIT_START, true)
                        )
                        vm.recordEvent(bookId, "TTS")
                    },
                )
            }
            composable(
                route = Routes.VIEWER_GENERIC,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                ReaderScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                    onOpenAnnotations = { nav.navigate(Routes.annotations(bookId)) },
                    onOpenDynamic = { nav.navigate(Routes.dynamic(bookId)) },
                    onStartTts = { _, _, _ -> vm.recordEvent(bookId, "TTS") },
                )
            }
            composable(
                route = Routes.ANNOTATIONS,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                AnnotationsScreen(
                    vm = vm,
                    bookId = bookId,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}

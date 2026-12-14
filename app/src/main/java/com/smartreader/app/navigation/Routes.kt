package com.smartreader.app.navigation

/** Rotas de navegação do aplicativo. */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val IMPORT = "import"
    const val MUSIC = "music"
    const val DYNAMIC_READING = "dynamic/{bookId}"
    const val DRIVE = "drive"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val BOOK_DETAIL = "book/{bookId}"
    const val READER_TEXT = "reader/text/{bookId}"
    const val READER_PDF = "reader/pdf/{bookId}"
    const val VIEWER_GENERIC = "viewer/{bookId}"
    const val ANNOTATIONS = "annotations/{bookId}"
    const val COLLECTIONS = "collections"
    const val PLAYLISTS = "playlists"

    fun bookDetail(bookId: Long) = "book/$bookId"
    fun readerText(bookId: Long) = "reader/text/$bookId"
    fun readerPdf(bookId: Long) = "reader/pdf/$bookId"
    fun viewer(bookId: Long) = "viewer/$bookId"
    fun annotations(bookId: Long) = "annotations/$bookId"
    fun dynamic(bookId: Long) = "dynamic/$bookId"
}

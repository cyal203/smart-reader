package com.smartreader.app.domain.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Motor de PDF: renderização fiel via PdfRenderer (Android nativo)
 * + OCR com ML Kit para extrair texto (pesquisa, narração e leitura
 * dinâmica) — inclusive de PDFs digitalizados.
 */
class PdfEngine(private val file: File) {

    private var renderer: PdfRenderer? = null
    private var descriptor: ParcelFileDescriptor? = null

    val pageCount: Int
        get() = synchronized(this) { openRenderer().pageCount }

    @Synchronized
    private fun openRenderer(): PdfRenderer {
        renderer?.let { return it }
        descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val r = PdfRenderer(descriptor!!)
        renderer = r
        return r
    }

    @Synchronized
    fun render(pageIndex: Int, maxWidth: Int, maxHeight: Int): Bitmap? {
        val r = openRenderer()
        if (pageIndex !in 0 until r.pageCount) return null
        r.openPage(pageIndex).use { page ->
            val scale = minOf(
                maxWidth.toFloat() / page.width,
                maxHeight.toFloat() / page.height,
            ).coerceAtLeast(0.1f)
            val w = (page.width * scale).toInt().coerceAtLeast(1)
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    @Synchronized
    fun close() {
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }

    // ---- Texto via OCR (cache em arquivo por página) ----

    private val textDir: File
        get() = File(file.parentFile, "pdftext_${file.nameWithoutExtension}").apply { mkdirs() }

    suspend fun textForPage(pageIndex: Int, context: Context): String = withContext(Dispatchers.IO) {
        val cache = File(textDir, "$pageIndex.txt")
        if (cache.exists()) return@withContext cache.readText()
        val bitmap = render(pageIndex, 1600, 2200) ?: return@withContext ""
        val text = recognize(bitmap)
        runCatching { cache.writeText(text) }
        text
    }

    private suspend fun recognize(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        try {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result -> cont.resume(result.text) }
                .addOnFailureListener { cont.resume("") }
        } catch (e: Exception) {
            cont.resume("")
        }
    }

    /** Texto de várias páginas (para pesquisa no documento). */
    suspend fun textRange(startPage: Int, endPage: Int, context: Context): String {
        val sb = StringBuilder()
        for (p in startPage..endPage.coerceAtMost(startPage + 30)) {
            val t = textForPage(p, context)
            if (t.isNotBlank()) {
                sb.append("— p.").append(p + 1).append(" —\n").append(t).append('\n')
            }
        }
        return sb.toString()
    }
}

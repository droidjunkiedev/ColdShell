package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfPageDraft(
    val id: Long,
    val sourceUri: Uri,
    val highContrastBw: Boolean = false
)

object PdfScanner {
    // Standard Letter-ish aspect at 150 DPI for crisp yet lightweight offline PDFs
    private const val PAGE_WIDTH = 1240
    private const val PAGE_HEIGHT = 1754

    fun pdfsDirectory(context: Context): File = File(context.filesDir, "pdfs")

    suspend fun exportPagesToPdf(
        context: Context,
        pages: List<PdfPageDraft>,
        documentTitle: String
    ): File = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "Add at least one page before exporting PDF" }

        val dir = pdfsDirectory(context).apply { mkdirs() }
        val safeTitle = documentTitle
            .trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(32)
            .ifBlank { "scan" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "${safeTitle}_$stamp.pdf")

        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, draft ->
                val raw = decodeDownsampled(context, draft.sourceUri, PAGE_WIDTH, PAGE_HEIGHT)
                    ?: throw IOException("Unable to decode page ${index + 1}")
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    val canvas: Canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val margin = 48
                    val maxW = PAGE_WIDTH - margin * 2
                    val maxH = PAGE_HEIGHT - margin * 2
                    val scale = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height)
                    val destW = (raw.width * scale).toInt()
                    val destH = (raw.height * scale).toInt()
                    val left = (PAGE_WIDTH - destW) / 2
                    val top = (PAGE_HEIGHT - destH) / 2

                    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                    if (draft.highContrastBw) {
                        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }
                        val contrast = 1.65f
                        val translate = (-0.5f * contrast + 0.5f) * 255f
                        val contrastMatrix = ColorMatrix(
                            floatArrayOf(
                                contrast, 0f, 0f, 0f, translate,
                                0f, contrast, 0f, 0f, translate,
                                0f, 0f, contrast, 0f, translate,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                        grayMatrix.postConcat(contrastMatrix)
                        paint.colorFilter = ColorMatrixColorFilter(grayMatrix)
                    }

                    canvas.drawBitmap(
                        raw,
                        null,
                        Rect(left, top, left + destW, top + destH),
                        paint
                    )
                    pdfDocument.finishPage(page)
                } finally {
                    raw.recycle()
                }
            }

            FileOutputStream(outFile).use { out ->
                pdfDocument.writeTo(out)
            }
        } finally {
            pdfDocument.close()
        }

        outFile
    }

    fun listSavedPdfs(context: Context): List<File> {
        val dir = pdfsDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deletePdf(file: File): Boolean = runCatching { file.exists() && file.delete() }.getOrDefault(false)

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Extracts a 1-based page range from an existing PDF URI, optionally rotates each page,
     * and writes the resulting PDF to `context.filesDir/pdfs/`.
     */
    suspend fun extractAndRotatePdfPages(
        context: Context,
        sourceUri: Uri,
        startPage1Based: Int,
        endPage1Based: Int,
        rotationDegrees: Int = 0,
        outputTitle: String = "extracted"
    ): File = withContext(Dispatchers.IO) {
        val dir = pdfsDirectory(context).apply { mkdirs() }
        val safeTitle = outputTitle.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "extracted" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "${safeTitle}_$stamp.pdf")

        val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
            ?: throw IOException("Unable to open source PDF")
        val renderer = android.graphics.pdf.PdfRenderer(pfd)
        val outDoc = PdfDocument()
        try {
            val total = renderer.pageCount
            require(total > 0) { "Source PDF has no pages" }
            val startIdx = (startPage1Based - 1).coerceIn(0, total - 1)
            val endIdx = (endPage1Based - 1).coerceIn(startIdx, total - 1)
            val normRot = ((rotationDegrees % 360) + 360) % 360

            var outNum = 1
            for (i in startIdx..endIdx) {
                renderer.openPage(i).use { page ->
                    val w = (page.width * 2).coerceIn(600, 1800)
                    val h = (page.height * (w.toFloat() / page.width.coerceAtLeast(1))).toInt().coerceIn(600, 2600)
                    val rendered = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    Canvas(rendered).drawColor(Color.WHITE)
                    page.render(rendered, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val finalBmp = if (normRot != 0) {
                        val m = android.graphics.Matrix().apply { postRotate(normRot.toFloat()) }
                        Bitmap.createBitmap(rendered, 0, 0, rendered.width, rendered.height, m, true).also {
                            if (it !== rendered) rendered.recycle()
                        }
                    } else {
                        rendered
                    }

                    try {
                        val info = PdfDocument.PageInfo.Builder(finalBmp.width, finalBmp.height, outNum++).create()
                        val outPage = outDoc.startPage(info)
                        outPage.canvas.drawBitmap(finalBmp, 0f, 0f, null)
                        outDoc.finishPage(outPage)
                    } finally {
                        finalBmp.recycle()
                    }
                }
            }
            FileOutputStream(outFile).use { outDoc.writeTo(it) }
            outFile
        } catch (e: Exception) {
            CrashLogger.logError("PdfScanner", "PDF extract/rotate failed", e)
            outFile.delete()
            throw e
        } finally {
            runCatching { outDoc.close() }
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }

    private fun decodeDownsampled(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
                sample *= 2
            }
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }
}

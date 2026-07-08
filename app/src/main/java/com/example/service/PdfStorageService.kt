package com.example.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.PdfTextBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class PdfStorageService {

    suspend fun saveEditedPdf(
        context: Context,
        originalUri: String?,
        totalPages: Int,
        editedTextLayers: Map<Int, List<PdfTextBlock>>,
        fallbackBitmaps: List<Bitmap>?
    ): File? = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()

        try {
            var originalRenderer: PdfRenderer? = null
            var parcelFileDescriptor: ParcelFileDescriptor? = null

            if (originalUri != null) {
                try {
                    val uri = Uri.parse(originalUri)
                    parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    if (parcelFileDescriptor != null) {
                        originalRenderer = PdfRenderer(parcelFileDescriptor)
                    }
                } catch (e: Exception) {
                    Log.e("PdfStorageService", "Failed to open original PDF renderer: ${e.message}")
                }
            }

            for (pageIndex in 0 until totalPages) {
                // Determine dimensions
                var pageWith = 595 // Standard A4 Width in PostScript points (1/72 inch)
                var pageHeight = 842 // Standard A4 Height

                var originalPage: PdfRenderer.Page? = null
                var bitmapBackground: Bitmap? = null

                if (originalRenderer != null && pageIndex < originalRenderer.pageCount) {
                    try {
                        originalPage = originalRenderer.openPage(pageIndex)
                        pageWith = originalPage.width
                        pageHeight = originalPage.height

                        // Render original page to bitmap to preserve layout perfectly
                        bitmapBackground = Bitmap.createBitmap(pageWith, pageHeight, Bitmap.Config.ARGB_8888)
                        bitmapBackground.eraseColor(Color.WHITE)
                        originalPage.render(bitmapBackground, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    } catch (e: Exception) {
                        Log.e("PdfStorageService", "Error rendering original page $pageIndex: ${e.message}")
                    }
                } else if (fallbackBitmaps != null && pageIndex < fallbackBitmaps.size) {
                    val fallback = fallbackBitmaps[pageIndex]
                    pageWith = fallback.width
                    pageHeight = fallback.height
                    bitmapBackground = fallback
                }

                val pageInfo = PdfDocument.PageInfo.Builder(pageWith, pageHeight, pageIndex + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                // 1. Draw background page image
                if (bitmapBackground != null) {
                    canvas.drawBitmap(bitmapBackground, 0f, 0f, null)
                } else {
                    canvas.drawColor(Color.WHITE)
                }

                // Close original page reference
                originalPage?.close()

                // 2. Draw edited/added text overlay blocks
                val blocks = editedTextLayers[pageIndex] ?: emptyList()
                for (block in blocks) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = block.fontSize * (pageWith / 600f) // Scale font size relative to rendered canvas width
                        color = Color.parseColor(block.colorHex)

                        // Font Style
                        val typefaceStyle = when {
                            block.isBold && block.isItalic -> Typeface.BOLD_ITALIC
                            block.isBold -> Typeface.BOLD
                            block.isItalic -> Typeface.ITALIC
                            else -> Typeface.NORMAL
                        }

                        val baseTypeface = when (block.fontFamily) {
                            "Serif" -> Typeface.SERIF
                            "Monospace" -> Typeface.MONOSPACE
                            "Cursive" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                            else -> Typeface.SANS_SERIF
                        }

                        typeface = Typeface.create(baseTypeface, typefaceStyle)
                        isUnderlineText = block.isUnderline
                        letterSpacing = block.letterSpacing / 10f
                    }

                    val blockX = block.xPercentage * pageWith
                    val blockY = block.yPercentage * pageHeight
                    val blockW = block.widthPercentage * pageWith

                    // Split lines by newline and draw
                    val lines = block.text.split("\n")
                    var currentY = blockY + paint.textSize // Offset y for first baseline

                    val bounds = Rect()

                    for (line in lines) {
                        var textX = blockX
                        if (block.alignment == "Center" || block.alignment == "Right") {
                            paint.getTextBounds(line, 0, line.length, bounds)
                            val lineWidth = bounds.width().toFloat()
                            if (block.alignment == "Center") {
                                textX = blockX + (blockW - lineWidth) / 2f
                            } else {
                                textX = blockX + blockW - lineWidth
                            }
                        }

                        canvas.drawText(line, textX, currentY, paint)
                        currentY += paint.textSize * block.lineHeight
                    }
                }

                pdfDocument.finishPage(page)
            }

            // Close original file
            originalRenderer?.close()
            parcelFileDescriptor?.close()

            // Save PDF to cache file
            val cacheFile = File(context.cacheDir, "edited_pdf_${System.currentTimeMillis()}.pdf")
            FileOutputStream(cacheFile).use { fos ->
                pdfDocument.writeTo(fos)
            }

            return@withContext cacheFile

        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to generate PDF document: ${e.message}", e)
            return@withContext null
        } finally {
            pdfDocument.close()
        }
    }

    suspend fun downloadPdfToPublicFolder(context: Context, pdfFile: File, displayName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val fileName = if (displayName.endsWith(".pdf")) displayName else "$displayName.pdf"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/PDFEditor")
                }

                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri).use { output ->
                        pdfFile.inputStream().use { input ->
                            input.copyTo(output!!)
                        }
                    }
                    return@withContext uri
                }
            } else {
                val targetDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "PDFEditor")
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }
                val targetFile = File(targetDir, fileName)
                pdfFile.copyTo(targetFile, overwrite = true)
                return@withContext Uri.fromFile(targetFile)
            }
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to save PDF to Downloads folder: ${e.message}", e)
        }
        return@withContext null
    }

    fun sharePdf(context: Context, pdfFile: File, displayName: String = "edited_document.pdf") {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, pdfFile)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Edited PDF: $displayName")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, "Share Edited PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to share PDF: ${e.message}", e)
        }
    }

    fun getFileNameFromUri(context: Context, uri: Uri): String {
        if (uri.toString().contains("raw/demo")) {
            return "Demo_Interactive_Doc.pdf"
        }
        var name = "Document.pdf"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to resolve file name: ${e.message}")
        }
        return name
    }

    fun getFileSizeFromUri(context: Context, uri: Uri): String {
        if (uri.toString().contains("raw/demo")) {
            return "45 KB"
        }
        var sizeBytes = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst()) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to resolve file size: ${e.message}")
        }

        if (sizeBytes <= 0) return "Unknown size"
        val kb = sizeBytes / 1024f
        val mb = kb / 1024f
        return if (mb >= 1.0f) {
            String.format("%.1f MB", mb)
        } else {
            String.format("%.0f KB", kb)
        }
    }

    fun copyUriToCache(context: Context, uri: Uri): File? {
        if (uri.toString().contains("raw/demo")) {
            return generateDemoPdfFile(context)
        }
        try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            if (inputStream != null) {
                val tempFile = File(context.cacheDir, "temp_editor_${System.currentTimeMillis()}.pdf")
                tempFile.outputStream().use { output ->
                    inputStream.copyTo(output)
                }
                return tempFile
            }
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Error copying uri to cache: ${e.message}")
        }
        return null
    }

    private fun generateDemoPdfFile(context: Context): File {
        val pdfDocument = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val file = File(context.cacheDir, "demo_template.pdf")

        // Draw a 2-page document
        for (pageIndex in 0..1) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            // Clear canvas
            canvas.drawColor(Color.WHITE)

            // Draw header bar
            paint.color = Color.parseColor("#1565C0") // Deep Blue
            canvas.drawRect(0f, 0f, 595f, 60f, paint)

            paint.color = Color.WHITE
            paint.textSize = 22f
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            canvas.drawText("PDF EDITOR STUDIO", 30f, 38f, paint)

            // Draw decorative divider lines
            paint.color = Color.parseColor("#BBDEFB")
            canvas.drawRect(30f, 130f, 565f, 133f, paint)

            paint.color = Color.parseColor("#CFD8DC")
            canvas.drawRect(30f, 740f, 565f, 742f, paint)

            pdfDocument.finishPage(page)
        }

        try {
            FileOutputStream(file).use { fos ->
                pdfDocument.writeTo(fos)
            }
        } catch (e: Exception) {
            Log.e("PdfStorageService", "Failed to write demo template PDF: ${e.message}")
        } finally {
            pdfDocument.close()
        }
        return file
    }
}

package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generatePdf(
        file: File,
        reportTitle: String,
        subtitle: String,
        summaryKpis: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        file.parentFile?.mkdirs()
        val document = PdfDocument()
        val pageWidth = 842 // A4 landscape for rich tables
        val pageHeight = 595
        val margin = 32f
        val usableWidth = pageWidth - margin * 2

        val headerBgPaint = Paint().apply { color = Color.parseColor("#D0111A") }
        val accentPaint = Paint().apply { color = Color.parseColor("#9E0B12") }
        val altRowPaint = Paint().apply { color = Color.parseColor("#FFF5F5") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#E5D0D3")
            strokeWidth = 1f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#FEE2E2")
            textSize = 11f
            isAntiAlias = true
        }
        val kpiLabelPaint = Paint().apply {
            color = Color.parseColor("#4B5563")
            textSize = 9.5f
            isAntiAlias = true
        }
        val kpiValuePaint = Paint().apply {
            color = Color.parseColor("#9E0B12")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val thPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tdPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 9f
            isAntiAlias = true
        }

        val colCount = headers.size.coerceAtLeast(1)
        val colWidth = usableWidth / colCount

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        fun drawBanner() {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 66f, headerBgPaint)
            canvas.drawRect(0f, 66f, pageWidth.toFloat(), 70f, accentPaint)
            canvas.drawText("NATIONAL INDUSTRIES — $reportTitle", margin, 30f, titlePaint)
            val dateStamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            canvas.drawText("$subtitle   |   Generated: $dateStamp", margin, 50f, subPaint)
        }

        fun drawTableHeader(yPos: Float): Float {
            canvas.drawRect(margin, yPos, pageWidth - margin, yPos + 24f, headerBgPaint)
            headers.forEachIndexed { idx, h ->
                val x = margin + idx * colWidth + 6f
                canvas.drawText(truncate(h, 18), x, yPos + 16f, thPaint)
            }
            return yPos + 24f
        }

        drawBanner()
        var y = 86f

        if (summaryKpis.isNotEmpty()) {
            val kpiBoxWidth = usableWidth / summaryKpis.size.coerceAtMost(5)
            summaryKpis.take(5).forEachIndexed { i, (label, value) ->
                val x = margin + i * kpiBoxWidth
                canvas.drawRect(x, y, x + kpiBoxWidth - 8f, y + 42f, altRowPaint)
                canvas.drawText(truncate(label, 22), x + 8f, y + 15f, kpiLabelPaint)
                canvas.drawText(truncate(value, 20), x + 8f, y + 33f, kpiValuePaint)
            }
            y += 56f
        }

        y = drawTableHeader(y)

        rows.forEachIndexed { rowIndex, row ->
            if (y + 22f > pageHeight - margin) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                drawBanner()
                y = drawTableHeader(86f)
            }
            if (rowIndex % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + 20f, altRowPaint)
            }
            row.take(colCount).forEachIndexed { cIdx, valStr ->
                val x = margin + cIdx * colWidth + 6f
                canvas.drawText(truncate(valStr, 20), x, y + 14f, tdPaint)
            }
            canvas.drawLine(margin, y + 20f, pageWidth - margin, y + 20f, borderPaint)
            y += 20f
        }

        document.finishPage(page)
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    private fun truncate(text: String, maxLen: Int): String =
        if (text.length <= maxLen) text else text.take(maxLen - 1) + "…"
}

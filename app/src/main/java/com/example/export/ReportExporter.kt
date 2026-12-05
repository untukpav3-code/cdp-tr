package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.LinkSummary
import com.example.data.model.LinkVisitEntity
import com.example.util.Formatters
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun generateCsv(context: Context, visits: List<LinkVisitEntity>): Uri {
        val fileName = "qlinkwatcher_laporan_${System.currentTimeMillis()}.csv"
        val file = File(context.cacheDir, fileName)

        FileOutputStream(file).use { out ->
            val writer = out.bufferedWriter(Charsets.UTF_8)
            // UTF-8 BOM for Excel compatibility
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

            writer.appendLine("ID,URL,Host,Kategori,Waktu Akses,Durasi (Detik),Durasi Terbaca,Besaran Data (Bytes),Besaran Data Terbaca,Aplikasi,Judul")
            for (visit in visits) {
                val escapedUrl = escapeCsv(visit.url)
                val escapedHost = escapeCsv(visit.host)
                val escapedCat = escapeCsv(visit.category)
                val timeStr = escapeCsv(Formatters.formatDateTime(visit.timestamp))
                val durSec = visit.durationSeconds
                val durStr = escapeCsv(Formatters.formatDuration(visit.durationSeconds))
                val bytes = visit.dataBytes
                val bytesStr = escapeCsv(Formatters.formatBytes(visit.dataBytes))
                val app = escapeCsv(visit.sourceApp)
                val title = escapeCsv(visit.title)

                writer.appendLine("${visit.id},$escapedUrl,$escapedHost,$escapedCat,$timeStr,$durSec,$durStr,$bytes,$bytesStr,$app,$title")
            }
            writer.flush()
        }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun generatePdf(
        context: Context,
        visits: List<LinkVisitEntity>,
        summaries: List<LinkSummary>
    ): Uri {
        val fileName = "qlinkwatcher_laporan_${System.currentTimeMillis()}.pdf"
        val file = File(context.cacheDir, fileName)

        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 standard point width
        val pageHeight = 842 // A4 standard point height
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background
        paint.color = Color.rgb(248, 250, 252)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paint)

        // Header banner
        paint.color = Color.rgb(15, 23, 42) // Slate 900
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 95f, paint)

        // App title in header
        paint.color = Color.rgb(6, 182, 212) // Cyan 500
        paint.textSize = 20f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("qlinkwatcher", 32f, 40f, paint)

        paint.color = Color.WHITE
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Laporan Riwayat Akses Tautan Internet (Full Offline)", 32f, 60f, paint)

        paint.color = Color.rgb(148, 163, 184)
        paint.textSize = 9f
        canvas.drawText("Dibuat: ${Formatters.formatDateTime(System.currentTimeMillis())} | Total Log: ${visits.size}", 32f, 78f, paint)

        // Summary Box
        var currentY = 120f
        paint.color = Color.WHITE
        canvas.drawRoundRect(24f, currentY, pageWidth - 24f, currentY + 70f, 10f, 10f, paint)

        val totalDuration = visits.sumOf { it.durationSeconds }
        val totalBytes = visits.sumOf { it.dataBytes }

        paint.color = Color.rgb(71, 85, 105)
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("RINGKASAN AKTIVITAS", 40f, currentY + 24f, paint)

        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Tautan Unik: ${summaries.size}", 40f, currentY + 45f, paint)
        canvas.drawText("Total Akses: ${visits.size} kali", 160f, currentY + 45f, paint)
        canvas.drawText("Total Durasi: ${Formatters.formatDuration(totalDuration)}", 280f, currentY + 45f, paint)
        canvas.drawText("Total Data: ${Formatters.formatBytes(totalBytes)}", 430f, currentY + 45f, paint)

        currentY += 95f

        // Table Header
        paint.color = Color.rgb(226, 232, 240)
        canvas.drawRect(24f, currentY, pageWidth - 24f, currentY + 24f, paint)

        paint.color = Color.rgb(15, 23, 42)
        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("WAKTU AKSES", 30f, currentY + 16f, paint)
        canvas.drawText("TAUTAN / HOST", 140f, currentY + 16f, paint)
        canvas.drawText("KATEGORI", 350f, currentY + 16f, paint)
        canvas.drawText("DURASI", 445f, currentY + 16f, paint)
        canvas.drawText("DATA", 515f, currentY + 16f, paint)

        currentY += 24f

        // Table Rows (Take top 25 recent visits to fit cleanly on page)
        val sampleVisits = visits.take(24)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        for ((index, visit) in sampleVisits.withIndex()) {
            val rowY = currentY + (index * 22f)
            if (rowY > pageHeight - 50f) break

            // Alternating row background
            if (index % 2 == 1) {
                paint.color = Color.rgb(241, 245, 249)
                canvas.drawRect(24f, rowY - 14f, pageWidth - 24f, rowY + 8f, paint)
            }

            paint.color = Color.rgb(51, 65, 85)
            paint.textSize = 8f
            canvas.drawText(Formatters.formatDateTime(visit.timestamp), 30f, rowY, paint)

            val displayHost = if (visit.host.length > 34) visit.host.take(32) + ".." else visit.host
            paint.color = Color.rgb(15, 23, 42)
            canvas.drawText(displayHost, 140f, rowY, paint)

            paint.color = Color.rgb(100, 116, 139)
            val cat = if (visit.category.length > 16) visit.category.take(14) + ".." else visit.category
            canvas.drawText(cat, 350f, rowY, paint)

            paint.color = Color.rgb(30, 41, 59)
            canvas.drawText(Formatters.formatDuration(visit.durationSeconds), 445f, rowY, paint)
            canvas.drawText(Formatters.formatBytes(visit.dataBytes), 515f, rowY, paint)
        }

        // Footer
        paint.color = Color.rgb(148, 163, 184)
        paint.textSize = 8f
        canvas.drawText("qlinkwatcher - Privasi Terjamin: Basis data SQLite Room lokal tanpa transmisi cloud.", 32f, pageHeight - 20f, paint)

        pdfDocument.finishPage(page)

        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun shareFile(context: Context, fileUri: Uri, mimeType: String, title: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, fileUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    private fun escapeCsv(value: String): String {
        var res = value.replace("\"", "\"\"")
        if (res.contains(",") || res.contains("\n") || res.contains("\"")) {
            res = "\"$res\""
        }
        return res
    }
}

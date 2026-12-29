package com.fileconverter.pro

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.graphics.BitmapFactory
import org.apache.poi.util.Units
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

object OfflineConverter {
    fun convert(data: ByteArray, mode: String): ByteArray = when (mode) {
        "PDF → Word" -> pdfToWord(data)
        "Word → PDF" -> wordToPdf(data)
        "Excel → Word" -> excelToWord(data)
        "Word → Excel" -> wordToExcel(data)
        "Excel → PDF" -> excelToPdf(data)
        "PDF → Excel" -> pdfToExcel(data)
        "JPG → PDF" -> jpgToPdf(data)
        "JPG → Word" -> jpgToWord(data)
        else -> error("Unsupported conversion")
    }

    private fun pdfText(data: ByteArray): String {
        PDFBoxResourceLoader.init(com.fileconverter.pro.AppContext.app)
        return PDDocument.load(data).use { PDFTextStripper().getText(it) }
    }
    private fun pdfToWord(data: ByteArray): ByteArray {
        val doc = XWPFDocument()
        pdfText(data).lines().forEach { doc.createParagraph().createRun().setText(it) }
        return ByteArrayOutputStream().also { doc.write(it); doc.close() }.toByteArray()
    }
    private fun wordToPdf(data: ByteArray): ByteArray {
        val doc = XWPFDocument(ByteArrayInputStream(data))
        val lines = doc.paragraphs.map { it.text } + doc.tables.flatMap { t -> t.rows.map { r -> r.tableCells.joinToString(" | ") { it.text } } }
        return makePdf(lines)
    }
    private fun excelRows(data: ByteArray): List<String> {
        val wb = XSSFWorkbook(ByteArrayInputStream(data))
        return try { wb.sheetIterator().asSequence().flatMap { sheet -> sheet.rowIterator().asSequence().map { row ->
            (0 until row.lastCellNum.coerceAtLeast(0).toInt()).joinToString(" | ") { i -> row.getCell(i)?.toString() ?: "" }
        } }.toList() } finally { wb.close() }
    }
    private fun excelToWord(data: ByteArray): ByteArray {
        val doc = XWPFDocument()
        excelRows(data).forEach { doc.createParagraph().createRun().setText(it) }
        return ByteArrayOutputStream().also { doc.write(it); doc.close() }.toByteArray()
    }
    private fun wordToExcel(data: ByteArray): ByteArray {
        val doc = XWPFDocument(ByteArrayInputStream(data))
        val wb = XSSFWorkbook()
        val sheet = wb.createSheet("Converted")
        doc.paragraphs.forEachIndexed { i, p -> sheet.createRow(i).createCell(0).setCellValue(p.text) }
        doc.tables.forEach { table -> table.rows.forEach { row ->
            val r = sheet.createRow(sheet.lastRowNum + if (sheet.physicalNumberOfRows == 0) 0 else 1)
            row.tableCells.forEachIndexed { i, c -> r.createCell(i).setCellValue(c.text) }
        } }
        doc.close()
        return ByteArrayOutputStream().also { wb.write(it); wb.close() }.toByteArray()
    }
    private fun excelToPdf(data: ByteArray): ByteArray = makePdf(excelRows(data))
    private fun pdfToExcel(data: ByteArray): ByteArray {
        val wb = XSSFWorkbook()
        val sheet = wb.createSheet("PDF Text")
        pdfText(data).lines().forEachIndexed { i, line -> sheet.createRow(i).createCell(0).setCellValue(line) }
        return ByteArrayOutputStream().also { wb.write(it); wb.close() }.toByteArray()
    }

    private fun decodeJpg(data: ByteArray) =
        BitmapFactory.decodeByteArray(data, 0, data.size)
            ?: throw IllegalArgumentException("Could not read this image. Please choose a JPG or JPEG file.")

    private fun jpgToPdf(data: ByteArray): ByteArray {
        val bitmap = decodeJpg(data)
        val doc = PdfDocument()
        try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val scale = minOf(555f / bitmap.width, 802f / bitmap.height)
            val w = bitmap.width * scale
            val h = bitmap.height * scale
            val left = (595f - w) / 2f
            val top = (842f - h) / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            page.canvas.drawBitmap(bitmap, null, android.graphics.RectF(left, top, left + w, top + h), paint)
            doc.finishPage(page)
            return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun jpgToWord(data: ByteArray): ByteArray {
        val bitmap = decodeJpg(data)
        val doc = XWPFDocument()
        try {
            val maxWidthEmu = Units.toEMU(6.3)
            val maxHeightEmu = Units.toEMU(8.5)
            val ratio = minOf(maxWidthEmu.toDouble() / bitmap.width, maxHeightEmu.toDouble() / bitmap.height)
            val width = (bitmap.width * ratio).toInt()
            val height = (bitmap.height * ratio).toInt()
            val imageBytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
            val run = doc.createParagraph().createRun()
            run.addPicture(ByteArrayInputStream(imageBytes), XWPFDocument.PICTURE_TYPE_JPEG, "image.jpg", width, height)
            return ByteArrayOutputStream().also { doc.write(it); doc.close() }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun makePdf(lines: List<String>): ByteArray {
        val doc = PdfDocument()
        val paint = Paint().apply { textSize = 11f }
        var page: PdfDocument.Page? = null
        var canvas: android.graphics.Canvas? = null
        var y = 40f
        var pageNo = 1
        fun newPage() {
            page?.let { doc.finishPage(it) }
            page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo++).create())
            canvas = page!!.canvas
            y = 40f
        }
        newPage()
        lines.forEach { line ->
            if (y > 810f) newPage()
            val chunks = line.chunked(90).ifEmpty { listOf("") }
            chunks.forEach { part -> if (y > 810f) newPage(); canvas!!.drawText(part, 32f, y, paint); y += 16f }
        }
        page?.let { doc.finishPage(it) }
        return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
    }
}

package com.fileconverter.pro

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import android.os.Bundle
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF172B4D)
private val Blue = Color(0xFF315FEA)
private val Pale = Color(0xFFF3F6FC)
private val Muted = Color(0xFF71809A)

class MainActivity : ComponentActivity() {
    private var selected by mutableStateOf<Uri?>(null)
    private var capturedBitmap by mutableStateOf<Bitmap?>(null)
    private val camera = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        capturedBitmap = bitmap
        status = if (bitmap == null) "Camera capture cancelled." else "Photo captured. Save it as PDF below."
    }
    private var conversion by mutableStateOf("PDF → Word")
    private var status by mutableStateOf("Choose a file to get started.")
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selected = uri
        status = if (uri == null) "No file selected." else "File selected. You're ready to convert."
    }
    private fun saveConvertedToDownloads(bytes: ByteArray, format: String): Uri {
        val (extension, mime) = when (format.substringAfter("→ ").trim()) {
            "Word" -> ".docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "PDF" -> ".pdf" to "application/pdf"
            else -> ".xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "FileConverterPro_${System.currentTimeMillis()}$extension")
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/FileConverterPro")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create file in Downloads")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("Could not write converted file")
            val ready = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
            return uri
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun scannedImageToPdf(bitmap: Bitmap): ByteArray {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            val scale = minOf(555f / bitmap.width, 802f / bitmap.height)
            val width = bitmap.width * scale
            val height = bitmap.height * scale
            val left = (595f - width) / 2f
            val top = (842f - height) / 2f
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bitmap, null, android.graphics.RectF(left, top, left + width, top + height), paint)
            document.finishPage(page)
            val output = ByteArrayOutputStream()
            document.writeTo(output)
            return output.toByteArray()
        } finally {
            document.close()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(243, 246, 252)
        window.navigationBarColor = android.graphics.Color.rgb(243, 246, 252)
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Blue,
                    onPrimary = Color.White,
                    background = Pale,
                    surface = Color.White,
                    onSurface = Ink
                )
            ) {
                var choice by remember { mutableStateOf("PDF → Word") }
                var isConverting by remember { mutableStateOf(false) }
                var showSuccess by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val options = listOf(
                    "PDF → Word" to "PDF  ·  DOCX",
                    "Word → PDF" to "DOCX  ·  PDF",
                    "Excel → Word" to "XLSX  ·  DOCX",
                    "Word → Excel" to "DOCX  ·  XLSX",
                    "Excel → PDF" to "XLSX  ·  PDF",
                    "PDF → Excel" to "PDF  ·  XLSX",
                    "JPG → Word" to "JPG  ·  DOCX",
                    "JPG → PDF" to "JPG  ·  PDF"
                )
                Surface(modifier = Modifier.fillMaxSize(), color = Pale) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(46.dp).background(Blue, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("FC", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("FILE CONVERTER", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                Text("Pro", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(color = Color(0xFFE6F7EF), shape = RoundedCornerShape(50)) {
                                Text("● OFFLINE", modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = Color(0xFF168451), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(Brush.linearGradient(listOf(Color(0xFF2449C8), Color(0xFF4778F5))), RoundedCornerShape(24.dp))
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Your files,\nyour control.", color = Color.White, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
                            Text("Convert documents quickly. Files stay on your device.", color = Color(0xFFE2E9FF), fontSize = 13.sp, lineHeight = 19.sp)
                            Spacer(Modifier.height(3.dp))
                            Text("8 CONVERSION TOOLS  ·  NO UPLOAD REQUIRED", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Choose a conversion", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Select the format you want to convert", color = Muted, fontSize = 12.sp)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            options.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    pair.forEach { (label, formats) ->
                                        val active = choice == label
                                        Surface(
                                            onClick = { choice = label },
                                            modifier = Modifier.weight(1f).height(76.dp)
                                                .border(
                                                    width = if (active) 1.5.dp else 1.dp,
                                                    color = if (active) Blue else Color(0xFFE3E9F2),
                                                    shape = RoundedCornerShape(16.dp)
                                                ),
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (active) Color(0xFFEDF2FF) else Color.White
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RadioButton(
                                                    selected = active,
                                                    onClick = { choice = label },
                                                    modifier = Modifier.size(28.dp),
                                                    colors = RadioButtonDefaults.colors(selectedColor = Blue)
                                                )
                                                Spacer(Modifier.width(7.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                    Text(formats, color = Muted, fontSize = 9.sp, letterSpacing = 0.3.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Button(
                                    onClick = { conversion = choice; pick.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f).height(52.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Blue)
                                ) {
                                    Text("＋  Choose file", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { camera.launch(null) },
                                    modifier = Modifier.weight(1f).height(52.dp),
                                    shape = RoundedCornerShape(15.dp)
                                ) {
                                    Text("📷  Camera", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            capturedBitmap?.let { bitmap ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color.White,
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE3E9F2))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Captured document preview", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        androidx.compose.foundation.Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Captured document",
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { camera.launch(null) }, modifier = Modifier.weight(1f)) {
                                                Text("Retake photo")
                                            }
                                            Button(
                                                onClick = {
                                                    if (!isConverting) {
                                                        isConverting = true
                                                        showSuccess = false
                                                        status = "Creating PDF from camera photo…"
                                                        scope.launch {
                                                            try {
                                                                withContext(Dispatchers.IO) {
                                                                    val pdfBytes = scannedImageToPdf(bitmap)
                                                                    saveConvertedToDownloads(pdfBytes, "Image → PDF")
                                                                }
                                                                status = "Scanned PDF saved in Downloads/FileConverterPro"
                                                                showSuccess = true
                                                            } catch (e: Exception) {
                                                                status = "PDF save failed: ${e.message ?: "unknown error"}"
                                                            } finally {
                                                                isConverting = false
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = !isConverting
                                            ) {
                                                Text("Save as PDF")
                                            }
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    val source = selected
                                    if (source != null && !isConverting) {
                                        conversion = choice
                                        isConverting = true
                                        showSuccess = false
                                        status = "Converting your file…"
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    val input = contentResolver.openInputStream(source)
                                                        ?: throw IllegalStateException("Cannot open selected file")
                                                    val original = input.use { it.readBytes() }
                                                    val converted = OfflineConverter.convert(original, choice)
                                                    saveConvertedToDownloads(converted, choice)
                                                }
                                                status = "Saved in Downloads/FileConverterPro"
                                                showSuccess = true
                                            } catch (e: Exception) {
                                                status = "Conversion failed: ${e.message ?: "unsupported file"}"
                                            } finally {
                                                isConverting = false
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                enabled = selected != null && !isConverting,
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE3E9F5),
                                    contentColor = Ink,
                                    disabledContainerColor = Color(0xFFE9EDF4),
                                    disabledContentColor = Color(0xFF9AA5B7)
                                )
                            ) {
                                if (isConverting) {
                                    CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp, color = Blue)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Converting…", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Convert & Save  →", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.White,
                            shape = RoundedCornerShape(15.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE6EBF3))
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                Text(if (selected == null) "ⓘ" else "✓", color = Blue, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(if (selected == null) "Ready when you are" else "File selected", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(status, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                                }
                            }
                        }

                        AnimatedVisibility(visible = showSuccess, enter = fadeIn() + scaleIn()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFFE8F8EF),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB9E8CC))
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(34.dp).background(Color(0xFF1D9A59), RoundedCornerShape(50)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("✓", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column {
                                        Text("File saved successfully!", color = Color(0xFF176B40), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("Find it in Downloads / FileConverterPro", color = Color(0xFF397A59), fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.weight(1f))
                        Text(
                            "PRIVATE BY DESIGN  ·  BASIC TEXT & TABLE CONVERSION",
                            modifier = Modifier.fillMaxWidth(),
                            color = Muted,
                            fontSize = 9.sp,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            "Complex layouts, charts and scanned-PDF OCR may not be preserved.",
                            color = Muted,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}
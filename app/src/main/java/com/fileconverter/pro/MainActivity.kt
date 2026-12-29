package com.fileconverter.pro

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
    private var selected: Uri? = null
    private var conversion by mutableStateOf("PDF → Word")
    private var status by mutableStateOf("Choose a file to get started.")
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selected = uri
        status = if (uri == null) "No file selected." else "File selected. You're ready to convert."
    }
    private val save = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = selected
        if (uri == null || source == null) {
            status = "Save cancelled."
            return@registerForActivityResult
        }
        try {
            val bytes = contentResolver.openInputStream(source)!!.use { it.readBytes() }
            val result = OfflineConverter.convert(bytes, conversion)
            contentResolver.openOutputStream(uri)!!.use { it.write(result) }
            status = "Done! Your converted file has been saved."
        } catch (e: Exception) {
            status = "Conversion failed: ${e.message ?: "unsupported file"}"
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
                val options = listOf(
                    "PDF → Word" to "PDF  ·  DOCX",
                    "Word → PDF" to "DOCX  ·  PDF",
                    "Excel → Word" to "XLSX  ·  DOCX",
                    "Word → Excel" to "DOCX  ·  XLSX",
                    "Excel → PDF" to "XLSX  ·  PDF",
                    "PDF → Excel" to "PDF  ·  XLSX"
                )
                Surface(modifier = Modifier.fillMaxSize(), color = Pale) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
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
                            Text("6 CONVERSION TOOLS  ·  NO UPLOAD REQUIRED", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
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
                            Button(
                                onClick = { conversion = choice; pick.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Blue)
                            ) {
                                Text("＋   Choose a file", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    conversion = choice
                                    val ext = when (choice.substringAfter("→ ").trim()) {
                                        "Word" -> ".docx"
                                        "PDF" -> ".pdf"
                                        else -> ".xlsx"
                                    }
                                    save.launch("FileConverterPro_converted$ext")
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                enabled = selected != null,
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE3E9F5),
                                    contentColor = Ink,
                                    disabledContainerColor = Color(0xFFE9EDF4),
                                    disabledContentColor = Color(0xFF9AA5B7)
                                )
                            ) {
                                Text("Convert & Save  →", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
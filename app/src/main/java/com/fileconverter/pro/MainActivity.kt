package com.fileconverter.pro

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {
    private var selected: Uri? = null
    private var conversion by mutableStateOf("PDF → Word")
    private var status by mutableStateOf("Choose a file, then select a conversion.")
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selected = uri
        status = if (uri == null) "No file selected." else "File selected. Tap Convert."
    }
    private val save = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = selected
        if (uri == null || source == null) { status = "Save cancelled."; return@registerForActivityResult }
        try {
            val bytes = contentResolver.openInputStream(source)!!.use { it.readBytes() }
            val result = OfflineConverter.convert(bytes, conversion)
            contentResolver.openOutputStream(uri)!!.use { it.write(result) }
            status = "Conversion complete. Saved successfully."
        } catch (e: Exception) { status = "Conversion failed: ${e.message ?: "unsupported file"}" }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var choice by remember { mutableStateOf("PDF → Word") }
                val options = listOf("PDF → Word", "Word → PDF", "Excel → Word", "Word → Excel", "Excel → PDF", "PDF → Excel")
                Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("File Converter Pro", style = MaterialTheme.typography.headlineMedium)
                    Text("Offline-first document conversion", style = MaterialTheme.typography.bodyMedium)
                    Text("Select conversion", style = MaterialTheme.typography.titleMedium)
                    options.forEach { item ->
                        Row {
                            RadioButton(selected = choice == item, onClick = { choice = item })
                            Text(item, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                    Button(onClick = { conversion = choice; pick.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Choose file") }
                    Button(onClick = {
                        conversion = choice
                        val ext = when (choice.substringAfter("→ ").trim()) { "Word" -> ".docx"; "PDF" -> ".pdf"; else -> ".xlsx" }
                        save.launch("converted_file$ext")
                    }, modifier = Modifier.fillMaxWidth(), enabled = selected != null) { Text("Convert and save") }
                    Text(status, style = MaterialTheme.typography.bodyMedium)
                    Text("Note: Text and tables are converted. Complex layouts, charts and scanned-PDF OCR may not be preserved.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

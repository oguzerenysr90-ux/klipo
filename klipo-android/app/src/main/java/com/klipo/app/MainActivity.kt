package com.klipo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KlipoTheme {
                KlipoApp()
            }
        }
    }
}

enum class Quality(val label: String) {
    HIGHEST("En yüksek"), MEDIUM("Orta"), LOW("Düşük")
}

enum class Mode(val label: String) {
    BOTH("Video + Ses"), AUDIO("Sadece ses"), VIDEO("Sadece video")
}

sealed interface DlState {
    data object Idle : DlState
    data class Running(val progress: Float) : DlState
    data class Done(val name: String) : DlState
    data class Failed(val message: String) : DlState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KlipoApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var link by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<DlState>(DlState.Idle) }
    var showSheet by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(Quality.HIGHEST) }
    var mode by remember { mutableStateOf(Mode.BOTH) }
    var job by remember { mutableStateOf<Job?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun startDownload() {
        val url = link.trim()
        job = scope.launch {
            state = DlState.Running(-1f)
            try {
                val name = Downloader.download(context, url) { p -> state = DlState.Running(p) }
                state = DlState.Done(name)
            } catch (e: CancellationException) {
                state = DlState.Idle
                throw e
            } catch (e: Exception) {
                state = DlState.Failed(e.message ?: "İndirme başarısız oldu.")
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Klipo", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(
                "İndirme hakkın olan dosyanın linkini yapıştır.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("https://...") },
                trailingIcon = {
                    TextButton(onClick = {
                        clipboard.getText()?.text?.let { link = it }
                    }) { Text("Yapıştır") }
                }
            )

            Button(
                onClick = { showSheet = true },
                enabled = link.isNotBlank() && state !is DlState.Running,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("İndir", style = MaterialTheme.typography.titleMedium)
            }

            when (val s = state) {
                is DlState.Idle -> {}
                is DlState.Running -> StatusCard {
                    val percent = if (s.progress >= 0f) "%${(s.progress * 100).toInt()}" else "İndiriliyor..."
                    Text(percent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (s.progress >= 0f) {
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { job?.cancel() }) { Text("İptal") }
                }
                is DlState.Done -> StatusCard {
                    Text("Tamamlandı", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    Text("Download/Klipo/${s.name}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is DlState.Failed -> StatusCard {
                    Text(s.message, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("İndirme seçenekleri", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Kalite", color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChipRow(Quality.values().toList(), quality, { it.label }) { quality = it }
                Text("Ne indirilsin?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChipRow(Mode.values().toList(), mode, { it.label }) { mode = it }
                Button(
                    onClick = {
                        showSheet = false
                        startDownload()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("İndirmeyi başlat") }
            }
        }
    }
}

@Composable
fun StatusCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item)) }
            )
        }
    }
}

package app.logbook.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*
import app.logbook.modules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(null)
    val t = saved ?: return

    var kMin by remember(t) { mutableStateOf(num(t.kcalMin, 0)) }
    var kMax by remember(t) { mutableStateOf(num(t.kcalMax, 0)) }
    var pMin by remember(t) { mutableStateOf(num(t.proteinMin, 0)) }
    var pMax by remember(t) { mutableStateOf(num(t.proteinMax, 0)) }
    var st by remember(t) { mutableStateOf(t.steps.toString()) }
    var message by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                withContext(Dispatchers.IO) {
                    val tables = modules.flatMap { it.export() }
                    context.contentResolver.openOutputStream(uri)!!.use { out ->
                        ZipOutputStream(out).use { zip ->
                            tables.forEach { tb ->
                                zip.putNextEntry(ZipEntry(tb.fileName))
                                zip.write(Csv.write(tb.header, tb.rows).toByteArray())
                                zip.closeEntry()
                            }
                        }
                    }
                    tables.sumOf { it.rows.size }
                }
            }.fold({ "Exported $it rows as CSV files." }, { "Export failed: ${it.message}" })
        }
    }

    val numKb = KeyboardOptions(keyboardType = KeyboardType.Number)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header("Settings") }
        item { SectionLabel("Daily targets") }
        item {
            Panel {
                Text("Calories (kcal): aim between", style = Type.label)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Field(kMin, { kMin = it }, "min", Modifier.weight(1f), numKb); Field(kMax, { kMax = it }, "max", Modifier.weight(1f), numKb)
                }
                Spacer(Modifier.height(Space.md))
                Text("Protein (g): aim between", style = Type.label)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Field(pMin, { pMin = it }, "min", Modifier.weight(1f), numKb); Field(pMax, { pMax = it }, "max", Modifier.weight(1f), numKb)
                }
                Spacer(Modifier.height(Space.md))
                Text("Steps: at least", style = Type.label)
                Field(st, { st = it }, "steps", keyboard = numKb)
                Spacer(Modifier.height(Space.md))
                PrimaryButton("Save targets", {
                    val n = Targets(kMin.toDoubleOrNull() ?: -1.0, kMax.toDoubleOrNull() ?: -1.0,
                        pMin.toDoubleOrNull() ?: -1.0, pMax.toDoubleOrNull() ?: -1.0, st.toLongOrNull() ?: -1)
                    message = if (n.kcalMin < 0 || n.kcalMax < n.kcalMin || n.proteinMin < 0 || n.proteinMax < n.proteinMin || n.steps < 0)
                        "Check the numbers: each min must be 0 or more and not above its max."
                    else { scope.launch { Graph.db.prefs().put(n.toPrefs()) }; "Targets saved." }
                }, Modifier.fillMaxWidth())
            }
        }
        message?.let { m -> item { Note(m) } }
        item { SectionLabel("Your data") }
        item {
            Panel {
                Note("Everything is stored on this phone only. The app has no internet access. Android's own backup " +
                    "keeps a copy in your Google account backup, so it comes back if you reinstall on a new phone.")
                Spacer(Modifier.height(Space.md))
                QuietButton("Export all data (CSV)", { exporter.launch("logbook-${LocalDate.now()}.zip") },
                    Modifier.fillMaxWidth(), icon = Icons.Outlined.FileDownload)
                Text("Saves a .zip of CSV files you can open in Google Sheets or Excel.", style = Type.caption,
                    modifier = Modifier.padding(top = Space.sm))
            }
        }
        item { Spacer(Modifier.height(Space.xxl)) }
    }
}

package com.egadwys.hishoot.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Jembatan ke Activity untuk dialog berkas sistem (Storage Access Framework). */
interface StudioActions {
    fun open(target: OpenTarget)
    fun save(kind: SaveKind)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(vm: StudioViewModel, actions: StudioActions) {
    var showSettings by remember { mutableStateOf(false) }
    if (showSettings) SettingsDialog(vm) { showSettings = false }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 12.dp),
    ) {
        val wide = maxWidth >= 840.dp
        val canvasHeight = minOf(maxHeight * 0.58f, 540.dp)

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Header(vm) { showSettings = true }
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CanvasCard(vm, actions, Modifier.weight(1.25f).fillMaxHeight())
                    SettingsCard(vm, actions, Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CanvasCard(vm, actions, Modifier.fillMaxWidth().height(canvasHeight))
                    SettingsCard(vm, actions, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(vm: StudioViewModel, onSettings: () -> Unit) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text("HiShoot Editor", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground)
        }
        IconButton(onClick = onSettings) {
            Text("⚙", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CanvasCard(vm: StudioViewModel, actions: StudioActions, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(10.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            FlowRow(
                Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Button({ actions.open(OpenTarget.HTZ) }) { Text("Buka .htz") }
                OutlinedButton({ actions.open(OpenTarget.FRAME) }) { Text("Frame PNG") }
                OutlinedButton({ actions.open(OpenTarget.SHOT) }) { Text("Screenshot uji") }
                OutlinedButton({ vm.detect() }) { Text("Deteksi sudut") }
            }
            FlowRow(
                Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                val l = vm.layers
                FilterChip(l.frame, { vm.toggleLayer("frame") }, { Text("Frame") })
                FilterChip(l.glare, { vm.toggleLayer("glare") }, { Text("Glare") })
                FilterChip(l.shadow, { vm.toggleLayer("shadow") }, { Text("Shadow") })
                FilterChip(l.shot, { vm.toggleLayer("shot") }, { Text("Screenshot") })
                FilterChip(l.guides, { vm.toggleLayer("guides") }, { Text("Garis") })
            }
            Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ vm.zoomBy(1f / 1.5f) }) { Text("−") }
                OutlinedButton({ vm.zoomFit() }) { Text("Fit") }
                OutlinedButton({ vm.zoomBy(1.5f) }) { Text("+") }
                Spacer(Modifier.weight(1f))
                Text("${vm.template.width}×${vm.template.height} px", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorCanvas(vm, Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp))
        }
    }
}

@Composable
private fun SettingsCard(vm: StudioViewModel, actions: StudioActions, modifier: Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf("Sudut", "Info", "JSON", "Ekspor")
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(10.dp),
    ) {
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface) {
            titles.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        Column(Modifier.padding(12.dp)) {
            when (tab) {
                0 -> CornerPanel(vm)
                1 -> InfoPanel(vm)
                2 -> JsonPanel(vm)
                else -> ExportPanel(vm, actions)
            }
        }
    }
}

@Composable
private fun SettingsDialog(vm: StudioViewModel, onDismiss: () -> Unit) {
    val options = listOf(
        ThemeMode.DARK to "Dark",
        ThemeMode.LIGHT to "Light",
        ThemeMode.AUTO to "Auto",
        ThemeMode.AMOLED to "AMOLED",
    )
    var expanded by remember { mutableStateOf(false) }
    val current = options.first { it.first == vm.themeMode }.second
    val accent = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        // Header
        title = { Text("Settings") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                // Body
                Text("Themes", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(current, modifier = Modifier.weight(1f))
                        Text("▾")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        options.forEach { (mode, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    vm.selectTheme(mode)
                                    expanded = false
                                },
                            )
                        }
                    }
                }

                // Footer
                Spacer(Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                val footer = buildAnnotatedString {
                    append("created with ")
                    withStyle(SpanStyle(color = Color(0xFFE53935))) { append("\u2764") }
                    append(" by ")
                    withLink(
                        LinkAnnotation.Url(
                            "https://github.com/Egadwys/HishootEditor",
                            TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline)),
                        )
                    ) { append("Egadwys") }
                }
                Text(
                    footer,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
package com.egadwys.hishoot.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MsgBox(m: UiMsg, modifier: Modifier = Modifier) {
    val color = when (m.kind) {
        MsgKind.OK -> StudioColors.ok()
        MsgKind.WARN -> StudioColors.warn()
        MsgKind.ERR -> MaterialTheme.colorScheme.error
        MsgKind.NORMAL -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(7.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            m.text, color = color, fontSize = 13.sp,
            modifier = Modifier.padding(10.dp).defaultMinSize(minHeight = 20.dp),
        )
    }
}

@Composable
fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
}

/** Kolom angka bulat: boleh dikosongkan sementara saat mengetik; hanya nilai valid yang diteruskan. */
@Composable
fun IntField(value: Int, onChange: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            text = s
            s.trim().toIntOrNull()?.let(onChange)
        },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

// ============================ tab Sudut ============================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CornerPanel(vm: StudioViewModel) {
    val handle = StudioColors.handle()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        vm.template.corners.forEachIndexed { i, p ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val selected = i == vm.sel
                Surface(
                    onClick = { vm.select(i) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) handle else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(52.dp),
                ) {
                    Text(
                        CORNER_TAGS[i], fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp, modifier = Modifier.padding(vertical = 14.dp).fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                IntField(p.x, { vm.setCorner(i, x = it) }, "${CORNER_NAMES[i]}_x", Modifier.weight(1f))
                IntField(p.y, { vm.setCorner(i, y = it) }, "${CORNER_NAMES[i]}_y", Modifier.weight(1f))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Loupe(vm)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val pad = PaddingValues(0.dp)
                val bm = Modifier.size(width = 46.dp, height = 40.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Spacer(bm)
                    OutlinedButton({ vm.nudge(0, -1) }, bm, contentPadding = pad) { Text("↑") }
                    Spacer(bm)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ vm.nudge(-1, 0) }, bm, contentPadding = pad) { Text("←") }
                    OutlinedButton({ vm.cycleStep() }, bm, contentPadding = pad) {
                        Text("${vm.step}px", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton({ vm.nudge(1, 0) }, bm, contentPadding = pad) { Text("→") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Spacer(bm)
                    OutlinedButton({ vm.nudge(0, 1) }, bm, contentPadding = pad) { Text("↓") }
                    Spacer(bm)
                }
            }
        }

        Hint("Seret titik merah muda di kanvas, atau pilih sudut lalu geser per piksel. Tombol tengah mengganti langkah 1 / 5 / 20 px.")

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton({ vm.snapRect() }) { Text("Jadikan persegi panjang") }
            FilterChip(
                selected = vm.detectMode == DetectMode.BBOX,
                onClick = { vm.detectMode = DetectMode.BBOX },
                label = { Text("Kotak (bbox)") },
            )
            FilterChip(
                selected = vm.detectMode == DetectMode.TILT,
                onClick = { vm.detectMode = DetectMode.TILT },
                label = { Text("Miring (diagonal)") },
            )
        }

        val warnings = vm.validation()
        MsgBox(
            vm.detMsg ?: if (warnings.isEmpty()) UiMsg("Sudut valid.", MsgKind.OK)
            else UiMsg(warnings.joinToString(". "), MsgKind.WARN)
        )
    }
}

// ============================ tab Info ============================

@Composable
fun InfoPanel(vm: StudioViewModel) {
    val t = vm.template
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = t.name, onValueChange = vm::setName, singleLine = true,
            label = { Text("name (nama template, jadi nama file)") }, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = t.author, onValueChange = vm::setAuthor, singleLine = true,
            label = { Text("author") }, modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IntField(t.width, { vm.setSize(w = it) }, "template_width", Modifier.weight(1f))
            IntField(t.height, { vm.setSize(h = it) }, "template_height", Modifier.weight(1f))
        }
        Hint("Lebar dan tinggi harus sama dengan ukuran frame.png. Nilainya terisi otomatis saat frame dimuat.")
        OutlinedTextField(
            value = t.installedAt.toString(), onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text("installed_at (milidetik epoch)") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ============================ tab JSON ============================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JsonPanel(vm: StudioViewModel) {
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = vm.jsonText,
            onValueChange = vm::onJsonEdit,
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp),
            minLines = 12,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ vm.applyJson() }) { Text("Terapkan JSON") }
            OutlinedButton({
                clipboard.setText(AnnotatedString(vm.jsonText))
                vm.jsonCopied()
            }) { Text("Salin") }
            OutlinedButton({ vm.formatJson() }) { Text("Rapikan") }
        }
        MsgBox(vm.jsonMsg)
    }
}

// ============================ tab Ekspor ============================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportPanel(vm: StudioViewModel, actions: StudioActions) {
    fun kb(n: Int) = "${(n + 512) / 1024} KB"
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Isi paket", fontWeight = FontWeight.Bold, fontSize = 14.sp)

        @Composable
        fun FileItem(file: String, info: String, have: Boolean, replace: OpenTarget?, modifier: Modifier) {
            OutlinedCard(modifier = modifier) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(file, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                        color = if (have) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    Text(info, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (replace != null) OutlinedButton({ actions.open(replace) }) { Text("Ganti") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileItem("frame.png", vm.frame?.let { kb(it.bytes.size) } ?: "wajib", vm.frame != null,
                OpenTarget.LAYER_FRAME, Modifier.weight(1f))
            FileItem("glare.png", vm.glare?.let { kb(it.bytes.size) } ?: "opsional", vm.glare != null,
                OpenTarget.LAYER_GLARE, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileItem("shadow.png", vm.shadow?.let { kb(it.bytes.size) } ?: "opsional", vm.shadow != null,
                OpenTarget.LAYER_SHADOW, Modifier.weight(1f))
            FileItem("preview.png", vm.previewSize?.let { kb(it) } ?: "dibuat otomatis", vm.previewSize != null,
                null, Modifier.weight(1f))
        }

        Hint("Yang belum ada akan dibuat otomatis: shadow dan glare kosong (transparan), preview dari komposit kanvas.")

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ actions.save(SaveKind.HTZ) }) { Text("Simpan paket template") }
            OutlinedButton({ actions.save(SaveKind.JSON) }) { Text("Simpan template.json saja") }
        }
        MsgBox(vm.expMsg ?: UiMsg(""))
    }
}

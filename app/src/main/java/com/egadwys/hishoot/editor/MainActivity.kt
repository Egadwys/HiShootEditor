package com.egadwys.hishoot.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect

/**
 * Editor template HiShoot berbasis Jetpack Compose (tanpa WebView).
 * Berkas dibuka dan disimpan lewat Storage Access Framework, jadi tidak perlu izin penyimpanan.
 */
class MainActivity : ComponentActivity() {

    private val vm: StudioViewModel by viewModels()

    private val openLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.onPicked(uri)
        }
    private val saveHtzLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            vm.onSaveResult(uri)
        }
    private val saveJsonLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            vm.onSaveResult(uri)
        }

    private val actions = object : StudioActions {
        override fun open(target: OpenTarget) {
            vm.pendingOpen = target
            val mimes = when (target) {
                OpenTarget.HTZ -> arrayOf("*/*")
                OpenTarget.SHOT -> arrayOf("image/*")
                else -> arrayOf("image/png")
            }
            openLauncher.launch(mimes)
        }

        override fun save(kind: SaveKind) {
            val name = vm.prepareSave(kind) ?: return
            if (kind == SaveKind.HTZ) saveHtzLauncher.launch(name) else saveJsonLauncher.launch(name)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val dark = resolveDark(vm.themeMode, isSystemInDarkTheme())
            DisposableEffect(dark) {
                // Ikon status bar/navigasi mengikuti tema pilihan, bukan tema sistem.
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent)
                            else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            StudioTheme(vm.themeMode) {
                StudioScreen(vm, actions)
            }
        }
    }
}
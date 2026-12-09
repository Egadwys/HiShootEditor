package com.egadwys.hishoot.editor

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode { DARK, LIGHT, AUTO, AMOLED }

/** Apakah tema yang sedang aktif tergolong gelap (termasuk AMOLED). */
fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.AUTO -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
}

private val LocalDark = compositionLocalOf { false }
private val LocalAmoled = compositionLocalOf { false }

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0A7C72), onPrimary = Color.White,
    background = Color(0xFFF3F5F6), onBackground = Color(0xFF14201F),
    surface = Color.White, onSurface = Color(0xFF14201F),
    surfaceVariant = Color(0xFFE9EDEF), onSurfaceVariant = Color(0xFF5A6B69),
    outline = Color(0xFFD3DADD), error = Color(0xFFB3261E),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF3FD0C0), onPrimary = Color(0xFF06211E),
    background = Color(0xFF0F1514), onBackground = Color(0xFFE6EEED),
    surface = Color(0xFF172120), onSurface = Color(0xFFE6EEED),
    surfaceVariant = Color(0xFF20302E), onSurfaceVariant = Color(0xFF94A8A5),
    outline = Color(0xFF2F4240), error = Color(0xFFFF7A70),
)

/** Hitam pekat untuk layar AMOLED; kartu dibuat sedikit lebih terang agar tetap terbaca. */
private val AmoledScheme = darkColorScheme(
    primary = Color(0xFF3FD0C0), onPrimary = Color(0xFF06211E),
    background = Color.Black, onBackground = Color(0xFFE6EEED),
    surface = Color(0xFF0E0E0E), onSurface = Color(0xFFE6EEED),
    surfaceVariant = Color(0xFF1A1A1A), onSurfaceVariant = Color(0xFF94A8A5),
    outline = Color(0xFF2A2A2A), error = Color(0xFFFF7A70),
)

/** Warna khusus editor yang tidak ada di skema Material; mengikuti tema pilihan, bukan sistem. */
object StudioColors {
    @Composable fun handle() = if (LocalDark.current) Color(0xFFFF4F9A) else Color(0xFFE8267A)
    @Composable fun ok() = if (LocalDark.current) Color(0xFF58D07C) else Color(0xFF1D7A3A)
    @Composable fun warn() = if (LocalDark.current) Color(0xFFF0B24A) else Color(0xFFA15C00)
    @Composable fun checkA() = when {
        LocalAmoled.current -> Color(0xFF0B0B0B)
        LocalDark.current -> Color(0xFF1D2A29)
        else -> Color(0xFFDFE4E6)
    }
    @Composable fun checkB() = when {
        LocalAmoled.current -> Color(0xFF141414)
        LocalDark.current -> Color(0xFF233332)
        else -> Color(0xFFEEF1F2)
    }
}

@Composable
fun StudioTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = resolveDark(mode, isSystemInDarkTheme())
    val scheme = when {
        mode == ThemeMode.AMOLED -> AmoledScheme
        dark -> DarkScheme
        else -> LightScheme
    }
    CompositionLocalProvider(
        LocalDark provides dark,
        LocalAmoled provides (mode == ThemeMode.AMOLED),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
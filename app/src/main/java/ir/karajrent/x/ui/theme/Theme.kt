package ir.karajrent.x.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val Teal = Color(0xFF0F3D3E)
val TealLight = Color(0xFF1F6F6B)
val Sand = Color(0xFFF2B84B)
val Paper = Color(0xFFF6F7F5)
val Ok = Color(0xFF15803D)
val Warn = Color(0xFFB45309)
val Bad = Color(0xFFB91C1C)

private val scheme = lightColorScheme(
    primary = Teal, onPrimary = Color.White, primaryContainer = Color(0xFFD6ECE9), onPrimaryContainer = Teal,
    secondary = Sand, onSecondary = Color(0xFF2B1D00), secondaryContainer = Color(0xFFFFEBC2),
    background = Paper, surface = Color.White, surfaceVariant = Color(0xFFEDEFEC), outline = Color(0xFFC6CBC6),
)

@Composable
fun KarajTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}

package app.pocketpacer.android.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

val Lime = Color(0xFFC8F55A)
val Background = Color(0xFF09090B)
val Surface = Color(0xFF18181B)
val Muted = Color(0xFFA1A1AA)
val Border = Color(0xFF303036)
val Ink = Color(0xFFFAFAFA)
val Amber = Color(0xFFF4C577)

@Composable
fun PacerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Lime, onPrimary = Background, background = Background,
            onBackground = Ink, surface = Surface, onSurface = Ink, surfaceVariant = Color(0xFF242427),
            onSurfaceVariant = Muted, outline = Border, secondary = Lime),
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp)),
        content = content)
}

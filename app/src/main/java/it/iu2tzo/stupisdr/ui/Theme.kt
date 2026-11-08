package it.iu2tzo.stupisdr.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Colori dinamici Material You (Android 12+) con angoli molto arrotondati. */
@Composable
fun SdrTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        android.os.Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> androidx.compose.material3.darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF5CE1E6),
            tertiary = androidx.compose.ui.graphics.Color(0xFFFFB74D))
        else -> androidx.compose.material3.lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF006A6E))
    }
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(36.dp),
    )
    MaterialTheme(colorScheme = scheme, shapes = shapes, content = content)
}

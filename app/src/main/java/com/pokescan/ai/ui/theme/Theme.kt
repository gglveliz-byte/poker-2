package com.pokescan.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Paleta fija oscura: amarillo Pokémon + azul noche, alto contraste
private val PokeDarkColors = darkColorScheme(
    primary = Color(0xFFFFCB05),
    onPrimary = Color(0xFF151515),
    secondary = Color(0xFF4FA3FF),
    onSecondary = Color(0xFF0A0E17),
    background = Color(0xFF0A0E17),
    onBackground = Color(0xFFE8ECF4),
    surface = Color(0xFF121826),
    onSurface = Color(0xFFE8ECF4),
    surfaceVariant = Color(0xFF1B2436),
    onSurfaceVariant = Color(0xFF9AA5B8),
    outline = Color(0xFF2C3A55),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF1A0000)
)

private val PokeShapes = Shapes(
    small = RoundedCornerShape(16.dp),   // inputs
    medium = RoundedCornerShape(20.dp),  // cards
    large = RoundedCornerShape(20.dp)
)

@Composable
fun PokeScanTheme(content: @Composable () -> Unit) {
    // Tema oscuro forzado (requisito), tipografía default del sistema (Roboto ≈ Inter)
    MaterialTheme(
        colorScheme = PokeDarkColors,
        typography = Typography(),
        shapes = PokeShapes,
        content = content
    )
}

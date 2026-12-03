package org.tcftrainer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Forest = Color(0xFF245B4D)
private val ForestDeep = Color(0xFF18463B)
private val Sage = Color(0xFFDCEBE2)
private val Apricot = Color(0xFFF2B879)
private val Ink = Color(0xFF20322D)
private val MutedInk = Color(0xFF68766F)
private val Canvas = Color(0xFFF7F8F4)
private val Paper = Color(0xFFFFFEFB)
private val Line = Color(0xFFE4E9E2)
private val SoftBlue = Color(0xFFE8EFF8)
private val SoftPeach = Color(0xFFFFF0E2)

private val AppLightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Sage,
    onPrimaryContainer = ForestDeep,
    secondary = Color(0xFFAB6C34),
    onSecondary = Color.White,
    secondaryContainer = SoftPeach,
    onSecondaryContainer = Color(0xFF623A17),
    tertiary = Color(0xFF496C91),
    onTertiary = Color.White,
    tertiaryContainer = SoftBlue,
    onTertiaryContainer = Color(0xFF203F61),
    background = Canvas,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEEF1EC),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFBBC6BC),
    outlineVariant = Line,
    error = Color(0xFFB33C35),
)

@Composable
fun TcfTrainerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppLightColors,
        content = content,
    )
}

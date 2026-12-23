package ua.loe.outages.ui.theme

import androidx.compose.ui.graphics.Color

// "Grid Navy + Amber". Brand colours are kept neutral (navy) with an amber accent so that the
// semantic power colours (green = on, red = off) are the only saturated signal on screen.
// Every text/background pair below is >= 4.5:1.

// Brand
val Navy = Color(0xFF1F3A5F)
val NavyLight = Color(0xFFA9C7F0)
val Amber = Color(0xFFF5A524)
val AmberBright = Color(0xFFFFB938)
val AmberDeep = Color(0xFF7A4F00)
val OnAmber = Color(0xFF2B1A00)

// Light neutrals
val LightSurface = Color(0xFFF7F9FC)
val LightOnSurface = Color(0xFF161C24)
val LightSurfaceVariant = Color(0xFFDDE3EA)
val LightOnSurfaceVariant = Color(0xFF47515E)
val LightOutline = Color(0xFF75808C)
val LightOutlineVariant = Color(0xFFC4CBD4)

// Dark neutrals
val DarkSurface = Color(0xFF0F141B)
val DarkOnSurface = Color(0xFFE1E6ED)
val DarkSurfaceVariant = Color(0xFF3A4450)
val DarkOnSurfaceVariant = Color(0xFFBDC6D1)
val DarkOutline = Color(0xFF87919D)
val DarkOutlineVariant = Color(0xFF3A4450)
val DarkContainer = Color(0xFF19202A)

// Semantic power colours
val PowerOnLight = Color(0xFF17794A)
val PowerOnDark = Color(0xFF5CD68F)
val PowerOffLight = Color(0xFFC62828)
val PowerOffDark = Color(0xFFFF8A80)
val WarningLight = AmberDeep
val WarningDark = AmberBright

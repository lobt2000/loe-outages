package ua.loe.outages.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.ui.text.powerHeadline

@Composable
fun headline(now: PowerNow): String = powerHeadline(LocalContext.current, now)

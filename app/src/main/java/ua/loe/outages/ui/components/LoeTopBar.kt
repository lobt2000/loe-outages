package ua.loe.outages.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import ua.loe.outages.ui.theme.LoeColors

/** Same branded top bar on every screen: navy in light mode, a dark container in dark mode. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoeTopBar(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LoeColors.status
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = c.appBar,
            titleContentColor = c.onAppBar,
            navigationIconContentColor = c.onAppBar,
            actionIconContentColor = c.onAppBar,
        ),
    )
}

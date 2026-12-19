package app.dadsdiary.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.dadsdiary.ui.theme.LocalTextScale

/**
 * An AlertDialog that follows the app's text size. A dialog opens in its own window, which
 * brings its own density and so drops the app's Large / Extra large setting: each slot here
 * puts it back.
 */
@Composable
fun SpyAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { AppTextSize(confirmButton) },
        modifier = modifier,
        dismissButton = dismissButton?.let { d -> { AppTextSize(d) } },
        title = title?.let { t -> { AppTextSize(t) } },
        icon = icon,
        text = text?.let { t -> { AppTextSize(t) } },
    )
}

/** Re-applies the app's text size inside a window that has lost it. */
@Composable
fun AppTextSize(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * LocalTextScale.current), content = content)
}

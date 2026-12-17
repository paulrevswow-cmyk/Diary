package app.dadsdiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Title row with a back arrow, for screens opened from a menu. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    }
}

/**
 * The top of every tab: a small gold "MISSION LOG · …" line over a serif title, with a short gold
 * rule underneath, so each tab looks like a page from the same file. [action] sits on the right.
 */
@Composable
fun TabHeader(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    kickerColor: Color = MaterialTheme.colorScheme.primary,
    /** Space on the left; less when the screen already pads its content. */
    inset: Dp = 16.dp,
    action: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(start = inset, end = 4.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(kicker, style = MaterialTheme.typography.labelSmall, color = kickerColor)
            Text(title, style = MaterialTheme.typography.headlineSmall)
            GoldRule(color = kickerColor)
        }
        action?.invoke()
    }
}

/** A short gold line under a title: the house style for headings. */
@Composable
fun GoldRule(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(modifier.padding(top = 6.dp).width(48.dp).height(2.dp).background(color))
}

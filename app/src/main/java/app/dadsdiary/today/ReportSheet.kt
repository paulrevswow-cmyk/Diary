package app.dadsdiary.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dadsdiary.ui.GunBarrel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fileDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

/**
 * The day's report as a page from a dossier: a "FILE" strip along the top, a faint gun-barrel
 * watermark while it's empty, and a gold SECURED stamp once there's a saved report. The stamp
 * thumps down when a save finishes; opening an already-filed day just shows it.
 */
@Composable
fun ReportSheet(
    date: LocalDate,
    text: String,
    onTextChange: (String) -> Unit,
    readOnly: Boolean,
    loading: Boolean,
    status: SaveStatus,
    modifier: Modifier = Modifier,
    /** The day's weather, if it's been filed. */
    weather: app.dadsdiary.data.DayWeather? = null,
    /** Goes up each time Dad presses "Finished": the stamp thumps down again to show it's filed. */
    filed: Int = 0,
    /** Lets the page know when the typing box is selected. */
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) scheme.primary else scheme.outlineVariant),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "FILE · ${date.format(fileDate).uppercase(Locale.UK)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                    // The day's codename, read out as words rather than shouted capitals.
                    val codename = Codename.of(date)
                    Text(
                        codename,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "Codename: " + codename.lowercase(Locale.UK) },
                    )
                    weather?.let { app.dadsdiary.weather.WeatherLine(it, Modifier.padding(top = 2.dp)) }
                }
                SecuredStamp(show = !loading && text.isNotBlank() && status == SaveStatus.Saved, status = status, date = date, filed = filed)
            }
            HorizontalDivider(color = scheme.outlineVariant)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!loading && text.isEmpty()) {
                    GunBarrel(Modifier.align(Alignment.Center).alpha(if (app.dadsdiary.ui.theme.LocalBright.current) 0.05f else 0.07f).clearAndSetSemantics { }, size = 170.dp)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    readOnly = readOnly,
                    interactionSource = interaction,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    placeholder = {
                        Text(
                            if (loading) "" else "No report filed for this day. Tap Report in below to talk, or tap here to type.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true),
                )
            }
        }
    }
}

@Composable
private fun SecuredStamp(show: Boolean, status: SaveStatus, date: LocalDate, filed: Int) {
    // Thump only when a save has just finished on this day, not when a filed day is opened.
    var lastStatus by remember(date) { mutableStateOf(status) }
    val justSaved = show && lastStatus != SaveStatus.Saved
    LaunchedEffect(status) { lastStatus = status }

    val scale = remember(date) { Animatable(1f) }
    val fade = remember(date) { Animatable(if (show) 1f else 0f) }
    // A ricochet the first time a day's report is secured, not at every pause in typing.
    var ricocheted by remember(date) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(show, date) {
        if (show && justSaved) {
            if (!ricocheted) {
                ricocheted = true
                app.dadsdiary.sound.SoundEffects.play(context, app.dadsdiary.sound.Sfx.Ricochet)
            }
            scale.snapTo(1.8f)
            fade.snapTo(0f)
            fade.animateTo(1f, tween(120))
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        } else {
            scale.snapTo(1f)
            fade.animateTo(if (show) 1f else 0f, tween(150))
        }
    }
    // "Finished" pressed on a report that was already saved: thump again so he sees it's done.
    // (If it was still saving, the thump above comes when the save lands.)
    var lastFiled by remember(date) { mutableIntStateOf(filed) }
    LaunchedEffect(filed) {
        if (filed == lastFiled) return@LaunchedEffect
        lastFiled = filed
        if (show) {
            scale.snapTo(1.8f)
            fade.snapTo(0f)
            fade.animateTo(1f, tween(120))
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    val gold = MaterialTheme.colorScheme.primary
    Text(
        "SECURED",
        color = gold,
        fontWeight = FontWeight.Black,
        fontSize = 13.sp,
        letterSpacing = 2.sp,
        modifier = Modifier
            .clearAndSetSemantics { } // "Secured" under the sheet already says it
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = fade.value
                rotationZ = -8f
            }
            .border(2.dp, gold, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

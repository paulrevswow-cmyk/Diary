package app.dadsdiary.agent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsdiary.photos.AddPhotoDialog
import app.dadsdiary.photos.PhotoImage
import app.dadsdiary.photos.rememberPhotoActions
import app.dadsdiary.photos.PhotoStore
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SpyAlertDialog
import app.dadsdiary.ui.capture
import app.dadsdiary.ui.sharePicture
import app.dadsdiary.ui.theme.Spy
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/** His spy ID card: photo, number, codename, rank and the headline figures. Can be sent as a picture. */
@Composable
fun IdCardScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = remember { AgentProfile(context) }
    // Bumped after an edit, so the card reads the details again.
    var edits by remember { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val facts by produceState<IdCardFacts?>(null) { value = AgentId.facts(AgentFiles.load(context)) }
    val layer = rememberGraphicsLayer()

    var adding by rememberSaveable { mutableStateOf(false) }
    // His photo: a selfie with the camera, or one already on the phone.
    val photoActions = rememberPhotoActions(
        onPhotos = { uris, afterwards ->
            scope.launch {
                val ok = uris.firstOrNull()?.let { PhotoStore(context).saveUpright(it, profile.photo, maxSide = 900) } == true
                afterwards()
                if (ok) edits++ else problem = "That photo couldn't be read. Try another."
            }
        },
        onProblem = { problem = it },
        single = true,
    )
    val choosePhoto = { adding = true }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Agent ID card", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val f = facts
            if (f != null) {
                // Read again after each edit.
                val details = remember(edits) { Triple(profile.name, profile.number, profile.codename) }
                val hasPhoto = remember(edits) { profile.photo.exists() }
                IdCard(
                    name = details.first, number = details.second, codename = details.third,
                    photo = if (hasPhoto) profile.photo else null, photoVersion = edits, facts = f,
                    modifier = Modifier.fillMaxWidth().capture(layer),
                )
                Text(
                    "The card keeps itself up to date as you file reports, swim, play golf and earn medals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { scope.launch { sharePicture(context, layer, "agent-id-card.png", "My agent ID card") } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("  Send it as a picture")
                }
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Text("  Change the name or number")
                }
                OutlinedButton(onClick = choosePhoto, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                    Text(if (hasPhoto) "  Change the photo" else "  Add your photo")
                }
            }
        }
    }

    if (adding) {
        AddPhotoDialog(
            onTake = { adding = false; photoActions.takePhoto() },
            onChoose = { adding = false; photoActions.choosePhotos() },
            onDismiss = { adding = false },
        )
    }
    if (editing) {
        EditDetailsDialog(
            name = profile.name,
            number = profile.number,
            hasPhoto = profile.photo.exists(),
            onSave = { name, number, newCodename ->
                profile.name = name
                profile.number = number
                if (newCodename) profile.codename = AgentId.newCodename()
                editing = false
                edits++
            },
            onRemovePhoto = { profile.photo.delete(); PhotoStore.forget(profile.photo); edits++ },
            onDismiss = { editing = false },
        )
    }
    problem?.let {
        SpyAlertDialog(
            onDismissRequest = { problem = null },
            title = { Text("No photo") },
            text = { Text(it, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = { problem = null }) { Text("OK") } },
        )
    }
}

/** The card itself, always black and gold (it's a picture he may send, so it doesn't follow bright mode). */
@Composable
fun IdCard(
    name: String,
    number: String,
    codename: String,
    photo: java.io.File?,
    facts: IdCardFacts,
    modifier: Modifier = Modifier,
    photoVersion: Int = 0,
) {
    val gold = Spy.Gold
    val ivory = Spy.Ivory
    val silver = Spy.Silver
    val type = MaterialTheme.typography
    val label = type.labelSmall.copy(color = gold)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Spy.Graphite, Spy.Black)))
            .border(2.dp, gold, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SECRET SERVICE", style = label, modifier = Modifier.weight(1f))
            Text("AGENT ID", style = label)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val photoShape = RoundedCornerShape(8.dp)
            Box(
                Modifier.size(width = 96.dp, height = 120.dp).clip(photoShape).background(Spy.Steel).border(1.dp, gold, photoShape),
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) {
                    androidx.compose.runtime.key(photoVersion) { PhotoImage(photo, maxSide = 600, modifier = Modifier.fillMaxSize()) }
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = silver, modifier = Modifier.size(64.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Field("NAME", name.ifBlank { "Agent $number" }, label, type.titleLarge.copy(color = ivory))
                Field("AGENT NO.", number, label, type.titleMedium.copy(color = ivory))
                Field("CODENAME", codename, label, type.titleSmall.copy(color = ivory))
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).heightIn(min = 1.dp).background(gold.copy(alpha = 0.6f)))
        // A line each: "Confidential" won't fit half the card at the biggest text size.
        Field("RANK", facts.rank, label, type.titleLarge.copy(color = gold))
        Field("CLEARANCE", facts.clearance.uppercase(), label, type.titleLarge.copy(color = gold))
        val n = NumberFormat.getIntegerInstance(Locale.UK)
        val km = if (facts.km < 100) String.format(Locale.UK, "%.1f", facts.km) else n.format(facts.km.toLong())
        val stats = listOf(
            "REPORTS" to n.format(facts.reports),
            "KM SWUM" to km,
            "GOLF ROUNDS" to n.format(facts.rounds),
            "HOLTS PUBS" to n.format(facts.pubs),
            "MEDALS" to n.format(facts.medals),
            "SERVING SINCE" to (facts.since?.toString() ?: "Today"),
        )
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (l, v) -> Field(l, v, label, type.headlineSmall.copy(color = ivory), Modifier.weight(1f)) }
            }
        }
        Text(
            AgentId.machineLine(number, codename),
            style = type.bodySmall.copy(color = silver, fontFamily = FontFamily.Monospace),
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }, // just decoration
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    labelStyle: androidx.compose.ui.text.TextStyle,
    valueStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
        Text(label, style = labelStyle)
        Text(value, style = valueStyle)
    }
}

@Composable
private fun EditDetailsDialog(
    name: String,
    number: String,
    hasPhoto: Boolean,
    onSave: (name: String, number: String, newCodename: Boolean) -> Unit,
    onRemovePhoto: () -> Unit,
    onDismiss: () -> Unit,
) {
    var n by rememberSaveable { mutableStateOf(name) }
    var no by rememberSaveable { mutableStateOf(number) }
    var newCodename by rememberSaveable { mutableStateOf(false) }
    var photoGone by rememberSaveable { mutableStateOf(false) }
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your ID card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = n,
                    onValueChange = { n = it.take(30) },
                    label = { Text("Name") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.width(220.dp),
                )
                OutlinedTextField(
                    value = no,
                    onValueChange = { no = it.take(6) },
                    label = { Text("Agent number") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.width(220.dp),
                )
                TextButton(onClick = { newCodename = !newCodename }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (newCodename) "✓ New codename on saving" else "Give me a new codename")
                }
                if (hasPhoto && !photoGone) {
                    TextButton(onClick = { photoGone = true; onRemovePhoto() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Take the photo off")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(n, no, newCodename) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

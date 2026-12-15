package app.dadsdiary.diary

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.data.EntryPreview
import app.dadsdiary.data.SearchHit
import app.dadsdiary.today.longText
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
// Matching words: black on gold, like a highlighter on a classified file.
private val Highlight = SpanStyle(fontWeight = FontWeight.Bold, color = app.dadsdiary.ui.theme.Spy.Black, background = app.dadsdiary.ui.theme.Spy.Gold)

@Composable
fun DiaryScreen(
    onOpenEntry: (LocalDate) -> Unit,
    onOpenSayings: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    vm: DiaryViewModel = viewModel(),
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val browse by vm.browse.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize()) {
        SearchBar(query = query, onQueryChange = vm::setQuery, onOpenSayings = onOpenSayings, onOpenSettings = onOpenSettings)
        when (val r = results) {
            SearchResults.None -> browse?.let { BrowseList(it, onOpenEntry) } ?: Loading()
            SearchResults.Searching -> Loading()
            is SearchResults.Found -> SearchResultsList(r, onOpenEntry)
        }
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, onOpenSayings: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var menuOpen by remember { mutableStateOf(false) }

    // Speak a search using the phone's own speech screen (needs no permission).
    val speak = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onQueryChange)
    }
    val speechIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what to look for in the files")
    }
    val canSpeak = remember { speechIntent.resolveActivity(context.packageManager) != null }

    Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text("Search the files", style = MaterialTheme.typography.bodyLarge) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                when {
                    query.isNotEmpty() -> IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                    canSpeak -> IconButton(onClick = {
                        try { speak.launch(speechIntent) } catch (_: ActivityNotFoundException) {}
                    }) {
                        Icon(Icons.Filled.Mic, contentDescription = "Say what to search for")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        )
        Box {
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("The Ste P dossier", style = MaterialTheme.typography.bodyLarge) },
                    onClick = { menuOpen = false; onOpenSayings() },
                )
                DropdownMenuItem(
                    text = { Text("Q Branch: settings and backup", style = MaterialTheme.typography.bodyLarge) },
                    onClick = { menuOpen = false; onOpenSettings() },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowseList(list: BrowseList, onOpenEntry: (LocalDate) -> Unit) {
    if (list.rows.isEmpty()) {
        Message("No files yet. File a report on the Report tab.")
        return
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (list.yearStarts.size > 1) {
        // Jump to a year: highlights the year currently at the top of the list.
        // derivedStateOf: only redraw the buttons when the year changes, not on every scroll step.
        val currentYear by remember(list) {
            derivedStateOf { list.yearStarts.lastOrNull { it.second <= listState.firstVisibleItemIndex }?.first }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list.yearStarts, key = { it.first }) { (year, index) ->
                FilterChip(
                    selected = year == currentYear,
                    onClick = { scope.launch { listState.scrollToItem(index) } },
                    label = { Text(year.toString(), style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        for (row in list.rows) {
            when (row) {
                is BrowseRow.OnThisDay -> item(key = row.key) { OnThisDayCard(row.entries, onOpenEntry) }
                is BrowseRow.MonthHeader -> stickyHeader(key = row.key) { MonthHeader(row) }
                is BrowseRow.Entry -> item(key = row.key) {
                    EntryRow(row.date, AnnotatedString(row.entry.preview.replace('\n', ' ')), onOpenEntry)
                }
            }
        }
    }
}

@Composable
private fun OnThisDayCard(entries: List<EntryPreview>, onOpenEntry: (LocalDate) -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().padding(12.dp)) {
        Text(
            "From the archives: on this day",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp).semantics { heading() },
        )
        entries.forEach { e ->
            val date = LocalDate.parse(e.date)
            val yearsAgo = LocalDate.now().year - date.year
            Column(
                Modifier.fillMaxWidth().clickable { onOpenEntry(date) }.padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    "${date.year} · $yearsAgo year${if (yearsAgo == 1) "" else "s"} ago",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    e.preview.replace('\n', ' '),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MonthHeader(row: BrowseRow.MonthHeader) {
    Text(
        row.month.format(monthFormat),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
    )
}

@Composable
private fun EntryRow(date: LocalDate, text: AnnotatedString, onOpenEntry: (LocalDate) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Open this file") { onOpenEntry(date) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(date.longText(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider()
}

@Composable
private fun SearchResultsList(found: SearchResults.Found, onOpenEntry: (LocalDate) -> Unit) {
    val n = found.hits.size
    val what = found.words.joinToString(" ")
    if (n == 0) {
        Message("No files found for “$what”. Try fewer words or a different spelling.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "count") {
            Text(
                "${NumberFormat.getIntegerInstance().format(n)} ${if (n == 1) "file" else "files"} found for “$what”",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider()
        }
        items(found.hits, key = { it.date }) { hit -> EntryRow(LocalDate.parse(hit.date), hit.highlighted(), onOpenEntry) }
    }
}

private fun SearchHit.highlighted(): AnnotatedString {
    val h = SearchQuery.parseSnippet(snippet)
    return buildAnnotatedString {
        append(h.text)
        h.highlights.forEach { addStyle(Highlight, it.first, it.last + 1) }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) { CircularProgressIndicator() }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(24.dp))
}

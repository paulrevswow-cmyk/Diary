package app.dadsdiary.diary

import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.FolderOpen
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.UK)
// Matching words: black on gold, like a highlighter on a classified file.
private val Highlight = SpanStyle(fontWeight = FontWeight.Bold, color = app.dadsdiary.ui.theme.Spy.Black, background = app.dadsdiary.ui.theme.Spy.Gold)

@Composable
fun DiaryScreen(
    onOpenEntry: (LocalDate) -> Unit,
    onOpenSayings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMedals: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenIdCard: () -> Unit = {},
    onOpenQuiz: () -> Unit = {},
    onOpenDebrief: () -> Unit = {},
    vm: DiaryViewModel = viewModel(),
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val browse by vm.browse.collectAsStateWithLifecycle()
    val order by vm.order.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize()) {
        app.dadsdiary.ui.TabHeader("MISSION LOG · THE FILES", "Your files", action = {
            FilesMenu(
                listOf(
                    "The Ste P dossier" to onOpenSayings,
                    "Commendations: your medals" to onOpenMedals,
                    "Agent ID card" to onOpenIdCard,
                    "Q's quiz" to onOpenQuiz,
                    "Mission debrief: your year" to onOpenDebrief,
                    "Q Branch: settings and backup" to onOpenSettings,
                ),
            )
        })
        SearchBar(query = query, onQueryChange = vm::setQuery)
        OrderPicker(order, vm::setOrder)
        when (val r = results) {
            // key(order): a new order starts again from the top of the list.
            SearchResults.None -> browse?.let { androidx.compose.runtime.key(order) { BrowseList(it, onOpenEntry) } } ?: Loading()
            SearchResults.Searching -> Loading()
            is SearchResults.Found -> SearchResultsList(r, onOpenEntry)
        }
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current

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

    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
    }
}

/** The dossier, medals, ID card, quiz, debrief and Q Branch, from the ⋮ at the top of the Files tab. */
@Composable
private fun FilesMenu(items: List<Pair<String, () -> Unit>>) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options") }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            items.forEach { (label, open) ->
                DropdownMenuItem(
                    text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
                    onClick = { menuOpen = false; open() },
                )
            }
        }
    }
}

/** Newest first or oldest first: applies to the list and to search results. */
@Composable
private fun OrderPicker(order: FilesOrder, onChange: (FilesOrder) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        FilesOrder.entries.forEachIndexed { i, o ->
            SegmentedButton(
                modifier = Modifier.heightIn(min = 48.dp),
                selected = order == o,
                onClick = { onChange(o) },
                shape = SegmentedButtonDefaults.itemShape(i, FilesOrder.entries.size),
                icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
            ) { Text(o.label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowseList(list: BrowseList, onOpenEntry: (LocalDate) -> Unit) {
    if (list.rows.isEmpty()) {
        app.dadsdiary.ui.EmptyState(Icons.Filled.FolderOpen, "No files yet", "File a report on the Report tab and it will appear here.")
        return
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // The year and month at the top of the list: their buttons are lit.
    // derivedStateOf: only redraw the buttons when these change, not on every scroll step.
    val currentMonth by remember(list) {
        derivedStateOf { list.monthStarts.lastOrNull { it.second <= listState.firstVisibleItemIndex }?.first }
    }
    val currentYear = currentMonth?.year ?: list.yearStarts.firstOrNull()?.first

    if (list.yearStarts.size > 1) {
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
    // Jump to a month of the year on screen.
    val months = list.monthsOf(currentYear)
    if (list.monthStarts.size > 1 && months.isNotEmpty()) {
        val monthRow = rememberLazyListState()
        // Keep the lit month in view as the list scrolls.
        androidx.compose.runtime.LaunchedEffect(currentMonth, currentYear) {
            val i = months.indexOfFirst { it.first == currentMonth }
            if (i >= 0) monthRow.animateScrollToItem(maxOf(0, i - 2))
        }
        LazyRow(state = monthRow, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(months, key = { it.first.toString() }) { (month, index) ->
                FilterChip(
                    selected = month == currentMonth,
                    onClick = { scope.launch { listState.scrollToItem(index) } },
                    label = { Text(month.format(shortMonth), style = MaterialTheme.typography.labelLarge) },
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
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth().padding(12.dp)) {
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
        app.dadsdiary.ui.EmptyState(Icons.Filled.SearchOff, "Nothing found", "No files mention “$what”. Try fewer words or a different spelling.")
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


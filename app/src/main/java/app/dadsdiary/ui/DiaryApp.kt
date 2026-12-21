package app.dadsdiary.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material.icons.filled.SportsBar
import androidx.compose.material3.NavigationBarItemDefaults
import app.dadsdiary.sos.SosScreen
import app.dadsdiary.ui.theme.Spy
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.dadsdiary.diary.DiaryScreen
import app.dadsdiary.golf.GolfScreen
import app.dadsdiary.swim.SwimmingScreen
import app.dadsdiary.sayings.SayingsScreen
import app.dadsdiary.settings.SettingsScreen
import androidx.activity.compose.BackHandler
import app.dadsdiary.today.TodayScreen
import app.dadsdiary.medals.MedalsScreen
import app.dadsdiary.agent.DebriefReadyDialog
import app.dadsdiary.agent.DebriefScreen
import app.dadsdiary.agent.IdCardScreen
import app.dadsdiary.agent.QuizScreen
import app.dadsdiary.medals.NewMedalsDialog
import app.dadsdiary.today.TodayViewModel
import java.text.NumberFormat

/** Screens opened from the Diary tab's menu, shown in place of the tab's content. */
private enum class Overlay { Sayings, Settings, Medals, IdCard, Quiz, Debrief }

private enum class Tab(val label: String, val icon: ImageVector) {
    Today("Report", Icons.Filled.EditNote),
    Diary("Files", Icons.Filled.Search),
    Swimming("Training", Icons.Filled.Pool),
    Golf("Golf", Icons.Filled.GolfCourse),
    Sos("SOS", Icons.Filled.SportsBar),
}

@Composable
fun DiaryApp(openReport: Int = 0, vm: MainViewModel = viewModel()) {
    val counts by vm.counts.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val setUpDone by vm.setUpDone.collectAsStateWithLifecycle()
    val medals by vm.medals.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var confirmReplace by rememberSaveable { mutableStateOf(false) }
    // True after opening an entry from the Diary tab, so Today can offer "Back to search".
    var openedFromDiary by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    BackHandler(enabled = overlay != null) { overlay = null }
    val todayVm: TodayViewModel = viewModel()
    // The reminder notification was tapped: straight to today's report.
    androidx.compose.runtime.LaunchedEffect(openReport) {
        if (openReport > 0) {
            overlay = null
            tab = Tab.Today
            openedFromDiary = false
            todayVm.open(java.time.LocalDate.now())
        }
    }
    // Keeps each tab's scroll position and other UI state while on another tab.
    val tabState = rememberSaveableStateHolder()

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val startImport = { pickFile.launch(arrayOf("*/*")) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t; openedFromDiary = false; overlay = null },
                        icon = { Icon(t.icon, contentDescription = null) },
                        // One line, shrinking to fit at the biggest text sizes ("Training" used to wrap).
                        label = {
                            androidx.compose.foundation.text.BasicText(
                                t.label,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium.copy(color = androidx.compose.material3.LocalContentColor.current),
                                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                                    minFontSize = 10.sp,
                                    maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                                ),
                            )
                        },
                        // SOS stands out in alert red.
                        colors = if (t == Tab.Sos) {
                            NavigationBarItemDefaults.colors(unselectedIconColor = MaterialTheme.colorScheme.error, unselectedTextColor = MaterialTheme.colorScheme.error, selectedTextColor = MaterialTheme.colorScheme.error)
                        } else {
                            NavigationBarItemDefaults.colors()
                        },
                    )
                }
            }
        },
    ) { padding ->
        val c = counts
        val firstRun = c != null && c.isEmpty && !setUpDone
        val loadFile = { if (c == null || c.isEmpty) startImport() else confirmReplace = true }
        if (c != null && !firstRun) {
            // A page (Sayings, Q Branch) slides over the tabs; changing tab fades.
            androidx.compose.animation.AnimatedContent(
                targetState = overlay?.name ?: "tab:${tab.name}",
                transitionSpec = {
                    when {
                        !targetState.startsWith("tab:") -> Transitions.open
                        !initialState.startsWith("tab:") -> Transitions.back
                        else -> Transitions.tab
                    }
                },
                label = "screen",
            ) { screen ->
            when (screen) {
                Overlay.Sayings.name -> SayingsScreen(onBack = { overlay = null }, modifier = Modifier.padding(padding))
                Overlay.Settings.name -> SettingsScreen(onBack = { overlay = null }, onRestore = loadFile, modifier = Modifier.padding(padding))
                Overlay.Medals.name -> MedalsScreen(medals.orEmpty(), onBack = { overlay = null }, modifier = Modifier.padding(padding))
                Overlay.IdCard.name -> IdCardScreen(onBack = { overlay = null }, modifier = Modifier.padding(padding))
                Overlay.Quiz.name -> QuizScreen(onBack = { overlay = null }, modifier = Modifier.padding(padding))
                Overlay.Debrief.name -> DebriefScreen(onBack = { overlay = null }, modifier = Modifier.padding(padding))
                else -> tabState.SaveableStateProvider(screen) {
                when (Tab.valueOf(screen.removePrefix("tab:"))) {
                    Tab.Today -> TodayScreen(
                        // The tab bar's space is already left: the keyboard only needs the rest.
                        modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                        vm = todayVm,
                        onBackToDiary = if (openedFromDiary) ({ tab = Tab.Diary; openedFromDiary = false }) else null,
                    )
                    Tab.Swimming -> SwimmingScreen(Modifier.padding(padding))
                    Tab.Golf -> GolfScreen(Modifier.padding(padding))
                    Tab.Sos -> SosScreen(Modifier.padding(padding))
                    Tab.Diary -> DiaryScreen(
                        onOpenEntry = { date ->
                            todayVm.open(date)
                            openedFromDiary = true
                            tab = Tab.Today
                        },
                        onOpenSayings = { overlay = Overlay.Sayings },
                        onOpenSettings = { overlay = Overlay.Settings },
                        onOpenMedals = { overlay = Overlay.Medals },
                        onOpenIdCard = { overlay = Overlay.IdCard },
                        onOpenQuiz = { overlay = Overlay.Quiz },
                        onOpenDebrief = { overlay = Overlay.Debrief },
                        modifier = Modifier.padding(padding),
                    )
                }
                }
            }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    c == null -> CircularProgressIndicator()
                    firstRun -> FirstRun(
                        onImport = startImport,
                        onStartEmpty = vm::startEmpty,
                        working = importState == ImportState.Working,
                    )
                }
            }
        }
    }

    val showWhatsNew by vm.showWhatsNew.collectAsStateWithLifecycle()
    if (showWhatsNew) WhatsNewDialog(onDismiss = vm::whatsNewSeen)

    // New medals are announced once nothing else is on screen.
    val newMedals by vm.newMedals.collectAsStateWithLifecycle()
    val quiet = counts?.let { !(it.isEmpty && !setUpDone) } == true && !showWhatsNew && !confirmReplace && importState is ImportState.Idle
    val christmasCard by vm.showChristmasCard.collectAsStateWithLifecycle()
    val debriefYear by vm.debriefReady.collectAsStateWithLifecycle()
    if (quiet && christmasCard) {
        ChristmasCard(onDismiss = vm::christmasCardSeen)
    } else if (quiet && debriefYear != null) {
        DebriefReadyDialog(
            debriefYear!!,
            onOpen = { vm.debriefSeen(); overlay = Overlay.Debrief },
            onDismiss = vm::debriefSeen,
        )
    } else if (quiet && newMedals.isNotEmpty()) {
        NewMedalsDialog(
            newMedals,
            onOpen = { vm.medalsSeen(); overlay = Overlay.Medals },
            onDismiss = vm::medalsSeen,
        )
    }

    if (confirmReplace) {
        app.dadsdiary.ui.SpyAlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Replace all the files?") },
            text = {
                Text(
                    "Loading a file shreds every report, swim and saying now in the app and " +
                        "puts the file's contents in their place.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReplace = false; startImport() }) { Text("Replace them") }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Cancel") } },
        )
    }

    when (val s = importState) {
        is ImportState.Done -> MessageDialog("Mission accomplished", s.message, vm::dismissImportMessage)
        is ImportState.Failed -> MessageDialog("Mission failed", s.message, vm::dismissImportMessage)
        else -> Unit
    }
}

@Composable
private fun FirstRun(onImport: () -> Unit, onStartEmpty: () -> Unit, working: Boolean) {
    app.dadsdiary.ui.GunBarrel()
    Text("WELCOME, AGENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    Text("Your Mission Log", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
        "To bring in your old diary and swims, tap the button below and choose the mission file you were sent.",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    if (working) {
        CircularProgressIndicator()
    } else {
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            Text("Load the mission file")
        }
        TextButton(onClick = onStartEmpty, modifier = Modifier.heightIn(min = 56.dp)) {
            Text("No file? Start a fresh log")
        }
    }
}

@Composable
private fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

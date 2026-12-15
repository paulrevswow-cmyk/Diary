package app.dadsdiary

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Lives as long as the app process. Used for saves that must finish even if the
 * screen that started them goes away (e.g. Dad presses Home mid-sentence).
 */
object AppScope : CoroutineScope by CoroutineScope(SupervisorJob() + Dispatchers.Default)

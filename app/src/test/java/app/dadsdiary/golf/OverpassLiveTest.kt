package app.dadsdiary.golf

import org.junit.Test

/** Manual check against the real servers: LIVE_OVERPASS=1 ./gradlew testDebugUnitTest --tests '*OverpassLive*' */
class OverpassLiveTest {
    @Test
    fun rawAnswers() {
        if (System.getenv("LIVE_OVERPASS") == null) return
        val body = "data=" + java.net.URLEncoder.encode(Overpass.query(Place(52.4778, -1.8990)), "UTF-8")
        for (server in Overpass.servers) {
            try {
                val c = java.net.URL(server).openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.readTimeout = 100_000
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                c.setRequestProperty("User-Agent", "MissionLog-Android/1.0 (personal diary app)")
                c.outputStream.use { it.write(body.toByteArray()) }
                val code = c.responseCode
                val text = (if (code < 400) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() } ?: ""
                println("RAW $server -> $code ${c.contentType} len=${text.length} " + text.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").take(400))
            } catch (e: Exception) { println("RAW $server -> $e") }
        }
    }

    @Test
    fun fetchForReal() {
        if (System.getenv("LIVE_OVERPASS") == null) return
        repeat(4) {
            val t = System.currentTimeMillis()
            try {
                val found = Overpass.fetch(Place(52.4778, -1.8990))
                println("LIVE OK: ${found.size} courses in ${System.currentTimeMillis() - t} ms")
            } catch (e: Exception) {
                println("LIVE FAILED after ${System.currentTimeMillis() - t} ms: $e")
            }
        }
    }
}

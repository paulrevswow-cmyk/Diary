package app.dadsdiary.diary

import app.dadsdiary.data.DayWeather
import app.dadsdiary.data.SearchHit
import app.dadsdiary.weather.Weather
import app.dadsdiary.weather.WeatherSearch

/**
 * Search with weather words in it ("golf rain"): a report is found if its text has every word,
 * or if it has the other words and the day's weather fits the weather words. Days found by their
 * weather show it, highlighted, before the report.
 */
object WeatherHits {
    /**
     * [textHits] match every word in the text; [candidates] match the other words (or are every
     * report when there are none). Newest first.
     */
    fun merge(textHits: List<SearchHit>, candidates: List<SearchHit>, weather: Map<String, DayWeather>, words: List<String>): List<SearchHit> {
        val weatherWords = words.filter(WeatherSearch::isWeatherWord)
        val found = textHits.map { it.date }.toSet()
        val byWeather = candidates.filter { it.date !in found }.mapNotNull { hit ->
            val w = weather[hit.date]?.takeIf { WeatherSearch.matches(weatherWords, it) } ?: return@mapNotNull null
            SearchHit(hit.date, SearchQuery.START + Weather.line(w) + SearchQuery.END + " · " + hit.snippet)
        }
        return (textHits + byWeather).sortedByDescending { it.date }
    }
}

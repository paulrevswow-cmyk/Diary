package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse

/**
 * Folds a fresh map search into the saved courses. The map only fills in or refreshes its own
 * facts (location, town, website, phone, private); anything Dad has entered (name, par, ratings,
 * notes, rounds) is never overwritten. A course Dad added by hand with the same name is linked
 * to the map's one rather than duplicated.
 */
object CourseMerge {
    data class Result(val inserts: List<GolfCourse>, val updates: List<GolfCourse>)

    fun merge(existing: List<GolfCourse>, found: List<FoundCourse>): Result {
        val byOsm = existing.filter { it.osmId != null }.associateBy { it.osmId }
        val handAdded = existing.filter { it.osmId == null }.toMutableList()
        val inserts = mutableListOf<GolfCourse>()
        val updates = mutableListOf<GolfCourse>()
        for (f in found) {
            val old = byOsm[f.osmId] ?: handAdded.firstOrNull { Overpass.sameName(it.name, f.name) }?.also { handAdded.remove(it) }
            if (old == null) {
                inserts += GolfCourse(
                    osmId = f.osmId, name = f.name, lat = f.place.lat, lon = f.place.lon, town = f.town,
                    website = f.website, phone = f.phone, holes = f.holes, par = f.par, privateClub = f.privateClub,
                )
            } else {
                val new = old.copy(
                    osmId = f.osmId,
                    lat = f.place.lat,
                    lon = f.place.lon,
                    town = f.town ?: old.town,
                    website = f.website ?: old.website,
                    phone = f.phone ?: old.phone,
                    holes = old.holes ?: f.holes,
                    par = old.par ?: f.par,
                    privateClub = f.privateClub,
                )
                if (new != old) updates += new
            }
        }
        return Result(inserts, updates)
    }
}

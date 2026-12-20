package app.dadsdiary.today

import java.time.LocalDate

/**
 * Each day's mission gets its own codename, "OPERATION VELVET KIPPER" style. It comes from the
 * date alone, so a day always has the same name, and no two days share one for about 4½ years.
 */
object Codename {
    // 40 and 41 have no common factor, so every pairing comes round once in 40 × 41 days.
    private val ADJECTIVES = listOf(
        "VELVET", "SILENT", "GOLDEN", "CRIMSON", "MIDNIGHT", "COPPER", "TWEED", "WOOLLEN", "SILVER", "THUNDER",
        "MARMALADE", "BRASS", "PEPPERED", "FOGGY", "IRON", "PLATINUM", "MISTY", "AMBER", "SCARLET", "STORMY",
        "MOONLIT", "DOUBLE", "FROSTY", "BUTTERED", "OAKEN", "BRONZE", "PINSTRIPE", "TOASTED", "RAINY", "COBALT",
        "SECRET", "HIGHLAND", "JADE", "SATIN", "ROYAL", "PICKLED", "EMERALD", "WHISPERING", "SHADOW", "NORTHERN",
    )
    private val NOUNS = listOf(
        "KIPPER", "TEAPOT", "BADGER", "CROSSWORD", "UMBRELLA", "BULLDOG", "PIGEON", "CRUMPET", "TROMBONE", "LIGHTHOUSE",
        "CARDIGAN", "HEDGEHOG", "WALRUS", "BISCUIT", "OTTER", "COMPASS", "SPANNER", "PUFFIN", "MACKEREL", "GNOME",
        "TROLLEY", "FALCON", "PORRIDGE", "CHIMNEY", "TOAD", "BOWLER", "DOMINO", "SPROUT", "HADDOCK", "BEACON",
        "PELICAN", "CANAL", "FLAMINGO", "PASTY", "GANNET", "WELLINGTON", "PIPER", "TELESCOPE", "MOOSE", "TRUMPET",
        "CORMORANT",
    )

    fun of(date: LocalDate): String {
        app.dadsdiary.ui.Festive.codename(date)?.let { return it }
        val d = date.toEpochDay()
        val adjective = ADJECTIVES[Math.floorMod(d * 17, ADJECTIVES.size.toLong()).toInt()]
        val noun = NOUNS[Math.floorMod(d * 23, NOUNS.size.toLong()).toInt()]
        return "OPERATION $adjective $noun"
    }
}

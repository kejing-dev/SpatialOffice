package io.embodit.spatialoffice.ui.home

/**
 * v0.7.1 (QA #17 q17-1, D44): what the local Browse page shows under the folder list, so a short folder (or the
 * three places at the top) is not a mostly empty page in the 720 dp home window.
 *
 * Every block is something the page is for, never a bigger font or taller control:
 * - [Plan.more]   "File somewhere else?" + [Open file…] (the system picker), first, whenever it fits;
 * - [Plan.places] the other places as chips with how many items each holds (jump there without [Up] [Up]);
 * - [Plan.newCards] / [Plan.newRow] start a new file (saved in Documents/SpatialOffice), as the cards of
 *   Recent / New when there is room for them, else as one row of three buttons.
 * Blocks are added in that order while the estimated page still ends above the window's bottom padding.
 *
 * Heights are dp measured on the v0.7.0 emulator screenshots (QA #17 shots 91 / 93, window 720 dp = 834 px at
 * 1932 px wide): title glyphs start 29 dp below the window top, the list starts at 167 dp, a file row is 77 dp + 8.
 */
internal object BrowseFill {
    const val WINDOW = 720
    const val TOP_GAP = 29
    /** Bottom of the scroll area: window minus PageBody's 24 dp bottom padding. */
    const val LIMIT = WINDOW - 24
    const val LIST_TOP = 167
    const val ROW = 85
    const val EMPTY = 48
    const val GRANT = 120
    const val MORE = 81
    const val PLACES = 112
    const val NEW_ROW = 100
    const val NEW_CARDS = 246
    /** Cover height of the new-file cards here: card = cover + 78 dp. */
    const val CARD_COVER = 120

    data class Plan(val more: Boolean, val places: Boolean, val newCards: Boolean, val newRow: Boolean, val bottom: Int) {
        /** D44 measure: blank above + below the content block, as a share of the window height. */
        val blank: Double get() = (TOP_GAP + (WINDOW - minOf(bottom, LIMIT)).coerceAtLeast(0)).toDouble() / WINDOW
    }

    /** [entries] = items listed in the folder, null at the device root (the three places). [grant] = the all-files row shows. */
    fun plan(entries: Int?, grant: Boolean): Plan {
        var y = LIST_TOP + when {
            entries == null -> 3 * ROW
            entries == 0 -> EMPTY
            else -> minOf(entries, 40) * ROW
        }
        if (grant) y += GRANT
        fun fits(h: Int) = y + h <= LIMIT
        val more = fits(MORE).also { if (it) y += MORE }
        val places = entries != null && fits(PLACES)
        if (places) y += PLACES
        val cards = fits(NEW_CARDS)
        if (cards) y += NEW_CARDS
        val row = !cards && fits(NEW_ROW)
        if (row) y += NEW_ROW
        return Plan(more, places, cards, row, y)
    }
}

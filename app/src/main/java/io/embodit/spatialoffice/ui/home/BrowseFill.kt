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
 *
 * v0.7.2 (motion merge): a window made smaller than its design size is drawn smaller in one proportion ([Fitted]), so
 * the page is laid out in [window] dp of its own, not always 720: 1120 × 720 shrunk evenly lays out in ~669 dp, and a
 * window made only lower in 620. The plan takes that height ([LocalWinHeight]); 720 when it is not known.
 */
internal object BrowseFill {
    const val WINDOW = 720
    const val TOP_GAP = 29
    /** PageBody's bottom padding. */
    const val BOTTOM_PAD = 24
    /** Bottom of the scroll area in the default window: window minus PageBody's bottom padding. */
    const val LIMIT = WINDOW - BOTTOM_PAD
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
    /** v0.7.2: in a window laid out lower than 720 dp the cards may take a lower cover, down to this, before falling back to the row. */
    const val MIN_COVER = 80

    data class Plan(val more: Boolean, val places: Boolean, val newCards: Boolean, val newRow: Boolean, val bottom: Int, val window: Int = WINDOW, val cover: Int = CARD_COVER) {
        /** Bottom of the scroll area in this window. */
        val limit: Int get() = window - BOTTOM_PAD
        /** D44 measure: blank above + below the content block, as a share of the window height. */
        val blank: Double get() = (TOP_GAP + (window - minOf(bottom, limit)).coerceAtLeast(0)).toDouble() / window
    }

    /**
     * [entries] = items listed in the folder, null at the device root (the three places). [grant] = the all-files row shows.
     * [window] = height the page is laid out in (dp of the window's own scale).
     */
    fun plan(entries: Int?, grant: Boolean, window: Int = WINDOW): Plan {
        val limit = window - BOTTOM_PAD
        var y = LIST_TOP + when {
            entries == null -> 3 * ROW
            entries == 0 -> EMPTY
            else -> minOf(entries, 40) * ROW
        }
        if (grant) y += GRANT
        fun fits(h: Int) = y + h <= limit
        val more = fits(MORE).also { if (it) y += MORE }
        val places = entries != null && fits(PLACES)
        if (places) y += PLACES
        // the cards' cover gives up to 40 dp before the cards turn into the row of three buttons
        val cover = (limit - y - (NEW_CARDS - CARD_COVER)).coerceAtMost(CARD_COVER)
        val cards = cover >= MIN_COVER
        if (cards) y += NEW_CARDS - CARD_COVER + cover
        val row = !cards && fits(NEW_ROW)
        if (row) y += NEW_ROW
        return Plan(more, places, cards, row, y, window, if (cards) cover else CARD_COVER)
    }
}

package io.embodit.spatialoffice.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** QA #17 q17-1 (D44): every state of the local Browse page keeps blank above + below the content ≤ 25 % (aim ≤ 22 %). */
class BrowseFillTest {
    private val counts: List<Int?> = listOf(null) + (0..12).toList()

    @Test fun everyStateIsFull() {
        for (grant in listOf(false, true)) for (n in counts) {
            val p = BrowseFill.plan(n, grant)
            assertTrue("entries=$n grant=$grant blank=${p.blank}", p.blank <= 0.22)
        }
    }

    @Test fun blocksNeverPushThePageOffTheWindow() {
        // added blocks never make a page scroll that would not scroll anyway (the list itself may)
        for (grant in listOf(false, true)) for (n in counts) {
            val p = BrowseFill.plan(n, grant)
            val list = BrowseFill.plan(n, grant).let { it.bottom - (if (it.more) BrowseFill.MORE else 0) - (if (it.places) BrowseFill.PLACES else 0) -
                (if (it.newCards) BrowseFill.NEW_CARDS else 0) - (if (it.newRow) BrowseFill.NEW_ROW else 0) }
            if (list <= BrowseFill.LIMIT) assertTrue("entries=$n grant=$grant bottom=${p.bottom}", p.bottom <= BrowseFill.LIMIT)
        }
    }

    @Test fun shortPagesKeepTheWayToEverythingElse() {
        // q1-6: [Open file…] follows the places list and any folder of up to five items
        for (n in listOf(null, 0, 1, 2, 3, 4, 5)) assertTrue("entries=$n", BrowseFill.plan(n, grant = false).more)
        for (n in listOf(null, 0, 1, 2, 3)) assertTrue("entries=$n grant", BrowseFill.plan(n, grant = true).more)
    }

    @Test fun rootListsNoPlacesTwiceAndEmptyFolderOffersNewCards() {
        assertFalse(BrowseFill.plan(null, false).places)
        val empty = BrowseFill.plan(0, false)
        assertTrue(empty.places && empty.newCards && empty.more)
        val two = BrowseFill.plan(2, false) // QA #17: Documents/SpatialOffice with two files was 46 %
        assertTrue(two.places && (two.newRow || two.newCards))
        assertTrue(BrowseFill.plan(null, false).newRow) // QA #17: the three places were 34 %
    }

    @Test fun longFoldersAddNothing() {
        val p = BrowseFill.plan(12, false)
        assertFalse(p.more || p.places || p.newCards || p.newRow)
    }
}

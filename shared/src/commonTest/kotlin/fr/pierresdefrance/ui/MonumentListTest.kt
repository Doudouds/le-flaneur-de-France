package fr.pierresdefrance.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class MonumentListTest {
    @Test fun distanceUsesFrenchDecimalSeparatorAndTruncatesMetres() {
        assertEquals("0 m", distanceLabel(0.0))
        assertEquals("999 m", distanceLabel(0.9999))
        assertEquals("1,0 km", distanceLabel(1.0))
        assertEquals("1,3 km", distanceLabel(1.25))
        assertEquals("10,0 km", distanceLabel(9.99))
    }

    @Test fun communeNamesAreGroupedWithoutDuplicates() {
        assertEquals("Tours", communeLabel("Tours"))
        assertEquals("Tours et 1 autre commune", communeLabel("Tours; Amboise; Tours"))
        assertEquals("Tours et 2 autres communes", communeLabel("Tours; Amboise; Blois"))
    }
}

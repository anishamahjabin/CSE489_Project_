package com.campusconnect.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamesTest {

    @Test fun firstName_takesFirstWord() = assertEquals("Ayesha", Names.firstName("Ayesha Rahman"))

    @Test fun firstName_trimsAndCollapsesSpaces() = assertEquals("Nabil", Names.firstName("   Nabil   Hasan "))

    @Test fun firstName_blankIsNull() {
        assertNull(Names.firstName("   "))
        assertNull(Names.firstName(null))
    }

    @Test fun initials_firstAndLastWord() = assertEquals("AR", Names.initials("ayesha binte rahman"))

    @Test fun initials_singleWord() = assertEquals("N", Names.initials("Nabil"))

    @Test fun initials_blank() = assertEquals("", Names.initials(" "))
}

package com.myhiking.log.presentation.profile.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OpenSourceLicensesTest {

    @Test
    fun `hard wrapped lines join into one paragraph`() {
        val text = "Permission is hereby granted,\n  free of charge.\n\nTHE SOFTWARE IS PROVIDED \"AS IS\"\r\n"
        assertEquals(listOf("Permission is hereby granted, free of charge.", "THE SOFTWARE IS PROVIDED \"AS IS\""), licenseParagraphs(text))
    }

    @Test
    fun `divider lines are dropped`() {
        val text = "-----\nSIL OPEN FONT LICENSE\n-----\n\n=====\n\nPREAMBLE"
        assertEquals(listOf("SIL OPEN FONT LICENSE", "PREAMBLE"), licenseParagraphs(text))
    }

    @Test
    fun `license ids are unique and found`() {
        val ids = openSourceLicenseGroups.flatMap { group -> group.items.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { assertNotNull(findOpenSourceLicense(it)) }
    }
}

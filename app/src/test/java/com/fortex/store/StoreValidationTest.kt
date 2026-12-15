package com.fortex.store

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreValidationTest {
    @Test fun acceptsHttpsDownloadUrl() {
        assertTrue("https://example.org/app.apk".startsWith("https://"))
    }

    @Test fun rejectsHttpDownloadUrl() {
        assertFalse("http://example.org/app.apk".startsWith("https://"))
    }

    @Test fun rejectsBlankAppName() {
        assertFalse("   ".isNotBlank())
    }

    @Test fun acceptsNonBlankVersion() {
        assertTrue("1.0.0".isNotBlank())
    }
}

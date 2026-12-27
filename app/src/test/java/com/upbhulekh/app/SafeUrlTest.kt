package com.upbhulekh.app

import com.upbhulekh.app.ui.isSafeHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeUrlTest {

    @Test
    fun allowsHttpAndHttpsUrls() {
        assertTrue(isSafeHttpUrl("https://upbhulekh.gov.in/"))
        assertTrue(isSafeHttpUrl("http://example.gov.in/status"))
        assertTrue(isSafeHttpUrl("  HTTPS://www.cbse.gov.in/  "))
    }

    @Test
    fun blocksUnsafeSchemesAndBlankStrings() {
        assertFalse(isSafeHttpUrl(null))
        assertFalse(isSafeHttpUrl(""))
        assertFalse(isSafeHttpUrl("   "))
        assertFalse(isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(isSafeHttpUrl("JAVASCRIPT:void(0)"))
        assertFalse(isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(isSafeHttpUrl("content://com.android.providers/file"))
        assertFalse(isSafeHttpUrl("data:text/html,<script>alert(1)</script>"))
        assertFalse(isSafeHttpUrl("tel:112"))
        assertFalse(isSafeHttpUrl("mailto:test@gov.in"))
    }
}

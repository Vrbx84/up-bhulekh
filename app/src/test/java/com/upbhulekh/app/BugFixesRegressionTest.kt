package com.upbhulekh.app

import com.upbhulekh.app.data.EcourtsApi
import com.upbhulekh.app.data.EdistrictStatusHelper
import com.upbhulekh.app.data.JansunwaiApi
import com.upbhulekh.app.data.MandiApi
import com.upbhulekh.app.ui.computeInSampleSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BugFixesRegressionTest {

    @Test
    fun mandiSelectiveCacheFilterPreservesApiKeyAndState() {
        val keys = setOf(
            "api_key",
            "selected_state",
            "cache_uttar pradesh",
            "cache_bihar",
            "cache_madhya pradesh",
            "custom_setting"
        )
        val toRemove = MandiApi.filterCacheKeysToRemove(keys).toSet()
        assertEquals(
            setOf("cache_uttar pradesh", "cache_bihar", "cache_madhya pradesh"),
            toRemove
        )
        assertFalse(toRemove.contains("api_key"))
        assertFalse(toRemove.contains("selected_state"))
        assertFalse(toRemove.contains("custom_setting"))
    }

    @Test
    fun ecourtsCacheKeyNormalizationAndCacheMiss() {
        assertEquals("ecourts_cnr:UPPG010000012024", EcourtsApi.cnrCacheKey(" up-pg 01000001-2024 "))
        assertNull(EcourtsApi.cnrCacheKey("UPPG01"))
        assertNull(EcourtsApi.cnrCacheKey(""))
        // Cache is uninitialized in plain JVM tests -> safe null return on miss
        assertNull(EcourtsApi.loadCachedByCnr("UPPG010000012024"))
        assertNull(EcourtsApi.loadCachedByCnr("INVALID"))
    }

    @Test
    fun jansunwaiCacheKeyValidationAndCacheMiss() {
        assertEquals(
            "jansunwai:400123456:9876543210",
            JansunwaiApi.complaintCacheKey(" 400123456 ", " 9876543210 ")
        )
        assertNull(JansunwaiApi.complaintCacheKey("abc123", "9876543210"))
        assertNull(JansunwaiApi.complaintCacheKey("400123456", "98765"))
        assertNull(JansunwaiApi.complaintCacheKey("", "9876543210"))
        assertNull(JansunwaiApi.loadCachedComplaint("400123456", "9876543210"))
        assertNull(JansunwaiApi.loadCachedComplaint("400123456", "bad"))
    }

    @Test
    fun edistrictRecentSrnsDeduplicatesAndCapsAtFive() {
        var list = emptyList<String>()
        for (i in 1..6) {
            list = EdistrictStatusHelper.appendRecentSrn(list, " 2026000$i ")
        }
        assertEquals(5, list.size)
        assertEquals(
            listOf("20260006", "20260005", "20260004", "20260003", "20260002"),
            list
        )
        // Re-viewing an existing SRN moves it to front without duplicating
        list = EdistrictStatusHelper.appendRecentSrn(list, "20260003")
        assertEquals(5, list.size)
        assertEquals("20260003", list.first())
        assertEquals(1, list.count { it == "20260003" })
        // Too-short SRNs are ignored
        val unchanged = EdistrictStatusHelper.appendRecentSrn(list, "12")
        assertEquals(list, unchanged)
        assertTrue(EdistrictStatusHelper.recentSrns().isEmpty())
    }

    @Test
    fun computeInSampleSizeUsesPowerOfTwoWithin2048px() {
        assertEquals(1, computeInSampleSize(1600, 1200, 2048))
        assertEquals(1, computeInSampleSize(2048, 1536, 2048))
        assertEquals(2, computeInSampleSize(4000, 3000, 2048)) // 12 MP -> 2000x1500
        assertEquals(2, computeInSampleSize(4096, 3072, 2048)) // -> 2048x1536
        assertEquals(4, computeInSampleSize(8000, 6000, 2048)) // 48 MP -> 2000x1500
        assertEquals(4, computeInSampleSize(3000, 8160, 2048)) // Portrait -> 750x2040
        assertEquals(8, computeInSampleSize(12000, 9000, 2048)) // -> 1500x1125
    }
}

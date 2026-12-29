package com.betapix.pluginstream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdGatingTest {

    private fun ad(
        enabled: Boolean = true,
        title: String = "Title",
        message: String = "**Message**",
        buttonText: String = "Get it",
        images: List<String> = listOf("https://example.com/a.webp"),
        clickUrl: String = "https://example.com/go",
        showAfterSeconds: Int = 3,
        autoCloseSeconds: Int = 20,
        startDate: String = "2026-01-01",
        endDate: String = "2026-12-31",
        maxDailyViews: Int = 3,
        intervalHours: Int = 7,
    ) = DialogAd(
        enabled = enabled,
        badge = "Hot Offer",
        title = title,
        message = message,
        buttonText = buttonText,
        images = images,
        showIndicator = true,
        clickUrl = clickUrl,
        showAfterSeconds = showAfterSeconds,
        autoCloseSeconds = autoCloseSeconds,
        startDate = startDate,
        endDate = endDate,
        maxDailyViews = maxDailyViews,
        intervalHours = intervalHours,
    )

    private fun gate(
        lastShowTime: Long = 0L,
        viewsToday: Int = 0,
        lastViewDate: String? = null,
    ) = AdGate(lastShowTime, viewsToday, lastViewDate)

    @Test
    fun noLimitIsUnbounded() {
        assertEquals(Int.MAX_VALUE, parseMaxDailyViews("no limit"))
        assertEquals(Int.MAX_VALUE, parseMaxDailyViews(" NO LIMIT "))
        assertEquals(3, parseMaxDailyViews(3))
        assertEquals(0, parseMaxDailyViews(null))
    }

    @Test
    fun invalidFieldsBlockTheAd() {
        assertFalse(ad(title = "").hasValidFields())
        assertFalse(ad(message = "").hasValidFields())
        assertFalse(ad(buttonText = "").hasValidFields())
        assertFalse(ad(images = emptyList()).hasValidFields())
        assertFalse(ad(clickUrl = "").hasValidFields())
        assertFalse(ad(showAfterSeconds = 0).hasValidFields())
        assertFalse(ad(autoCloseSeconds = 0).hasValidFields())
        assertFalse(ad(enabled = false).hasValidFields())
        assertTrue(ad().hasValidFields())
    }

    @Test
    fun dateWindowIsInclusiveAndIgnoresBlanks() {
        assertTrue(isWithinDateWindow("2026-06-15", "2026-01-01", "2026-12-31"))
        assertTrue(isWithinDateWindow("2026-01-01", "2026-01-01", "2026-12-31"))
        assertTrue(isWithinDateWindow("2026-12-31", "2026-01-01", "2026-12-31"))
        assertFalse(isWithinDateWindow("2025-12-31", "2026-01-01", "2026-12-31"))
        assertFalse(isWithinDateWindow("2027-01-01", "2026-01-01", "2026-12-31"))
        // A config without dates is always in window.
        assertTrue(isWithinDateWindow("2026-06-15", "", ""))
    }

    @Test
    fun dailyCountResetsOnANewDay() {
        val today = "2026-06-15"
        assertEquals(2, viewsShownToday(gate(viewsToday = 2, lastViewDate = today), today))
        assertEquals(0, viewsShownToday(gate(viewsToday = 2, lastViewDate = "2026-06-14"), today))
    }

    @Test
    fun dailyCapBlocksFurtherShows() {
        val today = "2026-06-15"
        val now = 10_000_000_000L
        assertTrue(shouldShowAd(ad(maxDailyViews = 3), gate(viewsToday = 2), today, now))
        assertFalse(shouldShowAd(ad(maxDailyViews = 3), gate(viewsToday = 3), today, now))
        // "no limit" is never blocked by the cap.
        assertTrue(shouldShowAd(ad(maxDailyViews = Int.MAX_VALUE), gate(viewsToday = 99), today, now))
    }

    @Test
    fun intervalBlocksTooSoon() {
        val today = "2026-06-15"
        val last = 1_000_000_000_000L
        val sevenHours = 7 * 3_600_000L
        assertFalse(shouldShowAd(ad(intervalHours = 7), gate(lastShowTime = last), today, last + 1000))
        assertFalse(shouldShowAd(ad(intervalHours = 7), gate(lastShowTime = last), today, last + sevenHours - 1))
        assertTrue(shouldShowAd(ad(intervalHours = 7), gate(lastShowTime = last), today, last + sevenHours))
    }

    @Test
    fun disabledOrOutOfWindowNeverShows() {
        val today = "2026-06-15"
        val now = 10_000_000_000L
        assertFalse(shouldShowAd(ad(enabled = false), gate(), today, now))
        assertFalse(shouldShowAd(ad(endDate = "2026-01-31"), gate(), today, now))
    }

    @Test
    fun badgeColoursMatchTheLabel() {
        assertEquals(0xFFEF5350, badgeColors("anything").gradient.first())
        assertEquals(0xFFF9A825, badgeColors("VIP").gradient.last())
        assertTrue(badgeColors("Premium").darkText)
        assertFalse(badgeColors("Premium").gradient.isEmpty())
        assertFalse(badgeColors("Sponsored").darkText)
    }
}

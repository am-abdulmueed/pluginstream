package com.betapix.pluginstream.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BrandTest {

    @Test
    fun titleCaseIsRebranded() {
        assertEquals("PluginStream", "CloudStream".pluginstreamBranded())
    }

    @Test
    fun lowercaseIsRebranded() {
        assertEquals("pluginstream", "cloudstream".pluginstreamBranded())
    }

    @Test
    fun uppercaseIsRebranded() {
        assertEquals("PLUGINSTREAM", "CLOUDSTREAM".pluginstreamBranded())
    }

    @Test
    fun camelCaseIsRebranded() {
        assertEquals("pluginStream", "cloudStream".pluginstreamBranded())
    }

    @Test
    fun singleCapitalIsRebranded() {
        assertEquals("Pluginstream", "Cloudstream".pluginstreamBranded())
    }

    @Test
    fun everyOccurrenceIsRebranded() {
        assertEquals(
            "PluginStream and pluginstream and PLUGINSTREAM",
            "CloudStream and cloudstream and CLOUDSTREAM".pluginstreamBranded(),
        )
    }

    @Test
    fun surroundingTextIsKept() {
        assertEquals(
            "Paste a pluginstreamrepo:// link",
            "Paste a cloudstreamrepo:// link".pluginstreamBranded(),
        )
    }

    @Test
    fun unrelatedTextIsUntouched() {
        assertEquals("PluginStream", "PluginStream".pluginstreamBranded())
        assertEquals("cloudy streaming", "cloudy streaming".pluginstreamBranded())
        assertEquals("", "".pluginstreamBranded())
    }
}

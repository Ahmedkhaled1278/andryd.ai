package ai.androidassistant.app

import ai.androidassistant.app.data.WebSearchClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSearchClientTest {
    private val sample = """{"web":{"results":[
        {"title":"A","url":"https://a.example/x","description":"<strong>hi</strong> there","age":"2 days ago"},
        {"title":"Bad","url":"javascript:alert(1)","description":"x"},
        {"title":"B","url":"http://b.example","description":"second"}]}}"""

    @Test
    fun parsesOnlyHttpResultsAndStripsMarkup() {
        val hits = WebSearchClient.parseResults(sample, 5)
        assertEquals(2, hits.size)
        assertEquals("hi there", hits[0].snippet)
    }

    @Test
    fun formattedOutputIncludesSourceUrlsAndUntrustedNotice() {
        val text = WebSearchClient.formatHits("q", WebSearchClient.parseResults(sample, 5))
        assertTrue(text.contains("https://a.example/x"))
        assertTrue(text.contains("غير موثوق"))
    }
}

package ai.androidassistant.app

import ai.androidassistant.app.data.CloudSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSettingsValidationTest {
    @Test fun defaultCloudSettingsAreDisabled() {
        assertFalse(CloudSettings().enabled)
    }

    @Test fun defaultEndpointUsesHttps() {
        assertTrue(CloudSettings().baseUrl.startsWith("https://"))
    }
}

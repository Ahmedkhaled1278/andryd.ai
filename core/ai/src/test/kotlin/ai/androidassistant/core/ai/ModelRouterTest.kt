package ai.androidassistant.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class FakeProvider(override val id: String) : ModelProvider {
    override suspend fun generate(request: ModelRequest) = ModelResponse("ok", id)
}

class ModelRouterTest {
    private val local = FakeProvider("local")
    private val cloud = FakeProvider("cloud")
    private val router = ModelRouter(local, cloud)

    @Test fun choosesCloudWhenNetworkAndPermissionAreAvailable() {
        assertEquals("cloud", router.select(networkAvailable = true, cloudAllowed = true).id)
    }

    @Test fun fallsBackToLocalWhenOffline() {
        assertEquals("local", router.select(networkAvailable = false, cloudAllowed = true).id)
    }

    @Test fun usesLocalWhenCloudIsNotAllowed() {
        assertEquals("local", router.select(networkAvailable = true, cloudAllowed = false).id)
    }

    @Test fun localProviderIsAlwaysAvailableAsFallback() {
        val noCloud = ModelRouter(local, null)
        assertEquals("local", noCloud.select(networkAvailable = true, cloudAllowed = true).id)
    }
}

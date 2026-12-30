package ir.ayantech.versioncontrol.data.mapper

import com.google.gson.Gson
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigResponseDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ColocationBaseUrlContractTest {
    @Test
    fun decodesLiveBaseUrlShapeAndFiltersBlankAddresses() {
        // Arrange
        val json = """{"Parameters":{"EndpointList":[{"Name":"Server1","BaseUrl":"https://example.com/Core.svc/"},{"Name":"PushNotification","BaseUrl":"https://example.com/App.svc/"},{"Name":"Invalid","BaseUrl":" "}]},"Status":{"Code":"G00000"}}"""

        // Act
        val endpoints = Gson().fromJson(json, GetApplicationColocationConfigResponseDto::class.java)
            .toColocationEndpoints()

        // Assert
        assertEquals(listOf("Server1", "PushNotification"), endpoints.map { it.name })
        assertEquals(listOf("https://example.com/Core.svc/", "https://example.com/App.svc/"), endpoints.map { it.url })
    }

    @Test
    fun ignoresLegacyFieldsAndRequiresBaseUrl() {
        // Arrange
        val json = """{"Parameters":{"EndpointList":[{"Name":"Legacy","Url":"https://example.com/old/","URL":"https://example.com/old/"},{"Name":"Current","Url":"https://example.com/old/","BaseUrl":"https://example.com/current/"},{"Name":"Missing"},{"Name":"Null","BaseUrl":null}]}}"""

        // Act
        val endpoints = Gson().fromJson(json, GetApplicationColocationConfigResponseDto::class.java)
            .toColocationEndpoints()

        // Assert
        assertEquals(1, endpoints.size)
        assertEquals("Current", endpoints.single().name)
        assertEquals("https://example.com/current/", endpoints.single().url)
    }
}

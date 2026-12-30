package ir.ayantech.versioncontrol

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import ir.ayantech.versioncontrol.data.remote.dto.EndpointDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigParametersDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigResponseDto
import ir.ayantech.versioncontrol.data.remote.dto.VCStatusDto
import ir.ayantech.versioncontrol.domain.model.ColocationLane
import ir.ayantech.versioncontrol.domain.repository.VersionControlRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionControlColocationConfigTest {

    private val repository: VersionControlRepository = mockk()
    private val versionControl = VersionControl(repository)
    private val iranBaseUrl = "https://custom-iran.example.com/App.svc/"
    private val internationalBaseUrl = "https://custom-international.example.com/App.svc/"
    private val response = GetApplicationColocationConfigResponseDto(
        parameters = GetApplicationColocationConfigParametersDto(
            endpointList = listOf(
                EndpointDto(
                    name = "VersionControl",
                    baseUrl = "https://vc.example.com/"
                )
            )
        ),
        status = VCStatusDto("G00000", "Success")
    )

    @Test
    fun `direct API forwards application origin and custom base URLs`() = runTest {
        // Arrange
        stubRepository("direct-origin", ColocationLane.IRAN)

        // Act
        val result = versionControl.getApplicationColocationConfig(
            applicationName = "testApp",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl,
            applicationOrigin = "direct-origin",
            colocationPriority = ColocationLane.IRAN
        )

        // Assert
        assertTrue(result.isSuccess)
        assertEquals("https://vc.example.com/", result.getOrThrow().versionControlBaseUrl)
        verifyRepositoryCall("direct-origin", ColocationLane.IRAN)
    }

    @Test
    fun `config API forwards application origin and custom base URLs`() = runTest {
        // Arrange
        stubRepository("config-origin", ColocationLane.IRAN)
        val config = VersionControlConfig(
            baseUrl = "https://unused.example.com/",
            applicationName = "testApp",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl,
            applicationOrigin = "config-origin"
        )

        // Act
        val result = versionControl.getApplicationColocationConfig(config, ColocationLane.IRAN)

        // Assert
        assertTrue(result.isSuccess)
        assertEquals("https://vc.example.com/", result.getOrThrow().versionControlBaseUrl)
        verifyRepositoryCall("config-origin", ColocationLane.IRAN)
    }

    @Test
    fun `direct API forwards an empty origin`() = runTest {
        // Arrange
        stubRepository("", ColocationLane.IRAN)

        // Act
        val result = versionControl.getApplicationColocationConfig(
            applicationName = "testApp",
            applicationType = "android",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl,
            applicationOrigin = "",
            colocationPriority = ColocationLane.IRAN
        )

        // Assert
        assertTrue(result.isSuccess)
        verifyRepositoryCall("", ColocationLane.IRAN)
    }

    @Test
    fun `config API retains empty origin when omitted`() = runTest {
        // Arrange
        stubRepository("", ColocationLane.IRAN)
        val config = VersionControlConfig(
            baseUrl = "https://unused.example.com/",
            applicationName = "testApp",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl
        )

        // Act
        val result = versionControl.getApplicationColocationConfig(config, ColocationLane.IRAN)

        // Assert
        assertTrue(result.isSuccess)
        verifyRepositoryCall("", ColocationLane.IRAN)
    }

    @Test
    fun `direct API forwards international priority through use case`() = runTest {
        // Arrange
        stubRepository("myket", ColocationLane.INTERNATIONAL)

        // Act
        val result = versionControl.getApplicationColocationConfig(
            applicationName = "testApp",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl,
            applicationOrigin = "myket",
            colocationPriority = ColocationLane.INTERNATIONAL
        )

        // Assert
        assertEquals("https://vc.example.com/", result.getOrThrow().versionControlBaseUrl)
        verifyRepositoryCall("myket", ColocationLane.INTERNATIONAL)
    }

    @Test
    fun `config API forwards international priority through use case`() = runTest {
        // Arrange
        stubRepository("playstore", ColocationLane.INTERNATIONAL)
        val config = VersionControlConfig(
            baseUrl = "https://unused.example.com/",
            applicationName = "testApp",
            applicationVersion = "1.0.0",
            iranBaseUrl = iranBaseUrl,
            internationalBaseUrl = internationalBaseUrl,
            applicationOrigin = "playstore"
        )

        // Act
        val result = versionControl.getApplicationColocationConfig(config, ColocationLane.INTERNATIONAL)

        // Assert
        assertEquals("https://vc.example.com/", result.getOrThrow().versionControlBaseUrl)
        verifyRepositoryCall("playstore", ColocationLane.INTERNATIONAL)
    }

    private fun stubRepository(applicationOrigin: String, priority: ColocationLane) {
        coEvery {
            repository.getApplicationColocationConfig(
                "testApp", "android", applicationOrigin, "1.0.0", iranBaseUrl, internationalBaseUrl, priority
            )
        } returns Result.success(response)
    }

    private fun verifyRepositoryCall(applicationOrigin: String, priority: ColocationLane) {
        coVerify(exactly = 1) {
            repository.getApplicationColocationConfig(
                "testApp", "android", applicationOrigin, "1.0.0", iranBaseUrl, internationalBaseUrl, priority
            )
        }
    }
}

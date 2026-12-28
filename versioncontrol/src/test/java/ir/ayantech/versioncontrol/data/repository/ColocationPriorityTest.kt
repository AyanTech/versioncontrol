package ir.ayantech.versioncontrol.data.repository

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifySequence
import io.mockk.mockk
import ir.ayantech.versioncontrol.data.remote.VersionControlRemoteDataSource
import ir.ayantech.versioncontrol.data.remote.dto.EndpointDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigParametersDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigResponseDto
import ir.ayantech.versioncontrol.data.remote.dto.VCStatusDto
import ir.ayantech.versioncontrol.domain.model.ColocationLane
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.IOException

@RunWith(Parameterized::class)
class ColocationPriorityTest(
    private val priority: ColocationLane,
    private val failure: String,
) {
    private val remote: VersionControlRemoteDataSource = mockk()
    private val dispatcher = StandardTestDispatcher()
    private val repository = VersionControlRepositoryImpl(remote, mockk(), dispatcher)
    private val iranUrl = "https://iran.example.com/"
    private val internationalUrl = "https://international.example.com/"
    private val firstUrl = if (priority == ColocationLane.IRAN) iranUrl else internationalUrl
    private val secondUrl = if (priority == ColocationLane.IRAN) internationalUrl else iranUrl
    private val secondLane = if (priority == ColocationLane.IRAN) ColocationLane.INTERNATIONAL else ColocationLane.IRAN
    private val success = response(listOf(EndpointDto("VersionControl", "https://vc.example.com/")))

    @Test
    fun `successful preferred lane returns addresses without fallback`() = runTest(dispatcher) {
        // Arrange
        coEvery { remote.getApplicationColocationConfig(firstUrl, any()) } returns success

        // Act
        val result = resolve()

        // Assert
        assertEquals(success, result.getOrThrow())
        coVerify(exactly = 1) {
            remote.getApplicationColocationConfig(firstUrl, match {
                it.parameters?.colocationType == priority.laneId &&
                    it.parameters.applicationOrigin == "origin-independent-of-priority"
            })
        }
        coVerify(exactly = 0) { remote.getApplicationColocationConfig(secondUrl, any()) }
    }

    @Test
    fun `failure or unusable addresses triggers the other lane exactly once`() = runTest(dispatcher) {
        // Arrange
        stubFailure(firstUrl)
        coEvery { remote.getApplicationColocationConfig(secondUrl, any()) } returns success

        // Act
        val result = resolve()

        // Assert
        assertEquals(success, result.getOrThrow())
        coVerifySequence {
            remote.getApplicationColocationConfig(firstUrl, match { it.parameters?.colocationType == priority.laneId })
            remote.getApplicationColocationConfig(secondUrl, match { it.parameters?.colocationType == secondLane.laneId })
        }
    }

    @Test
    fun `both lanes failing returns the final lane error`() = runTest(dispatcher) {
        // Arrange
        stubFailure(firstUrl)
        stubFailure(secondUrl)

        // Act
        val result = resolve()

        // Assert
        assertTrue(result.isFailure)
        val expected = when (failure) {
            "network" -> "Network failure at $secondUrl"
            "status" -> "Server rejected request at $secondUrl"
            "null-status" -> "Server error: unknown"
            else -> "Empty endpoint list from lane ${secondLane.laneId}"
        }
        assertEquals(expected, result.exceptionOrNull()?.message)
        coVerifySequence {
            remote.getApplicationColocationConfig(firstUrl, any())
            remote.getApplicationColocationConfig(secondUrl, any())
        }
    }

    @Test
    fun `cancellation propagates without fallback`() = runTest(dispatcher) {
        // Arrange
        val cancellation = CancellationException("Cancelled")
        coEvery { remote.getApplicationColocationConfig(firstUrl, any()) } throws cancellation

        // Act
        val thrown = try {
            resolve()
            null
        } catch (exception: CancellationException) {
            exception
        }

        // Assert
        assertTrue(thrown is CancellationException)
        assertEquals("Cancelled", thrown?.message)
        coVerify(exactly = 0) { remote.getApplicationColocationConfig(secondUrl, any()) }
    }

    private suspend fun resolve() = repository.getApplicationColocationConfig(
        applicationName = "testApp",
        applicationType = "android",
        applicationOrigin = "origin-independent-of-priority",
        applicationVersion = "1.0.0",
        iranBaseUrl = iranUrl,
        internationalBaseUrl = internationalUrl,
        colocationPriority = priority
    )

    private fun stubFailure(url: String) {
        if (failure == "network") {
            coEvery { remote.getApplicationColocationConfig(url, any()) } throws IOException("Network failure at $url")
            return
        }
        val invalidResponse = when (failure) {
            "status" -> success.copy(status = VCStatusDto("E50000", "Server rejected request at $url"))
            "null-status" -> success.copy(status = null)
            "null-parameters" -> success.copy(parameters = null)
            "null-list" -> response(null)
            "empty-list" -> response(emptyList())
            else -> response(listOf(EndpointDto("Api", null), EndpointDto("Api", " "), EndpointDto(null, "https://api.example.com/")))
        }
        coEvery { remote.getApplicationColocationConfig(url, any()) } returns invalidResponse
    }

    private fun response(endpoints: List<EndpointDto>?) = GetApplicationColocationConfigResponseDto(
        parameters = GetApplicationColocationConfigParametersDto(endpoints),
        status = VCStatusDto("G00000", "Success")
    )

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}, {1}")
        fun cases(): List<Array<Any>> = ColocationLane.entries.flatMap { lane ->
            listOf("network", "status", "null-status", "null-parameters", "null-list", "empty-list", "invalid-endpoints")
                .map { arrayOf<Any>(lane, it) }
        }
    }
}

package ir.ayantech.versioncontrol

import android.content.Context
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import ir.ayantech.versioncontrol.domain.model.ColocationConfigResult
import ir.ayantech.versioncontrol.domain.model.ColocationEndpoint
import ir.ayantech.versioncontrol.domain.model.ColocationLane
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class VersionControlCoreColocationTest(private val priority: ColocationLane) {
    private val context: Context = mockk()
    private val sdk: VersionControl = mockk()
    private val iranUrl = "https://iran.example.com/"
    private val internationalUrl = "https://international.example.com/"
    private val response = ColocationConfigResult(
        listOf(ColocationEndpoint("VersionControl", "https://vc.example.com/")),
        "https://vc.example.com/"
    )

    @Before
    fun setUp() {
        resetInstance()
        mockkObject(VersionControl.Companion)
        every { VersionControl.create(context) } returns sdk
        coEvery { sdk.getApplicationColocationConfig(any(), any(), any(), any(), any(), any(), any()) } returns Result.success(response)
    }

    @After
    fun tearDown() {
        resetInstance()
        unmockkObject(VersionControl.Companion)
    }

    @Test
    fun `suspend API forwards request priority`() = runTest {
        // Arrange
        val core = core()

        // Act
        val result = core.getApplicationColocationConfig(context, colocationPriority = priority)

        // Assert
        assertEquals(response, result.getOrThrow())
        verifyPriority(priority)
    }

    @Test
    fun `suspend API uses the priority of each call`() = runTest {
        // Arrange
        val core = core()
        val override = otherLane()

        // Act
        val result = core.getApplicationColocationConfig(context, colocationPriority = override)

        // Assert
        assertEquals(response, result.getOrThrow())
        verifyPriority(override)
    }

    @Test
    fun `callback API forwards request priority`() = runTest {
        // Arrange
        val core = core()
        var received: ColocationConfigResult? = null

        // Act
        core.getApplicationColocationConfig(context, priority) { received = it.getOrThrow() }
        advanceUntilIdle()

        // Assert
        assertEquals(response, received)
        verifyPriority(priority)
    }

    @Test
    fun `URL callback API uses the priority of each call`() = runTest {
        // Arrange
        val core = core()
        var received: ColocationConfigResult? = null

        // Act
        core.getApplicationColocationConfig(context, iranUrl, internationalUrl, otherLane()) {
            received = it.getOrThrow()
        }
        advanceUntilIdle()

        // Assert
        assertEquals(response, received)
        verifyPriority(otherLane())
    }

    private fun kotlinx.coroutines.CoroutineScope.core() =
        VersionControlCore.getInstance("https://default.example.com/", this)
            .setApplicationName("testApp")
            .setApplicationType("android")
            .setApplicationVersion("1.0.0")
            .setApplicationOrigin("myket")
            .setIranBaseUrl(iranUrl)
            .setInternationalBaseUrl(internationalUrl)

    private fun resetInstance() {
        VersionControlCore::class.java.getDeclaredField("instance").apply {
            isAccessible = true
            set(null, null)
        }
    }

    private fun otherLane() = if (priority == ColocationLane.IRAN) ColocationLane.INTERNATIONAL else ColocationLane.IRAN

    private fun verifyPriority(expected: ColocationLane) {
        coVerify(exactly = 1) {
            sdk.getApplicationColocationConfig(
                applicationName = "testApp",
                applicationType = "android",
                applicationVersion = "1.0.0",
                iranBaseUrl = iranUrl,
                internationalBaseUrl = internationalUrl,
                applicationOrigin = "myket",
                colocationPriority = expected
            )
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun priorities(): List<Array<Any>> = ColocationLane.entries.map { arrayOf<Any>(it) }
    }
}

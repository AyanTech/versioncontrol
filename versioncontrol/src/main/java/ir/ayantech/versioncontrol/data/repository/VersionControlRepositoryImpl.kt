package ir.ayantech.versioncontrol.data.repository

import ir.ayantech.versioncontrol.data.downloader.ApkDownloader
import ir.ayantech.versioncontrol.data.mapper.getExceptionOrNull
import ir.ayantech.versioncontrol.data.mapper.isResponseSuccessful
import ir.ayantech.versioncontrol.data.mapper.toColocationEndpoints
import ir.ayantech.versioncontrol.data.remote.VersionControlRemoteDataSource
import ir.ayantech.versioncontrol.data.remote.dto.CheckVersionInputDto
import ir.ayantech.versioncontrol.data.remote.dto.CheckVersionResponseDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigInputDto
import ir.ayantech.versioncontrol.data.remote.dto.GetApplicationColocationConfigResponseDto
import ir.ayantech.versioncontrol.data.remote.dto.GetLastVersionInputDto
import ir.ayantech.versioncontrol.data.remote.dto.GetLastVersionResponseDto
import ir.ayantech.versioncontrol.data.remote.dto.VCRequestDto
import ir.ayantech.versioncontrol.domain.model.ColocationLane
import ir.ayantech.versioncontrol.domain.model.DownloadState
import ir.ayantech.versioncontrol.domain.repository.VersionControlRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class VersionControlRepositoryImpl(
    private val remoteDataSource: VersionControlRemoteDataSource,
    private val apkDownloader: ApkDownloader,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : VersionControlRepository {

    override suspend fun checkVersion(
        baseUrl: String, inputDto: CheckVersionInputDto
    ): Result<CheckVersionResponseDto> {
        return withContext(ioDispatcher) {
            runCatching {
                remoteDataSource.checkVersion(baseUrl, VCRequestDto(inputDto))
            }
        }
    }

    override suspend fun getLastVersion(
        baseUrl: String, inputDto: GetLastVersionInputDto
    ): Result<GetLastVersionResponseDto> {
        return withContext(ioDispatcher) {
            runCatching {
                remoteDataSource.getLastVersion(baseUrl, VCRequestDto(inputDto))
            }
        }
    }

    override fun downloadApk(url: String, destinationPath: String): Flow<DownloadState> {
        return apkDownloader.downloadApk(url, destinationPath)
    }

    override suspend fun getApplicationColocationConfig(
        applicationName: String,
        applicationType: String,
        applicationOrigin: String,
        applicationVersion: String,
        iranBaseUrl: String,
        internationalBaseUrl: String,
        colocationPriority: ColocationLane,
    ): Result<GetApplicationColocationConfigResponseDto> = withContext(ioDispatcher) {
        if (iranBaseUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Iran base URL must be provided by the application.")
            )
        }
        if (internationalBaseUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("International base URL must be provided by the application.")
            )
        }

        val fallbackLane = when (colocationPriority) {
            ColocationLane.IRAN -> ColocationLane.INTERNATIONAL
            ColocationLane.INTERNATIONAL -> ColocationLane.IRAN
        }
        suspend fun request(lane: ColocationLane) = requestColocationConfig(
            applicationName = applicationName,
            applicationType = applicationType,
            applicationOrigin = applicationOrigin,
            applicationVersion = applicationVersion,
            lane = lane,
            baseUrl = when (lane) {
                ColocationLane.IRAN -> iranBaseUrl
                ColocationLane.INTERNATIONAL -> internationalBaseUrl
            }
        )

        val preferredResult = request(colocationPriority)
        if (preferredResult.isSuccess) {
            return@withContext preferredResult
        }
        request(fallbackLane)
    }

    private suspend fun requestColocationConfig(
        applicationName: String,
        applicationType: String,
        applicationVersion: String,
        applicationOrigin: String,
        lane: ColocationLane,
        baseUrl: String,
    ): Result<GetApplicationColocationConfigResponseDto> {
        return try {
            val inputDto = GetApplicationColocationConfigInputDto(
                applicationType = applicationType,
                applicationName = applicationName,
                applicationOrigin = applicationOrigin,
                colocationType = lane.laneId,
                currentApplicationVersion = applicationVersion
            )
            val response = remoteDataSource.getApplicationColocationConfig(
                baseUrl = baseUrl, request = VCRequestDto(inputDto)
            )
            when {
                !response.status.isResponseSuccessful() -> Result.failure(
                    response.status.getExceptionOrNull()
                        ?: IllegalStateException("Server error: ${response.status?.code}")
                )

                response.toColocationEndpoints().isEmpty() -> Result.failure(
                    IllegalStateException("Empty endpoint list from lane ${lane.laneId}")
                )

                else -> Result.success(response)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }
}

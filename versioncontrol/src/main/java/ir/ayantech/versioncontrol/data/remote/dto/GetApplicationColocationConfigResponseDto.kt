package ir.ayantech.versioncontrol.data.remote.dto

import com.google.gson.annotations.SerializedName

data class EndpointDto(
    @SerializedName("Name")
    val name: String? = null,
    @SerializedName("BaseUrl")
    val baseUrl: String? = null
)

data class GetApplicationColocationConfigParametersDto(
    @SerializedName("EndpointList")
    val endpointList: List<EndpointDto>? = null
)

data class GetApplicationColocationConfigResponseDto(
    @SerializedName("Parameters")
    val parameters: GetApplicationColocationConfigParametersDto? = null,
    @SerializedName("Status")
    val status: VCStatusDto? = null
)

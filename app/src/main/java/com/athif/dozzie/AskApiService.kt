package com.athif.dozzie

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.POST

// ── Request / response ────────────────────────────────────────────────────────

data class AskRequest(
    @SerializedName("question")     val question:    String?,
    @SerializedName("image_base64") val imageBase64: String?,
    @SerializedName("history")      val history:     List<HistoryMessage>?,
)

data class AskResponse(
    @SerializedName("original") val original: String?,
    @SerializedName("english")  val english:  String?,
    @SerializedName("meaning")  val meaning:  String?,
    @SerializedName("headline") val headline: String? = null,
    @SerializedName("reply")    val reply:    String,
    @SerializedName("language") val language: String? = null,
)

data class HistoryMessage(
    @SerializedName("role")    val role:    String,
    @SerializedName("content") val content: String,
)

// ── Retrofit interface ────────────────────────────────────────────────────────

interface AskApiService {
    @POST("ask")
    suspend fun ask(@Body request: AskRequest): AskResponse
}

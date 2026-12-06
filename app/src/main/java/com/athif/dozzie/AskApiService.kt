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

// ── Follow-up request / response ──────────────────────────────────────────────

data class FollowUpRequest(
    @SerializedName("question") val question: String,
    @SerializedName("context")  val context:  FollowUpContext?,   // null = plain-chat mode (omitted in JSON)
    @SerializedName("history")  val history:  List<FollowUpHistoryItem>,
)

data class FollowUpContext(
    @SerializedName("original") val original: String,
    @SerializedName("english")  val english:  String,
    @SerializedName("meaning")  val meaning:  String,
    @SerializedName("language") val language: String,
)

data class FollowUpHistoryItem(
    @SerializedName("role") val role: String,  // "user" | "assistant"
    @SerializedName("text") val text: String,
)

data class FollowUpResponse(
    @SerializedName("reply") val reply: String,
)

interface FollowUpApiService {
    @POST("ask/followup")
    suspend fun followUp(@Body request: FollowUpRequest): FollowUpResponse
}

// ── Title request / response ──────────────────────────────────────────────────

data class TitleRequest(
    @SerializedName("question") val question: String,
    @SerializedName("reply")    val reply:    String,
)

data class TitleResponse(
    @SerializedName("title") val title: String,
)

interface TitleApiService {
    @POST("ask/title")
    suspend fun generateTitle(@Body request: TitleRequest): TitleResponse
}

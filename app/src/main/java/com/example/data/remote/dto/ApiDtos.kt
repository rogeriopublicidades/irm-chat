package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val nick: String,
    val email: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val identifier: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class RecoverRequestBody(
    val email: String,
)

@JsonClass(generateAdapter = true)
data class RecoverConfirmBody(
    val email: String,
    val code: String,
    @Json(name = "new_password") val newPassword: String,
)

@JsonClass(generateAdapter = true)
data class UserDto(
    val id: String,
    val nick: String,
    val email: String,
    @Json(name = "last_seen") val lastSeen: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val token: String,
    val user: UserDto,
    @Json(name = "invite_code") val inviteCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class GenericOkResponse(
    val ok: Boolean = true,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class MeResponse(
    val user: UserDto,
    @Json(name = "invite_code") val inviteCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateNickRequest(
    val nick: String,
)

@JsonClass(generateAdapter = true)
data class UpdateNickResponse(
    val ok: Boolean,
    val nick: String,
    val token: String? = null,
)

@JsonClass(generateAdapter = true)
data class FcmTokenRequest(
    @Json(name = "fcm_token") val fcmToken: String,
)

@JsonClass(generateAdapter = true)
data class InviteCodeResponse(
    @Json(name = "invite_code") val inviteCode: String?,
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class InviteRequestBody(
    val code: String,
)

@JsonClass(generateAdapter = true)
data class ContactDto(
    @Json(name = "user_id") val userId: String,
    val nick: String,
    val online: Boolean = false,
    @Json(name = "last_seen") val lastSeen: Long = 0L,
    val status: String,
    @Json(name = "relationship_id") val relationshipId: String,
)

@JsonClass(generateAdapter = true)
data class ContactsListResponse(
    val approved: List<ContactDto> = emptyList(),
    @Json(name = "pending_incoming") val pendingIncoming: List<ContactDto> = emptyList(),
    @Json(name = "pending_outgoing") val pendingOutgoing: List<ContactDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ErrorResponse(
    val error: String? = null,
)

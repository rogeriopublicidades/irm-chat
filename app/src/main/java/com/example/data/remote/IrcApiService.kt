package com.example.data.remote

import com.example.data.remote.dto.AuthResponse
import com.example.data.remote.dto.ContactsListResponse
import com.example.data.remote.dto.FcmTokenRequest
import com.example.data.remote.dto.GenericOkResponse
import com.example.data.remote.dto.InviteCodeResponse
import com.example.data.remote.dto.InviteRequestBody
import com.example.data.remote.dto.LoginRequest
import com.example.data.remote.dto.MeResponse
import com.example.data.remote.dto.RecoverConfirmBody
import com.example.data.remote.dto.RecoverRequestBody
import com.example.data.remote.dto.RegisterRequest
import com.example.data.remote.dto.UpdateNickRequest
import com.example.data.remote.dto.UpdateNickResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface IrcApiService {
    @POST("register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("recover-request")
    suspend fun recoverRequest(@Body body: RecoverRequestBody): GenericOkResponse

    @POST("recover-confirm")
    suspend fun recoverConfirm(@Body body: RecoverConfirmBody): GenericOkResponse

    @GET("me")
    suspend fun getMe(): MeResponse

    @PATCH("me/nick")
    suspend fun updateNick(@Body body: UpdateNickRequest): UpdateNickResponse

    @POST("me/fcm-token")
    suspend fun registerFcmToken(@Body body: FcmTokenRequest): GenericOkResponse

    @GET("invites/current")
    suspend fun getCurrentInvite(): InviteCodeResponse

    @POST("invites/regenerate")
    suspend fun regenerateInvite(): InviteCodeResponse

    @POST("invites/request")
    suspend fun sendInviteRequest(@Body body: InviteRequestBody): GenericOkResponse

    @GET("contacts")
    suspend fun getContacts(): ContactsListResponse

    @POST("contacts/{id}/accept")
    suspend fun acceptContact(@Path("id") relationshipId: String): GenericOkResponse

    @POST("contacts/{id}/reject")
    suspend fun rejectContact(@Path("id") relationshipId: String): GenericOkResponse

    @POST("contacts/{id}/block")
    suspend fun blockContact(@Path("id") idOrUserId: String): GenericOkResponse

    @DELETE("contacts/{id}")
    suspend fun removeContact(@Path("id") idOrUserId: String): GenericOkResponse
}

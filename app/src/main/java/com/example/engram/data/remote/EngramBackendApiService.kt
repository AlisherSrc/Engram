package com.example.engram.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * Retrofit REST service communicating with the Presque Vu (Engram) Backend API
 * for authentication, remote user profiles, and Memory Palace cloud synchronization.
 */
interface EngramBackendApiService {

    @GET("api/health")
    suspend fun health(): HealthResponseDto

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @POST("api/auth/logout")
    suspend fun logout(): LogoutResponseDto

    @GET("api/profile")
    suspend fun getProfile(): ProfileResponseDto

    @PUT("api/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequestDto): ProfileResponseDto

    @PUT("api/sync/snapshot")
    suspend fun uploadSnapshot(@Body request: SyncSnapshotRequestDto): SyncReceiptDto

    @GET("api/sync/snapshot")
    suspend fun downloadSnapshot(): SyncSnapshotResponseDto
}

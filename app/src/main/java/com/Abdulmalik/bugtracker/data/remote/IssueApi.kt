/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueApi.kt
 * Purpose: Declares the real HTTP endpoints used for issue create, read, update, and delete.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Retrofit service for the public objects endpoint. */
interface IssueApi {
    /** Lists all objects returned by the public API. */
    @GET("objects")
    suspend fun listObjects(): Response<List<RemoteObjectDto>>

    /** Creates a new backend object. */
    @POST("objects")
    suspend fun createObject(@Body request: IssueRequestDto): Response<RemoteObjectDto>

    /** Reads one backend object by identifier. */
    @GET("objects/{id}")
    suspend fun getObject(@Path("id") remoteId: String): Response<RemoteObjectDto>

    /** Replaces an existing backend object. */
    @PUT("objects/{id}")
    suspend fun updateObject(
        @Path("id") remoteId: String,
        @Body request: IssueRequestDto,
    ): Response<RemoteObjectDto>

    /** Deletes a backend object by identifier. */
    @DELETE("objects/{id}")
    suspend fun deleteObject(@Path("id") remoteId: String): Response<ResponseBody>
}

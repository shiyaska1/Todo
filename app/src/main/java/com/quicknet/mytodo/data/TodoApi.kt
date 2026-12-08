package com.quicknet.mytodo.data

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * Talks to the exact same api/api.php your PHP backend already runs —
 * nothing on the server needs to change for the Android app to work
 * alongside the web PWA. See api/api.php and api/functions.php for the
 * authoritative contract; keep this file in sync if that ever changes.
 */
interface TodoApi {

    @GET("api.php")
    suspend fun today(@Query("action") action: String = "today"): ApiEnvelope<TodayData>

    @GET("api.php")
    suspend fun day(
        @Query("action") action: String = "day",
        @Query("date") date: String
    ): ApiEnvelope<TodayData>

    @GET("api.php")
    suspend fun history(
        @Query("action") action: String = "history",
        @Query("start") start: String,
        @Query("end") end: String
    ): ApiEnvelope<List<TodoDto>>

    @GET("api.php")
    suspend fun templates(@Query("action") action: String = "templates"): ApiEnvelope<List<TodoDto>>

    @Multipart
    @POST("api.php?action=create")
    suspend fun create(
        @Part("title") title: RequestBody,
        @Part("date") date: RequestBody?,
        @Part("time") time: RequestBody?,
        @Part("is_template") isTemplate: RequestBody,
        @Part("notify_enabled") notifyEnabled: RequestBody,
        @Part attachment: MultipartBody.Part?
    ): ApiEnvelope<CreateResult>

    @Multipart
    @POST("api.php?action=update")
    suspend fun update(
        @Part("id") id: RequestBody,
        @Part("title") title: RequestBody?,
        @Part("date") date: RequestBody?,
        @Part("time") time: RequestBody?,
        @Part("comment") comment: RequestBody?,
        @Part("notify_enabled") notifyEnabled: RequestBody?,
        @Part attachment: MultipartBody.Part?
    ): ApiEnvelope<Unit>

    @FormUrlEncoded
    @POST("api.php?action=complete")
    suspend fun complete(@Field("id") id: Int): ApiEnvelope<Unit>

    @FormUrlEncoded
    @POST("api.php?action=uncomplete")
    suspend fun uncomplete(@Field("id") id: Int): ApiEnvelope<Unit>

    @POST("api.php?action=reorder")
    suspend fun reorder(@Body body: ReorderBody): ApiEnvelope<Unit>

    @FormUrlEncoded
    @POST("api.php?action=postpone")
    suspend fun postpone(
        @Field("id") id: Int,
        @Field("date") date: String,
        @Field("time") time: String,
        @Field("comment") comment: String
    ): ApiEnvelope<Unit>

    @FormUrlEncoded
    @POST("api.php?action=stop_alarm")
    suspend fun stopAlarm(@Field("id") id: Int): ApiEnvelope<Unit>

    @FormUrlEncoded
    @POST("api.php?action=delete")
    suspend fun delete(@FieldMap fields: Map<String, String>): ApiEnvelope<Unit>

    @POST("api.php?action=copy_templates")
    suspend fun copyTemplates(@Body body: CopyTemplatesBody): ApiEnvelope<CopyResult>
}

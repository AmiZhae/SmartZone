
package com.smartzone.data.remote

import com.google.gson.JsonElement

import com.smartzone.data.model.AuthResponse
import com.smartzone.data.model.CameraSnapshotResponse
import com.smartzone.data.model.CameraStatusResponse
import com.smartzone.data.model.DashboardResponse
import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.data.model.HistoryPageResponse

import retrofit2.Response

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query


interface SmartZoneApi {


    // =====================================
    // AUTHENTICATION
    // =====================================

    @POST("api/auth/verify/")
    suspend fun verifySecurityKey(

        @Header("Authorization")
        authorization: String

    ): Response<AuthResponse>


    // =====================================
    // DASHBOARD
    // =====================================

    @GET("api/dashboard/")
    suspend fun getDashboard(

        @Header("Authorization")
        authorization: String

    ): Response<DashboardResponse>


    // =====================================
    // CAMERA STATUS
    // =====================================

    @GET("api/cameras/status/")
    suspend fun getCameraStatus(

        @Header("Authorization")
        authorization: String

    ): Response<CameraStatusResponse>


    // =====================================
    // CAMERA SNAPSHOT
    // =====================================

    @GET("api/cameras/snapshot/latest/")
    suspend fun getLatestSnapshot(

        @Header("Authorization")
        authorization: String

    ): Response<CameraSnapshotResponse>


    // =====================================
    // EXISTING EVENT LIST
    // =====================================

    @GET("api/events/")
    suspend fun getEvents(

        @Header("Authorization")
        authorization: String

    ): Response<JsonElement>


    // =====================================
    // LATEST EVENT
    // =====================================

    @GET("api/events/latest/")
    suspend fun getLatestEvent(

        @Header("Authorization")
        authorization: String

    ): Response<SecurityEventResponse>


    // =====================================
    // EVENT DETAILS
    // =====================================

    @GET("api/events/{id}/")
    suspend fun getEventDetails(

        @Header("Authorization")
        authorization: String,

        @Path("id")
        id: Int

    ): Response<SecurityEventResponse>


    // =====================================
    // PAGINATED EVENT HISTORY
    // =====================================

    @GET("api/events/history/")
    suspend fun getHistoryPage(

        @Header("Authorization")
        authorization: String,

        @Query("page")
        page: Int = 1,

        @Query("page_size")
        pageSize: Int = 20,

        @Query("event_type")
        eventType: String = "ALL",

        @Query("sort")
        sort: String = "newest",

        @Query("start_date")
        startDate: String? = null,

        @Query("end_date")
        endDate: String? = null

    ): Response<HistoryPageResponse>
}

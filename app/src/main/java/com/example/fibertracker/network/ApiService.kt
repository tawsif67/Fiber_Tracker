package com.example.fibertracker.network

import com.example.fibertracker.models.FiberIncident
import com.example.fibertracker.models.FiberHistory
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.*

data class CloudRequest(
    val action: String, // "sync" or "resolve"
    val data: FiberIncident
)

interface ApiService {
    @GET("exec")
    fun getActiveIncidents(@Query("db") database: String): Call<List<FiberIncident>>

    @GET("exec")
    fun getHopHistory(
        @Query("db") database: String,
        @Query("action") action: String = "history",
        @Query("hop") hop: String
    ): Call<List<FiberHistory>>

    @POST("exec")
    fun updateIncident(@Body request: CloudRequest, @Query("db") database: String): Call<ResponseBody>
}

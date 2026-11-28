package com.example.data.remote

import com.example.data.model.GenerateJobResponse
import com.example.data.model.GenerateTextRequest
import com.example.data.model.HealthResponse
import com.example.data.model.JobStatusResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming

interface SagenApiService {
    @GET("health")
    suspend fun getHealth(): HealthResponse

    @POST("generate")
    suspend fun generateTextVideo(
        @Body request: GenerateTextRequest
    ): GenerateJobResponse

    @Multipart
    @POST("generate-image")
    suspend fun generateImageVideo(
        @Part image: MultipartBody.Part,
        @Part("prompt") prompt: RequestBody,
        @Part("style") style: RequestBody,
        @Part("duration_seconds") durationSeconds: RequestBody,
        @Part("resolution") resolution: RequestBody
    ): GenerateJobResponse

    @GET("status/{job_id}")
    suspend fun getJobStatus(
        @Path("job_id") jobId: String
    ): JobStatusResponse

    @Streaming
    @GET("video/{job_id}")
    suspend fun downloadVideo(
        @Path("job_id") jobId: String
    ): Response<ResponseBody>
}

package com.example.network

import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.QueryMap
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class AttendancePayload(
    val userId: String,
    val employeeName: String,
    val action: String, // "CHECK_IN" or "CHECK_OUT"
    val timestamp: String, // E.g., "yyyy-MM-dd HH:mm:ss"
    val location: String, // "12.3456, 78.9012"
    val spreadsheetId: String? = null
)

interface GoogleSheetsApi {

    @POST
    suspend fun sendAttendancePost(
        @Url url: String,
        @Body body: AttendancePayload
    ): Response<ResponseBody>

    @GET
    suspend fun sendAttendanceGet(
        @Url url: String,
        @QueryMap params: Map<String, String>
    ): Response<ResponseBody>

    companion object {
        fun create(): GoogleSheetsApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            // Main base URL doesn't matter since we pass dynamic absolute @Url
            return Retrofit.Builder()
                .baseUrl("https://script.google.com/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(GoogleSheetsApi::class.java)
        }
    }
}

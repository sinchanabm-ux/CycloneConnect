package com.example.cycloneconnect.data.news.remote

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleNewsApi {

    @GET("rss/search")
    suspend fun getCycloneNews(
        @Query("q") query: String,
        @Query("hl") language: String = "en-IN",
        @Query("gl") country: String = "IN",
        @Query("ceid") edition: String = "IN:en"
    ): ResponseBody
}
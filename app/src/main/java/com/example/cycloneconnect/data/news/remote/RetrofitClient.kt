package com.example.cycloneconnect.data.news.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://news.google.com/")
        .client(okHttpClient)
        .build()

    val googleNewsApi: GoogleNewsApi =
        retrofit.create(GoogleNewsApi::class.java)
}
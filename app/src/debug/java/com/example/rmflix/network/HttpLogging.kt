package com.example.rmflix.network

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

internal fun OkHttpClient.Builder.configureHttpLogging(): OkHttpClient.Builder =
    addInterceptor(HttpLoggingInterceptor { Log.d("RMflixHttp", it) }.apply {
        level = HttpLoggingInterceptor.Level.BODY
        listOf("Authorization", "Proxy-Authorization", "Cookie", "Set-Cookie", "X-API-Key")
            .forEach(::redactHeader)
    })

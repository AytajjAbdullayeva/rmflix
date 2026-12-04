package com.example.rmflix.network

import okhttp3.OkHttpClient

internal fun OkHttpClient.Builder.configureHttpLogging(): OkHttpClient.Builder = this

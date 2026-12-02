package com.bz.network.api

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Converter
import retrofit2.converter.kotlinx.serialization.asConverterFactory

internal val networkJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

internal fun jsonConverterFactory(): Converter.Factory =
    networkJson.asConverterFactory("application/json".toMediaType())

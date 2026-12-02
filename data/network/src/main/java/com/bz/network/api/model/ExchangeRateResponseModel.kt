package com.bz.network.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ExchangeRateResponseModel(
    val meta: ExchangeMetaData,
    val data: Map<String, ExchangeRate>
)

@Serializable
internal data class ExchangeMetaData(
    @SerialName("last_updated_at") val lastUpdatedAt: String
)

@Serializable
internal data class ExchangeRate(val code: String, val value: Float)

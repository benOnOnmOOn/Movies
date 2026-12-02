package com.bz.network.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CurrencyResponseModel(
    val symbol: String,
    val name: String,
    @SerialName("symbol_native") val symbolNative: String,
    @SerialName("decimal_digits") val decimalDigits: Int,
    val rounding: Int,
    val code: String,
    @SerialName("name_plural") val namePlural: String,
    val type: String,
    val countries: List<String>
)

@Serializable
internal data class CurrenciesResponseModel(val data: Map<String, CurrencyResponseModel>)

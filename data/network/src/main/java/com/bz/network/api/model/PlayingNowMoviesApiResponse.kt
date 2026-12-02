package com.bz.network.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PlayingNowMoviesApiResponse(
    val dates: Dates,
    val page: Int,
    @SerialName("results") val movies: List<MovieApiResponse>,
    @SerialName("total_pages") val totalPages: Int,
    @SerialName("total_results") val totalResults: Int
)

@Serializable
internal data class Dates(val maximum: String, val minimum: String)

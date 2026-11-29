package com.bz.network.repository

import com.bz.dto.CurrencyDto
import com.bz.dto.ExchangeRateDto
import com.bz.movies.data.network.BuildConfig
import com.bz.network.api.model.CurrenciesResponseModel
import com.bz.network.api.model.ExchangeRateResponseModel
import com.bz.network.api.service.CurrencyService
import com.bz.network.repository.mapper.toCurrencyDto
import com.bz.network.repository.mapper.toExchangeRateDto
import com.bz.network.utils.InternetConnection
import com.bz.tools.throwOnMainThread
import dagger.Lazy
import javax.inject.Inject


public interface CurrencyRepository {
    public suspend fun getAllCurrencies(): Result<List<CurrencyDto>>

    public suspend fun getExchangeRate(baseCurrency: String): Result<List<ExchangeRateDto>>
}

internal class CurrencyRepositoryImpl @Inject constructor(
    private val currencyService: Lazy<CurrencyService>,
    private val internetConnectionChecker: Lazy<InternetConnection>
) : CurrencyRepository {
    init {
        throwOnMainThread()
    }

    override suspend fun getAllCurrencies(): Result<List<CurrencyDto>> = executeApiCall(
        internetConnectionChecker.get(),
        CurrenciesResponseModel::toCurrencyDto
    ) {
        currencyService.get().getSupportedCurrencies(BuildConfig.CURRENCY_API_KEY)
    }

    override suspend fun getExchangeRate(baseCurrency: String): Result<List<ExchangeRateDto>> =
        executeApiCall(
            internetConnectionChecker.get(),
            ExchangeRateResponseModel::toExchangeRateDto
        ) {
            currencyService.get().getExchangeRate(BuildConfig.CURRENCY_API_KEY, baseCurrency)
        }
}

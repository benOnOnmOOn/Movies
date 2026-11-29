package com.bz.network.di

import com.bz.tools.DelegatingSocketFactory
import com.bz.tools.throwOnMainThread
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

private const val NETWORK_CONNECTION_TIMEOUT = 30L

private const val MOVIES_HOST = "api.themoviedb.org"
private const val AMAZON_RSA_2048_M04_PIN = "sha256/G9LNNAql897egYsabashkzUCTEJkWBzgoEtk8X/678c="
private const val AMAZON_ROOT_CA_1_PIN = "sha256/++MBgDH5WGvL9Bcn5Be30cRcL0f5O+NyoXuWtQdX1aI="

private const val CURRENCY_HOST = "api.currencyapi.com"
private const val GOOGLE_TRUST_SERVICES_WE1_PIN = "sha256/kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4="
private const val GTS_ROOT_R4_PIN = "sha256/mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="

@Module
@InstallIn(SingletonComponent::class)
internal object ApiModule {
    @Singleton
    @Provides
    internal fun provideOkHttpClient(): OkHttpClient {
        throwOnMainThread()
        return OkHttpClient.Builder()
            .connectTimeout(NETWORK_CONNECTION_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(NETWORK_CONNECTION_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(NETWORK_CONNECTION_TIMEOUT, TimeUnit.SECONDS)
            .certificatePinner(
                CertificatePinner.Builder()
                    .add(MOVIES_HOST, AMAZON_RSA_2048_M04_PIN, AMAZON_ROOT_CA_1_PIN)
                    .add(CURRENCY_HOST, GOOGLE_TRUST_SERVICES_WE1_PIN, GTS_ROOT_R4_PIN)
                    .build()
            )
            .socketFactory(DelegatingSocketFactory())
            .build()
    }
}

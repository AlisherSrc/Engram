package com.example.engram.data.remote

import com.example.engram.data.local.SessionStore
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * OkHttp interceptor attaching the persisted JWT Bearer token to authenticated backend requests.
 */
class AuthTokenInterceptor(
    private val tokenProvider: () -> String?
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val original = chain.request()
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
        val request = if (token != null) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

/**
 * Network provider configuring Retrofit + OkHttp clients for:
 * 1. Public DummyJSON Quotes REST API (`https://dummyjson.com/`)
 * 2. Presque Vu REST Backend (auth, remote profile, and Memory Palace cloud sync)
 */
object RetrofitClient {

    private const val TIMEOUT_SECONDS = 15L

    private val loggingInterceptor: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
    }

    private val publicOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    private val quotesRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(QuotesApiService.BASE_URL)
            .client(publicOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val quotesApiService: QuotesApiService by lazy {
        quotesRetrofit.create(QuotesApiService::class.java)
    }

    /**
     * Creates an [EngramBackendApiService] pointing at [baseUrl] with automatic Bearer token injection.
     */
    fun createBackendApiService(
        baseUrl: String,
        sessionStore: SessionStore
    ): EngramBackendApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthTokenInterceptor { sessionStore.getAuthToken() })
            .addInterceptor(loggingInterceptor)
            .build()

        val safeUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(safeUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EngramBackendApiService::class.java)
    }
}

package com.example.engram

import android.app.Application
import com.example.engram.data.local.EngramDatabase
import com.example.engram.data.remote.RetrofitClient
import com.example.engram.data.repository.EngramRepository
import com.example.engram.data.repository.NetworkQuotesRepository
import com.example.engram.data.repository.QuotesRepository
import com.example.engram.data.repository.RoomEngramRepository

/**
 * Application container providing the singleton Room database, local repository,
 * and Retrofit-backed remote QuotesRepository instance.
 */
class EngramApplication : Application() {

    val database: EngramDatabase by lazy {
        EngramDatabase.getInstance(this)
    }

    val repository: EngramRepository by lazy {
        RoomEngramRepository(database, this)
    }

    val quotesRepository: QuotesRepository by lazy {
        NetworkQuotesRepository(RetrofitClient.quotesApiService)
    }
}

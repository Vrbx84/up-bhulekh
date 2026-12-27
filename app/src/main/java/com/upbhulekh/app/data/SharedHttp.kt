package com.upbhulekh.app.data

import okhttp3.CookieJar
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient connection & dispatcher pool for the whole app.
 * Per-API clients derive from [base] via [client] (`.newBuilder()`) so
 * sockets, TLS sessions, and threads are reused instead of creating 11
 * independent pools.
 */
object SharedHttp {
    val base: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun client(
        connectTimeoutSec: Long = 12,
        readTimeoutSec: Long = 25,
        writeTimeoutSec: Long = 15,
        followRedirects: Boolean = true,
        retryOnConnectionFailure: Boolean = true,
        cookieJar: CookieJar? = null
    ): OkHttpClient = base.newBuilder()
        .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
        .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
        .writeTimeout(writeTimeoutSec, TimeUnit.SECONDS)
        .followRedirects(followRedirects)
        .retryOnConnectionFailure(retryOnConnectionFailure)
        .apply { if (cookieJar != null) cookieJar(cookieJar) }
        .build()
}

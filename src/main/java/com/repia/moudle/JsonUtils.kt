package com.repia.moudle

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object JsonUtils {
    private val MAPPER = ObjectMapper()

    @JvmStatic
    fun httpClient(cfg: Config): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(cfg.connectTimeout?.toLong() ?: 10000, TimeUnit.MILLISECONDS)
            .readTimeout(cfg.readTimeout?.toLong() ?: 30000, TimeUnit.MILLISECONDS)
            .build()
    }

    @JvmStatic
    @Throws(IOException::class)
    fun fetchArrayOfObjects(http: OkHttpClient, url: String): List<Map<String, Any>> {
        val req = Request.Builder().url(url).get().build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            val body = res.body?.string() ?: throw IOException("Empty body")
            return MAPPER.readValue(body, object : TypeReference<List<Map<String, Any>>>() {})
        }
    }
}

package com.repia.moudle

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
class ApiSpec {
    @kotlin.jvm.JvmField
    val name: String? = null
    val url: String? = null
    val table: String? = null
    private val upsert_keys: List<String>? = null
    private val date_patterns: List<String>? = null

    val upsertKeys: List<String>
        get() = upsert_keys ?: emptyList()

    val datePatterns: List<String>
        get() = date_patterns
            ?: mutableListOf(
                "yyyyMMdd",
                "yyyy-MM-dd",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd HH:mm:ss.SSS"
            )
}

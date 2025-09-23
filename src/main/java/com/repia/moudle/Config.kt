package com.repia.moudle

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.nio.file.Files
import java.nio.file.Paths

@JsonIgnoreProperties(ignoreUnknown = true)
class Config {
    class H2 {
        var url: String? = null
        var username: String? = null
        var password: String? = null
    }

    class Logs {
        var dir: String? = null
    }

    class HttpTimeout {
        var connectTimeout: Int? = null
        var readTimeout: Int? = null
    }

    var h2: H2? = null
    private val logs: Logs? = null
    private val http: HttpTimeout? = null
    val apis: List<ApiSpec>? = null
        get() = field ?: emptyList()

    val h2Url: String?
        get() = h2!!.url
    val h2Username: String?
        get() = h2!!.username
    val h2Password: String?
        get() = h2!!.password

    val connectTimeout: Int?
        get() = if (http != null) http.connectTimeout else 10000
    val readTimeout: Int?
        get() = if (http != null) http.readTimeout else 30000

    companion object {
        @JvmStatic
        @Throws(Exception::class)
        fun load(path: String): Config {
            val mapper = ObjectMapper(YAMLFactory())
            Files.newInputStream(Paths.get(path)).use { `in` ->
                return mapper.readValue(
                    `in`,
                    Config::class.java
                )
            }
        }
    }
}

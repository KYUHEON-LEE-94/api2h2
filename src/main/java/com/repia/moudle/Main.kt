package com.repia.moudle

import com.repia.moudle.Config.Companion.load
import com.repia.moudle.JsonUtils.fetchArrayOfObjects
import com.repia.moudle.JsonUtils.httpClient
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File

object Main {
    private val log: Logger = LoggerFactory.getLogger(Main::class.java)

    @Throws(Exception::class)
    @JvmStatic
    fun main(args: Array<String>) {
        val configPath = if (args.isNotEmpty()) {
            // 사용자가 인자로 넘긴 경로를 절대경로로 변환
            File(args[0]).absolutePath
        } else {
            // 기본값: 현재 실행 디렉토리 기준 config.yaml
            File("config.yaml").absolutePath
        }

        log.info("Starting api2h2 with config: {}", configPath)
        val f = File(configPath)

        val config = load(configPath)
        val h2 = H2Client(config.h2Url!!, config.h2Username, config.h2Password)

        val http = httpClient(config)

        for (api in config.apis!!) {
            try {
                log.info("Processing API: {} -> table {}", api.name, api.table)
                val rows: List<Map<String, Any>> = fetchArrayOfObjects(http, api.url!!)

                if (rows.isEmpty()) {
                    log.warn("API {} returned empty array. Skipping.", api.name)
                    continue
                }

                // 스키마 추론
                val inferer = SchemaInferer(api.datePatterns)
                val schema: Map<String, SchemaInferer.SqlType> =
                    inferer.infer(rows).filterValues { it != null }.mapValues { it.value!! }

                // 테이블 생성
                h2.ensureTable(api.table!!, schema, api.upsertKeys)

                // UPSERT
                val batch = h2.upsert(api.table, schema, api.upsertKeys, rows)
                log.info("Upserted {} rows into {}", batch, api.table)
            } catch (e: Exception) {
                log.error("Failed to process API '{}': {}", api.name, e.message, e)
            }
        }

        h2.close()
        log.info("Done.")
    }
}
package com.repia.moudle

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
* API에서 받은 JSON 데이터를 보고 → 그 데이터에 맞는 DB 테이블 컬럼 타입을 추론하는 기능을 담당
* */
class SchemaInferer(patterns: List<String>) {
    enum class Kind {
        INTEGER, BIGINT, DOUBLE, DATE, TIMESTAMP, VARCHAR
    }

    class SqlType(val kind: Kind, val length: Int) {
        companion object {
            fun varchar(len: Int): SqlType {
                return SqlType(
                    Kind.VARCHAR,
                    max(64.0, min(4000.0, len.toDouble())).toInt()
                )
            }

            fun of(k: Kind): SqlType {
                return SqlType(k, 0)
            }
        }
    }

    private val dateParsers: List<DateTimeFormatter>

    init {
        val list: MutableList<DateTimeFormatter> = ArrayList()
        for (p in patterns) list.add(DateTimeFormatter.ofPattern(p))
        this.dateParsers = list
    }

    fun infer(rows: List<Map<String, Any?>>): Map<String, SqlType?> {
        val types: MutableMap<String, SqlType?> = LinkedHashMap()
        for (col in rows[0].keys) types[col] = null

        for (row in rows) {
            for (e in types.entries) {
                val col = e.key
                val v = row[col]
                val current = e.value
                val cand = inferOne(v)
                e.setValue(merge(current, cand, v))
            }
        }

        for (e in types.entries) {
            if (e.value == null) e.setValue(SqlType.varchar(256))
        }
        return types
    }

    private fun inferOne(v: Any?): SqlType? {
        if (v == null) return null
        if (v is Number) {
            val n = v
            val lv = n.toLong()
            val dv = n.toDouble()
            if (floor(dv) == dv) {
                if (lv >= Int.MIN_VALUE && lv <= Int.MAX_VALUE) return SqlType.of(Kind.INTEGER)
                return SqlType.of(Kind.BIGINT)
            }
            return SqlType.of(Kind.DOUBLE)
        }
        val s = v.toString().trim { it <= ' ' }
        if (s.isEmpty() || s == "-") return null

        try {
            val lv = s.toLong()
            if (lv >= Int.MIN_VALUE && lv <= Int.MAX_VALUE) return SqlType.of(Kind.INTEGER)
            return SqlType.of(Kind.BIGINT)
        } catch (ignore: Exception) {
        }

        try {
            s.toDouble()
            return SqlType.of(Kind.DOUBLE)
        } catch (ignore: Exception) {
        }

        for (fmt in dateParsers) {
            try {
                val dt = LocalDateTime.parse(s, fmt)
                return SqlType.of(Kind.TIMESTAMP)
            } catch (e1: Exception) {
                try {
                    val d = LocalDate.parse(s, fmt)
                    return SqlType.of(Kind.DATE)
                } catch (e2: Exception) {
                }
            }
        }
        return SqlType.varchar(s.length)
    }

    private fun merge(a: SqlType?, b: SqlType?, v: Any?): SqlType? {
        if (a == null) return b
        if (b == null) return a
        if (a.kind == b.kind) {
            if (a.kind == Kind.VARCHAR) {
                val len = max(
                    a.length.toDouble(),
                    (if (v == null) a.length else max(
                        a.length.toDouble(),
                        v.toString().length.toDouble()
                    )).toDouble()
                ).toInt()
                return SqlType.varchar(len)
            }
            return a
        }
        val numericOrder = Arrays.asList(Kind.INTEGER, Kind.BIGINT, Kind.DOUBLE)
        if (numericOrder.contains(a.kind) && numericOrder.contains(b.kind)) {
            val ia = numericOrder.indexOf(a.kind)
            val ib = numericOrder.indexOf(b.kind)
            return SqlType.of(numericOrder[max(ia.toDouble(), ib.toDouble()).toInt()])
        }
        if ((a.kind == Kind.DATE || a.kind == Kind.TIMESTAMP) && (b.kind == Kind.DATE || b.kind == Kind.TIMESTAMP)) {
            return if ((a.kind == Kind.TIMESTAMP || b.kind == Kind.TIMESTAMP)) SqlType.of(Kind.TIMESTAMP) else SqlType.of(
                Kind.DATE
            )
        }
        val len = max(a.length.toDouble(), (v?.toString()?.length ?: 256).toDouble()).toInt()
        return SqlType.varchar(max(len.toDouble(), 256.0).toInt())
    }
}

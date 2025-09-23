package com.repia.moudle

import com.repia.moudle.SchemaInferer.SqlType
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.sql.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.stream.Collectors

class H2Client(url: String, user: String?, pass: String?) : AutoCloseable {
    private val conn: Connection = DriverManager.getConnection(url, user, pass)

    init {
        conn.autoCommit = false
    }

    @Throws(SQLException::class)
    fun ensureTable(table: String, schema: Map<String, SqlType>, upsertKeys: List<String>) {
        val qName = quote(table)
        // CREATE TABLE IF NOT EXISTS
        val cols = schema.entries.stream()
            .map { e: Map.Entry<String, SqlType> -> quote(e.key) + " " + toDDL(e.value) }
            .collect(Collectors.joining(", "))
        val create = "CREATE TABLE IF NOT EXISTS $qName ($cols)"
        conn!!.createStatement().use { st ->
            st.execute(create)
        }
        // Unique index for upsert key(s) if present
        if (!upsertKeys.isEmpty()) {
            val idxName = quote(table + "_UK")
            val keys = upsertKeys.stream().map { id: String -> this.quote(id) }.collect(Collectors.joining(", "))
            val createIdx = "CREATE UNIQUE INDEX IF NOT EXISTS $idxName ON $qName ($keys)"
            conn.createStatement().use { st ->
                st.execute(createIdx)
            }
        }
        conn.commit()
    }

    @Throws(SQLException::class)
    fun upsert(
        table: String,
        schema: Map<String, SqlType>,
        upsertKeys: List<String>,
        rows: List<Map<String, Any?>>
    ): Int {
        val columns: MutableList<String> = ArrayList(schema.keys)
        var colList = columns.stream().map { id: String -> this.quote(id) }.collect(Collectors.joining(", "))
        var placeholders = columns.stream().map { c: String? -> "?" }.collect(Collectors.joining(", "))
        val keyClause: String
        if (!upsertKeys.isEmpty()) {
            keyClause = upsertKeys.stream().map { id: String -> this.quote(id) }.collect(Collectors.joining(", "))
        } else {
            addSyntheticKey(table)
            keyClause = quote("_row_hash")
            if (!columns.contains("_row_hash")) {
                columns.add("_row_hash")
                colList = columns.stream().map { id: String -> this.quote(id) }.collect(Collectors.joining(", "))
                placeholders = columns.stream().map { c: String? -> "?" }.collect(Collectors.joining(", "))
            }
        }
        val sql =
            "MERGE INTO " + quote(table) + " (" + colList + ") KEY (" + keyClause + ") VALUES (" + placeholders + ")"
        conn!!.prepareStatement(sql).use { ps ->
            var count = 0
            for (row in rows) {
                var i = 1
                for (col in schema.keys) {
                    val v = row[col]
                    setParam(ps, i++, schema[col]!!, v)
                }
                if (keyClause == quote("_row_hash")) {
                    ps.setString(i, hashRow(row, schema.keys))
                }
                ps.addBatch()
                count++
                if (count % 1000 == 0) ps.executeBatch()
            }
            ps.executeBatch()
            conn.commit()
            return count
        }
    }

    /*교유키가 없는 경우 각 행 내용을 합쳐서 해시(_row_hash)를 만들어서 고유키처럼 사용*/
    @Throws(SQLException::class)
    private fun addSyntheticKey(table: String) {
        conn!!.createStatement().use { st ->
            st.execute("ALTER TABLE " + quote(table) + " ADD COLUMN IF NOT EXISTS " + quote("_row_hash") + " VARCHAR(128)")
            st.execute(
                "CREATE UNIQUE INDEX IF NOT EXISTS " + quote(table + "_ROWHASH_UK") + " ON " + quote(table) + "(" + quote(
                    "_row_hash"
                ) + ")"
            )
            conn.commit()
        }
    }

    private fun quote(id: String): String {
        return "\"" + id + "\""
    }

    @Throws(SQLException::class)
    override fun close() {
        conn?.close()
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(H2Client::class.java)
        private fun hashRow(row: Map<String, Any?>, cols: Collection<String>): String {
            val sb = StringBuilder()
            for (c in cols) {
                val v = row[c]
                sb.append(c).append('=').append(v?.toString() ?: "").append('|')
            }
            return Integer.toHexString(sb.toString().hashCode())
        }

        private fun toDDL(t: SqlType): String {
            return when (t.kind) {
                SchemaInferer.Kind.INTEGER -> "INTEGER"
                SchemaInferer.Kind.BIGINT -> "BIGINT"
                SchemaInferer.Kind.DOUBLE -> "DOUBLE"
                SchemaInferer.Kind.DATE -> "DATE"
                SchemaInferer.Kind.TIMESTAMP -> "TIMESTAMP"
                SchemaInferer.Kind.VARCHAR -> "VARCHAR(" + t.length + ")"
                else -> "VARCHAR(255)"
            }
        }

        @Throws(SQLException::class)
        private fun setParam(ps: PreparedStatement, idx: Int, t: SqlType, v: Any?) {
            if (v == null) {
                ps.setObject(idx, null)
                return
            }
            try {
                when (t.kind) {
                    SchemaInferer.Kind.INTEGER -> ps.setInt(idx, (v as Number).toInt())
                    SchemaInferer.Kind.BIGINT -> ps.setLong(idx, (v as Number).toLong())
                    SchemaInferer.Kind.DOUBLE -> ps.setDouble(idx, (v as Number).toDouble())
                    SchemaInferer.Kind.DATE -> ps.setDate(idx, Date.valueOf(v as LocalDate))
                    SchemaInferer.Kind.TIMESTAMP -> ps.setTimestamp(idx, Timestamp.valueOf(v as LocalDateTime))
                    SchemaInferer.Kind.VARCHAR -> ps.setString(idx, v.toString())
                    else -> ps.setObject(idx, v)
                }
            } catch (e: ClassCastException) {
                ps.setString(idx, v.toString())
            }
        }
    }
}

package com.nxredux.mobile.nexlocal

/** A NEX station URL: `scheme:/key=value;key=value`, fields in any order. */
class StationUrl(val scheme: String, val fields: LinkedHashMap<String, String>) {
    operator fun get(key: String): String? = fields[key]
    fun int(key: String): Int? = fields[key]?.toLongOrNull()?.toInt()

    override fun toString() = "$scheme:/" + fields.entries.joinToString(";") { "${it.key}=${it.value}" }

    companion object {
        fun parse(s: String): StationUrl {
            val i = s.indexOf(":/")
            if (i < 0) return StationUrl(s, LinkedHashMap())
            val map = LinkedHashMap<String, String>()
            s.substring(i + 2).split(';').filter { it.isNotEmpty() }.forEach {
                val eq = it.indexOf('=')
                if (eq > 0) map[it.substring(0, eq)] = it.substring(eq + 1)
            }
            return StationUrl(s.substring(0, i), map)
        }

        fun of(scheme: String, vararg fields: Pair<String, Any>) =
            StationUrl(scheme, LinkedHashMap(fields.associate { it.first to it.second.toString() }))
    }
}

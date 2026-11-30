package com.example.engram.data.local

import androidx.room.TypeConverter

/**
 * Pure-Kotlin Room TypeConverters that work identically on Android and JVM unit tests.
 * Uses length-prefixed encoding for List<String> so quotes, newlines, and Unicode text
 * round-trip without escaping bugs.
 */
class EngramConverters {

    @TypeConverter
    fun fromStringList(list: List<String>): String {
        if (list.isEmpty()) return ""
        return buildString {
            list.forEach { entry ->
                append(entry.length)
                append(':')
                append(entry)
            }
        }
    }

    @TypeConverter
    fun toStringList(serialized: String): List<String> {
        if (serialized.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var index = 0
        while (index < serialized.length) {
            val colonIdx = serialized.indexOf(':', startIndex = index)
            if (colonIdx == -1) break
            val length = serialized.substring(index, colonIdx).toIntOrNull() ?: break
            val start = colonIdx + 1
            val end = (start + length).coerceAtMost(serialized.length)
            result.add(serialized.substring(start, end))
            index = end
        }
        return result
    }
}

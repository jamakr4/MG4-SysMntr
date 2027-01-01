package com.jamakr4.sysmntr.metrics

import java.io.File

/** Content of a small /proc or /sys file, or null if it is missing or blocked. */
internal fun readFile(path: String): String? = try {
    File(path).readText()
} catch (_: Exception) {
    null
}

internal fun readLong(path: String): Long? = readFile(path)?.trim()?.toLongOrNull()

internal fun listNames(path: String): List<String> = try {
    File(path).list()?.sorted().orEmpty()
} catch (_: Exception) {
    emptyList()
}

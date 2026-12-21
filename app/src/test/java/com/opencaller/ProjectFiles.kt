package com.opencaller

import java.io.File

/** Finds files relative to the repository root, whether Gradle runs tests from app/ or from the root. */
object ProjectFiles {
    val root: File by lazy {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "settings.gradle.kts").exists()) dir = dir.parentFile
        dir ?: error("repository root not found")
    }

    fun file(path: String): File = File(root, path)
}

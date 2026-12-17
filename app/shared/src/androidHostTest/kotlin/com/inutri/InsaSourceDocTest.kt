package com.inutri

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The INSA source line in the app must stay word for word the one recorded in docs/decisoes.md (INU-108, INU-116).
 * Reads the file, so it runs on the JVM host only; one platform is enough to catch a drift.
 */
class InsaSourceDocTest {
    private fun decisions(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val file = File(dir, "docs/decisoes.md")
            if (file.isFile) return file
            dir = dir.parentFile
        }
        error("docs/decisoes.md not found above ${File("").absolutePath}")
    }

    @Test
    fun appSourceLineIsTheOneInTheDecisions() {
        val quoted = Regex("«(Fonte: [^»]*INSA[^»]*)»").findAll(decisions().readText()).map { it.groupValues[1] }.toList()
        assertTrue(quoted.isNotEmpty(), "docs/decisoes.md has no «Fonte: … INSA …» line")
        quoted.forEach { assertEquals(it, INSA_SOURCE) }
    }
}

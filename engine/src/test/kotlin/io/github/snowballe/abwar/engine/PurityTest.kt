package io.github.snowballe.abwar.engine

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Le moteur doit rester compilable en commonMain : aucune API java.* ni javax.* dans src/main. */
class PurityTest {
    @Test
    fun mainSourcesUseNoJavaApi() {
        val root = File(checkNotNull(System.getProperty("abwar.engineMain")))
        val sources = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty(), "sources introuvables dans $root")
        val javaUse = Regex("""(^|[^\w.])javax?\.""")
        val offenders = sources.flatMap { f ->
            f.readLines().withIndex().filter { javaUse.containsMatchIn(it.value) }.map { "${f.name}:${it.index + 1}" }
        }
        assertEquals(emptyList(), offenders)
    }
}

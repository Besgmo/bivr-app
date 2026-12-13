package io.bivr.app.i18n

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Guards against localization regressions:
 *  1. Default `res/values/strings.xml` MUST be 100% English (zero Cyrillic characters).
 *  2. Every shipped locale (`uk`, `de`, `es`, `fr`, `pl`) MUST define 100% of translatable
 *     keys from `values/strings.xml` so no key ever falls back to another language.
 *  3. Non-Ukrainian locales (`values`, `de`, `es`, `fr`, `pl`) MUST contain zero Cyrillic.
 */
class LocalizationCompletenessTest {

    private val cyrillicRegex = Regex("[\\u0400-\\u04FF]")
    private val expectedLocales = listOf("values-uk", "values-de", "values-es", "values-fr", "values-pl")

    @Test
    fun `app strings default to English and all locales have 100 percent parity`() {
        verifyModuleStrings(resolveResDir("app/src/main/res"))
    }

    @Test
    fun `achievements strings default to English and all locales have 100 percent parity`() {
        verifyModuleStrings(resolveResDir("core/achievements/src/main/res"))
    }

    private fun verifyModuleStrings(resDir: File) {
        val baseFile = File(resDir, "values/strings.xml")
        assertTrue("Missing base strings.xml at ${baseFile.absolutePath}", baseFile.isFile)

        val baseEntries = parseStringsXml(baseFile)
        assertTrue("Base strings.xml should not be empty", baseEntries.isNotEmpty())

        baseEntries.forEach { (key, entry) ->
            assertFalse(
                "Base English values/strings.xml contains Cyrillic in '$key': '${entry.text}'",
                cyrillicRegex.containsMatchIn(entry.text),
            )
        }

        val translatableKeys = baseEntries
            .filterValues { it.translatable }
            .keys

        for (localeDirName in expectedLocales) {
            val localeFile = File(resDir, "$localeDirName/strings.xml")
            assertTrue(
                "Missing $localeDirName/strings.xml in ${resDir.path}",
                localeFile.isFile,
            )
            val localeEntries = parseStringsXml(localeFile)
            val missing = translatableKeys - localeEntries.keys
            assertEquals(
                "Missing keys in ${resDir.path}/$localeDirName/strings.xml",
                emptySet<String>(),
                missing,
            )

            if (localeDirName != "values-uk") {
                localeEntries.forEach { (key, entry) ->
                    assertFalse(
                        "Non-Ukrainian $localeDirName/strings.xml contains Cyrillic in '$key': '${entry.text}'",
                        cyrillicRegex.containsMatchIn(entry.text),
                    )
                }
            }
        }
    }

    private data class StringEntry(val text: String, val translatable: Boolean)

    private fun parseStringsXml(file: File): Map<String, StringEntry> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val root = doc.documentElement
        val children = root.childNodes
        val result = linkedMapOf<String, StringEntry>()
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.tagName != "string" && node.tagName != "plurals") continue
            val name = node.getAttribute("name").takeIf { it.isNotBlank() } ?: continue
            val translatable = node.getAttribute("translatable") != "false"
            result["${node.tagName}:$name"] = StringEntry(
                text = node.textContent.orEmpty().trim(),
                translatable = translatable,
            )
        }
        return result
    }

    private fun resolveResDir(relativeFromRoot: String): File {
        val direct = File(relativeFromRoot)
        if (direct.isDirectory) return direct
        val fromModule = File("..", relativeFromRoot)
        if (fromModule.isDirectory) return fromModule
        error("Cannot locate $relativeFromRoot from working dir ${File(".").absolutePath}")
    }
}

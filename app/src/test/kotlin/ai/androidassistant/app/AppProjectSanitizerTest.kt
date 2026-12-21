package ai.androidassistant.app

import ai.androidassistant.app.data.builder.AppProjectExporter
import ai.androidassistant.app.data.builder.AppProjectSanitizer
import ai.androidassistant.app.data.builder.AppProjectType
import ai.androidassistant.app.data.builder.GeneratedAppFile
import ai.androidassistant.app.data.builder.GeneratedAppProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class AppProjectSanitizerTest {

    @Test
    fun sanitizeRelativePath_blocksTraversalAndSchemes() {
        assertNull(AppProjectSanitizer.sanitizeRelativePath("../secret.txt"))
        assertNull(AppProjectSanitizer.sanitizeRelativePath("src/../../evil.js"))
        assertNull(AppProjectSanitizer.sanitizeRelativePath("file:///etc/passwd"))
        assertNull(AppProjectSanitizer.sanitizeRelativePath("   "))
        assertEquals("src/main/app.js", AppProjectSanitizer.sanitizeRelativePath("/src\\main//app.js"))
    }

    @Test
    fun sanitizeExportFileName_stripsUnsafeCharsAndPreservesExtension() {
        assertEquals("my_app_v1.zip", AppProjectSanitizer.sanitizeExportFileName("my:app/v1*?", "zip"))
        assertEquals("android_ai_app.html", AppProjectSanitizer.sanitizeExportFileName("   ", ".html"))
    }

    @Test
    fun sanitizeFiles_deduplicatesAndDropsUnsafeEntries() {
        val raw = listOf(
            GeneratedAppFile("../hack.js", "js", "alert(1)"),
            GeneratedAppFile("index.html", "", "<html></html>"),
            GeneratedAppFile("INDEX.HTML", "html", "duplicate"),
            GeneratedAppFile("app.js", "javascript", "console.log(1)")
        )
        val clean = AppProjectSanitizer.sanitizeFiles(raw)
        assertEquals(2, clean.size)
        assertEquals("index.html", clean[0].path)
        assertEquals("html", clean[0].language)
        assertEquals("app.js", clean[1].path)
    }

    @Test
    fun buildSandboxedHtml_inlinesCssJsAndInjectsCsp() {
        val project = GeneratedAppProject(
            name = "تجربة",
            description = "وصف",
            type = AppProjectType.WEB_APP,
            prompt = "اصنع تجربة",
            entryFile = "index.html",
            files = listOf(
                GeneratedAppFile(
                    "index.html",
                    "html",
                    """<!DOCTYPE html><html><head><link rel="stylesheet" href="./style.css"></head><body><h1>مرحبا</h1><script src="app.js"></script></body></html>"""
                ),
                GeneratedAppFile("style.css", "css", "body { color: teal; }"),
                GeneratedAppFile("app.js", "javascript", "window.ok = true;")
            )
        )
        val html = AppProjectSanitizer.buildSandboxedHtml(project)
        assertTrue(html.contains("Content-Security-Policy"))
        assertTrue(html.contains("body { color: teal; }"))
        assertTrue(html.contains("window.ok = true;"))
    }

    @Test
    fun buildZipBytes_writesValidArchiveWithReadmeFallback() {
        val project = GeneratedAppProject(
            name = "تطبيق اختبار",
            description = "تطبيق حاسبة بسيط",
            type = AppProjectType.WEB_APP,
            prompt = "آلة حاسبة",
            entryFile = "index.html",
            files = listOf(
                GeneratedAppFile("index.html", "html", "<!DOCTYPE html><html><body>OK</body></html>")
            )
        )
        val zipBytes = AppProjectExporter.buildZipBytes(project)
        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.any { it.endsWith("/index.html") })
        assertTrue(entries.any { it.endsWith("/README.md") })
        assertTrue(entries.none { it.contains(".zip/") })
    }
}

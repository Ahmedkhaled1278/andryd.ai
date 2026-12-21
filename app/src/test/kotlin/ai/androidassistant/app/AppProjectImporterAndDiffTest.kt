package ai.androidassistant.app

import ai.androidassistant.app.data.builder.AppProjectDiff
import ai.androidassistant.app.data.builder.AppProjectImporter
import ai.androidassistant.app.data.builder.AppProjectType
import ai.androidassistant.app.data.builder.GeneratedAppFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AppProjectImporterAndDiffTest {

    private fun buildZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun parseZipStream_stripsRootFolderBlocksZipSlipAndSkipsBinaries() {
        val zipBytes = buildZip(
            listOf(
                "MyApp/index.html" to "<html><body>Hi</body></html>".toByteArray(),
                "MyApp/app.js" to "console.log('ok')".toByteArray(),
                "../evil.js" to "hack()".toByteArray(),
                "MyApp/logo.png" to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00, 0x01)
            )
        )
        val project = AppProjectImporter.parseZipStream(ByteArrayInputStream(zipBytes), "MyApp")
        assertEquals(AppProjectType.WEB_APP, project.type)
        assertEquals("index.html", project.entryFile)
        assertEquals(2, project.files.size)
        assertTrue(project.files.none { it.path.contains("evil") || it.path.contains("png") })
    }

    @Test
    fun parseZipStream_detectsFlutterProject() {
        val zipBytes = buildZip(
            listOf(
                "counter/pubspec.yaml" to "name: counter\n".toByteArray(),
                "counter/lib/main.dart" to "void main() {}".toByteArray()
            )
        )
        val project = AppProjectImporter.parseZipStream(ByteArrayInputStream(zipBytes), "Counter")
        assertEquals(AppProjectType.FLUTTER, project.type)
        assertEquals("lib/main.dart", project.entryFile)
    }

    @Test
    fun parseZipStream_detectsAndroidComposeProject() {
        val zipBytes = buildZip(
            listOf(
                "app/build.gradle.kts" to "plugins {}".toByteArray(),
                "app/src/main/kotlin/MainActivity.kt" to "class MainActivity".toByteArray()
            )
        )
        val project = AppProjectImporter.parseZipStream(ByteArrayInputStream(zipBytes), "ComposeApp")
        assertEquals(AppProjectType.ANDROID_COMPOSE, project.type)
        assertEquals("app/src/main/kotlin/MainActivity.kt", project.entryFile)
    }

    @Test
    fun computeDiff_countsAddedModifiedRemovedAndLineDelta() {
        val before = listOf(
            GeneratedAppFile("index.html", "html", "a\nb\nc"),
            GeneratedAppFile("old.css", "css", "body {}")
        )
        val after = listOf(
            GeneratedAppFile("index.html", "html", "a\nb\nc\nd\ne"),
            GeneratedAppFile("app.js", "javascript", "let x = 1;")
        )
        val diff = AppProjectDiff.compute(before, after)
        assertEquals(listOf("app.js"), diff.addedFiles)
        assertEquals(listOf("index.html"), diff.modifiedFiles)
        assertEquals(listOf("old.css"), diff.removedFiles)
        assertEquals(2, diff.netLineDelta)
        assertTrue(diff.toArabicLine().contains("+1 مضافة"))
        assertTrue(diff.toArabicLine().contains("1 معدّلة"))
    }
}

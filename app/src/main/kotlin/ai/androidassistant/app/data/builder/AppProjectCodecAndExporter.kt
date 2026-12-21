package ai.androidassistant.app.data.builder

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import ai.androidassistant.app.data.GeneratedAppEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Serializes project files to/from Room JSON storage.
 */
object AppProjectCodec {
    fun encodeFiles(files: List<GeneratedAppFile>): String {
        val array = JSONArray()
        for (file in files) {
            array.put(
                JSONObject()
                    .put("path", file.path)
                    .put("language", file.language)
                    .put("content", file.content)
            )
        }
        return array.toString()
    }

    fun decodeFiles(json: String): List<GeneratedAppFile> {
        if (json.isBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<GeneratedAppFile>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val path = obj.optString("path").trim()
            if (path.isEmpty()) continue
            list.add(
                GeneratedAppFile(
                    path = path,
                    language = obj.optString("language"),
                    content = obj.optString("content")
                )
            )
        }
        return AppProjectSanitizer.sanitizeFiles(list)
    }

    fun toEntity(project: GeneratedAppProject): GeneratedAppEntity = GeneratedAppEntity(
        id = project.id,
        name = project.name.take(120),
        description = project.description.take(400),
        projectType = project.type.key,
        prompt = project.prompt.take(2_000),
        entryFile = project.entryFile.take(160),
        filesJson = encodeFiles(project.files),
        summary = project.summary.take(1_000),
        createdAt = project.createdAt,
        updatedAt = project.updatedAt
    )

    fun toModel(entity: GeneratedAppEntity): GeneratedAppProject = GeneratedAppProject(
        id = entity.id,
        name = entity.name,
        description = entity.description,
        type = AppProjectType.fromKey(entity.projectType),
        prompt = entity.prompt,
        entryFile = entity.entryFile,
        files = decodeFiles(entity.filesJson),
        summary = entity.summary,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )
}

/**
 * Exports generated projects as standard ZIP archives (or standalone HTML) with zero storage permissions
 * using FileProvider sharing or SAF CreateDocument streams.
 */
object AppProjectExporter {
    fun buildZipBytes(project: GeneratedAppProject): ByteArray {
        val baos = ByteArrayOutputStream()
        writeZip(project, baos)
        return baos.toByteArray()
    }

    fun writeZip(project: GeneratedAppProject, outputStream: OutputStream) {
        val rootFolder = project.name
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_', '.', ' ')
            .take(40)
            .ifBlank { "android_ai_app" }
        val safeFiles = AppProjectSanitizer.sanitizeFiles(project.files)
        ZipOutputStream(outputStream.buffered()).use { zip ->
            for (file in safeFiles) {
                val entryPath = "$rootFolder/${file.path}"
                zip.putNextEntry(ZipEntry(entryPath))
                zip.write(file.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            if (safeFiles.none { it.path.equals("README.md", ignoreCase = true) }) {
                zip.putNextEntry(ZipEntry("$rootFolder/README.md"))
                val readme = buildString {
                    appendLine("# ${project.name}")
                    appendLine()
                    appendLine(project.description)
                    appendLine()
                    appendLine("النوع: ${project.type.title}")
                    appendLine("عدد الملفات: ${safeFiles.size}")
                    appendLine()
                    appendLine("تم إنشاء هذا المشروع عبر استوديو التطبيقات في Android AI.")
                }
                zip.write(readme.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    fun createShareZipIntent(context: Context, project: GeneratedAppProject): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Keep cache tidy by removing old export archives
        exportDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 30 * 60 * 1000L) {
                old.delete()
            }
        }
        val fileName = AppProjectSanitizer.sanitizeExportFileName(project.name, "zip")
        val targetFile = File(exportDir, fileName)
        targetFile.outputStream().use { out -> writeZip(project, out) }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, project.name)
            putExtra(Intent.EXTRA_TEXT, "${project.name} — ${project.description}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createShareHtmlIntent(context: Context, project: GeneratedAppProject): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = AppProjectSanitizer.sanitizeExportFileName(project.name, "html")
        val targetFile = File(exportDir, fileName)
        targetFile.writeText(AppProjectSanitizer.buildSandboxedHtml(project), Charsets.UTF_8)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, project.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

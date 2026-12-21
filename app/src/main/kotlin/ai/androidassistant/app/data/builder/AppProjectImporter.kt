package ai.androidassistant.app.data.builder

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Safely imports existing app projects (ZIP archives or single source/HTML files)
 * into the Studio using zero-permission Android document URIs.
 *
 * Security protections:
 * - Strict Zip Slip defense via AppProjectSanitizer.sanitizeRelativePath
 * - Zip-bomb caps (max files, max per-file bytes, max total uncompressed bytes)
 * - Text-only extension allowlist + null-byte guard to skip binary payloads
 */
object AppProjectImporter {
    private const val MAX_ZIP_ENTRIES_INSPECTED = 200
    private const val MAX_IMPORT_BYTES_PER_FILE = AppProjectSanitizer.MAX_FILE_CHARS
    private const val MAX_IMPORT_TOTAL_BYTES = AppProjectSanitizer.MAX_TOTAL_CHARS

    private val ALLOWED_EXTENSIONS = setOf(
        "html", "htm", "css", "js", "mjs", "ts", "tsx", "jsx",
        "kt", "kts", "java", "xml", "json", "yaml", "yml",
        "dart", "gradle", "properties", "md", "txt", "svg", "py", "sql"
    )

    fun importFromUri(context: Context, uri: Uri): GeneratedAppProject {
        val displayName = resolveDisplayName(context, uri)
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val resolver = context.contentResolver
        return if (ext == "zip" || resolver.getType(uri)?.contains("zip", ignoreCase = true) == true) {
            resolver.openInputStream(uri)?.use { stream ->
                parseZipStream(stream, fallbackName = displayName.substringBeforeLast('.'))
            } ?: throw IllegalStateException("تعذر فتح ملف ZIP المختار.")
        } else {
            resolver.openInputStream(uri)?.use { stream ->
                parseSingleFileStream(stream, fileName = displayName)
            } ?: throw IllegalStateException("تعذر قراءة الملف المختار.")
        }
    }

    /** Pure Kotlin ZIP importer with Zip Slip and zip-bomb protections (safe for JVM unit tests). */
    fun parseZipStream(inputStream: InputStream, fallbackName: String): GeneratedAppProject {
        val rawEntries = mutableListOf<Pair<String, String>>()
        var inspected = 0
        var totalBytes = 0

        ZipInputStream(inputStream.buffered()).use { zis ->
            while (inspected < MAX_ZIP_ENTRIES_INSPECTED && rawEntries.size < AppProjectSanitizer.MAX_FILES) {
                val entry = zis.nextEntry ?: break
                inspected++
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val safePath = AppProjectSanitizer.sanitizeRelativePath(entry.name)
                if (safePath == null || !isAllowedTextFile(safePath)) {
                    zis.closeEntry()
                    continue
                }
                val remaining = MAX_IMPORT_TOTAL_BYTES - totalBytes
                if (remaining <= 0) {
                    zis.closeEntry()
                    break
                }
                val maxRead = minOf(MAX_IMPORT_BYTES_PER_FILE, remaining)
                val bytes = readEntryBounded(zis, maxRead)
                zis.closeEntry()
                if (bytes == null || bytes.isEmpty()) continue
                if (looksBinary(bytes)) continue
                val content = String(bytes, Charsets.UTF_8)
                if (content.isBlank()) continue
                totalBytes += bytes.size
                rawEntries.add(safePath to content)
            }
        }

        if (rawEntries.isEmpty()) {
            throw IllegalStateException("لم يُعثر على ملفات كود نصية صالحة داخل أرشيف ZIP.")
        }

        val stripped = stripCommonRootFolder(rawEntries)
        val safeFiles = AppProjectSanitizer.sanitizeFiles(
            stripped.map { (path, content) ->
                GeneratedAppFile(
                    path = path,
                    language = AppProjectSanitizer.inferLanguage(path),
                    content = content
                )
            }
        )
        if (safeFiles.isEmpty()) {
            throw IllegalStateException("تعذر استيراد ملفات صالحة من المشروع.")
        }

        val detectedType = detectProjectType(safeFiles)
        val entryFile = pickEntryFile(safeFiles, detectedType)
        val cleanName = fallbackName.trim().ifBlank { "مشروع مستورد" }.take(60)
        val now = System.currentTimeMillis()

        return GeneratedAppProject(
            id = "app_" + UUID.randomUUID().toString().replace("-", "").take(16),
            name = cleanName,
            description = "تم استيراد ${safeFiles.size} ملفات (${detectedType.shortLabel}) للتعديل والتطوير.",
            type = detectedType,
            prompt = "مشروع مستورد: $cleanName",
            entryFile = entryFile,
            files = safeFiles,
            summary = "تم الاستيراد بنجاح وجاهز للتعديل اليدوي أو التطوير بالذكاء الاصطناعي.",
            createdAt = now,
            updatedAt = now
        )
    }

    fun parseSingleFileStream(inputStream: InputStream, fileName: String): GeneratedAppProject {
        val safeName = AppProjectSanitizer.sanitizeRelativePath(fileName) ?: "index.html"
        if (!isAllowedTextFile(safeName)) {
            throw IllegalStateException("نوع الملف غير مدعوم. اختر ZIP أو HTML/JS/CSS/Kotlin/Dart/XML.")
        }
        val bytes = readEntryBounded(inputStream, MAX_IMPORT_BYTES_PER_FILE)
            ?: throw IllegalStateException("حجم الملف أكبر من الحد الآمن (${MAX_IMPORT_BYTES_PER_FILE / 1024} KB).")
        if (looksBinary(bytes)) {
            throw IllegalStateException("لا يمكن استيراد ملف ثنائي غير نصي.")
        }
        val content = String(bytes, Charsets.UTF_8)
        if (content.isBlank()) {
            throw IllegalStateException("الملف المختار فارغ.")
        }
        val file = GeneratedAppFile(
            path = safeName,
            language = AppProjectSanitizer.inferLanguage(safeName),
            content = content
        )
        val type = detectProjectType(listOf(file))
        val cleanTitle = safeName.substringAfterLast('/').substringBeforeLast('.').ifBlank { "ملف مستورد" }.take(60)
        val now = System.currentTimeMillis()
        return GeneratedAppProject(
            id = "app_" + UUID.randomUUID().toString().replace("-", "").take(16),
            name = cleanTitle,
            description = "تم استيراد الملف $safeName للتعديل والتطوير.",
            type = type,
            prompt = "ملف مستورد: $safeName",
            entryFile = file.path,
            files = listOf(file),
            summary = "تم استيراد الملف بنجاح.",
            createdAt = now,
            updatedAt = now
        )
    }

    fun detectProjectType(files: List<GeneratedAppFile>): AppProjectType {
        val paths = files.map { it.path.lowercase() }
        return when {
            paths.any { it.endsWith("pubspec.yaml") || it.endsWith(".dart") } -> AppProjectType.FLUTTER
            paths.any { it.endsWith(".kt") || it.endsWith("androidmanifest.xml") || it.endsWith("build.gradle.kts") } ->
                AppProjectType.ANDROID_COMPOSE
            paths.any { it.endsWith(".html") || it.endsWith(".htm") } -> AppProjectType.WEB_APP
            else -> AppProjectType.WEB_APP
        }
    }

    private fun pickEntryFile(files: List<GeneratedAppFile>, type: AppProjectType): String {
        if (type == AppProjectType.WEB_APP) {
            files.firstOrNull { it.path.equals("index.html", ignoreCase = true) }?.let { return it.path }
            files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }?.let { return it.path }
        }
        if (type == AppProjectType.FLUTTER) {
            files.firstOrNull { it.path.endsWith("lib/main.dart", ignoreCase = true) }?.let { return it.path }
            files.firstOrNull { it.path.endsWith(".dart", ignoreCase = true) }?.let { return it.path }
        }
        if (type == AppProjectType.ANDROID_COMPOSE) {
            files.firstOrNull { it.path.endsWith("MainActivity.kt", ignoreCase = true) }?.let { return it.path }
            files.firstOrNull { it.path.endsWith(".kt", ignoreCase = true) }?.let { return it.path }
        }
        return files.first().path
    }

    private fun isAllowedTextFile(path: String): Boolean {
        val lower = path.lowercase()
        if (lower.startsWith("__macosx/") || "/__macosx/" in lower) return false
        val name = lower.substringAfterLast('/')
        if (name.startsWith(".")) return false
        val ext = name.substringAfterLast('.', "")
        return ext in ALLOWED_EXTENSIONS
    }

    private val PROTECTED_ROOT_FOLDERS = setOf("app", "src", "lib", "res", "assets", "public", "web", "android", "ios")

    private fun stripCommonRootFolder(entries: List<Pair<String, String>>): List<Pair<String, String>> {
        if (entries.isEmpty()) return entries
        val roots = entries.map { it.first.substringBefore('/', "") }.toSet()
        val onlyRoot = roots.singleOrNull().orEmpty()
        if (onlyRoot.isNotEmpty() &&
            onlyRoot.lowercase() !in PROTECTED_ROOT_FOLDERS &&
            entries.all { '/' in it.first }
        ) {
            val prefix = "$onlyRoot/"
            return entries.map { (path, content) -> path.removePrefix(prefix) to content }
        }
        return entries
    }

    private fun readEntryBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun looksBinary(bytes: ByteArray): Boolean {
        val sampleLen = minOf(bytes.size, 512)
        for (i in 0 until sampleLen) {
            if (bytes[i].toInt() == 0) return true
        }
        return false
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "imported_app.zip" } ?: "imported_app.zip"
    }
}

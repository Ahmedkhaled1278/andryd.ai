package ai.androidassistant.app.data.builder

import java.util.UUID

enum class AppProjectType(
    val key: String,
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val supportsLivePreview: Boolean
) {
    WEB_APP(
        key = "web_app",
        title = "تطبيق ويب حي",
        shortLabel = "ويب حي",
        subtitle = "يعمل مباشرة داخل التطبيق مع معاينة تفاعلية وتصدير HTML/ZIP",
        supportsLivePreview = true
    ),
    ANDROID_COMPOSE(
        key = "android_compose",
        title = "Android (Compose)",
        shortLabel = "أندرويد",
        subtitle = "مشروع Kotlin وJetpack Compose جاهز لـ Android Studio",
        supportsLivePreview = false
    ),
    FLUTTER(
        key = "flutter",
        title = "Flutter",
        shortLabel = "Flutter",
        subtitle = "هيكل مشروع Flutter متعدد المنصات جاهز للتشغيل",
        supportsLivePreview = false
    );

    companion object {
        fun fromKey(key: String?): AppProjectType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: WEB_APP
    }
}

data class GeneratedAppFile(
    val path: String,
    val language: String,
    val content: String
)

data class GeneratedAppProject(
    val id: String = "app_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val name: String,
    val description: String,
    val type: AppProjectType,
    val prompt: String,
    val entryFile: String,
    val files: List<GeneratedAppFile>,
    val summary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Pure Kotlin validation & security sanitizer for generated project paths, ZIP names, and preview HTML.
 */
object AppProjectSanitizer {
    const val MAX_FILES = 16
    const val MAX_FILE_CHARS = 100_000
    const val MAX_TOTAL_CHARS = 280_000

    private const val SANDBOX_CSP =
        """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; font-src data:;">"""

    /**
     * Normalizes a relative project file path and rejects traversal attempts (../, leading /, backslashes, etc.).
     * Returns null if the path is unsafe or empty.
     */
    fun sanitizeRelativePath(raw: String): String? {
        val cleaned = raw
            .replace('\u0000', ' ')
            .replace('\\', '/')
            .trim()
            .trimStart('/')
        if (cleaned.isEmpty() || cleaned.length > 160) return null
        if (cleaned.contains(':')) return null
        val segments = cleaned.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        if (segments.any { it == "." || it == ".." }) return null
        return segments.joinToString("/")
    }

    /** Produces a safe filesystem filename stem for ZIP/HTML exports. */
    fun sanitizeExportFileName(name: String, extension: String): String {
        val cleanExt = extension.trim().trimStart('.').ifBlank { "zip" }
        val base = name
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_', '.', ' ')
            .take(48)
            .ifBlank { "android_ai_app" }
        return "$base.$cleanExt"
    }

    /** Filters, deduplicates, and caps generated files to safe bounds. */
    fun sanitizeFiles(rawFiles: List<GeneratedAppFile>): List<GeneratedAppFile> {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<GeneratedAppFile>()
        var totalChars = 0
        for (file in rawFiles) {
            if (result.size >= MAX_FILES) break
            val safePath = sanitizeRelativePath(file.path) ?: continue
            if (!seen.add(safePath.lowercase())) continue
            val remaining = MAX_TOTAL_CHARS - totalChars
            if (remaining <= 0) break
            val safeContent = file.content.take(minOf(MAX_FILE_CHARS, remaining))
            totalChars += safeContent.length
            val safeLang = file.language.trim().lowercase().ifBlank { inferLanguage(safePath) }
            result.add(GeneratedAppFile(path = safePath, language = safeLang, content = safeContent))
        }
        return result
    }

    fun inferLanguage(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> "html"
            "css" -> "css"
            "js", "mjs" -> "javascript"
            "ts", "tsx" -> "typescript"
            "kt", "kts" -> "kotlin"
            "java" -> "java"
            "dart" -> "dart"
            "xml" -> "xml"
            "json" -> "json"
            "yaml", "yml" -> "yaml"
            "md" -> "markdown"
            "py" -> "python"
            else -> "text"
        }
    }

    /**
     * Combines a WEB_APP project's entry HTML with inline CSS/JS assets (if split across files)
     * and injects a strict Content-Security-Policy blocking external network fetches.
     */
    fun buildSandboxedHtml(project: GeneratedAppProject): String {
        val entry = project.files.firstOrNull {
            it.path.equals(project.entryFile, ignoreCase = true) && it.path.endsWith(".html", ignoreCase = true)
        } ?: project.files.firstOrNull {
            it.path.endsWith(".html", ignoreCase = true)
        } ?: return buildFallbackPreviewHtml(project)

        var html = entry.content

        // Inline local <link rel="stylesheet" href="..."> references if present in project.files
        val cssFiles = project.files.filter { it.path.endsWith(".css", ignoreCase = true) }
        for (css in cssFiles) {
            val fileName = css.path.substringAfterLast('/')
            val linkRegex = Regex(
                """<link[^>]*href\s*=\s*["'](?:\./)?(?:${Regex.escape(css.path)}|${Regex.escape(fileName)})["'][^>]*>""",
                RegexOption.IGNORE_CASE
            )
            if (linkRegex.containsMatchIn(html)) {
                html = linkRegex.replace(html) { "<style>\n${css.content}\n</style>" }
            }
        }

        // Inline local <script src="..."></script> references if present in project.files
        val jsFiles = project.files.filter { it.path.endsWith(".js", ignoreCase = true) }
        for (js in jsFiles) {
            val fileName = js.path.substringAfterLast('/')
            val scriptRegex = Regex(
                """<script[^>]*src\s*=\s*["'](?:\./)?(?:${Regex.escape(js.path)}|${Regex.escape(fileName)})["'][^>]*>\s*</script>""",
                RegexOption.IGNORE_CASE
            )
            if (scriptRegex.containsMatchIn(html)) {
                html = scriptRegex.replace(html) { "<script>\n${js.content}\n</script>" }
            }
        }

        // Ensure CSP meta tag is present right after <head> (or prepend a minimal HTML wrapper)
        if (!html.contains("Content-Security-Policy", ignoreCase = true)) {
            val headRegex = Regex("<head[^>]*>", RegexOption.IGNORE_CASE)
            val headMatch = headRegex.find(html)
            html = if (headMatch != null) {
                html.replaceRange(headMatch.range, "${headMatch.value}\n$SANDBOX_CSP")
            } else {
                """<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">$SANDBOX_CSP</head><body>$html</body></html>"""
            }
        }
        return html
    }

    private fun buildFallbackPreviewHtml(project: GeneratedAppProject): String = """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            $SANDBOX_CSP
            <style>
                body { font-family: system-ui, sans-serif; padding: 24px; background: #0f172a; color: #f8fafc; line-height: 1.7; }
                .card { background: #1e293b; border-radius: 16px; padding: 20px; border: 1px solid rgba(255,255,255,0.1); }
            </style>
        </head>
        <body>
            <div class="card">
                <h2>${escapeHtml(project.name)}</h2>
                <p>${escapeHtml(project.description)}</p>
                <p>لا يوجد ملف HTML للمعاينة المباشرة في هذا المشروع (${project.files.size} ملفات جاهزة للتصدير).</p>
            </div>
        </body>
        </html>
    """.trimIndent()

    fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}

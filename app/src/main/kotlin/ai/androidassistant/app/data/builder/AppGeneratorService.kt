package ai.androidassistant.app.data.builder

import android.util.Log
import ai.androidassistant.app.data.RetryPolicy
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AppGeneratorService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 32_000L

private val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_WORDS = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

/**
 * Generates and iterates full multi-file app projects using Firebase AI Logic structured JSON output.
 * WEB_APP projects are single-origin, offline-ready HTML/CSS/JS apps executed inside a sandboxed WebView.
 * ANDROID_COMPOSE and FLUTTER projects generate clean multi-file source scaffolds ready for export as ZIP.
 */
class AppGeneratorService {

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short app name (Arabic or English, max 40 chars)"),
            "description" to Schema.string(description = "Concise 1-2 sentence Arabic description of what the app does"),
            "entryFile" to Schema.string(description = "Primary entry file relative path, e.g. index.html or app/src/main/kotlin/com/example/MainActivity.kt"),
            "summary" to Schema.string(description = "Short Arabic explanation of features built or changes made"),
            "files" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Safe relative path inside project folder, e.g. index.html, style.css, app.js"),
                        "language" to Schema.string(description = "Language id such as html, css, javascript, kotlin, xml, dart, yaml, markdown"),
                        "content" to Schema.string(description = "Complete, production-quality, runnable source code for this file without placeholders or ellipses")
                    )
                ),
                description = "Complete list of project files (1 to 8 files)"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "أنت مهندس برمجيات ومصمّم واجهات عالمي داخل استوديو بناء التطبيقات في Android AI. " +
                "مهمتك توليد مشاريع وتطبيقات كاملة وحقيقية وجاهزة للتشغيل دون أي اختصارات أو تعليقات مثل TODO أو ... " +
                "قواعد إلزامية:\n" +
                "1. يجب أن تكون جميع النصوص الظاهرة للمستخدم باللغة العربية وباتجاه RTL (ما لم يطلب المستخدم لغة أخرى).\n" +
                "2. بالنسبة لـ WEB_APP:\n" +
                "   - أنشئ تطبيق ويب متكاملًا وأنيقًا داخل ملف واحد `index.html` يضم HTML وCSS وJavaScript مضمنة داخليًا (Self-contained) ليعمل فورًا دون إنترنت داخل WebView معزول.\n" +
                "   - يُمنع منعًا باتًا استخدام أي روابط خارجية أو CDNs أو خطوط خارجية أو fetch/XMLHttpRequest أو صور من الإنترنت؛ استخدم SVG مضمّنًا وCSS حديثًا وخطوط النظام.\n" +
                "   - اجعل التصميم متجاوبًا مع شاشات الهواتف (mobile-first, viewport width=device-width)، وبأسلوب عصري نظيف يشبه التطبيقات العالمية (ألوان متناسقة، ظلال ناعمة، حركات سلسة، أزرار مريحة للمس).\n" +
                "   - استخدم try/catch حول localStorage (فقد لا يتوفر في بعض بيئات العزل).\n" +
                "3. بالنسبة لـ ANDROID_COMPOSE:\n" +
                "   - ولّد ملفات حقيقية متناسقة (`app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/kotlin/com/example/app/MainActivity.kt`, وشاشات Kotlin/Compose منظمة، و`README.md`).\n" +
                "4. بالنسبة لـ FLUTTER:\n" +
                "   - ولّد `pubspec.yaml` و`lib/main.dart` وملفات الشاشات المطلوبة و`README.md`.\n" +
                "5. احرص أن تكون جميع المسارات نسبية وآمنة بدون `..` أو `/` في البداية."
        )
    }

    private fun modelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = projectSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = modelConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = modelConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP.containsMatchIn(msg) || TRANSIENT_WORDS.any { it in msg }
        }
        return false
    }

    private suspend fun generateJson(prompt: String, onProgress: (Int) -> Unit): String {
        val candidates = listOf(
            Triple(PRIMARY_MODEL, primaryModel, PRIMARY_TIMEOUT_MS),
            Triple(FALLBACK_MODEL, fallbackModel, FALLBACK_TIMEOUT_MS)
        )
        var lastError: Exception? = null
        for ((index, candidate) in candidates.withIndex()) {
            val (name, model, timeoutMs) = candidate
            try {
                return withTimeout(timeoutMs) {
                    val buf = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty() && buf.length < RetryPolicy.MAX_STREAM_TEXT_CHARS) {
                            buf.append(delta)
                            onProgress(buf.length)
                        }
                    }
                    buf.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "$name timed out after ${timeoutMs}ms", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransient(e)) throw e
                lastError = e
                Log.w(TAG, "$name hit transient error", e)
            }
            if (index < candidates.lastIndex) {
                delay(RetryPolicy.retryDelayWithJitterMs(0, baseMs = 500L, maxMs = 1_500L))
            }
        }
        throw lastError ?: IllegalStateException("تعذر توليد المشروع حاليًا. يرجى المحاولة مجددًا.")
    }

    suspend fun createProject(
        prompt: String,
        type: AppProjectType,
        onProgressChars: (Int) -> Unit = {}
    ): GeneratedAppProject {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.length >= 6) { "اكتب وصفًا أوضح للتطبيق المطلوب (6 أحرف على الأقل)." }

        val fullPrompt = buildString {
            appendLine("نوع المشروع المطلوب: ${type.name} (${type.title})")
            appendLine("وصف المستخدم:")
            appendLine(cleanPrompt.take(2_000))
            appendLine()
            when (type) {
                AppProjectType.WEB_APP -> appendLine("أرجع تطبيق ويب كامل يعمل مباشرة في المتصفح/WebView بدون إنترنت، داخل ملف index.html واحد متكامل.")
                AppProjectType.ANDROID_COMPOSE -> appendLine("أرجع مشروع Android Kotlin + Jetpack Compose + Material 3 متكامل (من 4 إلى 7 ملفات نظيفة).")
                AppProjectType.FLUTTER -> appendLine("أرجع مشروع Flutter كامل (pubspec.yaml وlib/main.dart وشاشات منظمة وREADME.md).")
            }
        }

        val rawJson = generateJson(fullPrompt, onProgressChars)
        return parseProjectJson(rawJson, type, originalPrompt = cleanPrompt, existing = null)
    }

    suspend fun modifyProject(
        existing: GeneratedAppProject,
        instruction: String,
        onProgressChars: (Int) -> Unit = {}
    ): GeneratedAppProject {
        val cleanInstruction = instruction.trim()
        require(cleanInstruction.length >= 4) { "اكتب التعديل المطلوب بوضوح." }

        val filesContext = buildString {
            var budget = 24_000
            for (file in existing.files) {
                if (budget <= 0) break
                val snippet = file.content.take(budget)
                appendLine("=== FILE: ${file.path} ===")
                appendLine(snippet)
                appendLine()
                budget -= snippet.length
            }
        }

        val fullPrompt = buildString {
            appendLine("أنت تقوم بتطوير وتعديل مشروع حالي من نوع: ${existing.type.name} (${existing.type.title}).")
            appendLine("اسم المشروع: ${existing.name}")
            appendLine("الوصف: ${existing.description}")
            appendLine()
            appendLine("الملفات الحالية:")
            appendLine(filesContext)
            appendLine()
            appendLine("طلب التعديل من المستخدم:")
            appendLine(cleanInstruction.take(1_500))
            appendLine()
            appendLine("أرجع المشروع كاملًا بعد تطبيق التعديل المطلوب مع الحفاظ على جميع المزايا السابقة وجودة التصميم دون اختصار الأكواد.")
        }

        val rawJson = generateJson(fullPrompt, onProgressChars)
        return parseProjectJson(rawJson, existing.type, originalPrompt = existing.prompt, existing = existing)
    }

    private fun parseProjectJson(
        rawJson: String,
        type: AppProjectType,
        originalPrompt: String,
        existing: GeneratedAppProject?
    ): GeneratedAppProject {
        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجع الذكاء الاصطناعي بيانات للمشروع.")
        }
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse generated project JSON (${rawJson.length} chars)", e)
            throw IllegalStateException("توقف توليد المشروع قبل اكتماله أو كان حجمه كبيرًا. جرّب وصفًا أبسط أو أعد المحاولة.")
        }
        val rawFilesArr = root.optJSONArray("files")
            ?: throw IllegalStateException("مخرجات المشروع لا تحتوي على ملفات صالحة.")

        val parsedFiles = buildList {
            for (i in 0 until rawFilesArr.length()) {
                val obj = rawFilesArr.optJSONObject(i) ?: continue
                val path = obj.optString("path").trim()
                val content = obj.optString("content")
                if (path.isEmpty() || content.isBlank()) continue
                add(GeneratedAppFile(path = path, language = obj.optString("language"), content = content))
            }
        }
        val safeFiles = AppProjectSanitizer.sanitizeFiles(parsedFiles)
        if (safeFiles.isEmpty()) {
            throw IllegalStateException("تعذر استخراج ملفات صالحة من رد النموذج.")
        }

        val defaultEntry = safeFiles.firstOrNull {
            type == AppProjectType.WEB_APP && it.path.endsWith(".html", ignoreCase = true)
        }?.path ?: safeFiles.first().path
        val requestedEntry = AppProjectSanitizer.sanitizeRelativePath(root.optString("entryFile"))
        val finalEntry = if (requestedEntry != null && safeFiles.any { it.path.equals(requestedEntry, ignoreCase = true) }) {
            safeFiles.first { it.path.equals(requestedEntry, ignoreCase = true) }.path
        } else {
            defaultEntry
        }

        val now = System.currentTimeMillis()
        val name = root.optString("name").trim().ifBlank { existing?.name ?: "تطبيق جديد" }.take(60)
        val description = root.optString("description").trim().ifBlank { existing?.description ?: originalPrompt.take(160) }.take(300)
        val summary = root.optString("summary").trim().take(600)
        val newId = existing?.id ?: ("app_" + java.util.UUID.randomUUID().toString().replace("-", "").take(16))

        return GeneratedAppProject(
            id = newId,
            name = name,
            description = description,
            type = type,
            prompt = originalPrompt,
            entryFile = finalEntry,
            files = safeFiles,
            summary = summary,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
    }
}

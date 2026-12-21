package ai.androidassistant.app.data.builder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ProjectRevision(
    val id: String = UUID.randomUUID().toString().take(12),
    val label: String,
    val timestamp: Long = System.currentTimeMillis(),
    val files: List<GeneratedAppFile>,
    val entryFile: String,
    val summary: String = ""
)

data class ProjectDiffSummary(
    val addedFiles: List<String>,
    val modifiedFiles: List<String>,
    val removedFiles: List<String>,
    val netLineDelta: Int
) {
    val hasChanges: Boolean
        get() = addedFiles.isNotEmpty() || modifiedFiles.isNotEmpty() || removedFiles.isNotEmpty()

    fun toArabicLine(): String {
        val parts = mutableListOf<String>()
        if (addedFiles.isNotEmpty()) parts.add("+${addedFiles.size} مضافة")
        if (modifiedFiles.isNotEmpty()) parts.add("${modifiedFiles.size} معدّلة")
        if (removedFiles.isNotEmpty()) parts.add("-${removedFiles.size} محذوفة")
        val lineSign = if (netLineDelta > 0) "+$netLineDelta" else "$netLineDelta"
        if (netLineDelta != 0) parts.add("$lineSign سطر")
        return if (parts.isEmpty()) "لا توجد تغييرات جوهرية" else parts.joinToString(" • ")
    }
}

/**
 * Pure Kotlin diff calculator comparing two versions of a generated project.
 */
object AppProjectDiff {
    fun compute(before: List<GeneratedAppFile>, after: List<GeneratedAppFile>): ProjectDiffSummary {
        val beforeMap = before.associateBy { it.path.lowercase() }
        val afterMap = after.associateBy { it.path.lowercase() }

        val added = after.filter { it.path.lowercase() !in beforeMap }.map { it.path }
        val removed = before.filter { it.path.lowercase() !in afterMap }.map { it.path }
        val modified = after.filter { file ->
            val old = beforeMap[file.path.lowercase()]
            old != null && old.content != file.content
        }.map { it.path }

        val beforeLines = before.sumOf { it.content.lines().size }
        val afterLines = after.sumOf { it.content.lines().size }
        return ProjectDiffSummary(
            addedFiles = added,
            modifiedFiles = modified,
            removedFiles = removed,
            netLineDelta = afterLines - beforeLines
        )
    }
}

/**
 * Persists a capped revision history (last 6 snapshots per project) in app-private storage
 * so users can experiment freely with AI upgrades and roll back in one tap.
 */
class AppRevisionStore(context: Context) {
    private val baseDir = File(context.applicationContext.filesDir, "studio_revisions")

    private fun fileFor(projectId: String): File {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
        return File(baseDir, "$safeId.json")
    }

    fun loadRevisions(projectId: String): List<ProjectRevision> {
        val target = fileFor(projectId)
        if (!target.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(target.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val filesJson = obj.optString("filesJson")
                    val files = AppProjectCodec.decodeFiles(filesJson)
                    if (files.isEmpty()) continue
                    add(
                        ProjectRevision(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(12) },
                            label = obj.optString("label").ifBlank { "نسخة محفوظة" },
                            timestamp = obj.optLong("timestamp", 0L),
                            files = files,
                            entryFile = obj.optString("entryFile").ifBlank { files.first().path },
                            summary = obj.optString("summary")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSnapshot(project: GeneratedAppProject, label: String): List<ProjectRevision> {
        val current = loadRevisions(project.id)
        val snapshot = ProjectRevision(
            label = label.trim().ifBlank { "نسخة قبل التعديل" }.take(80),
            timestamp = System.currentTimeMillis(),
            files = project.files,
            entryFile = project.entryFile,
            summary = project.summary.take(200)
        )
        val updated = (listOf(snapshot) + current).take(MAX_REVISIONS)
        persist(project.id, updated)
        return updated
    }

    fun deleteRevisions(projectId: String) {
        runCatching { fileFor(projectId).delete() }
    }

    fun clearAll() {
        runCatching { if (baseDir.exists()) baseDir.deleteRecursively() }
    }

    private fun persist(projectId: String, revisions: List<ProjectRevision>) {
        runCatching {
            if (!baseDir.exists()) baseDir.mkdirs()
            val arr = JSONArray()
            for (rev in revisions) {
                arr.put(
                    JSONObject()
                        .put("id", rev.id)
                        .put("label", rev.label)
                        .put("timestamp", rev.timestamp)
                        .put("entryFile", rev.entryFile)
                        .put("summary", rev.summary)
                        .put("filesJson", AppProjectCodec.encodeFiles(rev.files))
                )
            }
            fileFor(projectId).writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    companion object {
        private const val MAX_REVISIONS = 6
    }
}

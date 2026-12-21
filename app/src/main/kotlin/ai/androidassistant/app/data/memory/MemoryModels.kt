package ai.androidassistant.app.data.memory

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class MemoryCategory(val key: String, val label: String) {
    PERSONAL("personal", "شخصي"),
    PREFERENCE("preference", "تفضيل"),
    GOAL("goal", "هدف"),
    PROJECT("project", "مشروع"),
    AGENT_SUMMARY("agent_summary", "ملخص مهمة"),
    RULE("rule", "تعليمة");

    companion object {
        fun fromKey(raw: String?): MemoryCategory =
            entries.firstOrNull { it.key == raw } ?: PERSONAL
    }
}

enum class MemorySource(val key: String, val label: String) {
    AUTO("auto", "تلقائي"),
    MANUAL("manual", "يدوي"),
    AGENT("agent", "الوكيل");

    companion object {
        fun fromKey(raw: String?): MemorySource =
            entries.firstOrNull { it.key == raw } ?: MANUAL
    }
}

enum class ResponseStyle(val key: String, val label: String) {
    BALANCED("balanced", "متوازن"),
    CONCISE("concise", "مختصر"),
    DETAILED("detailed", "مفصّل"),
    FORMAL("formal", "رسمي"),
    CASUAL("casual", "وديّ");

    companion object {
        fun fromKey(raw: String?): ResponseStyle =
            entries.firstOrNull { it.key == raw } ?: BALANCED
    }
}

enum class PreferredLanguage(val key: String, val label: String) {
    AR("ar", "العربية"),
    EN("en", "الإنجليزية"),
    AUTO("auto", "تلقائي");

    companion object {
        fun fromKey(raw: String?): PreferredLanguage =
            entries.firstOrNull { it.key == raw } ?: AR
    }
}

enum class PinnedContextKind(val key: String, val label: String) {
    MANUAL_SNIPPET("manual_snippet", "مقتطف نصي"),
    WORKSPACE_FILE("workspace_file", "ملف مساحة عمل");

    companion object {
        fun fromKey(raw: String?): PinnedContextKind =
            entries.firstOrNull { it.key == raw } ?: MANUAL_SNIPPET
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val displayName: String = "",
    val preferredAddress: String = "",
    val responseStyle: String = ResponseStyle.BALANCED.key,
    val preferredLanguage: String = PreferredLanguage.AR.key,
    val goals: String = "",
    val bio: String = "",
    val autoExtract: Boolean = true,
    val includeDeviceContext: Boolean = true,
    val includeNotesAndTasks: Boolean = true,
    val includeAgentSummaries: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryFactDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val text: String = "",
    val category: String = MemoryCategory.PERSONAL.key,
    val source: String = MemorySource.MANUAL.key,
    val importance: Long = 3L,
    val pinned: Boolean = false,
    val keywords: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val messageCount: Long = 0L,
    val keywords: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SessionMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "ASSISTANT",
    val content: String = "",
    val agentRole: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PinnedContextDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = PinnedContextKind.MANUAL_SNIPPET.key,
    val content: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentSummaryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val goal: String = "",
    val status: String = "SUCCEEDED",
    val summary: String = "",
    val toolsUsed: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ExtractedMemoryCandidate(
    val text: String,
    val category: MemoryCategory,
    val importance: Int,
    val keywords: List<String>
)

data class LiveAwarenessSnapshot(
    val activeTabLabel: String = "المحادثة والوكيل",
    val isPrivateMode: Boolean = false,
    val currentTimeLabel: String = "",
    val batteryLabel: String = "",
    val networkLabel: String = "",
    val deviceSummary: String = "",
    val activeProfile: UserProfileDoc? = null,
    val selectedMemories: List<MemoryFactDoc> = emptyList(),
    val matchedSessions: List<ChatSessionDoc> = emptyList(),
    val recentNotes: List<NoteDoc> = emptyList(),
    val activeTasksSummary: List<String> = emptyList(),
    val recentAgentSummaries: List<AgentSummaryDoc> = emptyList(),
    val activePinnedContext: List<PinnedContextDoc> = emptyList(),
    val totalMemoryCount: Int = 0,
    val totalSessionCount: Int = 0,
    val composedPromptBlock: String = ""
)

object ArabicSearchUtils {
    private val STOP_WORDS = setOf(
        "في", "من", "الى", "إلى", "على", "عن", "مع", "هذا", "هذه", "ذلك", "تلك",
        "التي", "الذي", "الذين", "ما", "ماذا", "كيف", "لماذا", "اين", "متى", "هل",
        "او", "أو", "ثم", "لان", "لأن", "ان", "أن", "إن", "لا", "نعم", "كل", "بعض",
        "انا", "أنا", "انت", "أنت", "هو", "هي", "نحن", "هم", "كان", "يكون", "غير",
        "the", "and", "for", "with", "that", "this", "from", "you", "your", "are", "was"
    )

    private val DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}\\s]")

    fun normalize(input: String): String = input
        .lowercase(Locale.getDefault())
        .replace(DIACRITICS, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace(NON_WORD, " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun extractKeywords(text: String, limit: Int = 12): List<String> {
        val tokens = normalize(text).split(" ")
            .map { it.trim() }
            .filter { it.length >= 2 && it !in STOP_WORDS }
        return tokens.distinct().take(limit)
    }

    fun scoreMatch(query: String, targetText: String, targetKeywords: List<String> = emptyList()): Int {
        val qNorm = normalize(query)
        if (qNorm.isBlank()) return 0
        val tNorm = normalize(targetText)
        val qTokens = extractKeywords(query, limit = 16)
        if (qTokens.isEmpty()) return 0
        var score = 0
        if (qNorm.length >= 4 && tNorm.contains(qNorm)) {
            score += 6
        }
        val kwNorm = targetKeywords.map(::normalize).toSet()
        for (tok in qTokens) {
            when {
                tok in kwNorm -> score += 3
                tNorm.contains(tok) -> score += 2
            }
        }
        return score
    }

    fun isNearDuplicate(a: String, b: String): Boolean {
        val na = normalize(a)
        val nb = normalize(b)
        if (na == nb) return true
        if (na.length >= 12 && nb.length >= 12 && (na.contains(nb) || nb.contains(na))) return true
        val ka = extractKeywords(a, limit = 16).toSet()
        val kb = extractKeywords(b, limit = 16).toSet()
        if (ka.isEmpty() || kb.isEmpty()) return false
        val overlap = ka.intersect(kb).size.toDouble()
        val union = ka.union(kb).size.toDouble()
        return union > 0 && (overlap / union) >= 0.72
    }
}

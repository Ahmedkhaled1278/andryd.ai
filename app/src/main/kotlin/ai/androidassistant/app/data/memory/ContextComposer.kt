package ai.androidassistant.app.data.memory

import ai.androidassistant.app.data.PhoneStatusSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_CONTEXT_CHARS = 4_500

/**
 * Composes a bounded, high-signal Arabic awareness block combining profile, long-term memories,
 * relevant archived sessions, notes, tasks, agent summaries, pinned workspace context,
 * and live device/app status.
 */
object ContextComposer {

    fun compose(
        query: String,
        activeTabLabel: String,
        isPrivateMode: Boolean,
        profile: UserProfileDoc?,
        memories: List<MemoryFactDoc>,
        sessions: List<ChatSessionDoc>,
        notes: List<NoteDoc>,
        activeTasksSummary: List<String>,
        agentSummaries: List<AgentSummaryDoc>,
        pinnedContext: List<PinnedContextDoc>,
        phoneSnapshot: PhoneStatusSnapshot
    ): LiveAwarenessSnapshot {
        val timeFmt = SimpleDateFormat("EEEE، d MMMM yyyy — hh:mm a", Locale.forLanguageTag("ar"))
        val currentTimeLabel = timeFmt.format(Date())
        val batteryLabel = if (phoneSnapshot.batteryPercent >= 0) {
            "${phoneSnapshot.batteryPercent}%" + if (phoneSnapshot.isCharging) " (يشحن)" else ""
        } else "غير معروف"
        val networkLabel = phoneSnapshot.networkLabel.ifBlank { "غير معروف" }
        val deviceSummary = buildString {
            append("البطارية $batteryLabel، الشبكة $networkLabel")
            if (phoneSnapshot.freeStorageGb > 0) {
                append("، التخزين المتاح ${String.format(Locale.US, "%.1f", phoneSnapshot.freeStorageGb)} جيجابايت")
            }
        }

        if (isPrivateMode) {
            return LiveAwarenessSnapshot(
                activeTabLabel = activeTabLabel,
                isPrivateMode = true,
                currentTimeLabel = currentTimeLabel,
                batteryLabel = batteryLabel,
                networkLabel = networkLabel,
                deviceSummary = deviceSummary,
                totalMemoryCount = memories.size,
                totalSessionCount = sessions.size,
                composedPromptBlock = ""
            )
        }

        val includeDevice = profile?.includeDeviceContext ?: true
        val includeNotesTasks = profile?.includeNotesAndTasks ?: true
        val includeAgents = profile?.includeAgentSummaries ?: true

        // 1. Pinned memories always included, plus query-relevant memories
        val pinnedMemories = memories.filter { it.pinned }.sortedByDescending { it.importance }.take(8)
        val nonPinned = memories.filter { !it.pinned }
        val scoredMemories = if (query.isNotBlank()) {
            nonPinned.map { it to ArabicSearchUtils.scoreMatch(query, it.text, it.keywords) }
                .sortedWith(compareByDescending<Pair<MemoryFactDoc, Int>> { it.second }.thenByDescending { it.first.importance })
                .filter { it.second > 0 || it.first.importance >= 4 }
                .map { it.first }
                .take(8)
        } else {
            nonPinned.sortedByDescending { it.importance }.take(6)
        }
        val selectedMemories = (pinnedMemories + scoredMemories).distinctBy { it.id.ifBlank { it.text } }.take(12)

        // 2. Relevant archived sessions
        val matchedSessions = if (query.isNotBlank()) {
            sessions.map { it to ArabicSearchUtils.scoreMatch(query, "${it.title} ${it.summary}", it.keywords) }
                .filter { it.second >= 2 }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(3)
        } else {
            sessions.take(2)
        }

        // 3. Recent notes & active pinned context
        val recentNotes = if (includeNotesTasks) {
            val ranked = if (query.isNotBlank()) {
                notes.map { it to ArabicSearchUtils.scoreMatch(query, it.text) }
                    .sortedWith(compareByDescending<Pair<NoteDoc, Int>> { it.second })
                    .map { it.first }
            } else notes
            ranked.take(4)
        } else emptyList()

        val activePinned = pinnedContext.filter { it.active }.take(4)
        val recentAgents = if (includeAgents) agentSummaries.take(4) else emptyList()
        val tasksList = if (includeNotesTasks) activeTasksSummary.take(4) else emptyList()

        val block = buildString {
            // Profile
            profile?.let { p ->
                val profileParts = buildList {
                    if (p.displayName.isNotBlank()) add("اسم المستخدم: ${p.displayName}")
                    if (p.preferredAddress.isNotBlank()) add("نادِه بـ: ${p.preferredAddress}")
                    add("أسلوب الرد المفضل: ${ResponseStyle.fromKey(p.responseStyle).label}")
                    add("اللغة المفضلة: ${PreferredLanguage.fromKey(p.preferredLanguage).label}")
                    if (p.bio.isNotBlank()) add("نبذة: ${p.bio}")
                    if (p.goals.isNotBlank()) add("الأهداف الحالية: ${p.goals}")
                }
                if (profileParts.isNotEmpty()) {
                    appendLine("[الملف الشخصي للمستخدم]")
                    profileParts.forEach { appendLine("- $it") }
                    appendLine()
                }
            }

            // Live device & app awareness
            if (includeDevice) {
                appendLine("[الوعي اللحظي بالتطبيق والجهاز]")
                appendLine("- الوقت والتاريخ: $currentTimeLabel")
                appendLine("- الشاشة النشطة داخل Android AI: $activeTabLabel")
                appendLine("- حالة الهاتف: $deviceSummary")
                appendLine()
            }

            // Long-term memories
            if (selectedMemories.isNotEmpty()) {
                appendLine("[الذاكرة طويلة المدى عن المستخدم]")
                selectedMemories.forEach { mem ->
                    val tag = MemoryCategory.fromKey(mem.category).label
                    val pinMark = if (mem.pinned) "📌 " else ""
                    appendLine("- $pinMark[$tag] ${mem.text}")
                }
                appendLine()
            }

            // Pinned workspace / manual context
            if (activePinned.isNotEmpty()) {
                appendLine("[محتوى وملفات مثبّتة في السياق الحالي]")
                activePinned.forEach { item ->
                    val kindLabel = PinnedContextKind.fromKey(item.kind).label
                    appendLine("- $kindLabel «${item.title}»: ${item.content.take(450)}")
                }
                appendLine()
            }

            // Notes & Tasks
            if (recentNotes.isNotEmpty() || tasksList.isNotEmpty()) {
                appendLine("[الملاحظات والمهام الحالية]")
                recentNotes.forEach { appendLine("- ملاحظة: ${it.text.take(220)}") }
                tasksList.forEach { appendLine("- مهمة: $it") }
                appendLine()
            }

            // Agent summaries
            if (recentAgents.isNotEmpty()) {
                appendLine("[ملخصات آخر تشغيلات الوكيل]")
                recentAgents.forEach { run ->
                    appendLine("- هدف «${run.goal.take(80)}» (${run.status}): ${run.summary.take(220)}")
                }
                appendLine()
            }

            // Relevant archived sessions
            if (matchedSessions.isNotEmpty()) {
                appendLine("[مقتطفات ذات صلة من أرشيف المحادثات السابقة]")
                matchedSessions.forEach { sess ->
                    appendLine("- «${sess.title}»: ${sess.summary.take(240)}")
                }
            }
        }.trim().take(MAX_CONTEXT_CHARS)

        return LiveAwarenessSnapshot(
            activeTabLabel = activeTabLabel,
            isPrivateMode = false,
            currentTimeLabel = currentTimeLabel,
            batteryLabel = batteryLabel,
            networkLabel = networkLabel,
            deviceSummary = deviceSummary,
            activeProfile = profile,
            selectedMemories = selectedMemories,
            matchedSessions = matchedSessions,
            recentNotes = recentNotes,
            activeTasksSummary = tasksList,
            recentAgentSummaries = recentAgents,
            activePinnedContext = activePinned,
            totalMemoryCount = memories.size,
            totalSessionCount = sessions.size,
            composedPromptBlock = block
        )
    }
}

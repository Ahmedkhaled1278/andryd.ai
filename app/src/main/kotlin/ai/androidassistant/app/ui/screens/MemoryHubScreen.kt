package ai.androidassistant.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.data.memory.ArabicSearchUtils
import ai.androidassistant.app.data.memory.MemoryCategory
import ai.androidassistant.app.data.memory.MemoryFactDoc
import ai.androidassistant.app.data.memory.MemorySource
import ai.androidassistant.app.data.memory.PinnedContextDoc
import ai.androidassistant.app.data.memory.PinnedContextKind
import ai.androidassistant.app.data.memory.PreferredLanguage
import ai.androidassistant.app.data.memory.ResponseStyle
import ai.androidassistant.app.data.memory.UserProfileDoc
import ai.androidassistant.app.ui.components.IconBadge
import ai.androidassistant.app.ui.components.MemoryEditorDialog
import ai.androidassistant.app.ui.components.ModernSurfaceCard
import ai.androidassistant.app.ui.components.NoteEditorDialog
import ai.androidassistant.app.ui.components.PinnedContextEditorDialog
import ai.androidassistant.app.ui.components.SectionHeader
import ai.androidassistant.app.ui.components.SessionReaderDialog
import ai.androidassistant.app.ui.components.StatusPill
import ai.androidassistant.app.viewmodel.MemoryUiState

@Composable
fun MemoryHubScreen(
    state: MemoryUiState,
    onSaveProfile: (UserProfileDoc) -> Unit,
    onAddMemory: (String, MemoryCategory, Int, Boolean) -> Unit,
    onUpdateMemory: (MemoryFactDoc, String, MemoryCategory, Int, Boolean) -> Unit,
    onToggleMemoryPinned: (MemoryFactDoc) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategoryFilterChanged: (MemoryCategory?) -> Unit,
    onOpenSession: (ai.androidassistant.app.data.memory.ChatSessionDoc) -> Unit,
    onCloseSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddPinnedContext: (String, String, PinnedContextKind) -> Unit,
    onTogglePinnedContextActive: (PinnedContextDoc) -> Unit,
    onDeletePinnedContext: (String) -> Unit,
    onDeleteAgentSummary: (String) -> Unit,
    onOpenInspector: () -> Unit
) {
    var activeSection by rememberSaveable { mutableIntStateOf(1) } // 0: Profile, 1: Memories, 2: Archive & Context
    var editingMemory by remember { mutableStateOf<MemoryFactDoc?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var showAddPinnedDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    val sectionTitles = listOf("الملف", "الذكريات", "الأرشيف والسياق")

    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Hero Card
        ModernSurfaceCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.Psychology,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    size = 44.dp,
                    iconSize = 24.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "مركز الذاكرة والوعي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.memories.size} معلومة • ${state.sessions.size} جلسة • ${state.pinnedContext.count { it.active }} مثبّت نشط",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.isSyncing || state.isExtracting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    OutlinedButton(
                        onClick = onOpenInspector,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("memory_hub_open_inspector")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("الوعي الآن")
                    }
                }
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            sectionTitles.forEachIndexed { index, title ->
                SegmentedButton(
                    selected = activeSection == index,
                    onClick = { activeSection = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = sectionTitles.size),
                    modifier = Modifier.testTag("memory_section_$index")
                ) {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                0 -> ProfileSection(profile = state.profile, onSaveProfile = onSaveProfile)
                1 -> MemoriesSection(
                    state = state,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onCategoryFilterChanged = onCategoryFilterChanged,
                    onAddClick = { showAddMemoryDialog = true },
                    onEditClick = { editingMemory = it },
                    onTogglePinned = onToggleMemoryPinned,
                    onDeleteClick = onDeleteMemory
                )
                2 -> ArchiveAndContextSection(
                    state = state,
                    onOpenSession = onOpenSession,
                    onDeleteSession = onDeleteSession,
                    onAddNoteClick = { showAddNoteDialog = true },
                    onDeleteNote = onDeleteNote,
                    onAddPinnedClick = { showAddPinnedDialog = true },
                    onTogglePinnedActive = onTogglePinnedContextActive,
                    onDeletePinned = onDeletePinnedContext,
                    onDeleteAgentSummary = onDeleteAgentSummary
                )
            }
        }
    }

    if (showAddMemoryDialog) {
        MemoryEditorDialog(
            existing = null,
            onDismiss = { showAddMemoryDialog = false },
            onSave = { text, cat, imp, pin ->
                onAddMemory(text, cat, imp, pin)
                showAddMemoryDialog = false
            }
        )
    }

    editingMemory?.let { mem ->
        MemoryEditorDialog(
            existing = mem,
            onDismiss = { editingMemory = null },
            onSave = { text, cat, imp, pin ->
                onUpdateMemory(mem, text, cat, imp, pin)
                editingMemory = null
            }
        )
    }

    if (showAddPinnedDialog) {
        PinnedContextEditorDialog(
            onDismiss = { showAddPinnedDialog = false },
            onSave = { title, content, kind ->
                onAddPinnedContext(title, content, kind)
                showAddPinnedDialog = false
            }
        )
    }

    if (showAddNoteDialog) {
        NoteEditorDialog(
            onDismiss = { showAddNoteDialog = false },
            onSave = { text ->
                onAddNote(text)
                showAddNoteDialog = false
            }
        )
    }

    state.selectedSession?.let { session ->
        SessionReaderDialog(
            session = session,
            messages = state.selectedSessionMessages,
            isLoading = state.isLoadingSessionMessages,
            onDismiss = onCloseSession,
            onDelete = { onDeleteSession(session.id) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSection(
    profile: UserProfileDoc,
    onSaveProfile: (UserProfileDoc) -> Unit
) {
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var preferredAddress by remember(profile.preferredAddress) { mutableStateOf(profile.preferredAddress) }
    var style by remember(profile.responseStyle) { mutableStateOf(ResponseStyle.fromKey(profile.responseStyle)) }
    var language by remember(profile.preferredLanguage) { mutableStateOf(PreferredLanguage.fromKey(profile.preferredLanguage)) }
    var goals by remember(profile.goals) { mutableStateOf(profile.goals) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ModernSurfaceCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconBadge(
                        icon = Icons.Outlined.PersonOutline,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        size = 40.dp
                    )
                    Column {
                        Text("ملفك الشخصي الثابت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "يتذكر المساعد اسمك وأسلوبك وأهدافك تلقائيًا في كل محادثة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("الاسم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = preferredAddress,
                    onValueChange = { preferredAddress = it.take(60) },
                    label = { Text("طريقة المخاطبة المفضلة") },
                    placeholder = { Text("مثال: يا أحمد / بأسلوب أخوي مباشر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_address_input")
                )

                Text("أسلوب الرد", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ResponseStyle.entries.forEach { item ->
                        FilterChip(
                            selected = style == item,
                            onClick = { style = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                Text("اللغة المفضلة", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PreferredLanguage.entries.forEach { item ->
                        FilterChip(
                            selected = language == item,
                            onClick = { language = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = goals,
                    onValueChange = { goals = it.take(500) },
                    label = { Text("أهدافك الحالية") },
                    placeholder = { Text("مثال: إنهاء تطبيق أندرويد، تعلم Kotlin، تنظيم وقت الدراسة") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("profile_goals_input")
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(500) },
                    label = { Text("نبذة عنك") },
                    placeholder = { Text("معلومات عامة تريد أن يعرفها المساعد دائمًا") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                )

                Button(
                    onClick = {
                        onSaveProfile(
                            profile.copy(
                                displayName = displayName.trim(),
                                preferredAddress = preferredAddress.trim(),
                                responseStyle = style.key,
                                preferredLanguage = language.key,
                                goals = goals.trim(),
                                bio = bio.trim()
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button")
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("حفظ ومزامنة الملف الشخصي")
                }
            }
        }
    }
}

@Composable
private fun MemoriesSection(
    state: MemoryUiState,
    onSearchQueryChanged: (String) -> Unit,
    onCategoryFilterChanged: (MemoryCategory?) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (MemoryFactDoc) -> Unit,
    onTogglePinned: (MemoryFactDoc) -> Unit,
    onDeleteClick: (String) -> Unit
) {
    val filtered = remember(state.memories, state.memorySearchQuery, state.selectedCategory) {
        val q = state.memorySearchQuery.trim()
        state.memories.filter { mem ->
            val catOk = state.selectedCategory == null || mem.category == state.selectedCategory.key
            val queryOk = q.isBlank() || ArabicSearchUtils.scoreMatch(q, mem.text, mem.keywords) > 0
            catOk && queryOk
        }.sortedWith(compareByDescending<MemoryFactDoc> { it.pinned }.thenByDescending { it.importance })
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.memorySearchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = { Text("ابحث في الذكريات…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("memory_search_input")
            )
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(54.dp).testTag("add_memory_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "إضافة معلومة")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = state.selectedCategory == null,
                onClick = { onCategoryFilterChanged(null) },
                label = { Text("الكل") }
            )
            MemoryCategory.entries.forEach { cat ->
                FilterChip(
                    selected = state.selectedCategory == cat,
                    onClick = { onCategoryFilterChanged(cat) },
                    label = { Text(cat.label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            ModernSurfaceCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.outline)
                    Text(
                        text = if (state.memories.isEmpty()) "ذاكرتك فارغة حاليًا" else "لا توجد نتائج مطابقة للبحث",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "أضف حقائق وتفضيلات يدويًا أو تحدث بشكل طبيعي ليتم استخلاصها تلقائيًا.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { mem ->
                    val category = MemoryCategory.fromKey(mem.category)
                    val source = MemorySource.fromKey(mem.source)
                    ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(category.label, MaterialTheme.colorScheme.primary)
                                StatusPill(source.label, MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Text("${mem.importance}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                text = mem.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onTogglePinned(mem) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.PushPin,
                                        contentDescription = if (mem.pinned) "إلغاء التثبيت" else "تثبيت",
                                        tint = if (mem.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                                IconButton(onClick = { onEditClick(mem) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "تعديل", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteClick(mem.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(112.dp)) }
            }
        }
    }
}

@Composable
private fun ArchiveAndContextSection(
    state: MemoryUiState,
    onOpenSession: (ai.androidassistant.app.data.memory.ChatSessionDoc) -> Unit,
    onDeleteSession: (String) -> Unit,
    onAddNoteClick: () -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddPinnedClick: () -> Unit,
    onTogglePinnedActive: (PinnedContextDoc) -> Unit,
    onDeletePinned: (String) -> Unit,
    onDeleteAgentSummary: (String) -> Unit
) {
    var archiveQuery by remember { mutableStateOf("") }
    val filteredSessions = remember(state.sessions, archiveQuery) {
        val q = archiveQuery.trim()
        if (q.isBlank()) state.sessions
        else state.sessions.filter { s ->
            ArabicSearchUtils.scoreMatch(q, "${s.title} ${s.summary}", s.keywords) > 0
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = archiveQuery,
                onValueChange = { archiveQuery = it },
                placeholder = { Text("ابحث في أرشيف المحادثات…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("archive_search_input")
            )
        }

        // Pinned context & workspace files
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionHeader(title = "المحتوى والملفات المثبّتة", modifier = Modifier.weight(1f), trailing = "${state.pinnedContext.size}")
                OutlinedButton(
                    onClick = onAddPinnedClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("add_pinned_context_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("تثبيت")
                }
            }
        }
        if (state.pinnedContext.isEmpty()) {
            item {
                Text(
                    text = "ثبّت نصوصًا أو استورد ملفًا نصيًا من مساحة عملك ليكون حاضرًا دائمًا في وعي المساعد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(state.pinnedContext, key = { "pin_${it.id}" }) { item ->
                ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.PushPin, contentDescription = null, tint = if (item.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${PinnedContextKind.fromKey(item.kind).label} • ${item.content.take(70)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(checked = item.active, onCheckedChange = { onTogglePinnedActive(item) })
                        IconButton(onClick = { onDeletePinned(item.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Archived chat sessions
        item {
            SectionHeader(title = "أرشيف المحادثات السابقة", trailing = "${filteredSessions.size}")
        }
        if (filteredSessions.isEmpty()) {
            item {
                ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                        Text(
                            "عند بدء محادثة جديدة سيتم أرشفة المحادثة السابقة هنا تلقائيًا.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredSessions, key = { "ses_${it.id}" }) { session ->
                ModernSurfaceCard(
                    shape = RoundedCornerShape(18.dp),
                    onClick = { onOpenSession(session) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Outlined.Archive,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = session.title.ifBlank { "محادثة مؤرشفة" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${session.messageCount} رسالة • ${session.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الجلسة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Synced Notes
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionHeader(title = "ملاحظاتك المتزامنة", modifier = Modifier.weight(1f), trailing = "${state.notes.size}")
                OutlinedButton(
                    onClick = onAddNoteClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("add_note_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("ملاحظة")
                }
            }
        }
        items(state.notes, key = { "note_${it.id}" }) { note ->
            ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Text(note.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteNote(note.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الملاحظة", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Recent Agent Summaries
        if (state.agentSummaries.isNotEmpty()) {
            item {
                SectionHeader(title = "ملخصات تشغيلات الوكيل", trailing = "${state.agentSummaries.size}")
            }
            items(state.agentSummaries, key = { "ag_${it.id}" }) { ag ->
                ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Outlined.SmartToy,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(ag.goal, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ag.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onDeleteAgentSummary(ag.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الملخص", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(112.dp)) }
    }
}

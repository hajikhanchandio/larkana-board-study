package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkType
import com.example.data.model.ClassHistoryEntry
import com.example.data.model.ClassLevel
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeatureIcon3D
import com.example.ui.components.FeatureIconPalette
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PromoteClassConfirmationDialog
import com.example.ui.components.StudyCard3D
import com.example.ui.components.nextClassLevelOrNull
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ClassSelectionScreen(
    currentClass: ClassLevel,
    currentGroup: AcademicGroup,
    onSelectClass: (ClassLevel, AcademicGroup) -> Unit,
    onBack: () -> Unit,
    classHistory: List<ClassHistoryEntry> = emptyList(),
    onPromoteClass: ((ClassLevel, AcademicGroup) -> Unit)? = null
) {
    var showPromoteDialog by remember { mutableStateOf(false) }

    if (showPromoteDialog && onPromoteClass != null) {
        PromoteClassConfirmationDialog(
            currentClass = currentClass,
            currentGroup = currentGroup,
            onConfirmPromotion = { targetClass, targetGroup ->
                showPromoteDialog = false
                onPromoteClass(targetClass, targetGroup)
            },
            onDismiss = { showPromoteDialog = false }
        )
    }
    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Class Selection",
                subtitle = "BISE Larkana (Classes 9th–12th)",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GradientSectionBanner(
                        title = "Choose Your Board Class",
                        subtitle = "Switch seamlessly between SSC (Matric) and HSC (Intermediate) STBB syllabi.",
                        badgeText = "Sindh Textbook Board",
                        icon = Icons.Filled.School
                    )
                }

                val nextClass = nextClassLevelOrNull(currentClass)
                if (nextClass != null && onPromoteClass != null) {
                    item {
                        StudyCard3D(
                            borderColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.fillMaxWidth().testTag("class_selection_promote_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Ready for ${nextClass.title}?",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "After confirming completion of ${currentClass.title}, promote safely while keeping all previous academic progress.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { showPromoteDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("class_selection_promote_button")
                                ) {
                                    Text("Promote to ${nextClass.title}")
                                }
                                if (classHistory.isNotEmpty()) {
                                    Text(
                                        text = "History: ${classHistory.joinToString(" • ") { "Class ${it.fromClassCode} → ${it.toClassCode}" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }

                items(ClassLevel.entries, key = { it.code }) { level ->
                    val isSelected = level == currentClass
                    val subjectsCount = CurriculumCatalog.allSubjects.count { it.classLevel == level }
                    StudyCard3D(
                        onClick = {
                            val compatibleGroup = AcademicGroup.fromCode(currentGroup.code, level)
                            onSelectClass(level, compatibleGroup)
                            onBack()
                        },
                        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.fillMaxWidth().testTag("select_class_${level.code}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${level.code}th",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${level.title} — ${level.subtitle}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$subjectsCount STBB Books • ${level.boardStage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AcademicGroupsScreen(
    currentClass: ClassLevel,
    currentGroup: AcademicGroup,
    onSelectGroup: (AcademicGroup) -> Unit,
    onBack: () -> Unit
) {
    val groups = AcademicGroup.availableFor(currentClass)
    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Academic Groups",
                subtitle = "${currentClass.title} • ${currentClass.subtitle}",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(groups, key = { it.code }) { group ->
                    val isSelected = group == currentGroup
                    val groupSubjects = CurriculumCatalog.subjectsFor(currentClass, group)
                    StudyCard3D(
                        onClick = {
                            onSelectGroup(group)
                            onBack()
                        },
                        borderColor = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.fillMaxWidth().testTag("select_group_${group.code.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (isSelected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = group.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Subjects: ${groupSubjects.joinToString { it.name }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectsAndChaptersScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    onOpenNotes: (subjectId: String, chapterId: String) -> Unit,
    onStartQuiz: (subjectId: String, chapterTitle: String) -> Unit,
    onOpenClassSelection: () -> Unit,
    onOpenAcademicGroups: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Subjects & Chapters",
                subtitle = "Sindh Textbook Board Curriculum",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        when (profileState) {
            is UiState.Loading -> Box(Modifier.padding(innerPadding)) { LoadingStateBox() }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(profileState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val classLevel = ClassLevel.fromCode(profileState.data.selectedClass)
                val group = AcademicGroup.fromCode(profileState.data.academicGroup, classLevel)
                val subjects = CurriculumCatalog.subjectsFor(classLevel, group)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenClassSelection,
                                    modifier = Modifier.weight(1f).testTag("subjects_class_button")
                                ) {
                                    Text(classLevel.title)
                                }
                                OutlinedButton(
                                    onClick = onOpenAcademicGroups,
                                    modifier = Modifier.weight(1f).testTag("subjects_group_button")
                                ) {
                                    Text(group.title, maxLines = 1)
                                }
                            }
                        }

                        if (subjects.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.MenuBook,
                                    title = "No Subjects Found",
                                    subtitle = "Select a valid Class and Academic Group to view STBB chapters."
                                )
                            }
                        } else {
                            items(subjects, key = { it.id }) { subject ->
                                var expanded by remember(subject.id) { mutableStateOf(true) }
                                StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val palette = FeatureIconPalette.forIndex(subject.id.hashCode().let { if (it < 0) -it else it })
                                            FeatureIcon3D(
                                                icon = Icons.Filled.MenuBook,
                                                palette = palette,
                                                size = 44.dp,
                                                cornerRadius = 14.dp,
                                                enableFloatAnimation = false,
                                                contentDescription = subject.name
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                val doneCount = subject.chapters.count { it.id in studyTools.completedChapterIds }
                                                Text(
                                                    text = subject.name,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${subject.textbookCode} • Total ${subject.totalMarks} Marks • $doneCount/${subject.chapters.size} Completed",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { expanded = !expanded }) {
                                                Icon(
                                                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = if (expanded) "Collapse chapters" else "Expand chapters"
                                                )
                                            }
                                        }
                                        Text(
                                            text = subject.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        AnimatedVisibility(visible = expanded) {
                                            Column(
                                                modifier = Modifier.padding(top = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                subject.chapters.forEach { chapter ->
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                        shape = RoundedCornerShape(16.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.padding(14.dp)) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = "Ch ${chapter.number}: ${chapter.title}",
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                if (chapter.id in studyTools.completedChapterIds) {
                                                                    Surface(
                                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                                        shape = CircleShape,
                                                                        modifier = Modifier.padding(end = 6.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "Done ✓",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.secondary,
                                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                        )
                                                                    }
                                                                }
                                                                Surface(
                                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                                    shape = CircleShape
                                                                ) {
                                                                    Text(
                                                                        text = "${chapter.boardWeightagePercent}% Wt",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                            }
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            Text(
                                                                text = chapter.summary,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Spacer(modifier = Modifier.height(10.dp))
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                Button(
                                                                    onClick = { onOpenNotes(subject.id, chapter.id) },
                                                                    shape = RoundedCornerShape(12.dp),
                                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                                    modifier = Modifier.testTag("open_notes_${chapter.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.MenuBook,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(6.dp))
                                                                    Text("Study Notes", style = MaterialTheme.typography.labelLarge)
                                                                }
                                                                OutlinedButton(
                                                                    onClick = { onStartQuiz(subject.id, chapter.title) },
                                                                    shape = RoundedCornerShape(12.dp),
                                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                                    modifier = Modifier.testTag("start_quiz_${chapter.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Quiz,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(6.dp))
                                                                    Text("MCQs", style = MaterialTheme.typography.labelLarge)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudyNotesScreen(
    subjectId: String,
    chapterId: String,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    onToggleChapterCompleted: (String) -> Unit = {},
    onRecordChapterStudy: (subjectId: String, subjectName: String, chapterId: String, chapterTitle: String, classCode: String) -> Unit = { _, _, _, _, _ -> },
    onBookmarkNote: (BookmarkType, String, String, String, String, ClassLevel) -> Unit,
    onAskAiTutor: (String) -> Unit,
    onPracticeChapterMcqs: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val pair = remember(subjectId, chapterId) { CurriculumCatalog.findChapter(subjectId, chapterId) }
    val isChapterCompleted = pair?.second?.id?.let { it in studyTools.completedChapterIds } ?: false

    LaunchedEffect(pair?.first?.id, pair?.second?.id) {
        if (pair != null) {
            onRecordChapterStudy(
                pair.first.id,
                pair.first.name,
                pair.second.id,
                pair.second.title,
                pair.first.classLevel.code
            )
        }
    }
    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = pair?.second?.title ?: "Study Notes",
                subtitle = pair?.let { "${it.first.name} • ${it.first.classLevel.title}" } ?: "STBB Notes",
                onBackClick = onBack,
                actions = {
                    if (pair != null) {
                        val (subject, chapter) = pair
                        IconButton(
                            onClick = {
                                val combined = buildString {
                                    appendLine(chapter.summary)
                                    appendLine()
                                    appendLine("Key Concepts:")
                                    chapter.keyConcepts.forEach { appendLine("• $it") }
                                    appendLine()
                                    appendLine("Formulas & Laws:")
                                    chapter.formulasAndLaws.forEach { appendLine("• $it") }
                                }
                                onBookmarkNote(
                                    BookmarkType.NOTE,
                                    "Ch ${chapter.number}: ${chapter.title}",
                                    "${subject.name} • ${subject.classLevel.title}",
                                    combined,
                                    subject.id,
                                    subject.classLevel
                                )
                            },
                            modifier = Modifier.testTag("bookmark_note_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BookmarkAdd,
                                contentDescription = "Bookmark study note",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (pair == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.MenuBook,
                    title = "Chapter Not Found",
                    subtitle = "Please select a chapter from Subjects & Chapters."
                )
            }
        } else {
            val (subject, chapter) = pair
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        GradientSectionBanner(
                            title = "Chapter ${chapter.number}: ${chapter.title}",
                            subtitle = chapter.summary,
                            badgeText = "${subject.name} • ${chapter.boardWeightagePercent}% Board Weightage",
                            icon = Icons.Filled.MenuBook
                        )
                    }

                    // Key Concepts
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Key Concepts & Definitions", style = MaterialTheme.typography.titleLarge)
                                chapter.keyConcepts.forEach { point ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(point, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    // Formulas & Laws
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Functions, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Important Formulas & Rules", style = MaterialTheme.typography.titleLarge)
                                }
                                chapter.formulasAndLaws.forEach { formula ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = formula,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Short & Long Board Questions
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Board Short Questions (Section B)", style = MaterialTheme.typography.titleLarge)
                                chapter.shortQuestions.forEachIndexed { idx, qa ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Q: ${qa.question}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Ans: ${qa.conciseAnswer}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                                if (chapter.longQuestions.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    Text("Important Descriptive Questions (Section C)", style = MaterialTheme.typography.titleMedium)
                                    chapter.longQuestions.forEach { longQ ->
                                        Text("• $longQ", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    // Examiner Tip
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "BISE Larkana Examiner Tip",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = chapter.examTip,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Action Buttons
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onToggleChapterCompleted(chapter.id) },
                                shape = RoundedCornerShape(14.dp),
                                colors = if (isChapterCompleted) {
                                    ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("notes_toggle_completed_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isChapterCompleted) "Completed ✓ (Tap to Unmark)" else "Mark Chapter Completed")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { onPracticeChapterMcqs(subject.id, chapter.title) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("notes_practice_mcqs_button")
                                ) {
                                    Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Practice MCQs")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onAskAiTutor("Explain Chapter ${chapter.number} (${chapter.title}) of ${subject.classLevel.title} ${subject.name} in simple steps for BISE Larkana exams.")
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("notes_ask_tutor_button")
                                ) {
                                    Icon(Icons.Filled.QuestionAnswer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ask AI Tutor")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

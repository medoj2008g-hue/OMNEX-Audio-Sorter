package com.omnex.audiosorter

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withContext
import java.util.Locale

private val Night = Color(0xFF090916)
private val Panel = Color(0xFF15152A)
private val Violet = Color(0xFFB36BFF)
private val Cyan = Color(0xFF48E7F5)
private val Muted = Color(0xFF9999B5)

private enum class BuiltInCategory(val key: String, val emoji: String) {
    ALL("all", "✨"),
    CALLS("calls", "📞"),
    VOICE("voice", "🎙️"),
    WHATSAPP("whatsapp", "💬"),
    SCREEN("screen", "📹"),
    OTHER("other", "🎵")
}

private enum class SortField(val emoji: String) {
    SIZE("📦"),
    DATE("📅"),
    NAME("🔤"),
    DURATION("⏱️"),
    TYPE("🎵"),
    CATEGORY("📁")
}

private data class AudioItem(
    val uri: Uri,
    val name: String,
    val size: Long,
    val added: Long,
    val duration: Long,
    val path: String,
    val category: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OmnexApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OmnexApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("omnex_preferences", Context.MODE_PRIVATE) }
    var arabic by remember { mutableStateOf(prefs.getBoolean("arabic", false)) }
    val customCategories = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("categories", emptySet()).orEmpty().sorted())
        }
    }
    val files = remember { mutableStateListOf<AudioItem>() }
    val selected = remember { mutableStateOf(setOf<String>()) }
    var activeCategory by remember { mutableStateOf(BuiltInCategory.ALL.key) }
    var search by remember { mutableStateOf("") }
    var sortField by remember { mutableStateOf(SortField.DATE) }
    var ascending by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAssignCategory by remember { mutableStateOf(false) }
    var categoryDraft by remember { mutableStateOf("") }
    var playingUri by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackPosition by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsSuccess by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayer() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        playingUri = null
        isPlaying = false
        playbackPosition = 0
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = audioPermission(context) == PackageManager.PERMISSION_GRANTED
        permissionDenied = !granted
        if (granted) {
            scope.launch {
                loading = true
                files.replaceWith(scanAudio(context, prefs))
                loading = false
            }
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            notice = Strings(arabic).deleteSuccess
            noticeIsSuccess = true
            selected.value = emptySet()
        }
        scope.launch {
            loading = true
            files.replaceWith(scanAudio(context, prefs))
            loading = false
            if (result.resultCode == Activity.RESULT_OK) {
                delay(3200)
                notice = null
            }
        }
    }

    fun requestScan() {
        if (audioPermission(context) == PackageManager.PERMISSION_GRANTED) {
            scope.launch {
                loading = true
                files.replaceWith(scanAudio(context, prefs))
                loading = false
            }
        } else {
            permissionLauncher.launch(audioPermissions())
        }
    }

    LaunchedEffect(Unit) { requestScan() }
    DisposableEffect(Unit) { onDispose { stopPlayer() } }
    LaunchedEffect(search, activeCategory, files.size) {
        searching = search.isNotBlank()
        if (searching) {
            delay(450)
            searching = false
        }
    }
    LaunchedEffect(playingUri, isPlaying) {
        while (playingUri != null && isPlaying) {
            playbackPosition = player?.runCatching { currentPosition }?.getOrDefault(0) ?: 0
            delay(250)
        }
    }

    val layoutDirection = if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = Strings(arabic)
    val visibleItems = files
        .filter { activeCategory == BuiltInCategory.ALL.key || it.category == activeCategory }
        .filter { it.name.contains(search, ignoreCase = true) }
        .sortedWith(audioComparator(sortField, ascending))

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Cyan,
            background = Night,
            surface = Panel,
            onSurface = Color.White,
            onBackground = Color.White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            Surface(modifier = Modifier.fillMaxSize(), color = Night) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(20.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showDeveloperDialog = true }) {
                            Icon(Icons.Default.MoreVert, strings.moreOptions, tint = Violet)
                        }
                        Spacer(Modifier.width(4.dp))
                        val glow = rememberInfiniteTransition(label = "brandGlow")
                            .animateFloat(
                                initialValue = 0.72f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1500, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "brandGlowAlpha"
                            ).value
                        Box(
                            Modifier.size(48.dp).alpha(glow).background(Violet.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MusicNote, null, tint = Cyan)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("OMNEX", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Text("Medo sound", color = Cyan, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            Text(strings.subtitle, color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            arabic = !arabic
                            prefs.edit().putBoolean("arabic", arabic).apply()
                        }) {
                            Icon(Icons.Default.Language, strings.language, tint = Cyan)
                        }
                        IconButton(onClick = { showSortDialog = true }) {
                            Text("🔀", fontSize = 21.sp)
                        }
                        IconButton(onClick = { requestScan() }) {
                            Icon(Icons.Default.Refresh, strings.refresh, tint = Cyan)
                        }
                    }
                    }
                    Spacer(Modifier.height(18.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(strings.header, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(strings.summary(files.size), color = Muted, fontSize = 13.sp)
                            notice?.let {
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut() + scaleOut()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                            Text(if (noticeIsSuccess) "🎉✨" else "⚠️", fontSize = 20.sp)
                                        Spacer(Modifier.width(8.dp))
                                            Text(it, color = if (noticeIsSuccess) Cyan else Color(0xFFFF9DB0), fontSize = 13.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text(strings.search, color = Muted) },
                                leadingIcon = { Text("🔎🔍", fontSize = 18.sp) },
                                shape = RoundedCornerShape(16.dp)
                            )
                            AnimatedVisibility(
                                visible = search.isNotBlank(),
                                enter = fadeIn() + scaleIn(),
                                exit = fadeOut() + scaleOut()
                            ) {
                                SearchStatus(strings, searching, visibleItems.size)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    strings.selectedCount(selected.value.size),
                                    color = if (selected.value.isEmpty()) Muted else Cyan,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        val visibleIds = visibleItems.map { it.uri.toString() }.toSet()
                                        selected.value = if (visibleIds.isNotEmpty() && selected.value.containsAll(visibleIds)) {
                                            selected.value - visibleIds
                                        } else {
                                            selected.value + visibleIds
                                        }
                                    }
                                ) {
                                    Text(
                                        if (visibleItems.isNotEmpty() &&
                                            selected.value.containsAll(visibleItems.map { it.uri.toString() }.toSet())
                                        ) "☑️ ${strings.deselectAll}" else "☑️📂 ${strings.selectAll}",
                                        color = Cyan
                                    )
                                }
                            }
                            CategoryRail(
                                strings = strings,
                                items = files,
                                customCategories = customCategories,
                                active = activeCategory,
                                onSelect = { activeCategory = it },
                                onAdd = { categoryDraft = ""; showAddCategory = true }
                            )
                            Spacer(Modifier.height(12.dp))
                            if (selected.value.isNotEmpty()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ActionButton(
                                        text = "🏷️ ${strings.assign}",
                                        icon = Icons.Default.Check,
                                        modifier = Modifier.weight(1f),
                                        onClick = { showAssignCategory = true }
                                    )
                                    ActionButton(
                                        text = "🗑️ ${strings.delete}",
                                        icon = Icons.Default.Delete,
                                        modifier = Modifier.weight(1f),
                                        danger = true,
                                        onClick = { showDeleteConfirmation = true }
                                    )
                                }
                            }
                        }
                        if (loading) {
                            item { EmptyState("🔎✨", strings.scanning, animated = true) }
                        } else if (permissionDenied) {
                            item { EmptyState("🔒", strings.permissionNeeded) }
                        } else if (visibleItems.isEmpty()) {
                            item {
                                EmptyState(
                                    if (search.isNotBlank()) "😕📭" else "🎧📭",
                                    if (search.isNotBlank()) strings.noSearchResults else strings.empty,
                                    animated = true
                                )
                            }
                        } else {
                            items(visibleItems, key = { it.uri.toString() }) { item ->
                                AudioRow(
                                    item = item,
                                    strings = strings,
                                    selected = item.uri.toString() in selected.value,
                                    playing = item.uri.toString() == playingUri && isPlaying,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = tween(320),
                                        fadeOutSpec = tween(160)
                                    ),
                                    onSelect = {
                                        val id = item.uri.toString()
                                        selected.value = if (id in selected.value) selected.value - id else selected.value + id
                                    },
                                    onShare = {
                                        runCatching {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = context.contentResolver.getType(item.uri) ?: "*/*"
                                                putExtra(Intent.EXTRA_STREAM, item.uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, strings.shareRecording))
                                        }.onFailure {
                                            notice = strings.shareError
                                            noticeIsSuccess = false
                                        }
                                    },
                                    onSaveCopy = { destination ->
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    context.contentResolver.openInputStream(item.uri).use { input ->
                                                        val source = checkNotNull(input) { "Unable to open source recording" }
                                                        context.contentResolver.openOutputStream(destination).use { output ->
                                                            val target = checkNotNull(output) { "Unable to write selected destination" }
                                                            source.copyTo(target)
                                                        }
                                                    }
                                                }
                                            }.onSuccess {
                                                notice = strings.copySaved
                                                noticeIsSuccess = true
                                            }.onFailure {
                                                notice = strings.copyError
                                                noticeIsSuccess = false
                                            }
                                        }
                                    },
                                    onPlay = {
                                        if (playingUri == item.uri.toString()) {
                                            if (isPlaying) {
                                                player?.pause()
                                                isPlaying = false
                                            } else {
                                                player?.start()
                                                isPlaying = true
                                            }
                                        } else {
                                            stopPlayer()
                                            runCatching {
                                                player = MediaPlayer.create(context, item.uri)
                                                    ?: error(strings.playbackError)
                                                player?.setOnCompletionListener {
                                                    stopPlayer()
                                                }
                                                player?.start()
                                                playingUri = item.uri.toString()
                                                isPlaying = true
                                            }.onFailure {
                                                stopPlayer()
                                                notice = strings.playbackError
                                                noticeIsSuccess = false
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                    AnimatedVisibility(
                        visible = playingUri != null,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        PlaybackPanel(
                            title = files.firstOrNull { it.uri.toString() == playingUri }?.name.orEmpty(),
                            isPlaying = isPlaying,
                            position = playbackPosition,
                            duration = files.firstOrNull { it.uri.toString() == playingUri }?.duration ?: 0L,
                            strings = strings,
                            onToggle = {
                                val currentPlayer = player
                                if (currentPlayer != null) {
                                    if (isPlaying) {
                                        currentPlayer.pause()
                                        isPlaying = false
                                    } else {
                                        currentPlayer.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            onClose = { stopPlayer() }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("😢💔", fontSize = 38.sp)
                    Text(strings.confirmDeleteTitle, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    strings.confirmDelete(selected.value.size),
                    color = Muted,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    val uris = selected.value.mapNotNull { id -> files.find { it.uri.toString() == id }?.uri }
                    if (uris.isNotEmpty()) {
                        runCatching {
                            val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
                            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                        }.onFailure {
                            notice = strings.deleteError
                            noticeIsSuccess = false
                        }
                    }
                }) { Text("🗑️ ${strings.delete}", color = Color(0xFFFF718D)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("↩️ ${strings.cancel}") }
            }
        )
    }

    if (showAddCategory) {
        AlertDialog(
            onDismissRequest = { showAddCategory = false },
            title = { Text(strings.newCategory) },
            text = {
                OutlinedTextField(
                    value = categoryDraft,
                    onValueChange = { categoryDraft = it.take(32) },
                    singleLine = true,
                    label = { Text(strings.categoryName) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = categoryDraft.trim()
                    if (name.isNotEmpty() && customCategories.none { it.equals(name, true) }) {
                        customCategories.add(name)
                        prefs.edit().putStringSet("categories", customCategories.toSet()).apply()
                        activeCategory = name
                    }
                    showAddCategory = false
                }) { Text(strings.add, color = Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategory = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showAssignCategory) {
        AlertDialog(
            onDismissRequest = { showAssignCategory = false },
            title = { Text(strings.assignCategory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    customCategories.forEach { category ->
                        TextButton(onClick = {
                            assignSelected(files, selected.value, category, prefs)
                            selected.value = emptySet()
                            showAssignCategory = false
                            scope.launch {
                                loading = true
                                files.replaceWith(scanAudio(context, prefs))
                                loading = false
                            }
                        }) { Text("🏷️  $category", color = Cyan) }
                    }
                    if (customCategories.isEmpty()) Text(strings.addCategoryFirst, color = Muted)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAssignCategory = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text("🔀  ${strings.sortTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SortField.entries.forEach { field ->
                        TextButton(onClick = {
                            if (sortField == field) ascending = !ascending
                            else {
                                sortField = field
                                ascending = field != SortField.DATE
                            }
                            showSortDialog = false
                        }) {
                            Text(
                                "${field.emoji}  ${strings.sortLabel(field)}" +
                                    if (sortField == field) "  ${if (ascending) "⬆️" else "⬇️"}" else "",
                                color = if (sortField == field) Cyan else Color.White
                            )
                        }

                        if (showDeveloperDialog) {
                            AlertDialog(
                                onDismissRequest = { showDeveloperDialog = false },
                                title = { Text("✨ OMNEX Medo sound") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(strings.developerLabel, color = Muted)
                                        Text("👨‍💻 محمد عاطف", color = Cyan, fontWeight = FontWeight.Bold)
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showDeveloperDialog = false }) {
                                        Text("✅ ${strings.close}", color = Violet)
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ascending = !ascending
                    showSortDialog = false
                }) { Text("↕️ ${strings.reverseOrder}", color = Violet) }
            },
            dismissButton = {
                TextButton(onClick = { showSortDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun CategoryRail(
    strings: Strings,
    items: List<AudioItem>,
    customCategories: List<String>,
    active: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit
) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(BuiltInCategory.entries) { category ->
            val count = if (category == BuiltInCategory.ALL) items.size else items.count { it.category == category.key }
            FilterChip(
                selected = active == category.key,
                onClick = { onSelect(category.key) },
                label = { Text("${category.emoji} ${strings.category(category.key)} $count", fontSize = 12.sp) }
            )
        }
        items(customCategories) { category ->
            FilterChip(
                selected = active == category,
                onClick = { onSelect(category) },
                label = { Text("🏷️ $category ${items.count { it.category == category }}", fontSize = 12.sp) }
            )
        }
        item {
            FilterChip(
                selected = false,
                onClick = onAdd,
                label = { Icon(Icons.Default.Add, strings.addCategory, modifier = Modifier.size(18.dp)) }
            )
        }
    }
}

@Composable
private fun AudioRow(
    item: AudioItem,
    strings: Strings,
    selected: Boolean,
    playing: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: (Uri) -> Unit
) {
    val context = LocalContext.current
    val saveCopyLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(context.contentResolver.getType(item.uri) ?: "application/octet-stream")
    ) { destination ->
        if (destination != null) onSaveCopy(destination)
    }
    val cardColor by animateColorAsState(
        targetValue = when {
            selected -> Color(0xFF282044)
            playing -> Color(0xFF172936)
            else -> Panel
        },
        animationSpec = tween(220),
        label = "audioRowColor"
    )
    Card(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = selected, onCheckedChange = { onSelect() })
            IconButton(onClick = onPlay) {
                Text(if (playing) "⏸️" else "▶️", fontSize = 21.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(
                    "${if (playing) "🎶🎵  " else ""}${strings.category(item.category)}  •  ${formatDuration(item.duration)}  •  ${formatSize(item.size)}",
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Share, strings.shareRecording, tint = Cyan, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val displayName = runCatching {
                        context.contentResolver.query(
                            item.uri,
                            arrayOf(OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                    }.getOrNull() ?: item.name
                    saveCopyLauncher.launch(displayName)
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Download, strings.saveCopy, tint = Violet, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SearchStatus(strings: Strings, searching: Boolean, resultCount: Int) {
    val transition = rememberInfiniteTransition(label = "searchPulse")
    val scale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(850), repeatMode = RepeatMode.Reverse),
        label = "searchPulseScale"
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (searching) "🔎🔍" else if (resultCount > 0) "✨🎯" else "😕📭", modifier = Modifier.scale(if (searching) scale else 1f))
        Spacer(Modifier.width(8.dp))
        Text(
            when {
                searching -> strings.searching
                resultCount > 0 -> strings.resultsFound(resultCount)
                else -> strings.noSearchResults
            },
            color = if (resultCount > 0 && !searching) Cyan else Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun PlaybackPanel(
    title: String,
    isPlaying: Boolean,
    position: Int,
    duration: Long,
    strings: Strings,
    onToggle: () -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF17162D))
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isPlaying) "🎶🎵" else "🎧", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(strings.nowPlaying, color = Cyan, fontSize = 11.sp)
                    Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = onToggle) {
                    Text(if (isPlaying) "⏸️" else "▶️", fontSize = 21.sp)
                }
                TextButton(onClick = onClose) { Text("✖️", fontSize = 16.sp) }
            }
            val fraction = if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Cyan,
                trackColor = Violet.copy(alpha = 0.25f)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(position.toLong()), color = Muted, fontSize = 10.sp)
                Text(formatDuration(duration), color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) Color(0xFF542436) else Color(0xFF302148),
            contentColor = if (danger) Color(0xFFFF9DB0) else Cyan
        )
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, maxLines = 1)
    }
}

@Composable
private fun EmptyState(emoji: String, text: String, animated: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "emptyStatePulse")
    val scale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1200), repeatMode = RepeatMode.Reverse),
        label = "emptyStateScale"
    )
    Column(
        Modifier.fillMaxWidth().padding(vertical = 34.dp).animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(targetState = emoji, label = "emptyEmoji") { currentEmoji ->
            Text(currentEmoji, fontSize = 36.sp, modifier = Modifier.scale(if (animated) scale else 1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(text, color = Muted)
    }
}

private data class Strings(val arabic: Boolean) {
    val subtitle get() = if (arabic) "منظّم تسجيلاتك الصوتية" else "Your recordings, organized"
    val language get() = if (arabic) "Switch language" else "تغيير اللغة"
    val moreOptions get() = if (arabic) "خيارات إضافية" else "More options"
    val developerLabel get() = if (arabic) "المطوّر" else "Developer"
    val close get() = if (arabic) "إغلاق" else "Close"
    val shareRecording get() = if (arabic) "مشاركة التسجيل" else "Share recording"
    val saveCopy get() = if (arabic) "حفظ نسخة في الجهاز" else "Save a copy"
    val copySaved get() = if (arabic) "تم حفظ نسخة من التسجيل بنجاح." else "A copy of the recording was saved."
    val copyError get() = if (arabic) "تعذر حفظ نسخة من التسجيل." else "Could not save a copy of the recording."
    val shareError get() = if (arabic) "تعذرت مشاركة التسجيل." else "Could not share the recording."
    val sort get() = if (arabic) "تغيير الترتيب" else "Change sorting"
    val refresh get() = if (arabic) "إعادة الفحص" else "Scan again"
    val header get() = if (arabic) "مكتبة الصوت" else "Audio library"
    val search get() = if (arabic) "ابحث عن تسجيل..." else "Search recordings..."
    val assign get() = if (arabic) "تصنيف" else "Assign"
    val delete get() = if (arabic) "حذف" else "Delete"
    val scanning get() = if (arabic) "OMNEX بيفحص تسجيلاتك... 🔎✨" else "OMNEX is scanning your recordings... 🔎✨"
    val searching get() = if (arabic) "OMNEX بيدوّر على تسجيلاتك... 🕵️‍♂️" else "OMNEX is searching for your recordings... 🕵️‍♂️"
    val nowPlaying get() = if (arabic) "يعمل الآن" else "NOW PLAYING"
    val selectAll get() = if (arabic) "تحديد الكل" else "Select all"
    val deselectAll get() = if (arabic) "إلغاء تحديد الكل" else "Deselect all"
    val sortTitle get() = if (arabic) "ترتيب التسجيلات" else "Sort recordings"
    val reverseOrder get() = if (arabic) "عكس الترتيب" else "Reverse order"
    val permissionNeeded get() = if (arabic) "اسمح بالوصول إلى الصوت لفحص التسجيلات." else "Allow audio access to scan your recordings."
    val noSearchResults get() = if (arabic) "مش لاقيين تسجيلات مطابقة. جرّب كلمة تانية! 😕📭" else "No recordings match. Try another search! 😕📭"
    val empty get() = if (arabic) "مكتبتك فاضية دلوقتي. أضف تسجيلات وارجع لنا! 🎧📭" else "Your library is empty for now. Add recordings and come back! 🎧📭"
    val confirmDeleteTitle get() = if (arabic) "تأكيد الحذف" else "Confirm deletion"
    val deleteSuccess get() = if (arabic) "تم حذف التسجيلات بنجاح!" else "Recordings deleted successfully!"
    val cancel get() = if (arabic) "إلغاء" else "Cancel"
    val newCategory get() = if (arabic) "فئة جديدة" else "New category"
    val categoryName get() = if (arabic) "اسم الفئة" else "Category name"
    val add get() = if (arabic) "إضافة" else "Add"
    val assignCategory get() = if (arabic) "اختر فئة للتسجيلات المحددة" else "Choose a category for selected recordings"
    val addCategoryFirst get() = if (arabic) "أضف فئة مخصصة أولاً." else "Add a custom category first."
    val addCategory get() = if (arabic) "إضافة فئة" else "Add category"
    val play get() = if (arabic) "تشغيل أو إيقاف" else "Play or pause"
    val playbackError get() = if (arabic) "Audio playback could not be started" else "Audio playback could not be started"
    val deleteError get() = if (arabic) "تعذر بدء طلب الحذف من نظام Android." else "Android could not start the deletion request."
    fun summary(count: Int) = if (arabic) "$count تسجيل صوتي على هذا الجهاز" else "$count recordings on this device"
    fun selectedCount(count: Int) = if (arabic) "☑️ محدد: $count" else "☑️ Selected: $count"
    fun resultsFound(count: Int) = if (arabic) "✨🎯 لقينا $count تسجيلات!" else "✨🎯 Found $count recording(s)!"
    fun confirmDelete(count: Int) =
        if (arabic) "متأكد إنك عايز تحذف التسجيلات دي؟ 😢💔\nعدد الملفات: $count" else "Are you sure you want to delete these recordings? 😢💔\nSelected: $count"
    fun sortLabel(field: SortField) = when (field) {
        SortField.SIZE -> if (arabic) "حجم الملف" else "File size"
        SortField.DATE -> if (arabic) "التاريخ" else "Date"
        SortField.NAME -> if (arabic) "الاسم" else "Name"
        SortField.DURATION -> if (arabic) "المدة" else "Duration"
        SortField.TYPE -> if (arabic) "نوع الصوت" else "Audio type"
        SortField.CATEGORY -> if (arabic) "الفئة" else "Category"
    }
    fun category(key: String) = when (key) {
        BuiltInCategory.ALL.key -> if (arabic) "الكل" else "All"
        BuiltInCategory.CALLS.key -> if (arabic) "المكالمات" else "Calls"
        BuiltInCategory.VOICE.key -> if (arabic) "الصوتية" else "Voice"
        BuiltInCategory.WHATSAPP.key -> "WhatsApp"
        BuiltInCategory.SCREEN.key -> if (arabic) "الشاشة" else "Screen"
        BuiltInCategory.OTHER.key -> if (arabic) "أخرى" else "Other"
        else -> key
    }
}

private fun audioComparator(field: SortField, ascending: Boolean): Comparator<AudioItem> {
    val comparator = when (field) {
        SortField.SIZE -> compareBy<AudioItem> { it.size }
        SortField.DATE -> compareBy<AudioItem> { it.added }
        SortField.NAME -> compareBy<AudioItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortField.DURATION -> compareBy<AudioItem> { it.duration }
        SortField.TYPE -> compareBy<AudioItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name.substringAfterLast('.', "") }
        SortField.CATEGORY -> compareBy<AudioItem, String>(String.CASE_INSENSITIVE_ORDER) { it.category }
    }
    return if (ascending) comparator else comparator.reversed()
}

private suspend fun scanAudio(context: Context, prefs: android.content.SharedPreferences): List<AudioItem> =
    withContext(Dispatchers.IO) {
        val assignments = prefs.all.filterKeys { it.startsWith("assignment:") }
            .mapKeys { it.key.removePrefix("assignment:") }
            .mapValues { it.value as? String ?: "" }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.RELATIVE_PATH
        )
        val result = mutableListOf<AudioItem>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val pathColumn = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val name = cursor.getString(nameColumn) ?: ""
                val path = if (pathColumn >= 0) cursor.getString(pathColumn).orEmpty() else ""
                val category = assignments[uri.toString()]?.takeIf { it.isNotBlank() }
                    ?: classifyAudio(name, path)
                result += AudioItem(
                    uri = uri,
                    name = name,
                    size = cursor.getLong(sizeColumn),
                    added = cursor.getLong(addedColumn),
                    duration = cursor.getLong(durationColumn),
                    path = path,
                    category = category
                )
            }
        }
        val canReadVideo = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        if (canReadVideo) {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_ADDED,
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Video.Media.RELATIVE_PATH
                ),
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val pathColumn = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameColumn) ?: ""
                    val path = if (pathColumn >= 0) cursor.getString(pathColumn).orEmpty() else ""
                    if (!isScreenRecording(name, path)) continue
                    val id = cursor.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val category = assignments[uri.toString()]?.takeIf { it.isNotBlank() }
                        ?: BuiltInCategory.SCREEN.key
                    result += AudioItem(
                        uri = uri,
                        name = name,
                        size = cursor.getLong(sizeColumn),
                        added = cursor.getLong(addedColumn),
                        duration = cursor.getLong(durationColumn),
                        path = path,
                        category = category
                    )
                }
            }
        }
        result
    }

private fun classifyAudio(name: String, path: String): String {
    val text = "$name $path".lowercase(Locale.ROOT).replace('\\', '/')
    return when {
        listOf("whatsapp", "whats app", "voice notes/").any(text::contains) -> BuiltInCategory.WHATSAPP.key
        listOf("call recording", "call_record", "callrecord", "recordings/calls", "recordings/call").any(text::contains) ->
            BuiltInCategory.CALLS.key
        isScreenRecording(name, path) -> BuiltInCategory.SCREEN.key
        listOf("voice recorder", "voice_record", "voicerecord", "recordings/voice", "recordings/").any(text::contains) ->
            BuiltInCategory.VOICE.key
        else -> BuiltInCategory.OTHER.key
    }
}

private fun isScreenRecording(name: String, path: String): Boolean {
    val text = "$name $path".lowercase(Locale.ROOT).replace('\\', '/')
    return listOf("screen recording", "screen_record", "screenrecord", "screenshots/").any(text::contains)
}

private fun assignSelected(
    files: List<AudioItem>,
    selected: Set<String>,
    category: String,
    prefs: android.content.SharedPreferences
) {
    val editor = prefs.edit()
    files.filter { it.uri.toString() in selected }.forEach { editor.putString("assignment:${it.uri}", category) }
    editor.apply()
}

private fun audioPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun audioPermission(context: Context): Int =
    ContextCompat.checkSelfPermission(context, audioPermissions().first())

private fun formatDuration(milliseconds: Long): String {
    val seconds = milliseconds / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024f)
    else -> "$bytes B"
}

private fun <T> MutableList<T>.replaceWith(items: List<T>) {
    clear()
    addAll(items)
}

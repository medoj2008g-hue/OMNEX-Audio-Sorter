package com.omnex.audiosorter

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    var newestFirst by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAssignCategory by remember { mutableStateOf(false) }
    var categoryDraft by remember { mutableStateOf("") }
    var playingUri by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayer() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        playingUri = null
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
    ) {
        selected.value = emptySet()
        scope.launch {
            loading = true
            files.replaceWith(scanAudio(context, prefs))
            loading = false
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

    val layoutDirection = if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = Strings(arabic)
    val visibleItems = files
        .filter { activeCategory == BuiltInCategory.ALL.key || it.category == activeCategory }
        .filter { it.name.contains(search, ignoreCase = true) }
        .sortedWith(
            if (newestFirst) compareByDescending<AudioItem> { it.added }
            else compareBy { it.name.lowercase(Locale.ROOT) }
        )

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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).background(Violet.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MusicNote, null, tint = Cyan)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("OMNEX", color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp)
                            Text(strings.subtitle, color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            arabic = !arabic
                            prefs.edit().putBoolean("arabic", arabic).apply()
                        }) {
                            Icon(Icons.Default.Language, strings.language, tint = Cyan)
                        }
                        IconButton(onClick = { newestFirst = !newestFirst }) {
                            Icon(Icons.Default.Sort, strings.sort, tint = Violet)
                        }
                        IconButton(onClick = { requestScan() }) {
                            Icon(Icons.Default.Refresh, strings.refresh, tint = Cyan)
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
                                Spacer(Modifier.height(8.dp))
                                Text(it, color = Color(0xFFFF9DB0), fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text(strings.search, color = Muted) },
                                leadingIcon = { Icon(Icons.Default.Search, null, tint = Cyan) },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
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
                                        text = strings.assign,
                                        icon = Icons.Default.Check,
                                        modifier = Modifier.weight(1f),
                                        onClick = { showAssignCategory = true }
                                    )
                                    ActionButton(
                                        text = strings.delete,
                                        icon = Icons.Default.Delete,
                                        modifier = Modifier.weight(1f),
                                        danger = true,
                                        onClick = { showDeleteConfirmation = true }
                                    )
                                }
                            }
                        }
                        if (loading) {
                            item { EmptyState("⏳", strings.scanning) }
                        } else if (permissionDenied) {
                            item { EmptyState("🔒", strings.permissionNeeded) }
                        } else if (visibleItems.isEmpty()) {
                            item {
                                EmptyState(
                                    "🎧",
                                    if (search.isNotBlank()) strings.noSearchResults else strings.empty
                                )
                            }
                        } else {
                            items(visibleItems, key = { it.uri.toString() }) { item ->
                                AudioRow(
                                    item = item,
                                    strings = strings,
                                    selected = item.uri.toString() in selected.value,
                                    playing = item.uri.toString() == playingUri,
                                    onSelect = {
                                        val id = item.uri.toString()
                                        selected.value = if (id in selected.value) selected.value - id else selected.value + id
                                    },
                                    onPlay = {
                                        if (playingUri == item.uri.toString()) {
                                            if (player?.isPlaying == true) {
                                                player?.pause()
                                                playingUri = null
                                            } else {
                                                player?.start()
                                                playingUri = item.uri.toString()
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
                                            }.onFailure {
                                                stopPlayer()
                                                notice = strings.playbackError
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(strings.confirmDeleteTitle) },
            text = { Text(strings.confirmDelete(selected.value.size)) },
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
                            selected.value = emptySet()
                        }
                    }
                }) { Text(strings.continueDelete, color = Color(0xFFFF718D)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text(strings.cancel) }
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
    onSelect: () -> Unit,
    onPlay: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = selected, onCheckedChange = { onSelect() })
            IconButton(onClick = onPlay) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = strings.play,
                    tint = if (playing) Cyan else Violet
                )
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(
                    "${strings.category(item.category)}  •  ${formatDuration(item.duration)}  •  ${formatSize(item.size)}",
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
private fun EmptyState(emoji: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Muted)
    }
}

private data class Strings(val arabic: Boolean) {
    val subtitle get() = if (arabic) "منظّم تسجيلاتك الصوتية" else "Your recordings, organized"
    val language get() = if (arabic) "Switch language" else "تغيير اللغة"
    val sort get() = if (arabic) "تغيير الترتيب" else "Change sorting"
    val refresh get() = if (arabic) "إعادة الفحص" else "Scan again"
    val header get() = if (arabic) "مكتبة الصوت" else "Audio library"
    val search get() = if (arabic) "ابحث عن تسجيل..." else "Search recordings..."
    val assign get() = if (arabic) "تصنيف" else "Assign"
    val delete get() = if (arabic) "حذف" else "Delete"
    val scanning get() = if (arabic) "جارٍ فحص التسجيلات..." else "Scanning recordings..."
    val permissionNeeded get() = if (arabic) "اسمح بالوصول إلى الصوت لفحص التسجيلات." else "Allow audio access to scan your recordings."
    val noSearchResults get() = if (arabic) "لا توجد نتائج لهذا البحث." else "No recordings match your search."
    val empty get() = if (arabic) "لم يتم العثور على تسجيلات صوتية." else "No audio recordings found."
    val confirmDeleteTitle get() = if (arabic) "تأكيد الحذف" else "Confirm deletion"
    val continueDelete get() = if (arabic) "متابعة" else "Continue"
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
    fun confirmDelete(count: Int) =
        if (arabic) "سيتم طلب موافقتك مرة أخرى من نظام Android لحذف $count ملف(ات)." else "Android will ask you to approve deleting $count file(s) in a system dialog."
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

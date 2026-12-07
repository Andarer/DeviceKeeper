package com.andarer.devicekeeper

import android.os.Bundle
import android.net.Uri
import android.content.Intent
import android.widget.Toast
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.andarer.devicekeeper.data.BackupManager
import com.andarer.devicekeeper.data.PhotoStorage
import com.andarer.devicekeeper.data.resolveManagedMediaFile
import com.andarer.devicekeeper.data.local.AttachmentEntity
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.data.local.IssueEntity
import com.andarer.devicekeeper.data.local.RepairEntity
import com.andarer.devicekeeper.presentation.devices.DevicesViewModel
import com.andarer.devicekeeper.ui.theme.DeviceKeeperTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var restoreChecked by remember { mutableStateOf(false) }
            var restoreError by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                val result = withContext(Dispatchers.IO) {
                    BackupManager.applyPendingRestore(this@MainActivity)
                }
                restoreError = result.exceptionOrNull()?.localizedMessage
                    ?: if (result.isFailure) "Неизвестная ошибка восстановления" else null
                restoreChecked = true
            }
            DeviceKeeperTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        !restoreChecked -> RestoreCheckingScreen()
                        restoreError != null -> RestoreRecoveryBlockedScreen(
                            message = restoreError ?: "Неизвестная ошибка восстановления",
                            onRetry = { recreate() }
                        )
                        else -> DeviceKeeperApp()
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoreCheckingScreen() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Проверяем состояние резервного восстановления…")
    }
}

@Composable
private fun RestoreRecoveryBlockedScreen(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Info, contentDescription = null,
            tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text("Восстановление не завершено", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Text(
            "Приложение временно заблокировало доступ к базе, чтобы не повредить данные. " +
                "Не очищай данные приложения и не удаляй его до завершения восстановления.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRetry) { Text("Повторить проверку") }
    }
}

private data class AppDestination(val title: String, val icon: ImageVector)

private val destinations = listOf(
    AppDestination("Главная", Icons.Filled.Home),
    AppDestination("Устройства", Icons.Filled.Phone),
    AppDestination("Ремонты", Icons.Filled.Build),
    AppDestination("Корзина", Icons.Filled.ShoppingCart),
    AppDestination("О приложении", Icons.Filled.Info)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceKeeperApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher),
                        contentDescription = "DeviceKeeper",
                        modifier = Modifier.padding(start = 8.dp).size(36.dp)
                    )
                },
                title = {
                    Column {
                        Text("DeviceKeeper", fontWeight = FontWeight.Bold)
                        Text("Техника под контролем", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, destination ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(destination.icon, contentDescription = destination.title) },
                        label = { Text(destination.title) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> DashboardScreen(Modifier.padding(padding))
            1 -> DevicesScreen(Modifier.padding(padding))
            2 -> RepairsScreen(Modifier.padding(padding))
            3 -> PlaceholderScreen("Корзина", "Здесь соберём запчасти и покупки у разных продавцов.",
                Icons.Filled.ShoppingCart, Modifier.padding(padding))
            4 -> AboutScreen(Modifier.padding(padding))
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier) {
    val vm: DevicesViewModel = viewModel()
    val count by vm.deviceCount.collectAsState()
    val issueCount by vm.openIssueCount.collectAsState()
    val repairCount by vm.repairCount.collectAsState()
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Добро пожаловать!", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text("Управляй устройствами, ремонтами и закупками в одном месте.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Устройства", count.toString(), Icons.Filled.Phone, Modifier.weight(1f))
            SummaryCard("Открытые проблемы", issueCount.toString(), Icons.Filled.Build, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Записи о ремонте", repairCount.toString(), Icons.Filled.Build, Modifier.weight(1f))
            SummaryCard("Корзина", "—", Icons.Filled.ShoppingCart, Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(18.dp)) {
                Text("С чего начнём?", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Добавь первое устройство. Затем укажи его неисправности и необходимые запчасти.")
            }
        }
        Text("DeviceKeeper 0.3.6 · Автор: Andarer",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SummaryCard(title: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DevicesScreen(modifier: Modifier = Modifier) {
    val vm: DevicesViewModel = viewModel()
    val devices by vm.devices.collectAsState()
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DeviceEntity?>(null) }
    var pendingArchive by remember { mutableStateOf<DeviceEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var categoryFilter by remember { mutableStateOf("Все категории") }
    var statusFilter by remember { mutableStateOf("Все состояния") }
    val categoryOptions = listOf("Все категории") + devices.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    val statusOptions = listOf("Все состояния") + devices.map { it.status }.filter { it.isNotBlank() }.distinct().sorted()
    val visibleDevices = devices.filter { device ->
        (categoryFilter == "Все категории" || device.category == categoryFilter) &&
            (statusFilter == "Все состояния" || device.status == statusFilter)
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Добавить устройство")
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp, vertical = 12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; vm.setQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Поиск устройств") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (showArchived) "Архив: ${visibleDevices.size}" else "Устройств: ${visibleDevices.size}",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text("Архив", style = MaterialTheme.typography.labelMedium)
                Switch(checked = showArchived, onCheckedChange = {
                    showArchived = it
                    vm.showArchived(it)
                })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    ChoiceSelector("Категория", categoryFilter, categoryOptions) { categoryFilter = it }
                }
                Box(Modifier.weight(1f)) {
                    ChoiceSelector("Состояние", statusFilter, statusOptions) { statusFilter = it }
                }
            }
            if (categoryFilter != "Все категории" || statusFilter != "Все состояния") {
                TextButton(onClick = { categoryFilter = "Все категории"; statusFilter = "Все состояния" }) {
                    Text("Сбросить фильтры")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (visibleDevices.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Phone, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            devices.isNotEmpty() -> "По выбранным фильтрам ничего не найдено"
                            showArchived && query.isBlank() -> "Архив пуст"
                            !showArchived && query.isBlank() -> "Пока нет устройств"
                            else -> "Ничего не найдено"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        when {
                            devices.isNotEmpty() -> "Измени или сбрось фильтры."
                            query.isBlank() -> "Нажми +, чтобы добавить первое устройство."
                            else -> "Попробуй изменить поисковый запрос."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visibleDevices, key = { it.id }) { device ->
                        DeviceCard(device,
                            onEdit = { editing = device; showEditor = true },
                            onArchive = { pendingArchive = device },
                            onRestore = { vm.restore(device) })
                    }
                }
            }
        }
    }
    if (pendingArchive != null) {
        AlertDialog(
            onDismissRequest = { pendingArchive = null },
            title = { Text("Переместить в архив?") },
            text = { Text("Устройство «${pendingArchive?.name}» будет скрыто из основного списка. Его можно будет восстановить из архива.") },
            confirmButton = {
                Button(onClick = {
                    pendingArchive?.let(vm::archive)
                    pendingArchive = null
                }) { Text("В архив") }
            },
            dismissButton = { TextButton(onClick = { pendingArchive = null }) { Text("Отмена") } }
        )
    }
    if (showEditor) {
        DeviceEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { vm.save(it); showEditor = false; editing = null }
        )
    }
}

private val deviceCategories = listOf(
    "Смартфон", "Планшет", "Ноутбук", "Компьютер", "Телевизор",
    "Бытовая техника", "Автомобиль", "Генератор", "Другое"
)

private val deviceStatuses = listOf(
    "Активно", "Требует ремонта", "В ремонте", "Выведено из эксплуатации"
)

@Composable
private fun ChoiceSelector(
    label: String,
    value: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(value, maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.distinct().forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = { onSelected(option); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: DeviceEntity, onEdit: () -> Unit, onArchive: () -> Unit, onRestore: () -> Unit) {
    val context = LocalContext.current
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(device.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(listOf(device.manufacturer, device.model).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Изменить") }
                if (device.isArchived) {
                    TextButton(onClick = onRestore) { Text("Восстановить") }
                } else {
                    IconButton(onClick = onArchive) { Icon(Icons.Filled.Delete, contentDescription = "В архив") }
                }
            }
            if (device.photoUri.isNotBlank()) {
                AsyncImage(model = PhotoStorage.resolve(context, device.photoUri), contentDescription = "Фото ${device.name}",
                    modifier = Modifier.fillMaxWidth().height(170.dp))
            }
            Text("${device.category} · ${device.status}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
            if (device.serialNumber.isNotBlank()) Text("Серийный номер: ${device.serialNumber}",
                style = MaterialTheme.typography.bodySmall)
            if (device.notes.isNotBlank()) Text(device.notes, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DeviceEditorDialog(
    initial: DeviceEntity?,
    onDismiss: () -> Unit,
    onSave: (DeviceEntity) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Другое") }
    var manufacturer by remember(initial) { mutableStateOf(initial?.manufacturer.orEmpty()) }
    var model by remember(initial) { mutableStateOf(initial?.model.orEmpty()) }
    var serial by remember(initial) { mutableStateOf(initial?.serialNumber.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial?.status ?: "Активно") }
    var photoUri by remember(initial) { mutableStateOf(initial?.photoUri.orEmpty()) }
    var stagedPhotoUri by remember(initial) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoError by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val imported = PhotoStorage.import(context, uri)
                stagedPhotoUri?.let { staged -> scope.launch { PhotoStorage.delete(context, staged) } }
                stagedPhotoUri = imported
                photoUri = imported
                photoError = null
            } catch (error: Exception) {
                photoError = error.localizedMessage ?: "Не удалось сохранить фотографию"
            }
        }
    }
    AlertDialog(
        onDismissRequest = {
            stagedPhotoUri?.let { staged -> if (staged != initial?.photoUri) scope.launch { PhotoStorage.delete(context, staged) } }
            onDismiss()
        },
        title = { Text(if (initial == null) "Новое устройство" else "Изменить устройство") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название *") }, singleLine = true)
                ChoiceSelector("Категория", category, deviceCategories.filter { it != category } + category) { category = it }
                OutlinedTextField(manufacturer, { manufacturer = it }, label = { Text("Производитель") }, singleLine = true)
                OutlinedTextField(model, { model = it }, label = { Text("Модель") }, singleLine = true)
                OutlinedTextField(serial, { serial = it }, label = { Text("Серийный номер") }, singleLine = true)
                ChoiceSelector("Состояние", status, deviceStatuses.filter { it != status } + status) { status = it }
                OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }) {
                    Text(if (photoUri.isBlank()) "Добавить фотографию" else "Изменить фотографию")
                }
                if (photoUri.isNotBlank()) {
                    AsyncImage(model = PhotoStorage.resolve(context, photoUri), contentDescription = "Фото устройства",
                        modifier = Modifier.fillMaxWidth().height(150.dp))
                    TextButton(onClick = { photoUri = "" }) { Text("Убрать фотографию") }
                }
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(notes, { notes = it }, label = { Text("Заметки") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = {
                stagedPhotoUri?.takeIf { it != photoUri }?.let { staged ->
                    scope.launch { PhotoStorage.delete(context, staged) }
                }
                onSave(DeviceEntity(
                    id = initial?.id ?: 0,
                    name = name.trim(),
                    category = category.trim().ifBlank { "Другое" },
                    manufacturer = manufacturer.trim(),
                    model = model.trim(),
                    serialNumber = serial.trim(),
                    notes = notes.trim(),
                    status = status.trim().ifBlank { "Активно" },
                    photoUri = photoUri,
                    isArchived = initial?.isArchived ?: false,
                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                ))
            }, enabled = name.isNotBlank()) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = {
            stagedPhotoUri?.let { staged -> if (staged != initial?.photoUri) scope.launch { PhotoStorage.delete(context, staged) } }
            onDismiss()
        }) { Text("Отмена") } }
    )
}


@Composable
private fun RepairsScreen(modifier: Modifier = Modifier) {
    val vm: DevicesViewModel = viewModel()
    val allDevices by vm.allDevices.collectAsState()
    val issues by vm.issues.collectAsState()
    val repairs by vm.repairs.collectAsState()
    val attachments by vm.attachments.collectAsState()
    val context = LocalContext.current
    var pendingAttachmentOwner by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val owner = pendingAttachmentOwner
        if (owner != null) {
            uris.forEach { uri -> vm.addAttachment(context, uri, owner.first, owner.second) }
        }
        pendingAttachmentOwner = null
    }
    var showIssueEditor by remember { mutableStateOf(false) }
    var showRepairEditor by remember { mutableStateOf(false) }
    var editingRepair by remember { mutableStateOf<RepairEntity?>(null) }
    var editingIssue by remember { mutableStateOf<IssueEntity?>(null) }
    var issueFilter by remember { mutableStateOf("Все") }
    val deviceNames = allDevices.associate { it.id to it.name }
    val filteredIssues = issues.filter { issueFilter == "Все" || it.status == issueFilter }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FloatingActionButton(onClick = { editingRepair = null; showRepairEditor = true }) {
                    Icon(Icons.Filled.Build, contentDescription = "Добавить ремонт")
                }
                FloatingActionButton(onClick = { editingIssue = null; showIssueEditor = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Добавить неисправность")
                }
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 12.dp)) {
                    Text("Неисправности", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Зафиксируй проблему, её приоритет и ход диагностики.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceSelector("Фильтр по статусу", issueFilter,
                        listOf("Все", "Новая", "Диагностируется", "Ожидает детали", "В работе", "Решена", "Закрыта")
                    ) { issueFilter = it }
                }
            }
            if (filteredIssues.isEmpty()) {
                item {
                    Text(if (issues.isEmpty()) "Пока нет неисправностей. Нажми +, чтобы добавить первую."
                        else "По выбранному статусу проблем нет.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(filteredIssues, key = { "issue-${it.id}" }) { issue ->
                    IssueCard(
                        issue = issue,
                        deviceName = deviceNames[issue.deviceId] ?: "Устройство #${issue.deviceId}",
                        onEdit = { editingIssue = issue; showIssueEditor = true },
                        onStatus = { vm.setIssueStatus(issue.id, it) },
                        attachments = attachments.filter { it.ownerType == "issue" && it.ownerId == issue.id },
                        onAddAttachments = { pendingAttachmentOwner = ("issue" to issue.id); attachmentPicker.launch(arrayOf("*/*")) },
                        onDeleteAttachment = vm::deleteAttachment
                    )
                }
            }
            item {
                Text("История ремонтов", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                Text("Записи о выполненных работах и затратах.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (repairs.isEmpty()) {
                item {
                    Text("Ремонтные работы пока не зарегистрированы.",
                        modifier = Modifier.padding(vertical = 18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(repairs, key = { "repair-${it.id}" }) { repair ->
                    RepairCard(
                        repair = repair,
                        deviceName = deviceNames[repair.deviceId] ?: "Устройство #${repair.deviceId}",
                        onEdit = { editingRepair = repair; showRepairEditor = true },
                        attachments = attachments.filter { it.ownerType == "repair" && it.ownerId == repair.id },
                        onAddAttachments = { pendingAttachmentOwner = ("repair" to repair.id); attachmentPicker.launch(arrayOf("*/*")) },
                        onDeleteAttachment = vm::deleteAttachment
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (showIssueEditor) {
        IssueEditorDialog(
            initial = editingIssue,
            devices = allDevices,
            onDismiss = { showIssueEditor = false; editingIssue = null },
            onSave = { vm.saveIssue(it); showIssueEditor = false; editingIssue = null }
        )
    }
    if (showRepairEditor) {
        RepairEditorDialog(
            initial = editingRepair,
            devices = allDevices,
            issues = issues,
            onDismiss = { showRepairEditor = false; editingRepair = null },
            onSave = { vm.saveRepair(it); showRepairEditor = false; editingRepair = null }
        )
    }
}

@Composable
private fun IssueCard(
    issue: IssueEntity,
    deviceName: String,
    onEdit: () -> Unit,
    onStatus: (String) -> Unit,
    attachments: List<AttachmentEntity>,
    onAddAttachments: () -> Unit,
    onDeleteAttachment: (Long) -> Unit
) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(issue.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(deviceName, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onEdit) { Text("Изменить") }
            }
            Text("Статус: ${issue.status} · Приоритет: ${issue.priority}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            if (issue.description.isNotBlank()) Text(issue.description)
            if (issue.diagnosis.isNotBlank()) Text("Диагностика: ${issue.diagnosis}")
            AttachmentList(attachments, onAddAttachments, onDeleteAttachment)
            if (issue.status != "Решена" && issue.status != "Закрыта") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onStatus("В работе") }) { Text("В работу") }
                    TextButton(onClick = { onStatus("Решена") }) { Text("Решена") }
                }
            }
        }
    }
}

@Composable
private fun RepairCard(
    repair: RepairEntity,
    deviceName: String,
    onEdit: () -> Unit,
    attachments: List<AttachmentEntity>,
    onAddAttachments: () -> Unit,
    onDeleteAttachment: (Long) -> Unit
) {
    val total = repair.laborCostMinor + repair.partsCostMinor
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(repair.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onEdit) { Text("Изменить") }
            }
            Text(deviceName, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (repair.diagnosis.isNotBlank()) Text("Причина: ${repair.diagnosis}")
            if (repair.workDescription.isNotBlank()) Text("Работы: ${repair.workDescription}")
            if (repair.partsDescription.isNotBlank()) Text("Детали: ${repair.partsDescription}")
            Text("Работа: ${formatMoney(repair.laborCostMinor)} ${repair.currencyCode} · Детали: ${formatMoney(repair.partsCostMinor)} ${repair.currencyCode}",
                style = MaterialTheme.typography.bodySmall)
            Text("Итого: ${formatMoney(total)} ${repair.currencyCode}",
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            AttachmentList(attachments, onAddAttachments, onDeleteAttachment)
        }
    }
}

@Composable
private fun AttachmentList(
    attachments: List<AttachmentEntity>,
    onAdd: () -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Вложения: ${attachments.size}", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onAdd) { Text("Добавить файл") }
        }
        attachments.forEach { attachment ->
            Row(Modifier.fillMaxWidth().clickable {
                val file = resolveManagedMediaFile(context.filesDir, attachment.fileUri)
                if (file == null || !file.isFile) {
                    Toast.makeText(context, "Файл не найден", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        val contentUri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(contentUri, attachment.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Открыть файл"))
                    } catch (error: Exception) {
                        Toast.makeText(context, "Не удалось открыть файл: ${error.localizedMessage ?: "нет подходящего приложения"}", Toast.LENGTH_LONG).show()
                    }
                }
            }, verticalAlignment = Alignment.CenterVertically) {
                if (attachment.mimeType.startsWith("image/")) {
                    AsyncImage(
                        model = PhotoStorage.resolve(context, attachment.fileUri),
                        contentDescription = attachment.fileName,
                        modifier = Modifier.size(64.dp)
                    )
                } else {
                    Icon(Icons.Filled.Info, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                }
                Text(
                    attachment.fileName.ifBlank { "Вложение" },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
                IconButton(onClick = { onDelete(attachment.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Удалить вложение")
                }
            }
        }
    }
}

private fun parseMoneyMinor(value: String): Long? = runCatching {
    BigDecimal(value.trim().replace(',', '.')).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
}.getOrNull()?.takeIf { it >= 0L }

private fun formatMoney(minor: Long): String =
    BigDecimal.valueOf(minor, 2).setScale(2, RoundingMode.HALF_UP).toPlainString()

private fun formatMoney(minor: BigDecimal): String =
    minor.movePointLeft(2).setScale(2, RoundingMode.HALF_UP).toPlainString()

@Composable
private fun DevicePicker(devices: List<DeviceEntity>, selectedId: Long?, onSelected: (Long) -> Unit) {
    val selected = devices.firstOrNull { it.id == selectedId }
    ChoiceSelector(
        "Устройство",
        selected?.let { "${it.name} (#${it.id})" } ?: "Выбрать устройство",
        devices.map { "${it.name} (#${it.id})" }
    ) { label ->
        devices.firstOrNull { "${it.name} (#${it.id})" == label }?.let { onSelected(it.id) }
    }
}

@Composable
private fun IssueEditorDialog(
    initial: IssueEntity?,
    devices: List<DeviceEntity>,
    onDismiss: () -> Unit,
    onSave: (IssueEntity) -> Unit
) {
    var deviceId by remember(initial) { mutableStateOf(initial?.deviceId ?: devices.firstOrNull()?.id) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var diagnosis by remember(initial) { mutableStateOf(initial?.diagnosis.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial?.status ?: "Новая") }
    var priority by remember(initial) { mutableStateOf(initial?.priority ?: "Обычный") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая неисправность" else "Изменить неисправность") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (devices.isEmpty()) Text("Сначала добавь устройство в каталог.")
                else DevicePicker(devices, deviceId) { deviceId = it }
                OutlinedTextField(title, { title = it }, label = { Text("Краткое название *") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Симптомы и описание") }, minLines = 2)
                OutlinedTextField(diagnosis, { diagnosis = it }, label = { Text("Диагностика") }, minLines = 2)
                ChoiceSelector("Статус", status,
                    listOf("Новая", "Диагностируется", "Ожидает детали", "В работе", "Решена", "Закрыта")) { status = it }
                ChoiceSelector("Приоритет", priority,
                    listOf("Низкий", "Обычный", "Высокий", "Критический")) { priority = it }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && deviceId != null,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(IssueEntity(
                        id = initial?.id ?: 0,
                        deviceId = deviceId!!,
                        title = title.trim(),
                        description = description.trim(),
                        diagnosis = diagnosis.trim(),
                        status = status,
                        priority = priority,
                        reportedAt = initial?.reportedAt ?: now,
                        resolvedAt = if (status == "Решена" || status == "Закрыта") initial?.resolvedAt ?: now else null,
                        createdAt = initial?.createdAt ?: now
                    ))
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun RepairEditorDialog(
    initial: RepairEntity?,
    devices: List<DeviceEntity>,
    issues: List<IssueEntity>,
    onDismiss: () -> Unit,
    onSave: (RepairEntity) -> Unit
) {
    var deviceId by remember(initial) { mutableStateOf(initial?.deviceId ?: devices.firstOrNull()?.id) }
    var issueId by remember(initial) { mutableStateOf(initial?.issueId) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var diagnosis by remember(initial) { mutableStateOf(initial?.diagnosis.orEmpty()) }
    var work by remember(initial) { mutableStateOf(initial?.workDescription.orEmpty()) }
    var parts by remember(initial) { mutableStateOf(initial?.partsDescription.orEmpty()) }
    var labor by remember(initial) { mutableStateOf(initial?.laborCostMinor?.let { "%.2f".format(java.util.Locale.US, it / 100.0) } ?: "0") }
    var partsCost by remember(initial) { mutableStateOf(initial?.partsCostMinor?.let { "%.2f".format(java.util.Locale.US, it / 100.0) } ?: "0") }
    val deviceIssues = issues.filter { it.deviceId == deviceId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая запись о ремонте" else "Изменить запись о ремонте") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (devices.isEmpty()) Text("Сначала добавь активное устройство в каталог.")
                else DevicePicker(devices, deviceId) { deviceId = it; issueId = null }
                if (deviceIssues.isNotEmpty()) {
                    ChoiceSelector("Связанная неисправность",
                        deviceIssues.firstOrNull { it.id == issueId }?.let { it.title + " (#" + it.id + ")" } ?: "Без привязки",
                        listOf("Без привязки") + deviceIssues.map { it.title + " (#" + it.id + ")" }
                    ) { selected ->
                        issueId = if (selected == "Без привязки") null
                        else deviceIssues.firstOrNull { selected == it.title + " (#" + it.id + ")" }?.id
                    }
                } else {
                    Text("Для этого устройства нет зарегистрированных неисправностей.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(title, { title = it }, label = { Text("Название ремонта *") }, singleLine = true)
                OutlinedTextField(diagnosis, { diagnosis = it }, label = { Text("Причина / диагноз") }, minLines = 2)
                OutlinedTextField(work, { work = it }, label = { Text("Выполненные работы") }, minLines = 2)
                OutlinedTextField(parts, { parts = it }, label = { Text("Использованные детали") }, minLines = 2)
                OutlinedTextField(labor, { labor = it }, label = { Text("Стоимость работ, грн") }, singleLine = true)
                OutlinedTextField(partsCost, { partsCost = it }, label = { Text("Стоимость деталей, грн") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && deviceId != null &&
                    parseMoneyMinor(labor) != null && parseMoneyMinor(partsCost) != null,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(RepairEntity(
                        id = initial?.id ?: 0,
                        deviceId = deviceId!!,
                        issueId = issueId?.takeIf { selectedId ->
                            deviceIssues.any { it.id == selectedId }
                        },
                        title = title.trim(),
                        diagnosis = diagnosis.trim(),
                        workDescription = work.trim(),
                        partsDescription = parts.trim(),
                        laborCostMinor = parseMoneyMinor(labor) ?: 0L,
                        partsCostMinor = parseMoneyMinor(partsCost) ?: 0L,
                        currencyCode = initial?.currencyCode ?: "UAH",
                        performedAt = initial?.performedAt ?: now,
                        warrantyUntil = initial?.warrantyUntil,
                        createdAt = initial?.createdAt ?: now
                    ))
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PlaceholderScreen(title: String, description: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Text("Раздел будет реализован в следующих версиях.", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AboutScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupInProgress by remember { mutableStateOf(false) }
    var restoreInProgress by remember { mutableStateOf(false) }
    var restoreReady by remember { mutableStateOf(false) }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreReady = false
            scope.launch {
                restoreInProgress = true
                val result = BackupManager.stageRestore(context, uri)
                restoreInProgress = false
                result.onSuccess { count ->
                    restoreReady = true
                    Toast.makeText(context, "Архив проверен · файлов: $count", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    Toast.makeText(context, "Ошибка проверки архива: ${error.localizedMessage ?: "неизвестная ошибка"}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupInProgress = true
                val result = BackupManager.export(context, uri)
                backupInProgress = false
                result.onSuccess { count ->
                    Toast.makeText(context, "Резервная копия создана · файлов: $count", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    Toast.makeText(context, "Ошибка резервного копирования: ${error.localizedMessage ?: "неизвестная ошибка"}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("О приложении", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("DeviceKeeper", style = MaterialTheme.typography.titleLarge)
        Text("Личный менеджер устройств, ремонтов, запчастей и закупок.")
        Text("Резервное копирование", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Экспортирует локальную базу данных и все фотографии/вложения в ZIP-архив. Архив не зашифрован: храните его в защищённом месте и не отправляйте посторонним.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(java.util.Date())
                backupLauncher.launch("DeviceKeeper_backup_$stamp.zip")
            },
            enabled = !backupInProgress,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (backupInProgress) "Создание копии…" else "Создать резервную копию")
        }
        OutlinedButton(
            onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            enabled = !backupInProgress && !restoreInProgress,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (restoreInProgress) "Проверка архива…" else "Восстановить из ZIP")
        }
        Text("Перед восстановлением приложение проверит архив, контрольные суммы и базу данных. Текущие данные будут заменены после перезапуска.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (restoreReady) {
            AlertDialog(
                onDismissRequest = { restoreReady = false },
                title = { Text("Архив готов к восстановлению") },
                text = { Text("Проверка завершена. Для безопасной замены базы и вложений приложение необходимо закрыть и открыть снова. Текущие данные будут заменены содержимым архива.") },
                confirmButton = {
                    Button(onClick = {
                        val queued = BackupManager.commitStagedRestore(context)
                        queued.onSuccess {
                            restoreReady = false
                            Toast.makeText(context, "Архив поставлен в очередь. Открой DeviceKeeper снова для завершения восстановления", Toast.LENGTH_LONG).show()
                            (context as? ComponentActivity)?.finishAffinity()
                            android.os.Process.killProcess(android.os.Process.myPid())
                        }.onFailure { error ->
                            Toast.makeText(context, "Не удалось подготовить восстановление: ${error.localizedMessage ?: "ошибка"}", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("Закрыть приложение") }
                },
                dismissButton = { TextButton(onClick = { restoreReady = false }) { Text("Позже") } }
            )
        }
        Text("Автор и владелец проекта", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Andarer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Copyright © 2026 Andarer")
        Text("Исходный код и документация: github.com/Andarer/DeviceKeeper",
            style = MaterialTheme.typography.bodySmall)
        Text("Версия 0.3.6", style = MaterialTheme.typography.labelMedium)
    }
}

package com.andarer.devicekeeper

import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import kotlinx.coroutines.launch
import com.andarer.devicekeeper.data.PhotoStorage
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.presentation.devices.DevicesViewModel
import com.andarer.devicekeeper.ui.theme.DeviceKeeperTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DeviceKeeperTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DeviceKeeperApp()
                }
            }
        }
    }
}

private data class AppDestination(val title: String, val icon: ImageVector)

private val destinations = listOf(
    AppDestination("Главная", Icons.Filled.Home),
    AppDestination("Устройства", Icons.Filled.PhoneAndroid),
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
            2 -> PlaceholderScreen("Ремонты", "Здесь будут неисправности, диагностика и история работ.",
                Icons.Filled.Build, Modifier.padding(padding))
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
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Добро пожаловать!", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text("Управляй устройствами, ремонтами и закупками в одном месте.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Устройства", count.toString(), Icons.Filled.PhoneAndroid, Modifier.weight(1f))
            SummaryCard("Ремонты", "0", Icons.Filled.Build, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Запчасти", "0", Icons.Filled.Build, Modifier.weight(1f))
            SummaryCard("В корзине", "0", Icons.Filled.ShoppingCart, Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(18.dp)) {
                Text("С чего начнём?", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Добавь первое устройство. Затем укажи его неисправности и необходимые запчасти.")
            }
        }
        Text("DeviceKeeper 0.3.0 · Автор: Andarer",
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
                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(if (devices.isNotEmpty()) "По выбранным фильтрам ничего не найдено" else if (showArchived) "Архив пуст" else if (query.isBlank()) "Пока нет устройств" else "Ничего не найдено",
                        style = MaterialTheme.typography.titleLarge)
                    Text(if (query.isBlank()) "Нажми +, чтобы добавить первое устройство."
                        else "Попробуй изменить поисковый запрос.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                AsyncImage(model = PhotoStorage.resolve(device.photoUri), contentDescription = "Фото ${device.name}",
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoError by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                photoUri = PhotoStorage.import(context, uri)
                photoError = null
            } catch (error: Exception) {
                photoError = error.localizedMessage ?: "Не удалось сохранить фотографию"
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                    AsyncImage(model = PhotoStorage.resolve(photoUri), contentDescription = "Фото устройства",
                        modifier = Modifier.fillMaxWidth().height(150.dp))
                    TextButton(onClick = { photoUri = "" }) { Text("Убрать фотографию") }
                }
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(notes, { notes = it }, label = { Text("Заметки") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (initial?.photoUri.orEmpty().isNotBlank() && initial?.photoUri != photoUri) {
                    PhotoStorage.delete(initial?.photoUri.orEmpty())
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
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("О приложении", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("DeviceKeeper", style = MaterialTheme.typography.titleLarge)
        Text("Личный менеджер устройств, ремонтов, запчастей и закупок.")
        Text("Автор и владелец проекта", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Andarer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Copyright © 2026 Andarer")
        Text("Исходный код и документация: github.com/Andarer/DeviceKeeper",
            style = MaterialTheme.typography.bodySmall)
        Text("Версия 0.3.0", style = MaterialTheme.typography.labelMedium)
    }
}

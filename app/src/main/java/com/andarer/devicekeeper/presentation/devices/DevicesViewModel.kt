package com.andarer.devicekeeper.presentation.devices

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andarer.devicekeeper.data.DeviceRepository
import com.andarer.devicekeeper.data.PhotoStorage
import com.andarer.devicekeeper.data.local.AttachmentEntity
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.data.local.DeviceKeeperDatabase
import com.andarer.devicekeeper.data.local.IssueEntity
import com.andarer.devicekeeper.data.local.RepairEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DevicesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository(
        DeviceKeeperDatabase.getInstance(application).deviceDao()
    )
    private val query = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)

    val devices = showArchived.flatMapLatest { archived ->
        query.flatMapLatest { text ->
            if (archived) {
                if (text.isBlank()) repository.observeArchived()
                else repository.searchArchived(text.trim())
            } else {
                if (text.isBlank()) repository.observeDevices()
                else repository.searchDevices(text.trim())
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allDevices = repository.observeAllDevicesIncludingArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attachments = repository.observeAllAttachments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deviceCount = repository.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val issues = repository.observeIssues()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val openIssueCount = repository.observeOpenIssueCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val repairs = repository.observeRepairs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val repairCount = repository.observeRepairCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setQuery(value: String) { query.value = value }
    fun showArchived(value: Boolean) { showArchived.value = value }

    fun save(device: DeviceEntity) {
        viewModelScope.launch {
            val previousPhoto = if (device.id == 0L) null else repository.getDevice(device.id)?.photoUri
            repository.save(device)
            if (!previousPhoto.isNullOrBlank() && previousPhoto != device.photoUri) {
                PhotoStorage.delete(getApplication<Application>(), previousPhoto)
            }
        }
    }
    fun saveIssue(issue: IssueEntity) {
        viewModelScope.launch { repository.saveIssue(issue) }
    }
    fun setIssueStatus(issueId: Long, status: String) {
        viewModelScope.launch { repository.setIssueStatus(issueId, status) }
    }
    fun saveRepair(repair: RepairEntity) {
        viewModelScope.launch { repository.saveRepair(repair) }
    }
    fun addAttachment(context: Context, uri: Uri, ownerType: String, ownerId: Long) {
        viewModelScope.launch {
            var importedPath: String? = null
            try {
                val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                    }.orEmpty()
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                importedPath = PhotoStorage.import(context, uri)
                repository.saveAttachment(AttachmentEntity(
                    ownerType = ownerType, ownerId = ownerId, fileUri = importedPath,
                    mimeType = mime, fileName = name.ifBlank { "Вложение" }
                ))
            } catch (error: Exception) {
                importedPath?.let { PhotoStorage.delete(context, it) }
                Toast.makeText(context, "Не удалось добавить вложение", Toast.LENGTH_LONG).show()
            }
        }
    }
    fun deleteAttachment(id: Long) {
        viewModelScope.launch {
            val attachment = repository.getAttachment(id) ?: return@launch
            repository.deleteAttachment(id)
            PhotoStorage.delete(getApplication<Application>(), attachment.fileUri)
        }
    }
    fun archive(device: DeviceEntity) {
        viewModelScope.launch { repository.archive(device) }
    }
    fun restore(device: DeviceEntity) {
        viewModelScope.launch { repository.restore(device) }
    }
}

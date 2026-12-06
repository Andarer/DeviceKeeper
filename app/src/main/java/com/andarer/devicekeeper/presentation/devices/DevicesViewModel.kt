package com.andarer.devicekeeper.presentation.devices

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andarer.devicekeeper.data.DeviceRepository
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.data.local.DeviceKeeperDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DevicesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository(
        DeviceKeeperDatabase.getInstance(application).deviceDao()
    )
    private val query = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)

    val devices = showArchived.flatMapLatest { archived ->
        if (archived) repository.observeArchived()
        else query.flatMapLatest { text ->
            if (text.isBlank()) repository.observeDevices()
            else repository.searchDevices(text.trim())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deviceCount = repository.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setQuery(value: String) { query.value = value }
    fun showArchived(value: Boolean) { showArchived.value = value }

    fun save(device: DeviceEntity) {
        viewModelScope.launch { repository.save(device) }
    }
    fun archive(device: DeviceEntity) {
        viewModelScope.launch { repository.archive(device) }
    }
    fun restore(device: DeviceEntity) {
        viewModelScope.launch { repository.restore(device) }
    }
}

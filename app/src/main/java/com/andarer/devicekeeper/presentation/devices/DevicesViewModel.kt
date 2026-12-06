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

    val devices = query.flatMapLatest { text ->
        if (text.isBlank()) repository.observeDevices()
        else repository.searchDevices(text.trim())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deviceCount = repository.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setQuery(value: String) { query.value = value }

    fun save(device: DeviceEntity) {
        viewModelScope.launch { repository.save(device) }
    }

    fun delete(device: DeviceEntity) {
        viewModelScope.launch { repository.delete(device) }
    }
}

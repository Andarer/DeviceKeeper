package com.andarer.devicekeeper.data

import kotlinx.coroutines.sync.Mutex

/**
 * Serializes app-owned database and media mutations with backup snapshot creation.
 * Keep the critical section short; ZIP compression and destination I/O run outside it.
 */
internal object BackupCoordinator {
    val mutex = Mutex()
}

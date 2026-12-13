package io.bivr.core.data.repository

import io.bivr.core.database.dao.NotificationPreferencesDao
import io.bivr.core.model.NotificationPreferences
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encapsulates Room-persisted active-window notification scheduling settings so
 * app-layer workers and schedulers never touch Room DAOs directly.
 */
@Singleton
class NotificationScheduleRepository @Inject constructor(
    private val dao: NotificationPreferencesDao,
) {
    suspend fun load(): NotificationPreferences =
        dao.load()?.toDomain() ?: NotificationPreferences.Default
}

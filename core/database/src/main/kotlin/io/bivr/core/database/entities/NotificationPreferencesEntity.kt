package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.bivr.core.model.NotificationIntensity
import io.bivr.core.model.NotificationPreferences

@Entity(tableName = "notification_preferences")
data class NotificationPreferencesEntity(
    @PrimaryKey val id: Long = SINGLETON_ID,
    val activeFromHour: Int,
    val activeToHour: Int,
    /** Stored as enum name: "Casual" | "Regular" | "Intense". */
    val intensity: String,
) {
    fun toDomain(): NotificationPreferences = NotificationPreferences(
        activeFromHour = activeFromHour,
        activeToHour = activeToHour,
        intensity = runCatching { NotificationIntensity.valueOf(intensity) }
            .getOrElse { NotificationIntensity.Regular },
    )

    companion object {
        const val SINGLETON_ID = 1L

        fun fromDomain(prefs: NotificationPreferences) = NotificationPreferencesEntity(
            id = SINGLETON_ID,
            activeFromHour = prefs.activeFromHour,
            activeToHour = prefs.activeToHour,
            intensity = prefs.intensity.name,
        )

        val Default: NotificationPreferencesEntity = fromDomain(NotificationPreferences.Default)
    }
}

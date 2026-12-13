package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per UNLOCKED achievement — the durable record that an achievement was
 * earned (and when). Locked achievements simply have no row. [id] matches the
 * stable key from the achievements catalog.
 */
@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlockedAt: Long,
)

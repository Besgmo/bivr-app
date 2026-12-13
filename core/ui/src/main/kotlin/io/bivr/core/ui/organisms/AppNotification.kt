package io.bivr.core.ui.organisms

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class AppNotification(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    @DrawableRes val iconRes: Int? = null,
    val durationMs: Int = 3000
)

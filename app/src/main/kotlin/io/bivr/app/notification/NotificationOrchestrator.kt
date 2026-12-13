package io.bivr.app.notification

import io.bivr.core.ui.organisms.AppNotification

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Global singleton managing a queue of notifications.
 * It consumes the queue, displays a notification for its duration, then moves to the next.
 */
@Singleton
class NotificationOrchestrator @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = Channel<AppNotification>(Channel.UNLIMITED)
    
    private val _current = MutableStateFlow<AppNotification?>(null)
    val current: StateFlow<AppNotification?> = _current.asStateFlow()

    init {
        scope.launch {
            for (notification in queue) {
                _current.value = notification
                delay(notification.durationMs.toLong())
                if (_current.value == notification) {
                    _current.value = null
                    delay(300) // Small pause before the next notification slides in
                }
            }
        }
    }

    fun show(notification: AppNotification) {
        queue.trySend(notification)
    }

    fun dismiss(id: String) {
        if (_current.value?.id == id) {
            _current.value = null
        }
    }
}

package io.bivr.app.notification

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.app.notification.NotificationOrchestrator
import io.bivr.app.common.AppReviewManager
import io.bivr.core.ui.organisms.AppNotification
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val orchestrator: NotificationOrchestrator,
    private val appReviewManager: AppReviewManager,
) : ViewModel() {
    val currentNotification = orchestrator.current

    val showReviewBanner = appReviewManager.showReviewBanner

    /** Enqueue an in-app notification — the UI layer's single entry point for
     *  reacting to events (e.g. a completed stake) with a toast. */
    fun show(notification: AppNotification) {
        orchestrator.show(notification)
    }

    fun dismiss(id: String) {
        orchestrator.dismiss(id)
    }

    fun dismissReview() {
        appReviewManager.dismissReview()
    }

    fun markReviewed() {
        appReviewManager.markReviewed()
    }
}

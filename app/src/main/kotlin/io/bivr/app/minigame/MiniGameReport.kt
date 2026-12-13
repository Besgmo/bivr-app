package io.bivr.app.minigame

import androidx.annotation.StringRes
import io.bivr.app.R

/**
 * The kinds of problem a learner can flag from the mini-game header. Each entry
 * carries a [labelRes] (localized, shown as a radio option) and a stable [key]
 * that is sent to Crashlytics so reports of the same kind group together.
 */
enum class MiniGameReportReason(
    val key: String,
    @StringRes val labelRes: Int,
) {
    TRANSLATION("translation", R.string.report_reason_translation),
    SENTENCE("sentence", R.string.report_reason_sentence),
    IMAGE("image", R.string.report_reason_image),
    OPTIONS("options", R.string.report_reason_options),
    GAMEPLAY("gameplay", R.string.report_reason_gameplay),
    OTHER("other", R.string.report_reason_other),
}

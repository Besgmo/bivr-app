package io.bivr.app.stake

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** An amount that counts up from zero when it first appears. */
@Composable
fun countingGnot(ugnot: Long, delayMs: Long = 0): String {
    var target by remember { mutableStateOf(0L) }
    LaunchedEffect(ugnot) {
        delay(delayMs)
        target = ugnot
    }
    return animatedGnot(target)
}

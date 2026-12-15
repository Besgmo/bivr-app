package io.bivr.app.stake

import io.bivr.core.chain.ChainConfig
import io.bivr.core.chain.StakePlan
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The team runs a few demo accounts that join the 10-minute pool (see "Demo participants" in the
 * README). When a learner starts such a sprint, the app tells their server once, so the accounts join
 * within seconds instead of waiting for a timer. The request carries nothing about the learner: no
 * address, no id, no amount. It is best effort; if it fails, the timer on the server does the same later.
 */
internal object DemoBots {
    private const val WakeUrl = "https://bivr-bots.vercel.app/api/tick?wake=1"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun wakeAfterJoin(plan: StakePlan) {
        if (plan != StakePlan.Demo || ChainConfig.isTestnet) return
        scope.launch {
            runCatching {
                val connection = URL(WakeUrl).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 90_000
                    connection.responseCode // the server answers when it is done; the answer is not used
                } finally {
                    connection.disconnect()
                }
            }
        }
    }
}

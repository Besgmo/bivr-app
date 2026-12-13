package io.bivr.app.stake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.chain.isGnoAddress
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.organisms.BivrModalDialog
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import java.math.BigDecimal

/** A typed GNOT amount in ugnot; null when it is not a positive number with at most 6 decimals. */
fun parseGnot(text: String): Long? = runCatching {
    BigDecimal(text.trim().replace(',', '.'))
        .multiply(BigDecimal.valueOf(ChainConfig.UgnotPerGnot))
        .longValueExact()
}.getOrNull()?.takeIf { it > 0 }

/**
 * Sends coins from the wallet on this phone to another account. It is the only
 * way they leave: the app's key is not shown and has no recovery phrase.
 */
@Composable
fun WithdrawSheet(state: StakeUiState, onSend: (String, Long?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var to by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var sending by rememberSaveable { mutableStateOf(false) }

    val address = to.trim()
    val valid = isGnoAddress(address) && address != state.address
    val amount = parseGnot(typed)
    // Empty means all of it.
    val amountOk = typed.isBlank() || (amount != null && amount < state.balance)
    val busy = state.busy != null

    // Close once the transfer is through; keep it open to show what went wrong.
    LaunchedEffect(state.busy, state.error) {
        if (sending && state.busy == null) {
            sending = false
            if (state.error == null) onDismiss()
        }
    }

    BivrModalDialog(
        onDismiss = onDismiss,
        surfaceColor = BivrPalette.Surface,
        dismissEnabled = !busy,
        modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.stake_send_out),
                color = BivrPalette.Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onDismiss, enabled = !busy) {
                Icon(Icons.Default.Close, stringResource(R.string.report_close_cd), tint = Color.Gray)
            }
        }
        Text(
            text = stringResource(R.string.stake_balance, gnot(state.balance)),
            color = Color.Gray,
            fontSize = 13.sp,
        )

        val colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = BivrPalette.Ink,
            unfocusedTextColor = BivrPalette.Ink,
            focusedBorderColor = BivrPalette.Ink,
            focusedLabelColor = BivrPalette.Ink,
            cursorColor = BivrPalette.Ink,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = to,
            onValueChange = { to = it },
            label = { Text(stringResource(R.string.stake_send_to)) },
            placeholder = { Text("g1…") },
            isError = address.isNotEmpty() && !valid,
            supportingText = if (address.isNotEmpty() && !valid) {
                { Text(stringResource(R.string.stake_send_bad_address)) }
            } else {
                null
            },
            enabled = !busy,
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(stringResource(R.string.stake_send_amount)) },
            placeholder = { Text(stringResource(R.string.stake_send_everything)) },
            isError = !amountOk,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            enabled = !busy,
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        BivrHeroButton(
            onClick = {
                BivrHaptics.onboardingTransition(context)
                sending = true
                onSend(address, if (typed.isBlank()) null else amount)
            },
            enabled = valid && amountOk && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.busy == StakeAction.Sending) {
                BusyLabel(stringResource(R.string.stake_sending))
            } else {
                Text(
                    text = if (typed.isBlank() || amount == null) {
                        stringResource(R.string.stake_send_all)
                    } else {
                        stringResource(R.string.stake_send_cta, typed.trim())
                    },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        StakeErrorLine(state.error, Modifier.padding(top = 12.dp))
    }
}

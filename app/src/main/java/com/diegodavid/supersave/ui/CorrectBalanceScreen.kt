package com.diegodavid.supersave.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.R
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.theme.MoneyTone
import kotlin.math.absoluteValue

/**
 * "Correct my balance" (D14, D18): type the real bank balance; the difference counts
 * right away, this week included.
 */
@Composable
fun CorrectBalanceScreen(vm: MainViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val home by vm.home.collectAsStateWithLifecycle()
    val tracked = home?.balance ?: return
    var text by rememberSaveable { mutableStateOf("") }
    val real = parseMoney(text)

    ScreenScaffold(
        title = stringResource(R.string.correct_title),
        onBack = onDone,
        modifier = modifier,
        actions = {
            PrimaryButton(
                stringResource(R.string.correct_save),
                onClick = { vm.correctBalance(real!!); onDone() },
                modifier = Modifier.fillMaxWidth(),
                enabled = real != null && real != tracked,
            )
        },
    ) {
        BodyText(stringResource(R.string.correct_body))
        Text(stringResource(R.string.correct_tracked, formatMoney(tracked)), style = MaterialTheme.typography.titleMedium)
        MoneyField(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.correct_label),
            isError = text.isNotBlank() && real == null,
            big = true,
        )
        if (real != null) {
            val diff = real - tracked
            // Less money than expected is news, not a mistake: it stays neutral (D6).
            MessageBanner(
                when {
                    diff > 0 -> stringResource(R.string.correct_more, formatMoney(diff))
                    diff < 0 -> stringResource(R.string.correct_less, formatMoney(diff.absoluteValue))
                    else -> stringResource(R.string.correct_same)
                },
                tone = if (diff < 0) MoneyTone.NEUTRAL else MoneyTone.HEALTHY,
            )
        }
    }
}

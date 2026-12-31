package com.diegodavid.supersave.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.ReviewChoice
import com.diegodavid.supersave.ui.components.ChoiceCard
import com.diegodavid.supersave.ui.components.ChoiceGroup
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.theme.MoneyTone

/**
 * Extra money (D7, D31): money that arrived outside any schedule. The user picks
 * whether it goes to savings or to this month's spending.
 */
@Composable
fun ExtraMoneyScreen(vm: MainViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    // null = not chosen yet: the default from Settings (D21) applies.
    var save by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val saveIt = save ?: (settings?.defaultReviewChoice != ReviewChoice.SPEND)
    val amount = parseMoney(amountText)?.takeIf { it > 0 }

    ScreenScaffold(
        title = stringResource(R.string.extra_title),
        onBack = onDone,
        modifier = modifier,
        actions = {
            PrimaryButton(
                stringResource(R.string.extra_add),
                onClick = { vm.addExtraMoney(amount!!, note.trim().ifBlank { null }, saveIt); onDone() },
                modifier = Modifier.fillMaxWidth(),
                enabled = amount != null,
                tone = if (saveIt) MoneyTone.SAVINGS else null,
            )
        },
    ) {
        BodyText(stringResource(R.string.extra_body))
        MoneyField(
            value = amountText,
            onValueChange = { amountText = it },
            label = stringResource(R.string.extra_amount),
            isError = amountText.isNotBlank() && amount == null,
            big = true,
        )
        InputField(note, { note = it }, stringResource(R.string.extra_note))
        SectionTitle(stringResource(R.string.extra_question))
        ChoiceGroup {
            ChoiceCard(
                stringResource(R.string.extra_save), saveIt, { save = true },
                detail = stringResource(R.string.extra_save_note),
                icon = SuperIcons.Savings,
                tone = MoneyTone.SAVINGS,
            )
            ChoiceCard(
                stringResource(R.string.extra_spend), !saveIt, { save = false },
                detail = stringResource(R.string.extra_spend_note),
                icon = SuperIcons.Wallet,
            )
        }
    }
}

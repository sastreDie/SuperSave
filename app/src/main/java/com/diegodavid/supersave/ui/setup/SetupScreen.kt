package com.diegodavid.supersave.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.Schedule
import com.diegodavid.supersave.ui.BodyText
import com.diegodavid.supersave.ui.MoneyField
import com.diegodavid.supersave.ui.RecurringItemForm
import com.diegodavid.supersave.ui.RecurringItemRow
import com.diegodavid.supersave.ui.ReviewChoiceCards
import com.diegodavid.supersave.ui.SectionTitle
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.QuietButton
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.components.SecondaryButton
import com.diegodavid.supersave.ui.components.SegmentedChoice
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.formatMoney
import com.diegodavid.supersave.ui.parseMoney
import com.diegodavid.supersave.ui.theme.MoneyTone
import java.time.DayOfWeek

/**
 * First-run setup (D10 step 4): week start, balance, incomes, fixed payments, savings.
 * One screen at a time with Back / Next.
 */
@Composable
fun SetupScreen(modifier: Modifier = Modifier, vm: SetupViewModel = viewModel()) {
    // The phone's back button goes to the previous step instead of closing the app.
    BackHandler(enabled = vm.step != SetupStep.WELCOME) { vm.back() }

    // key: every step starts scrolled to its top.
    key(vm.step) {
        ScreenScaffold(
            title = stringResource(
                when (vm.step) {
                    SetupStep.WELCOME -> R.string.setup_welcome_title
                    SetupStep.BALANCE -> R.string.setup_balance_title
                    SetupStep.INCOMES -> R.string.setup_incomes_title
                    SetupStep.PAYMENTS -> R.string.setup_payments_title
                    SetupStep.SAVINGS -> R.string.setup_savings_title
                }
            ),
            onBack = if (vm.step == SetupStep.WELCOME) null else ({ vm.back() }),
            modifier = modifier,
            top = { StepProgress(vm.stepNumber, vm.stepCount) },
            actions = if (vm.adding) null else ({
                PrimaryButton(
                    stringResource(if (vm.isLastStep) R.string.setup_finish else R.string.setup_next),
                    onClick = { vm.next() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = vm.canContinue,
                )
            }),
        ) {
            when (vm.step) {
                SetupStep.WELCOME -> WelcomeStep(vm)
                SetupStep.BALANCE -> BalanceStep(vm)
                SetupStep.INCOMES -> IncomesStep(vm)
                SetupStep.PAYMENTS -> PaymentsStep(vm)
                SetupStep.SAVINGS -> SavingsStep(vm)
            }
        }
    }
}

/** One short bar per step, filled up to the current one, with the same thing in words. */
@Composable
private fun StepProgress(step: Int, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val color by animateColorAsState(
                if (i < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "step",
            )
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(color))
        }
    }
    Text(
        stringResource(R.string.setup_step_of, step, count),
        Modifier.padding(top = 6.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ---------- Steps ----------

@Composable
private fun WelcomeStep(vm: SetupViewModel) {
    BodyText(stringResource(R.string.setup_welcome_body))
    SectionTitle(stringResource(R.string.setup_week_start_question))
    SegmentedChoice(
        listOf(DayOfWeek.MONDAY to stringResource(R.string.monday), DayOfWeek.SUNDAY to stringResource(R.string.sunday)),
        selected = vm.weekStart,
        onSelect = { vm.weekStart = it },
    )
    // D36: the easiest moment to start is right after getting paid.
    MessageBanner(stringResource(R.string.setup_payday_tip))
    // For testing: only in SuperSave Test.
    if (booleanResource(R.bool.debug_tools)) QuietButton(stringResource(R.string.debug_load), { vm.loadTestData() })
}

@Composable
private fun BalanceStep(vm: SetupViewModel) {
    BodyText(stringResource(R.string.setup_balance_body))
    MoneyField(
        value = vm.balanceText,
        onValueChange = { vm.balanceText = it },
        label = stringResource(R.string.setup_balance_label),
        isError = vm.balanceText.isNotBlank() && vm.balance == null,
        big = true,
    )
    // D36: savings you already have are kept out of the budget from day one.
    SectionTitle(stringResource(R.string.setup_savings_question))
    BodyText(stringResource(R.string.setup_savings_question_body))
    MoneyField(
        value = vm.savingsText,
        onValueChange = { vm.savingsText = it },
        label = stringResource(R.string.setup_savings_part_label),
        isError = vm.savings == null,
        // A real amount that's still wrong is more than the balance, or negative.
        errorText = stringResource(
            if ((parseMoney(vm.savingsText) ?: -1L) >= 0) R.string.setup_savings_too_much else R.string.setup_money_error
        ),
    )
    // What's left is spread over the next 30 days, like a payday.
    val balance = vm.balance
    val savings = vm.savings
    if (balance != null && savings != null && balance - savings > 0) {
        MessageBanner(
            stringResource(R.string.setup_for_spending, formatMoney(balance - savings)),
            tone = MoneyTone.HEALTHY,
            icon = SuperIcons.Spread,
        )
    }
}

@Composable
private fun IncomesStep(vm: SetupViewModel) {
    BodyText(stringResource(R.string.setup_incomes_body))
    RecurringList(
        adding = vm.adding,
        onAdding = { vm.adding = it },
        items = vm.incomes.map { Triple(it.name, it.amount, it.schedule) },
        emptyText = R.string.setup_incomes_empty,
        addText = R.string.setup_add_income,
        onAdd = vm::addIncome,
        onRemove = { vm.incomes.removeAt(it) },
    )
}

@Composable
private fun PaymentsStep(vm: SetupViewModel) {
    BodyText(stringResource(R.string.setup_payments_body))
    RecurringList(
        adding = vm.adding,
        onAdding = { vm.adding = it },
        items = vm.payments.map { Triple(it.name, it.amount, it.schedule) },
        emptyText = R.string.setup_payments_empty,
        addText = R.string.setup_add_payment,
        onAdd = vm::addPayment,
        onRemove = { vm.payments.removeAt(it) },
    )
}

@Composable
private fun SavingsStep(vm: SetupViewModel) {
    BodyText(stringResource(R.string.setup_savings_body))
    MoneyField(
        value = vm.goalText,
        onValueChange = { vm.goalText = it },
        label = stringResource(R.string.setup_savings_label),
        isError = vm.goal == null,
        big = true,
    )

    SectionTitle(stringResource(R.string.setup_review_question))
    ReviewChoiceCards(vm.reviewChoice) { vm.reviewChoice = it }
    BodyText(stringResource(R.string.setup_review_note))

    // D24: recommend keeping savings apart.
    MessageBanner(stringResource(R.string.setup_savings_tip))
}

// ---------- Incomes and payments: same list, same form ----------

@Composable
private fun RecurringList(
    adding: Boolean,
    onAdding: (Boolean) -> Unit,
    items: List<Triple<String, Long, Schedule>>,
    emptyText: Int,
    addText: Int,
    onAdd: (String, Long, Schedule) -> Unit,
    onRemove: (Int) -> Unit,
) {
    // D28: anything due today is already in the balance the user typed, so count from tomorrow.
    val tomorrow = remember { AppClock.today().plusDays(1) }

    if (items.isEmpty() && !adding) {
        BodyText(stringResource(emptyText))
    }
    items.forEachIndexed { index, (name, amount, schedule) ->
        RecurringItemRow(name, amount, schedule) {
            QuietButton(stringResource(R.string.setup_remove), { onRemove(index) })
        }
    }
    if (adding) {
        RecurringItemForm(
            firstDate = tomorrow,
            onSave = { name, amount, schedule -> onAdd(name, amount, schedule); onAdding(false) },
            onCancel = { onAdding(false) },
        )
    } else {
        SecondaryButton(stringResource(addText), { onAdding(true) }, Modifier.fillMaxWidth(), icon = SuperIcons.Plus)
    }
}

package com.diegodavid.supersave.ui

import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.components.Panel
import com.diegodavid.supersave.engine.SplitProgress
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.ReviewChoice
import com.diegodavid.supersave.data.Schedule
import com.diegodavid.supersave.ui.components.ChoiceCard
import com.diegodavid.supersave.ui.components.ChoiceGroup
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.QuietButton
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.components.SecondaryButton
import com.diegodavid.supersave.ui.components.SegmentedChoice
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.theme.MoneyTone
import java.time.DayOfWeek

/**
 * Everything from setup, editable: week start (D2), savings goal, review default (D21),
 * recurring incomes (D7) and fixed payments (D15). The balance is changed with
 * "Correct my balance" instead (D14).
 */
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val incomes by vm.incomes.collectAsStateWithLifecycle()
    val monthlyCosts by vm.monthlyCosts.collectAsStateWithLifecycle()
    val s = settings ?: return

    // Starts with the saved goal, "2,000.00".
    var goalText by rememberSaveable(s.monthlySavingsGoal) { mutableStateOf(formatMoney(s.monthlySavingsGoal).removePrefix("$")) }
    val goal = if (goalText.isBlank()) 0L else parseMoney(goalText)?.takeIf { it >= 0 }

    // Which form is open: "income:new", "income:12", "payment:new", "payment:3", or null.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var stopping by remember { mutableStateOf<Stop?>(null) }
    // Changes made here count from today (unlike setup, which counts from tomorrow, D28).
    val today = remember { AppClock.today() }
    val focusManager = LocalFocusManager.current

    ScreenScaffold(stringResource(R.string.settings_title), onBack, modifier) {
        // D3: frozen weeks don't change.
        MessageBanner(stringResource(R.string.settings_next_week_note))

        SectionTitle(stringResource(R.string.setup_week_start_question))
        SegmentedChoice(
            listOf(DayOfWeek.MONDAY to stringResource(R.string.monday), DayOfWeek.SUNDAY to stringResource(R.string.sunday)),
            selected = s.weekStartDayOfWeek,
            onSelect = { vm.saveSettings(s.copy(weekStartDayOfWeek = it)) },
        )

        MoneyField(
            goalText, { goalText = it }, stringResource(R.string.setup_savings_label),
            isError = goal == null,
            modifier = Modifier.padding(top = 12.dp),
            big = true,
        )
        SecondaryButton(
            stringResource(R.string.settings_save_goal),
            // clearFocus closes the keyboard; otherwise it keeps popping back up.
            onClick = { vm.saveSettings(s.copy(monthlySavingsGoal = goal!!)); focusManager.clearFocus() },
            enabled = goal != null && goal != s.monthlySavingsGoal,
        )

        SectionTitle(stringResource(R.string.setup_review_question))
        ReviewChoiceCards(s.defaultReviewChoice) { vm.saveSettings(s.copy(defaultReviewChoice = it)) }

        // ----- Incomes -----
        SectionTitle(stringResource(R.string.setup_incomes_title))
        if (incomes.isEmpty() && editing != "income:new") BodyText(stringResource(R.string.setup_incomes_empty))
        incomes.forEach { income ->
            if (editing == "income:${income.id}") {
                RecurringItemForm(
                    firstDate = today,
                    initialName = income.name, initialAmount = income.amount, initialSchedule = income.schedule,
                    saveText = stringResource(R.string.settings_save),
                    onSave = { name, amount, schedule ->
                        vm.updateIncome(income.copy(name = name, amount = amount, schedule = schedule)); editing = null
                    },
                    onCancel = { editing = null },
                )
            } else {
                ItemRow(income.name, income.amount, income.schedule,
                    onEdit = { editing = "income:${income.id}" },
                    onStop = { stopping = Stop(income.id, income.name, isIncome = true) })
            }
        }
        if (editing == "income:new") {
            RecurringItemForm(
                firstDate = today,
                onSave = { name, amount, schedule ->
                    vm.addIncome(com.diegodavid.supersave.data.RecurringIncome(name = name, amount = amount, schedule = schedule))
                    editing = null
                },
                onCancel = { editing = null },
            )
        } else {
            SecondaryButton(stringResource(R.string.setup_add_income), { editing = "income:new" }, Modifier.fillMaxWidth(), icon = SuperIcons.Plus)
        }

        // ----- Fixed payments -----
        SectionTitle(stringResource(R.string.setup_payments_title))
        if (monthlyCosts.isEmpty() && editing != "payment:new") BodyText(stringResource(R.string.setup_payments_empty))
        monthlyCosts.forEach { cost ->
            val payment = cost.payment
            val split = cost.split
            if (split != null) {
                // What was agreed in a split doesn't change, so only its name can (D38).
                SplitRow(payment.name, payment.amount, split,
                    onRename = { vm.updatePayment(payment.copy(name = it)) },
                    onStop = { stopping = Stop(payment.id, payment.name, isIncome = false, stillOwed = split.remaining) })
            } else if (editing == "payment:${payment.id}") {
                RecurringItemForm(
                    firstDate = today,
                    initialName = payment.name, initialAmount = payment.amount, initialSchedule = payment.schedule,
                    saveText = stringResource(R.string.settings_save),
                    onSave = { name, amount, schedule ->
                        vm.updatePayment(payment.copy(name = name, amount = amount, schedule = schedule)); editing = null
                    },
                    onCancel = { editing = null },
                )
            } else {
                ItemRow(payment.name, payment.amount, payment.schedule,
                    onEdit = { editing = "payment:${payment.id}" },
                    onStop = { stopping = Stop(payment.id, payment.name, isIncome = false) })
            }
        }
        if (editing == "payment:new") {
            RecurringItemForm(
                firstDate = today,
                onSave = { name, amount, schedule ->
                    vm.addPayment(com.diegodavid.supersave.data.FixedPayment(name = name, amount = amount, schedule = schedule))
                    editing = null
                },
                onCancel = { editing = null },
            )
        } else {
            SecondaryButton(stringResource(R.string.setup_add_payment), { editing = "payment:new" }, Modifier.fillMaxWidth(), icon = SuperIcons.Plus)
        }
    }

    stopping?.let { stop ->
        ConfirmDialog(
            title = stringResource(R.string.settings_stop_title, stop.name),
            body = when {
                stop.isIncome -> stringResource(R.string.settings_stop_income_body)
                stop.stillOwed != null -> stringResource(R.string.settings_stop_split_body, formatMoney(stop.stillOwed))
                else -> stringResource(R.string.settings_stop_payment_body)
            },
            confirm = stringResource(R.string.settings_stop),
            onConfirm = { if (stop.isIncome) vm.endIncome(stop.id) else vm.cancelPayment(stop.id) },
            onDismiss = { stopping = null },
            other = if (stop.isIncome) null else stringResource(R.string.settings_delete_mistake),
            onOther = { vm.deletePayment(stop.id) },
        )
    }
}

/** An income or payment the user wants to stop (D15). */
private data class Stop(val id: Long, val name: String, val isIncome: Boolean, val stillOwed: Long? = null)

@Composable
private fun ItemRow(name: String, amount: Long, schedule: Schedule, onEdit: () -> Unit, onStop: () -> Unit) {
    RecurringItemRow(name, amount, schedule) {
        QuietButton(stringResource(R.string.settings_stop), onStop)
        QuietButton(stringResource(R.string.settings_edit), onEdit)
    }
}

/** A cost split over some months: how far along it is, and a meter that fills with what's paid. */
@Composable
private fun SplitRow(name: String, amount: Long, split: SplitProgress, onRename: (String) -> Unit, onStop: () -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable(name) { mutableStateOf(name) }
    Panel {
        Row(Modifier.fillMaxWidth()) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(formatMoney(amount), Modifier.padding(start = 12.dp), style = MoneyType.body)
        }
        BodyText(
            if (split.finished) stringResource(R.string.settings_split_done, split.of)
            else stringResource(R.string.settings_split_progress, split.paid, split.of, formatMoney(split.remaining)) +
                (split.lastDate?.let { " · " + stringResource(R.string.cost_until, formatDate(it)) } ?: "")
        )
        LinearProgressIndicator(
            progress = { split.paid.toFloat() / split.of },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp),
            drawStopIndicator = {},
        )
        if (renaming) {
            InputField(newName, { newName = it }, stringResource(R.string.setup_name), Modifier.padding(top = 8.dp))
        }
        // The buttons bring their own space, so pull them to the panel's edge.
        Row(Modifier.fillMaxWidth().offset(x = 12.dp, y = 8.dp), horizontalArrangement = Arrangement.End) {
            if (renaming) {
                QuietButton(stringResource(android.R.string.cancel), { renaming = false; newName = name })
                QuietButton(stringResource(R.string.settings_save), { onRename(newName.trim()); renaming = false }, enabled = newName.isNotBlank())
            } else {
                if (!split.finished) QuietButton(stringResource(R.string.settings_stop), onStop)
                QuietButton(stringResource(R.string.settings_edit), { renaming = true })
            }
        }
    }
}

/** What happens with a month's leftover when the user doesn't choose (D21). Used by setup too. */
@Composable
fun ReviewChoiceCards(selected: ReviewChoice, onSelect: (ReviewChoice) -> Unit) {
    ChoiceGroup {
        ChoiceCard(
            stringResource(R.string.review_keep), selected == ReviewChoice.KEEP, { onSelect(ReviewChoice.KEEP) },
            icon = SuperIcons.Savings, tone = MoneyTone.SAVINGS,
        )
        ChoiceCard(
            stringResource(R.string.review_spend), selected == ReviewChoice.SPEND, { onSelect(ReviewChoice.SPEND) },
            icon = SuperIcons.Wallet,
        )
    }
}

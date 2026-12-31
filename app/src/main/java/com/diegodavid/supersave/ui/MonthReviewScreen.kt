package com.diegodavid.supersave.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.R
import com.diegodavid.supersave.engine.monthCloseTransfer
import com.diegodavid.supersave.ui.components.ChoiceCard
import com.diegodavid.supersave.ui.components.ChoiceGroup
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.Rise
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.theme.MoneyTone
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * The month review (D9, D21, D25): how much was saved, how the goal went, and what to
 * do with what was left over. The important number, "You saved", goes up when Keep it
 * is picked.
 */
@Composable
fun MonthReviewScreen(vm: MainViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val home by vm.home.collectAsStateWithLifecycle()
    val review = home?.pendingReview
    if (review == null) {
        // Nothing to review (already done, or still loading): go back to home.
        LaunchedEffect(home) { if (home != null) onDone() }
        return
    }

    var keep by rememberSaveable(review.month.toString()) { mutableStateOf(review.kept) }
    val surplus = review.surplus.coerceAtLeast(0)
    val goalSaved = monthCloseTransfer(review.savingsGoal, review.surplus, keep = false)
    val short = review.savingsGoal - goalSaved
    val savedTotal = monthCloseTransfer(review.savingsGoal, review.surplus, keep)
    val monthName = monthName(review.month)

    // The number counts up when the screen opens, and again each time Keep it is picked.
    var timesKept by rememberSaveable(review.month.toString()) { mutableIntStateOf(0) }
    val rise = when {
        timesKept == 0 -> Rise("open", savedTotal)
        keep -> Rise("keep $timesKept", surplus)
        else -> null
    }

    ScreenScaffold(
        title = stringResource(R.string.review_title, monthName),
        onBack = onDone,
        modifier = modifier,
        actions = {
            PrimaryButton(
                stringResource(R.string.review_done),
                onClick = { vm.reviewMonth(review.month, keep); onDone() },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        MoneyHero(
            label = stringResource(R.string.review_you_saved),
            cents = savedTotal,
            tone = MoneyTone.SAVINGS,
            supporting = stringResource(R.string.review_goal_line, formatMoney(goalSaved), formatMoney(review.savingsGoal)),
            rise = rise,
            startFrom = 0L,
        )
        // D25 in the D6 tone: informative, never scolding.
        MessageBanner(
            if (short > 0) stringResource(R.string.review_short, formatMoney(short))
            else stringResource(R.string.review_goal_met),
            tone = if (short > 0) MoneyTone.NEUTRAL else MoneyTone.HEALTHY,
        )

        if (surplus > 0) {
            SectionTitle(stringResource(R.string.review_leftover, formatMoney(surplus)))
            BodyText(stringResource(R.string.extra_question))
            ChoiceGroup {
                ChoiceCard(
                    stringResource(R.string.review_keep), keep,
                    { if (!keep) { keep = true; timesKept++ } },
                    icon = SuperIcons.Savings, tone = MoneyTone.SAVINGS,
                )
                ChoiceCard(
                    stringResource(R.string.review_spend_now), !keep,
                    { if (keep) { keep = false; if (timesKept == 0) timesKept = 1 } },
                    icon = SuperIcons.Wallet,
                )
            }
        }
    }
}

/** "November 2026" / "noviembre 2026", in the phone's language. */
fun monthName(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy")).replaceFirstChar { it.titlecase() }

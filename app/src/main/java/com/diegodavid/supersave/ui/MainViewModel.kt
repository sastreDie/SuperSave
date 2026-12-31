package com.diegodavid.supersave.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.diegodavid.supersave.data.BudgetRepository
import com.diegodavid.supersave.data.ExpensePlan
import com.diegodavid.supersave.data.FixedPayment
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.data.MonthlyCost
import com.diegodavid.supersave.data.RecurringIncome
import com.diegodavid.supersave.data.Settings
import com.diegodavid.supersave.data.SuperSaveDatabase
import com.diegodavid.supersave.data.TestData
import com.diegodavid.supersave.engine.MonthlyPlan
import com.diegodavid.supersave.engine.MonthlyWeighing
import com.diegodavid.supersave.engine.WeekSummary
import com.diegodavid.supersave.engine.Weighing
import com.diegodavid.supersave.ui.components.Rise
import com.diegodavid.supersave.data.ActivityItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.diegodavid.supersave.AppClock
import java.time.LocalDate
import java.time.YearMonth

/**
 * Shared by the screens after setup: home, weigh, correct balance, settings.
 * Screens read the StateFlows and call the functions; the repository does the work.
 * The widget updates by itself after every write (SuperSaveApp). (Plumbing by Claude.)
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = SuperSaveDatabase.get(app)
    private val repository = BudgetRepository(db)

    // stateIn turns a Flow into a value the screen can read at any time.
    // WhileSubscribed(5000): keeps listening 5 s after the screen goes away (e.g. rotation).
    private fun <T> kotlinx.coroutines.flow.Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val home: StateFlow<HomeData?> = repository.observeHome().asState(null)

    /** How many days back the activity log shows; "Show older" adds a month (D34). */
    private val activityDays = MutableStateFlow(31L)
    @OptIn(ExperimentalCoroutinesApi::class)
    val activity: StateFlow<List<ActivityItem>> =
        activityDays.flatMapLatest { repository.observeActivity(it) }.asState(emptyList())
    fun showOlderActivity() { activityDays.value += 31 }
    val settings: StateFlow<Settings?> = repository.observeSettings().asState(null)
    val incomes: StateFlow<List<RecurringIncome>> = repository.observeIncomes().asState(emptyList())
    val payments: StateFlow<List<FixedPayment>> = repository.observePayments().asState(emptyList())
    /** The same payments as [payments], with a split's progress (D38). */
    val monthlyCosts: StateFlow<List<MonthlyCost>> = repository.observeMonthlyCosts().asState(emptyList())

    private fun today() = AppClock.today()
    private fun run(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    /** null when [date] is before the current part of the week: nothing to weigh (D35). */
    suspend fun weigh(amount: Long, date: LocalDate = today()): Weighing? = repository.weigh(amount, today(), date)
    /** What a monthly cost would do (D38). [firstDate]: today or later. */
    suspend fun weighMonthly(plan: MonthlyPlan, firstDate: LocalDate = today()): MonthlyWeighing? =
        repository.weighMonthly(plan, firstDate, today())

    /** [date]: today, or an earlier day of this month (D35). [plan]: D39, D40. */
    fun addExpense(amount: Long, note: String?, date: LocalDate = today(), plan: ExpensePlan = ExpensePlan.THIS_WEEK) =
        run { repository.addExpense(date, amount, note, plan, today()) }
    /** [firstDate]: today or later (D38). */
    fun addMonthlyCost(name: String, plan: MonthlyPlan, firstDate: LocalDate = today()) =
        run { repository.addMonthlyCost(name, plan, firstDate, today()) }
    fun reviewMonth(month: YearMonth, keep: Boolean) = run { repository.reviewMonth(month, keep, today()) }
    fun updateEntry(id: Long, amount: Long, note: String?) = run { repository.updateEntry(id, amount, note, today()) }
    fun removeEntry(id: Long) = run { repository.removeEntry(id, today()) }
    fun addExtraMoney(amount: Long, note: String?, save: Boolean) =
        run { repository.addExtraMoney(amount, note, save, today()) }
    fun correctBalance(real: Long) = run { repository.correctBalance(real, today()) }

    fun saveSettings(settings: Settings) = run { repository.saveSettings(settings) }
    fun addIncome(income: RecurringIncome) = run { repository.addIncome(income) }
    fun updateIncome(income: RecurringIncome) = run { repository.updateIncome(income) }
    fun endIncome(id: Long) = run { repository.endIncome(id, today()) }
    fun addPayment(payment: FixedPayment) = run { repository.addPayment(payment) }
    fun updatePayment(payment: FixedPayment) = run { repository.updatePayment(payment) }
    fun cancelPayment(id: Long) = run { repository.cancelPayment(id, today()) }
    /** Only for one added by mistake: its payments go away too. */
    fun deletePayment(id: Long) = run { repository.deletePayment(id, today()) }

    // ---------- Animations that play once (D42) ----------

    /** What the user already saw, so a flourish isn't repeated every time home opens. */
    private val seen = app.getSharedPreferences("seen", Context.MODE_PRIVATE)

    /** "+$120" when this week's budget grew thanks to last week (D41): the first time only. */
    fun takeWeekRise(week: WeekSummary): Rise? {
        val id = "week:${week.week.start}"
        val gain = week.fromLastWeek ?: 0L
        if (gain <= 0 || seen.getString("week", null) == id) return null
        seen.edit().putString("week", id).apply()
        return Rise(id, gain)
    }

    /** How much savings grew since home last showed them, or null if they didn't. */
    fun takeSavingsRise(saved: Long): Rise? {
        val before = seen.getLong("saved", -1L)
        if (before == saved) return null
        seen.edit().putLong("saved", saved).apply()
        return if (before in 0 until saved) Rise("saved:$saved", saved - before) else null
    }

    // TEMPORARY debug tools.
    fun loadTestData() = run { TestData.load(db) }
    fun clearAll() = run { TestData.clear(db) }
}

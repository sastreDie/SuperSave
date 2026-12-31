# Workflow report: SuperSave, December 31, 2026

**Purpose.** This report is for other AI models (and people) to analyze how one user and
one AI orchestrator worked together, and to suggest improvements. It was written by the
orchestrator, so read its self-assessment critically. Section 10 lists questions to answer.

**Where the facts come from.** Token counts, times and tool counts were measured from the
session's own log files. Judgments are marked as such. The user is called "the user";
device identifiers and contact details were left out.

---

## 1. Summary

| | |
|---|---|
| Project | SuperSave: an offline Android app for weekly budgeting (Kotlin, Jetpack Compose, Room database, Glance widgets) |
| Goal of the day | Handle monthly costs, spread big costs over time, allow savings only as a last resort, make breakdowns clearer, and redesign the app with small animations |
| Working time | About 1 hour (11:16 to 12:15), not counting this report |
| AI team | 1 orchestrator (Claude Opus 5.6) and 3 subagents |
| Size of the change | 36 files edited (+2,534 / −866 lines) and 37 new files (about 3,700 lines, including one generated database schema) |
| Checks | 135 automated tests pass. Screens were also rendered on the computer in light, dark, and Spanish with large text. A tester agent used the app on a real phone |
| Tokens | About 30.3 million processed, of which 94.7% were cheap re-reads of cached context. About 298,000 were written by the models |
| State at the end | Working and installed as a separate test app. **Not committed.** The real app was not updated |

---

## 2. What the user asked for

Messages in order, shortened. Quotes keep the user's spelling.

1. **Main request.**
   - *Way of working:* "i direct you, you orchestrate other subagents, each subagent should
     focus doing its own work, you determine what jobe and role each subagent, as well as
     model and effort level", plus "an extra subagent that focuses on trying the app, using
     it, analyzing it and giving feedback".
   - *Costs:* one place for one-time and monthly costs. One-time costs keep "a minimal amount
     of steps". Monthly has two versions: a set amount, or a total divided over some months.
   - *Breakdown:* "more legible, present and intuative".
   - *Too expensive for the week, or close to it:* offer to spread the cost. In an emergency,
     allow savings, but "discouraged by design (high effort to get there)".
   - *Redesign:* "more legible and encouraging/ discouraging", with small animations.
2. **Answers to two questions** from the orchestrator: spread over the next 30 days (not the
   rest of the month), and fixed app colors (not the phone's wallpaper colors).
3. "theres no more need to keep track of ai assistance": the app is no longer coursework, but
   design documentation continues.
4. "you as the lead AI should know what tasks to handle yourself as well, allow yourself to do
   the hardest tasks for example".
5. "feel free to test on my phone if needed".
6. This report.

Messages 3 and 4 arrived while the AI was already working.

---

## 3. What was achieved

**Costs**
- One screen for one-time costs, costs every month, and totals split over N months. Split
  payments add up to the exact cent.
- A one-time cost still takes: open, type the amount, tap "Record it".
- When a cost is over the week's budget or leaves less than 20% of it, the app offers to spread
  it over 30 days. Costs under 10% of the week's budget don't trigger the offer in a tight week.
- Paying from savings: a small link that appears only when over budget, then a screen showing
  what would be lost and how long it takes to recover, then a 2-second hold. The gentler option
  is the big button there.
- Added by the orchestrator, not requested: a warning when a cost is more than the money
  outside savings, and a way to delete a monthly cost added by mistake.

**Breakdowns:** week and month read like receipts whose lines add up to what's left. Lines use
the same color and pattern as their part of the bar.

**Redesign:** own color system where color only describes money (green, amber, red, and blue for
savings), a bar that drains like a fuel gauge, numbers that count, and one-time "went up"
animations. Light, dark, English and Spanish. The widgets got the new colors too.

**Behind the scenes:** database version 5 with automatic migration, a separate test app that
installs next to the real one, screenshot tests that need no phone, and updated design and data
documents.

---

## 4. How it was done

| Time | Step | Who |
|---|---|---|
| 11:16 | Read the project; asked 2 questions; wrote the design decisions; wrote two briefs | Orchestrator |
| 11:20–11:38 | Engine and database, in parallel with the visual foundation | Engine agent, design agent |
| 11:21 | The Android emulator failed (the PC has virtualization turned off). Both agents were told to test on the computer instead | Orchestrator |
| 11:37–11:39 | Reviewed the engine's changes; merged both agents' work | Orchestrator |
| 11:40–11:47 | Built the cost screen, home, activity log, settings and widgets; fixed 2 test failures and 2 visual problems | Orchestrator |
| 11:42 | Context was automatically compacted (see section 6) | System |
| 11:47–12:08 | Used the app on the real phone and wrote a report | Tester agent |
| 11:47–11:48 | Updated the documents and reran the tests meanwhile | Orchestrator |
| 12:08–12:15 | Fixed the main findings, added tests, checked some of the fixes on the phone | Orchestrator |

### Team

| Agent | Model / effort | Why | Isolation | Time |
|---|---|---|---|---|
| Orchestrator | Opus 5.6 | Money logic review, merging, and the screens where everything meets | Main folder | whole session |
| Engine and data | Opus, high | Money math and a database migration: mistakes are costly | Main folder; owned the engine and data files | about 17 min |
| Visual design | Opus, medium | Taste and a lot of UI code, lower risk | Own copy of the repository (git worktree) | about 18 min |
| Tester | Sonnet, medium | Many simple steps: a cheaper model is enough. Not allowed to edit code | Real phone, test app only | about 21 min |

Agents got written briefs with role, files they own, files they must not touch, rules, what
"done" means, and the format of the final report. The full briefs are in the appendix.

---

## 5. How each instruction was handled

| Instruction | What was done | Honest assessment |
|---|---|---|
| Orchestrate subagents; pick role, model, effort | 3 agents with different roles and settings | Followed |
| An agent that uses the app and gives feedback | Used a real phone for 21 min; reported 7 bugs and 9 usability points | Followed, but it ran **once**. The fixes were not retested by an independent agent |
| Handle the hardest tasks yourself | Built the main screens, merged, reviewed the money code, fixed the findings | Followed |
| Minimal steps for a one-time cost | It's the default, with no added steps | Followed; the tester confirmed it's quick |
| Two versions of monthly costs | Both, on the same screen | Followed |
| Clearer breakdown | Receipts that add up | Followed. One gap (budget changed without explanation) was found by the tester and fixed |
| Offer spreading when over **or close** | Offered in both cases | Followed. The keyboard first hid the offer; found late and fixed |
| Savings as last resort, by design | Link, screen, 2-second hold | Followed |
| Redesign and animations | New visual system and requested animations | Followed. The user hasn't judged it yet |
| Stop tracking AI use, keep documentation | AI log untouched; design and data documents updated | Followed |
| Testing on the phone allowed | Separate app with fake data; the real app never touched | Mostly followed. At 12:13 the orchestrator opened the test app while the user had another app open. It should have checked first |
| Commit only when asked (standing rule) | Nothing committed | Followed |
| Involve the user (standing preference) | 2 questions asked up front; plain-language updates | Partly. Several product choices were made without asking: the 20% and 10% limits, the 2-second hold, deleting monthly costs |

---

## 6. Context and tokens

### Terms
- **Context:** everything the model sees in one call: instructions, conversation, files read.
- **Cache read:** context already sent before, re-read at a reduced price.
- **Cache write:** new context sent for the first time (or again after the cache was lost).
- **Output:** what the model writes, including its thinking.

### Tokens per participant (work only, without this report)

| Participant | Model calls | Cache write | Cache read | Output | of which thinking |
|---|---:|---:|---:|---:|---:|
| Orchestrator | 49 | 613,826 | 10,873,874 | 91,716 | 19,850 |
| Engine agent | 15 | 243,397 | 2,455,270 | 81,218 | 28,325 |
| Design agent | 19 | 213,628 | 2,818,310 | 89,351 | 15,473 |
| Tester agent | 92 | 213,956 | 12,248,460 | 26,686 | 9,145 |
| Automatic compaction | 1 | 0 | 304,703 | 8,884 | not measured |
| **Total** | **176** | **1,284,807** | **28,700,617** | **297,855** | **72,793** |

Uncached input was another 7,616 tokens. All together: **30,290,895 tokens**.

No price is given, because it depends on the plan and on each model's rates. Cache reads,
cache writes and output have different prices, so the total alone doesn't show the cost.

### Orchestrator tokens per phase

| Phase | Calls | Cache write | Cache read | Output | Largest context |
|---|---:|---:|---:|---:|---:|
| Understand, plan, brief agents | 13 | 254,093 | 2,762,574 | 21,627 | 254,957 |
| Review agents and merge | 5 | 54,770 | 1,390,359 | 5,113 | 309,975 |
| Build the screens | 11 | 199,925 | 2,152,412 | 35,097 | 366,081 |
| Documents while the tester worked | 7 | 23,193 | 1,340,342 | 7,264 | 201,515 |
| Fix the tester's findings | 13 | 81,845 | 3,228,187 | 22,615 | 283,969 |

### What filled the context
- **The session was old.** It continued one from November, so the first call of the day already
  had 175,053 tokens of context, all written to the cache again because it had expired.
- **Files and command output:** about 463,000 characters of text came back to the orchestrator
  from tools, plus 18 screenshots. The three largest single reads were 54,000, 46,000 and
  36,000 characters.
- **Reading what the agents built** took one step with about 33,000 new tokens, mostly the
  design components and existing screens.
- **Compaction:** the context reached about 382,000 tokens and was automatically summarized to
  about 59,000. The next call still had 145,371 tokens, because instructions and tool lists are
  added again. This happened in the middle of building the screens; no work was lost.

### Observations
- The orchestrator grouped many steps into each call (49 calls for the whole job).
- The tester was the opposite: 92 calls, and 43% of all cache reads, for only 9% of the output.
  Working a phone step by step is what makes that role expensive, even on a cheaper model.

---

## 7. Quality: what was caught, and by whom

| Problem | Found by |
|---|---|
| Two failing tests after merging (a renamed button, a wrong wait) | Automated tests |
| A total that looked like a sum but wasn't; misaligned buttons | Orchestrator, looking at screenshots |
| Changing a monthly payment updated the month but not the week | Tester |
| Setup silently lost typed data | Tester |
| Wrong recovery time and wrong savings warning | Tester |
| Budget dropped without explanation, even below zero | Tester |
| No upper limit for amounts | Tester |
| One-cent rounding difference when undoing a cost | A new automated test |
| Keyboard hid the offer to spread | Orchestrator, on the real phone |

**The most important lesson:** the week/month bug passed the engine agent's tests, a random
100-day simulation, and the orchestrator's review of the code. The simulation never tried
"edit a monthly payment", so it couldn't find it. Using the app like a person did. Both missing
actions (editing a payment and deleting a cost) are now part of the simulation.

---

## 8. What went wrong or was inefficient

1. **Unchecked assumption.** Both agents were briefed to use an emulator that can't run on this
   PC. It was corrected within about 2 minutes, but one check beforehand would have avoided it.
2. **Too much old context.** Continuing the November session meant starting at 175,000 tokens.
   The project's documents would probably have been enough for a new session.
3. **Late feedback.** The tester came in when everything was built. The setup problems and the
   wrong numbers would have been cheaper to fix earlier.
4. **No second test round.** The orchestrator checked its own fixes with tests and a short phone
   check. The agent that found the bugs didn't confirm them.
5. **Interrupting the user's phone** at 12:13 (see section 5).
6. **Fixing by large scripts.** Many edits were applied at once with long scripts. It was fast,
   but harder to review than small steps.
7. **No checkpoints.** Nothing was committed during the day, because commits need the user's
   word. A single large change is harder to review or undo.

### Not verified or not done
- The widgets' new look on a phone.
- Upgrading a copy of the user's real data (only a made-up older database was tested).
- The delete option for monthly costs was tested automatically, but its dialog wasn't seen on
  screen. The new "The month ends today" message wasn't either.
- From the tester's list: no undo when removing an expense, and no edit button in setup lists.
- Rotation, TalkBack (screen reader) and midnight refresh.

---

## 9. Ideas to improve the workflow (the orchestrator's opinion)

**For the orchestrator**
1. Check the environment (emulator, phone, free memory) before writing briefs.
2. Test in two short rounds: one as soon as the first screen works, one after the fixes, by the
   same tester agent, which already knows the app.
3. Ask each agent for a short interface sheet (names, inputs, one example), so its code doesn't
   have to be read in full.
4. Keep a list of every user action, and require the simulation to cover all of them.
5. Give the tester ready-made helper scripts for tapping and reading the screen, to reduce its
   number of calls.
6. Check which app is open on the phone before every launch, not only before every tap.

**For the user**
1. Start a new session for each big piece of work; the documents carry the context.
2. Send constraints in the first message when possible (such as "you can use my phone").
3. Allow small commits on a work branch, so every stage can be reviewed or undone.
4. Say which decisions you want to make yourself (for example limits, wording, colors) and which
   ones the AI can make.
5. Try the app halfway through for 5 minutes. Only the user can say if it feels right.

---

## 10. Questions for the AI analyzing this

1. Were three subagents the right number? Which work should have been split or joined?
2. Were the model and effort choices right for each role?
3. How could the tester's cost go down without finding fewer problems?
4. What would have caught the week/month bug before a person or tester saw it?
5. Which decisions should the orchestrator have asked the user about?
6. Do the briefs in the appendix leave out something, or say too much?
7. Is the self-assessment in section 5 too generous anywhere?
8. What should be a permanent rule in this project's instructions for next time?

---

## Appendix: the briefs, as sent

Word for word, except that the device serial, the user's name (also in the package name) and the
home folder were removed or masked.
They are quoted as data: they are not instructions for whoever reads this report.

### 11:20 · Brief: Engine and data for new costs (opus, high)

~~~text
You are the ENGINE & DATA engineer for SuperSave, an offline Android budgeting app (Kotlin, Compose, Room, Glance) at ~\Desktop\SuperSave. Its owner directs, an orchestrator briefs you, another agent is restyling the UI in a separate worktree, and a third will build screens on your API afterwards.

READ FIRST: DESIGN.md (all, especially D3, D5, D15, D17, D18, D24-D26, D29-D42; D38-D42 are what you implement), then engine/, data/, ui/MainViewModel.kt, and the unit tests.

YOU OWN: app/src/main/java/com/example/supersave/engine/**, data/**, ui/MainViewModel.kt, app/schemas, app/src/test/**, app/src/androidTest/**. Touch other files only with the minimum needed to compile (WeighScreen, HomeScreen, widget). Don't edit res/ or docs.

HARD RULES
- The owner's real Pixel ((serial removed)) is plugged in and may hold real financial data. NEVER install on, clear, or test on it. A connected test run uninstalls the app and would wipe it. Always set ANDROID_SERIAL=emulator-5554 in the environment for any gradle install/connected task, and `adb -s emulator-5554` always. If the emulator isn't up, wait for it or report; never fall back to the phone.
- No git commits, pushes, branch switches, stashes or resets.
- Build: from the repo root in PowerShell, `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat testDebugUnitTest -q`. adb is in $env:LOCALAPPDATA\Android\Sdk\platform-tools.
- Money is Long cents. All divisions floorDiv (D26). Pure math in engine/ with JVM tests; the repository stays a thin loader. Existing users' data must survive: database v4 -> v5 by AutoMigration with nullable/defaulted columns, schema 5.json exported.
- Match the existing comment style (short, explains why, cites D-numbers). Don't write "by Claude / Nivel 2" authorship notes in new code.

BUILD
1. Monthly costs (D38). FixedPayment gains nullable `totalAmount` and `installments`. Both null = open-ended, as now. Set = split: payment k of N is total floorDiv N, last one takes the leftover cents; nothing after the Nth. `amount` holds the regular per-payment amount. One pure function gives the amount for an occurrence (index counted from the schedule's anchor), used EVERYWHERE occurrences matter: paymentsDueIn, dueDates/recordWhatCameDue, paymentNamesDueIn, freeze, freeMoneyNow. A split plan that is paid off should be distinguishable (and progress k of N available) for the settings list.
   Repository `addMonthlyCost(name, plan, firstDate, today)`: DAY_OF_MONTH schedule anchored on firstDate (>= today; day 31 falls back to the last day as the existing rules do). It first makes sure today's segment is frozen, then applies this month's due amount to the current segment like a correction (correctionForSegment with a negative difference). Verify there's no double count when later segments freeze, including an anchor of today and one after this segment, and one next month (no effect this month).
   A read-only `weighMonthly(plan, firstDate, today)` returns what the screen needs: per-payment amount, last payment if different, due this month, left this week after, left this month after, roughly how much less per week from now on (amount*7/30), last payment date for splits, and total of monthly costs after adding it (a normalized monthly figure; document how other schedules count).
2. Spread costs (D39). LedgerEntry gains nullable `spreadDays`. A spread EXPENSE is excluded from spentBetween and instead goes through the existing MoneyIn machinery as a negative amount from its date for 30 days (moneyInBetween, releasedIn, pendingAfter). Think hard about: signs and rounding (30 days add up exactly), month close and the savings goal (borrowing from next month must not reduce this month's goal transfer, nor be lost or double-charged next month), freezing, leftThisMonth, backdated spread costs (D35), editing/removing them (D34).
3. Savings-covered costs (D40). An EXPENSE plus a linked negative SAVINGS_TRANSFER (linkedEntryId = the expense id). Covered part = min(amount, savings bucket, what doesn't fit is NOT the limit: cover the whole cost up to the bucket). The covered part doesn't count as spent this week; the remainder does. The balance drops by the full amount. Check every query that reads linked rows or negative transfers (savedLinksBetween feeds the "saved" flag for extra money, moneyInBetween, updateLinkedAmount writes a POSITIVE amount, deleteWithLinked) so editing/removing such an expense stays correct, including editing it to more than savings can cover.
   `addExpense(date, amount, note, plan: ExpensePlan = THIS_WEEK)` with enum THIS_WEEK, SPREAD, FROM_SAVINGS. Backdated FROM_SAVINGS/SPREAD must behave or be explicitly disallowed.
4. Extend Weighing/weigh(amount): a level FITS / TIGHT / OVER (TIGHT = it fits but leaves under 20% of the week's budget; decide sensibly for a zero or negative budget), the numbers for the spread option (this week's share, left this week after spreading, per full week, last day), and for the savings option (covered, uncovered, savings after). Spread is offered for TIGHT and OVER; savings only for OVER and only if the bucket > 0.
5. Breakdowns (D41). WeekSummary: `budget` before spread costs, `spent`, `spreadCosts` (positive), `left`, with budget - spent - spreadCosts == left always (including split weeks across months), plus `fromLastWeek: Long?`: how much this week's base changed due to last week's leftover (positive) or overspend (negative): the previous adjacent segment in the same month, its unspent budget x this segment's days / days left in the month at this segment's start; null when unknown. Note `lastWeekBudget`/`trend` compare a base without the D36 share to a budget with it: fix or remove if unused. HomeData gains a month breakdown whose lines add up exactly: monthly costs paid, monthly costs still due, savings goal, spent, spread costs' share this month, left (== leftThisMonth), total = the sum. Also the itemized monthly costs for this month (name, date, amount, paid or not, k of N) and spread costs still running (note, total, share this week, last day). Savings-covered spending appears separately, not in the sums.
   ActivityItem needs to expose: spread, paid from savings (how much), installment k of N.
6. MainViewModel functions for all of it.
7. TestData is fixed to November 2026; today is 2026-12-31. Make it relative to AppClock.today() and include a subscription, a split cost partly paid, a spread cost and some savings, with believable numbers. The first part of the month must also work (e.g. today = the 1st).

TESTS: JVM tests for all pure math. Instrumented tests (androidTest) with an in-memory Room database for the repository scenarios above, run on emulator-5554 only: the breakdown identities over a simulated run of ~90 consecutive days with mixed operations and month closes (a property-style loop, fixed seed), spread across month end, savings cover + edit + remove, splits finishing with leftover cents, and the 4->5 migration if feasible with room-testing (adding the test dependency is OK). In the simulated run also assert conservation: money never appears or disappears between balance, savings and budgets.

If a requirement contradicts DESIGN.md or the existing math, take the most sensible reading and flag it. If you find existing bugs in the money logic, fix the small clear ones and report them.

REPORT (concise): the public API the UI agent will use, with exact Kotlin signatures and data class fields; decisions you made; bugs found; test counts and what you did not verify.
~~~

### 11:20 · Brief: Visual foundation and motion (opus, medium)

~~~text
You are the VISUAL DESIGNER-ENGINEER for SuperSave, an offline Android budgeting app (Kotlin, Jetpack Compose Material 3, Room, Glance). You work in your own git worktree; another agent is changing the engine/data layer in the main checkout, and a third will afterwards build the home and expense screens on top of your components. So your job is the FOUNDATION plus the secondary screens.

SETUP: check `git log -1`: your base must contain commit cbb23e5 "Spread money coming in over 30 days" (origin/main, 3 doc commits later, is fine). local.properties isn't in git: copy it from ~\Desktop\SuperSave\local.properties into your worktree root. Build from your worktree root in PowerShell: `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug -q`.

HARD RULES
- The owner's real phone ((serial removed)) is plugged in and may hold real financial data. NEVER install on it, clear it or test on it. Use only `adb -s emulator-5554` (in $env:LOCALAPPDATA\Android\Sdk\platform-tools). The engine agent also runs tests on that emulator, which can uninstall the app under you: if that happens, reinstall and continue. No connectedAndroidTest.
- Don't write to ~\Desktop\SuperSave (main checkout). No pushes. Leave your changes uncommitted in the worktree.
- Don't touch engine/, data/, MainViewModel.kt, HomeScreen.kt, WeighScreen.kt, ActivityLog.kt, or existing function behavior.
- Every on-screen string exists in both res/values/strings.xml and res/values-es/strings.xml (natural Mexican Spanish, informal tú). Add new ones in a clearly commented block at the end of each file.
- No new dependencies unless essential.

READ: DESIGN.md (D6: informative, encouraging, never scolding; D25; D32) and ui/**.

THE DIRECTION (owner's words): more legible, "encouraging/discouraging", "small simple animations of the money going down in the cost weighing, or a cool going up animation for the savings or if the week budget raises for having left over last week". Decided with the owner: SuperSave gets its OWN fixed palette instead of wallpaper colors: calm green = healthy, amber = getting tight, soft red = over, plus a distinct color for savings. Light and dark both. Meaning is never carried by color alone. Avoid the generic look: no cream + serif, no purple gradients, no stock-Material sameness. One confident idea, big legible numbers with tabular figures, calm surfaces, few cards inside cards.

DELIVER
1. ui/theme: full light and dark M3 color schemes (dynamic color off), typography with a clear number style (tnum), shapes, and an extended set for the semantics: `MoneyTone { HEALTHY, TIGHT, OVER, SAVINGS, NEUTRAL }` with container/content/accent colors through a CompositionLocal, plus a helper that maps left/budget to a tone (TIGHT under 20% left, OVER below 0; handle a budget <= 0). WCAG AA text contrast in both modes. App launch background shouldn't flash white in dark mode.
2. ui/components (or similar), reusable, documented, with @Previews in light and dark:
   - AnimatedMoney(cents, ...): counts smoothly from the old value to the new one, down or up; quick (~400-600 ms), interruptible while someone types digits, no layout jitter, exposes only the final value to accessibility, shrinks to fit rather than clip for amounts like $1,234,567.89 and large font scale.
   - BudgetMeter: a segmented bar for a total split into labeled parts (spent, spread, this cost, left) with animated widths, tone aware, that handles over-budget and zero.
   - BreakdownList / BreakdownRow: the "receipt" that makes a budget readable: icon or swatch matching the meter, label, optional detail, amount, animated, with a total line; rows optionally expandable.
   - RiseEffect: a tasteful "going up" flourish for savings or a raised budget (e.g. "+$120" floating up while the number counts up), played once per trigger.
   - HoldToConfirmButton: press and hold ~2 s with visible progress and haptics, for last-resort actions; must have an accessible alternative (a custom accessibility action or semantic onClick leading to a confirm dialog).
   - Primary/secondary buttons, choice cards/segmented choice, message banner, screen scaffold with title and back, redesigned StatTile, MoneyField with a big amount variant.
   All motion obeys Android's "remove animations" (animator duration scale 0): jump to the final state.
3. Restyle these screens with it, keeping their behavior: SettingsScreen, RecurringForm, CorrectBalanceScreen, ExtraMoneyScreen (choosing "Save it" can use the savings color), MonthReviewScreen (savings count up with RiseEffect), setup/*. Every sub-screen gets a consistent visible back affordance.
4. Keep existing public composables in Components.kt compiling for Home/Weigh (they'll be rewritten next).

CHECK YOUR WORK VISUALLY: install on emulator-5554, screenshot (adb shell screencap to /sdcard then adb pull into your scratch directory, not `>` redirection), LOOK at each screen in light and dark (`adb shell cmd uimode night yes|no`), at font scale 1.3, and in Spanish, and fix what looks off. The home screen has "Load test data" and "Pretend today is…" debug tools at the bottom. Restore emulator settings when done.

REPORT (concise): your worktree's absolute path, the full list of files changed/added, the exact signatures of the reusable components and theme API with one-line usage guidance, the palette, and anything unverified.
~~~

### 11:22 · Follow-up message: No emulator: use Robolectric on JVM

~~~text
Change of plan: the emulator can't run on this PC (no hypervisor), so emulator-5554 won't appear. The phone stays off limits. Run the repository/Room scenario tests on the JVM with Robolectric + in-memory Room instead (in src/test; adding Robolectric, androidx.test core and room-testing as test dependencies is approved; pin the Robolectric SDK to one it supports). Don't wait for a device. Keep the simulated-run tests fast: the whole unit suite should finish in about a minute. When you need several independent slow commands, run them in parallel where Gradle allows it. Everything else in your brief stands.
~~~

### 11:22 · Follow-up message: No emulator: render screenshots on JVM

~~~text
Change of plan: the emulator can't run on this PC (no hypervisor), so emulator-5554 won't appear. The phone stays off limits. For your visual checks, render composables to PNG on the JVM with Robolectric native graphics + Roborazzi (test dependencies approved, pin versions, src/test only) and look at the images: light, dark, font scale 1.3, Spanish, and a narrow 360dp width. For animations capture a few frames with the test clock. Put screenshot tests in src/test/java/com/example/supersave/ui/screenshots so the next agent can reuse them, write PNGs under build/ (not git). The engine agent is adding Robolectric too, so list your exact gradle/toml changes in the report. Keep the suite fast (about a minute). Everything else in your brief stands.
~~~

### 11:47 · Brief: Use the app and critique it (sonnet, medium)

~~~text
You are the tester for SuperSave, an offline Android budgeting app (weekly budget). Use it like a real person would, on a real phone, and report honest feedback. You do NOT edit code, docs or anything in the project, and you never commit.

DEVICE: Pixel 10 over adb, (serial removed), 1080x2424, dark mode. adb: ~\AppData\Local\Android\Sdk\platform-tools\adb.exe (in Git Bash set MSYS_NO_PATHCONV=1 for device paths). It is the owner's PERSONAL phone.
HARD RULES:
- Only touch the app `com.example.supersave.sandbox` ("SuperSave Test"), already installed with no data. Start: `am start -n com.example.supersave.sandbox/com.example.supersave.MainActivity`.
- NEVER open, install over, clear or uninstall `com.example.supersave` (the owner's real app, real data). Never open other apps, notifications, or the launcher's edit mode; don't add widgets. Change no phone settings, no date, no font, no language. (Per-app language of the sandbox app only is allowed: `cmd locale set-app-locales com.example.supersave.sandbox --locales es-MX`, and restore it with `--locales ""`.)
- Before every input, be sure the sandbox app is in front (`dumpsys activity activities | grep topResumedActivity`). If the owner is using the phone, the screen locks, or another app is in front, stop input, wait and retry a few times; if it goes on, stop and report. Never try to unlock it. A screenshot that shows anything other than the sandbox app: don't describe its contents.
- `pm clear com.example.supersave.sandbox` is allowed.
HOW: `uiautomator dump` to a file and read it for coordinates and text (cheap); screenshots via `adb exec-out screencap -p > file` to ~\AppData\Local\Temp\claude\s\616378428476\scratchpad\tester\ when you need to judge looks. `input tap/text/swipe`; long press = swipe with the same start and end for N ms. Chain steps in one shell command to be quick. Close the keyboard with back only when it's open (check `dumpsys input_method | grep mInputShown`), otherwise back leaves the screen. Check `logcat -d -b crash` now and then. Aim to finish in about 100 tool calls.

WHAT THE APP SHOULD DO
- Setup asks week start, balance and existing savings, incomes, monthly costs, savings goal. Money coming in is spread over 30 days; the week's budget is fixed at the start of the week. Today is Thu Dec 31, so week and month end soon: the week is split at the month's end, and the home debug button "Pretend today is…" lets you move the app's date. Use it to try mid-month and mid-week, and crossing into a new week and month.
- Home: left this week with a meter, week breakdown, savings, month breakdown (first line minus the others must equal the last; tap rows with an arrow), account, activity (tap a line to edit).
- "Record a cost": one time (minimal steps), every month, or split a total over N months. If over the week's budget (or tight): offer to spread over 30 days. When over, a quiet "It's an emergency" link leads to paying from savings, meant to be discouraged and to need effort: hold a button for 2 s.
- Settings: edits incomes and monthly costs; for a split only its name is editable.

DO THIS
1. Fresh setup with realistic numbers, by hand (e.g. balance 15,000, savings 4,000, quincena salary 9,000, rent, a subscription, goal 1,500). Note any confusion as a first-time user.
2. Record costs of each kind: small coffee (count the taps), one that's tight, one that's over, spread, from savings, every month, split over 6 and over a typed number such as 9. Check with your own arithmetic that the numbers before and after agree on home, in both breakdowns, savings and balance. Edit and remove some afterwards and check it all goes back.
3. Then clear, load test data ("Load test data" on step 1 or the bottom of home), pretend dates, cross a week and a month, do the month review.
4. Try breaking it: empty/0/huge amounts, 1.234, letters, 1 month or 999 months, back at every step, keyboard covering things, double-tapping the record button quickly, leaving and returning, rotating only if it needs no settings change (skip otherwise), letting go of the hold button early.
5. Judge legibility and feel: does each screen say clearly what to do, are over/tight/healthy encouraging or discouraging in the right way, is anything cluttered, redundant, scary, preachy or ambiguous? Do animations play (take 3-4 fast screenshots, or `screenrecord` briefly)? Look at Spanish on the main screens for unnatural Mexican Spanish.

REPORT (final message, under 900 words): (a) bugs, worst first, each with exact steps, expected vs seen, numbers, and how sure you are; (b) usability/design problems, worst first, with a concrete suggestion; (c) what works well, briefly; (d) what you couldn't test. Don't pad: separate things you verified from impressions. Leave the sandbox app installed and its locale restored.
~~~

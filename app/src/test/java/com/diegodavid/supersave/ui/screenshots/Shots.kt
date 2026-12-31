package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.data.SuperSaveDatabase
import com.diegodavid.supersave.data.TestData
import com.diegodavid.supersave.ui.theme.SuperSaveTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

// Tools for taking pictures of the screens on the computer, without a phone. The PNGs go
// to app/build/screenshots; run with: gradlew testDebugUnitTest --tests "*screenshots*"

/** How the phone is set up for a picture. */
data class Look(
    val name: String,
    val dark: Boolean = false,
    val fontScale: Float = 1f,
    val spanish: Boolean = false,
    /** 360 dp is a narrow phone. */
    val width: Int = 412,
)

val LIGHT = Look("light")
val DARK = Look("dark", dark = true)
/** The hardest case at once: big text, long Spanish words, narrow phone. */
val TIGHT_FIT = Look("es-big-narrow", fontScale = 1.3f, spanish = true, width = 360)
val ALL_LOOKS = listOf(LIGHT, DARK, TIGHT_FIT)

/**
 * Shows [content] with [look] and saves `build/screenshots/<name>-<look>.png`.
 * [height] is the screen's, in dp: make it tall to see a whole scrolling screen.
 * [before] runs with the screen open: click, type, wait for data, or move the clock.
 * [wholeScreen] also captures dialogs.
 */
fun ComposeTestRule.shoot(
    name: String,
    look: Look,
    height: Int = 892,
    wholeScreen: Boolean = false,
    before: ComposeTestRule.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    RuntimeEnvironment.setQualifiers(
        "${if (look.spanish) "es-rMX" else "en-rUS"}-w${look.width}dp-h${height}dp-${if (look.dark) "night" else "notnight"}-xhdpi"
    )
    RuntimeEnvironment.setFontScale(look.fontScale)
    ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
        scenario.onActivity { it.setContent { SuperSaveTheme { Surface { content() } } } }
        if (mainClock.autoAdvance) waitForIdle()
        before()
        save("$name-${look.name}", wholeScreen)
    }
}

/** Changes state from `before` while the clock is stopped (mainClock.autoAdvance = false). */
fun ComposeTestRule.change(block: () -> Unit) {
    runOnUiThread(block)
    Snapshot.sendApplyNotifications()
    mainClock.advanceTimeByFrame()
}

/** Saves what's showing right now. For several frames of an animation, call it from `before`. */
@OptIn(ExperimentalRoborazziApi::class)
fun ComposeTestRule.save(name: String, wholeScreen: Boolean = false) {
    val path = "build/screenshots/$name.png"
    if (wholeScreen) captureScreenRoboImage(path) else onAllNodes(isRoot()).onFirst().captureRoboImage(path)
}

/** A fresh database with the fake November data, on [today]. Call it before making a ViewModel. */
fun freshApp(today: LocalDate, withData: Boolean = true): Application {
    val app = ApplicationProvider.getApplicationContext<Application>()
    // The database is a singleton, but every test gets a new phone: forget the old one.
    // Not closed, because the last test's ViewModel may still be reading it.
    val field = SuperSaveDatabase::class.java.getDeclaredField("instance").apply { isAccessible = true }
    field.set(null, null)
    app.getSharedPreferences("seen", Application.MODE_PRIVATE).edit().clear().commit()
    AppClock.setPretend(today)
    val db = SuperSaveDatabase.get(app)
    if (withData) runBlocking { TestData.load(db) }
    return app
}

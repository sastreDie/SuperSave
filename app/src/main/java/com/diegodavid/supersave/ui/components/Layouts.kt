package com.diegodavid.supersave.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.R
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.colors

/** Space between the screen's edge and its content. */
val ScreenPadding = 16.dp

/**
 * Every screen that isn't home: a back arrow with the title, content that scrolls, and
 * [actions] that stay visible at the bottom, above the keyboard.
 * [onBack] null hides the arrow (first setup step). [top] goes between title and content and
 * doesn't scroll, unless [pinTop] is false. A new [page] shows other content from its start,
 * while [top] stays and can animate the change.
 */
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    top: (@Composable ColumnScope.() -> Unit)? = null,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    pinTop: Boolean = true,
    page: Any? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(
                start = if (onBack == null) ScreenPadding else 4.dp, end = ScreenPadding, top = 4.dp, bottom = 4.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, Modifier.size(48.dp)) {
                    Icon(SuperIcons.Back, stringResource(R.string.setup_back))
                }
                Spacer(Modifier.width(4.dp))
            }
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        if (top != null && pinTop) Column(Modifier.padding(horizontal = ScreenPadding), content = top)
        val scroll = rememberScrollState()
        LaunchedEffect(page) { if (page != null) scroll.scrollTo(0) }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (top != null && !pinTop) Column(content = top)
            content()
        }
        if (actions != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = actions,
            )
        }
    }
}

/** A quiet surface that groups related rows. Don't put one inside another, or inside a [MoneyHero]. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

/** The icon that goes with each tone, so it never depends on color. */
val MoneyTone.icon: ImageVector
    get() = when (this) {
        MoneyTone.HEALTHY -> SuperIcons.Check
        MoneyTone.TIGHT -> SuperIcons.Gauge
        MoneyTone.OVER -> SuperIcons.Over
        MoneyTone.SAVINGS -> SuperIcons.Savings
        MoneyTone.NEUTRAL -> SuperIcons.Info
    }

/**
 * A short message with an icon. Informative, never scolding (D6). With [onClick] the whole
 * banner is a button and shows an arrow. [announce]: TalkBack reads it when it changes.
 */
@Composable
fun MessageBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: MoneyTone = MoneyTone.NEUTRAL,
    title: String? = null,
    icon: ImageVector = tone.icon,
    announce: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            if (onClick != null) Icon(SuperIcons.ChevronRight, null, Modifier.size(20.dp))
        }
    }
    val shape = MaterialTheme.shapes.large
    val colors = tone.colors
    val outer = modifier.fillMaxWidth()
        .then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
    if (onClick == null) Surface(outer, shape, colors.container, colors.content, content = content)
    else Surface(onClick, outer, shape = shape, color = colors.container, contentColor = colors.content, content = content)
}

@LightDarkPreview
@Composable
private fun LayoutsPreview() = PreviewSurface {
    ScreenScaffold("Extra money", onBack = {}, actions = { PrimaryButton("Add", {}, Modifier.fillMaxWidth()) }) {
        MoneyTone.entries.forEach { MessageBanner("A message in the ${it.name.lowercase()} tone.", tone = it) }
        MessageBanner("See how it went", title = "November is over", tone = MoneyTone.SAVINGS, onClick = {})
        Panel { Text("A panel") }
    }
}

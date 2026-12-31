package com.diegodavid.supersave.ui.components

import android.content.res.Configuration
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.diegodavid.supersave.ui.theme.SuperSaveTheme

/** Put it on a preview to see it in light and dark mode. */
@Preview(name = "Light", widthDp = 360)
@Preview(name = "Dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class LightDarkPreview

@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) = SuperSaveTheme { Surface { content() } }

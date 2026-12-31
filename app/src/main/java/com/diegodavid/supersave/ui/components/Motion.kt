package com.diegodavid.supersave.ui.components

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** How long money takes to move from one amount to another. */
const val MONEY_MILLIS = 500

/** The same when savings pay for something: slower, so it's felt (D43). */
const val SAVINGS_DOWN_MILLIS = 1_600

/**
 * True when the user turned on Android's "Remove animations". Compose's own animations
 * already jump to their end by themselves; this is for decoration that should not appear at all.
 */
@Composable
fun rememberReducedMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

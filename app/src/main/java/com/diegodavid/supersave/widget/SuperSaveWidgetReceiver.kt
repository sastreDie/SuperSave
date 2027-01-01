package com.diegodavid.supersave.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Android talks to the widget through this (registered in AndroidManifest.xml). It just says what to draw. */
class SuperSaveWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SuperSaveWidget()
}

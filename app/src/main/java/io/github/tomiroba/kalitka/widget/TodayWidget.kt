package io.github.tomiroba.kalitka.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import io.github.tomiroba.kalitka.App
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.budget
import io.github.tomiroba.kalitka.data.Access
import io.github.tomiroba.kalitka.ui.MainActivity
import io.github.tomiroba.kalitka.ui.colorsOf
import io.github.tomiroba.kalitka.ui.duration
import io.github.tomiroba.kalitka.ui.heroBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Time on the phone today. The wide version also lists the three most used apps. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = redraw(context)

    private fun redraw(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { refresh(context.app) } finally { pending?.finish() } }
    }

    companion object {
        private const val WIDE = 230
        private val rows = listOf(
            Triple(R.id.row1, R.id.icon1, R.id.name1 to R.id.time1),
            Triple(R.id.row2, R.id.icon2, R.id.name2 to R.id.time2),
            Triple(R.id.row3, R.id.icon3, R.id.name3 to R.id.time3),
        )

        fun refresh(app: App) {
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val usage = if (Access.of(app).usage) app.usage.today() else null
            val small = views(app, usage, R.layout.widget_small)
            val wide = views(app, usage, R.layout.widget_wide)
            for (id in ids) {
                val content = if (Build.VERSION.SDK_INT >= 31) {
                    RemoteViews(mapOf(SizeF(100f, 40f) to small, SizeF(WIDE.toFloat(), 100f) to wide))
                } else {
                    if (manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= WIDE) wide else small
                }
                manager.updateAppWidget(id, content)
            }
        }

        /** [usage] is null when Android has not granted usage access. */
        fun views(app: App, usage: Map<String, Long>?, layout: Int): RemoteViews {
            val state = app.store.state.value
            val c = colorsOf(state.theme)
            val opened = usage?.let(app.apps::opened).orEmpty()
            val budget = budget(state, usage.orEmpty(), LocalDate.now().dayOfWeek.value)
            return RemoteViews(app.packageName, layout).apply {
                setInt(R.id.card, "setColorFilter", c.raised.toArgb())
                setImageViewBitmap(R.id.gate, heroBitmap(app, state.hero, budget, c, 300))
                setTextViewText(R.id.total, if (usage == null) "–" else app.duration((opened.values.sum() / 60_000).toInt()))
                setTextColor(R.id.total, c.cream.toArgb())
                setTextViewText(R.id.caption, app.getString(if (usage == null) R.string.widget_no_access else if (layout == R.layout.widget_wide) R.string.widget_today else R.string.total_all))
                setTextColor(R.id.caption, c.muted.toArgb())
                if (layout == R.layout.widget_wide) {
                    val top = opened.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }
                    rows.forEachIndexed { i, (row, icon, texts) ->
                        val entry = top.getOrNull(i)
                        setViewVisibility(row, if (entry == null) View.INVISIBLE else View.VISIBLE)
                        if (entry == null) return@forEachIndexed
                        app.apps.icon(entry.key)?.let { setImageViewBitmap(icon, it.asAndroidBitmap()) }
                        setTextViewText(texts.first, app.apps.label(entry.key))
                        setTextColor(texts.first, c.cream.toArgb())
                        setTextViewText(texts.second, app.duration((entry.value / 60_000).toInt()))
                        setTextColor(texts.second, c.muted.toArgb())
                    }
                }
                val open = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(app, 0, open, PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}

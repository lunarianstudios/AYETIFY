package com.ayetkilit.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class AyahWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_NEXT) {
            Selector.advance(context, manual = true)
            updateAll(context)
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_NEXT = "com.ayetkilit.app.NEXT_AYAH"

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, AyahWidgetProvider::class.java))
            ids.forEach { update(ctx, mgr, it) }
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val ayah = Selector.current(ctx)
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val views = RemoteViews(ctx.packageName, R.layout.widget_ayah).apply {
                setTextViewText(R.id.w_arabic, ayah.arabic)
                setTextViewText(R.id.w_turkish, ayah.turkish)
                setTextViewText(R.id.w_ref, ayah.reference)
                // Widget'a dokununca sonraki ayet, sure adına dokununca uygulama açılır
                val next = PendingIntent.getBroadcast(
                    ctx, 1, Intent(ctx, AyahWidgetProvider::class.java).setAction(ACTION_NEXT), flags
                )
                val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), flags)
                setOnClickPendingIntent(R.id.widget_root, next)
                setOnClickPendingIntent(R.id.w_ref, open)
            }
            mgr.updateAppWidget(id, views)
        }
    }
}

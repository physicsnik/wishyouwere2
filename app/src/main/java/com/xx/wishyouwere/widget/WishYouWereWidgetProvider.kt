package com.xx.wishyouwere.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.xx.wishyouwere.MainActivity
import com.xx.wishyouwere.R
import com.xx.wishyouwere.data.GameStorage
import com.xx.wishyouwere.data.PostcardRepository
import java.time.LocalDate

class WishYouWereWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, WishYouWereWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { id -> updateSingleWidget(context, manager, id) }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val storage = GameStorage(context)
            val mode = storage.getSelectedMode()
            val today = LocalDate.now()
            val modeState = storage.loadModeState(mode)
            val dailyProgress = modeState.dailyHistory[today.toString()]
            val issue = runCatching { PostcardRepository(context).dailyIssue(mode, today).first }.getOrNull()

            val stamped = dailyProgress?.results?.size ?: 0
            val total = issue?.cardIds?.size ?: 5
            val issueTitle = issue?.let { "Issue #${it.issueNumber}" } ?: "Daily Issue"
            val progressDots = buildString {
                repeat(total) { idx ->
                    append(if (idx < stamped) "● " else "○ ")
                }
            }.trim()

            val statusText = when {
                dailyProgress?.completed == true -> "Done · ${dailyProgress.totalScore} pts"
                stamped > 0 -> "$stamped / $total stamped today"
                else -> "Tap to play today's 5 postcards"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_wish_you_were).apply {
                setTextViewText(R.id.widget_title, "WISH YOU WERE · $issueTitle")
                setTextViewText(R.id.widget_streak, "🔥 ${modeState.streakCount}d  ❄️ ${storage.getStreakFreezes()}")
                setTextViewText(R.id.widget_dots, progressDots)
                setTextViewText(R.id.widget_status, statusText)

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

package com.rakshith.mypersonalos.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.rakshith.mypersonalos.MainActivity
import com.rakshith.mypersonalos.R
import com.rakshith.mypersonalos.ui.gym.planDayIndex
import com.rakshith.mypersonalos.ui.health.currentWeekKey
import com.rakshith.mypersonalos.ui.tasks.data.TaskDatabase
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TodayTasksWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in REFRESH_ACTIONS) updateAll(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { editor.remove(pageKey(it)) }
        editor.apply()
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.rakshith.mypersonalos.widget.TOGGLE_TASK"
        const val ACTION_TOGGLE_GYM_EXERCISE = "com.rakshith.mypersonalos.widget.TOGGLE_GYM_EXERCISE"
        const val ACTION_FINISH_GYM_DAY = "com.rakshith.mypersonalos.widget.FINISH_GYM_DAY"
        const val ACTION_SWITCH_PAGE = "com.rakshith.mypersonalos.widget.SWITCH_PAGE"

        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_EXERCISE_ID = "exercise_id"
        const val EXTRA_APPWIDGET_ID = "appWidgetId"
        const val EXTRA_PAGE = "page"

        private const val PAGE_TASKS = 0
        private const val PAGE_GYM = 1

        private const val PREFS = "today_tasks_widget_prefs"
        private const val PAGE_KEY_PREFIX = "page_"
        private const val KEY_GYM_OVERRIDE_DAY = "gymOverrideDayIndex"
        private const val KEY_GYM_OVERRIDE_DATE = "gymOverrideDate"
        private val GYM_DAY_RANGE = 1..7

        private const val REQUEST_OPEN_TASKS = 4501
        private const val REQUEST_ADD_TASK = 4502
        private const val REQUEST_OPEN_GYM = 4503
        private const val REQUEST_GYM_PICKER = 4504
        private const val REQUEST_LIST_TEMPLATE_TASKS = 4611
        private const val REQUEST_LIST_TEMPLATE_GYM = 4612
        private const val REQUEST_SWITCH_PAGE = 4530
        private const val REQUEST_FINISH_GYM = 4540

        private val REFRESH_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED
        )

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val mutex = Mutex()

        fun updateAll(context: Context) {
            val app = context.applicationContext
            scope.launch { runCatching { renderAll(app) } }
        }

        private fun pageKey(widgetId: Int) = "$PAGE_KEY_PREFIX$widgetId"

        fun pageFor(context: Context, widgetId: Int): Int =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(pageKey(widgetId), PAGE_TASKS)
                .coerceIn(PAGE_TASKS, PAGE_GYM)

        fun setPage(context: Context, widgetId: Int, page: Int) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(pageKey(widgetId), page.coerceIn(PAGE_TASKS, PAGE_GYM))
                .apply()
        }

        /**
         * Returns the active Forge day. A manual pick is valid only for the
         * calendar day it was made on; after midnight it clears itself and
         * falls back to today's scheduled weekday.
         */
        fun resolveGymDayIndex(context: Context, today: LocalDate = LocalDate.now()): Int {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val todayKey = today.toString()
            val overrideDate = prefs.getString(KEY_GYM_OVERRIDE_DATE, null)
            if (overrideDate != null) {
                val overrideDay = prefs.getInt(KEY_GYM_OVERRIDE_DAY, -1)
                if (overrideDate == todayKey && overrideDay in GYM_DAY_RANGE) {
                    return overrideDay
                }
                prefs.edit()
                    .remove(KEY_GYM_OVERRIDE_DAY)
                    .remove(KEY_GYM_OVERRIDE_DATE)
                    .apply()
            }
            // Existing Forge data uses Monday=1 .. Sunday=7, matching planDayIndex.
            return planDayIndex(today)
        }

        fun saveGymOverride(
            context: Context,
            dayIndex: Int,
            today: LocalDate = LocalDate.now()
        ) {
            if (dayIndex !in GYM_DAY_RANGE) return
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_GYM_OVERRIDE_DAY, dayIndex)
                .putString(KEY_GYM_OVERRIDE_DATE, today.toString())
                .apply()
        }

        suspend fun renderAll(context: Context) {
            mutex.withLock {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, TodayTasksWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return

                val todayDate = LocalDate.now()
                val today = todayDate.toString()
                val database = TaskDatabase.get(context)
                val taskDao = database.taskDao()
                val healthDao = database.healthDao()

                val todayTasks = runCatching { taskDao.getTodayTasksForWidget(today) }.getOrDefault(emptyList())
                val overdue = runCatching { taskDao.getOverdueTasksForWidget(today) }.getOrDefault(emptyList())
                val doneToday = todayTasks.count { it.isCompleted }
                val hasAnyTasks = todayTasks.isNotEmpty() || overdue.isNotEmpty()

                // Forge stores weekly gym checkmarks with this same week key and
                // Monday..Sunday day indexes (1..7), so the widget stays in sync
                // with both checkbox writes and the app's own weekly reset.
                val dayIndex = resolveGymDayIndex(context, todayDate)
                val weekKey = currentWeekKey(todayDate)
                val todaysExercises = runCatching {
                    healthDao.getAllExercises()
                        .filter { it.dayIndex == dayIndex }
                }.getOrDefault(emptyList())
                val totalExercises = todaysExercises.size
                val doneExercises = todaysExercises.count { it.completedWeek == weekKey }
                val allExercisesDone = totalExercises > 0 && doneExercises == totalExercises
                val gymTitle = if (totalExercises == 0) {
                    "Rest Day"
                } else {
                    WidgetFormatting.workoutTitle(dayIndex)
                }
                val gymTitleWithArrow = "$gymTitle ▾"
                val weekday = WidgetFormatting.weekdayName(todayDate)

                val openTasks = openAppPending(context, "tasks?tab=0", REQUEST_OPEN_TASKS)
                val addTask = openAppPending(context, "tasks?tab=0&add=1", REQUEST_ADD_TASK)
                val openGym = openAppPending(context, "fitness", REQUEST_OPEN_GYM)
                val pickWorkout = workoutPickerPending(context)
                val finishGym = finishGymPending(context)

                val inkMuted = context.getColor(R.color.widget_ink_muted)
                val accent = context.getColor(R.color.widget_accent)
                val taskRows = buildTaskRows(todayTasks, overdue)
                val gymRows = buildGymRows(todaysExercises, weekKey)
                val rowRenderer = WidgetListRowRenderer(context)

                ids.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_today_tasks)
                    val page = pageFor(context, widgetId)
                    views.setDisplayedChild(R.id.widget_flipper, page)
                    views.setOnClickPendingIntent(
                        R.id.widget_tasks_root,
                        if (page == PAGE_GYM) openGym else openTasks
                    )
                    views.setOnClickPendingIntent(R.id.widget_page_tasks, openTasks)
                    views.setOnClickPendingIntent(R.id.widget_page_gym, openGym)
                    views.setOnClickPendingIntent(R.id.widget_tasks_add, addTask)

                    bindListAdapters(
                        context,
                        views,
                        widgetId,
                        taskRows,
                        gymRows,
                        weekKey,
                        rowRenderer
                    )

                    // Page 0 header + scrollable checklist.
                    views.setTextViewText(R.id.widget_tasks_count, "$doneToday/${todayTasks.size}")
                    views.setContentDescription(
                        R.id.widget_tasks_count,
                        "$doneToday of ${todayTasks.size} tasks complete"
                    )
                    if (hasAnyTasks) {
                        views.setViewVisibility(R.id.widget_tasks_empty, View.GONE)
                    } else {
                        views.setViewVisibility(R.id.widget_tasks_empty, View.VISIBLE)
                    }

                    // Page 1 header: phase pop-down + pill on the left, real weekday on the right.
                    views.setTextViewText(R.id.widget_gym_title, gymTitleWithArrow)
                    views.setContentDescription(
                        R.id.widget_gym_title,
                        "Choose workout day. Current: $gymTitle"
                    )
                    views.setOnClickPendingIntent(R.id.widget_gym_title, pickWorkout)
                    views.setTextViewText(R.id.widget_gym_count, "$doneExercises/$totalExercises")
                    views.setContentDescription(
                        R.id.widget_gym_count,
                        "$doneExercises of $totalExercises exercises complete"
                    )
                    views.setTextViewText(R.id.widget_gym_weekday, weekday)
                    if (totalExercises == 0) {
                        views.setTextViewText(
                            R.id.widget_gym_empty,
                            "Rest day · Tap ▾ to load a workout"
                        )
                        views.setViewVisibility(R.id.widget_gym_empty, View.VISIBLE)
                        views.setOnClickPendingIntent(R.id.widget_gym_empty, pickWorkout)
                    } else {
                        views.setViewVisibility(R.id.widget_gym_empty, View.GONE)
                    }

                    // Footer: all-done status and compact Finish all.
                    if (totalExercises == 0) {
                        views.setViewVisibility(R.id.widget_gym_footer_row, View.GONE)
                    } else {
                        views.setViewVisibility(R.id.widget_gym_footer_row, View.VISIBLE)
                        if (allExercisesDone) {
                            views.setViewVisibility(R.id.widget_gym_footer, View.VISIBLE)
                            views.setTextViewText(
                                R.id.widget_gym_footer,
                                "Done · $doneExercises/$totalExercises"
                            )
                            views.setTextColor(R.id.widget_gym_footer, accent)
                            views.setOnClickPendingIntent(R.id.widget_gym_footer, openGym)
                            views.setTextViewText(
                                R.id.widget_gym_footer_action,
                                "Synced with Forge"
                            )
                            views.setTextColor(R.id.widget_gym_footer_action, inkMuted)
                            views.setOnClickPendingIntent(R.id.widget_gym_footer_action, openGym)
                        } else {
                            views.setViewVisibility(R.id.widget_gym_footer, View.GONE)
                            views.setTextViewText(R.id.widget_gym_footer_action, "Finish all")
                            views.setTextColor(R.id.widget_gym_footer_action, accent)
                            views.setOnClickPendingIntent(
                                R.id.widget_gym_footer_action,
                                finishGym
                            )
                        }
                    }

                    // Subtle page dots double as tap-to-flip fallback.
                    for (dotPage in PAGE_TASKS..PAGE_GYM) {
                        val dotViewId = if (dotPage == PAGE_TASKS) {
                            R.id.widget_dot_view_0
                        } else {
                            R.id.widget_dot_view_1
                        }
                        val dotTouchId = if (dotPage == PAGE_TASKS) {
                            R.id.widget_dot_0
                        } else {
                            R.id.widget_dot_1
                        }
                        views.setInt(
                            dotViewId,
                            "setBackgroundResource",
                            if (dotPage == page) R.drawable.widget_glass_dot_active
                            else R.drawable.widget_glass_dot_inactive
                        )
                        views.setContentDescription(
                            dotTouchId,
                            if (dotPage == PAGE_TASKS) "Today's tasks" else "Daily Gym"
                        )
                        views.setOnClickPendingIntent(
                            dotTouchId,
                            switchPagePending(context, widgetId, dotPage)
                        )
                    }

                    manager.updateAppWidget(widgetId, views)
                }

                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_tasks_list)
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_gym_list)
            }
        }

        private fun bindListAdapters(
            context: Context,
            views: RemoteViews,
            widgetId: Int,
            taskRows: List<WidgetListRow>,
            gymRows: List<WidgetListRow>,
            weekKey: String,
            renderer: WidgetListRowRenderer
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setRemoteAdapter(
                    R.id.widget_tasks_list,
                    collectionItems(taskRows, weekKey, renderer)
                )
                views.setRemoteAdapter(
                    R.id.widget_gym_list,
                    collectionItems(gymRows, weekKey, renderer)
                )
            } else {
                views.setRemoteAdapter(
                    R.id.widget_tasks_list,
                    listServiceIntent(context, widgetId, TodayWidgetListService.MODE_TASKS)
                )
                views.setRemoteAdapter(
                    R.id.widget_gym_list,
                    listServiceIntent(context, widgetId, TodayWidgetListService.MODE_GYM)
                )
            }
            views.setPendingIntentTemplate(
                R.id.widget_tasks_list,
                listTemplatePending(context, widgetId, TodayWidgetListService.MODE_TASKS)
            )
            views.setPendingIntentTemplate(
                R.id.widget_gym_list,
                listTemplatePending(context, widgetId, TodayWidgetListService.MODE_GYM)
            )
        }

        private fun collectionItems(
            rows: List<WidgetListRow>,
            weekKey: String,
            renderer: WidgetListRowRenderer
        ): RemoteViews.RemoteCollectionItems {
            val builder = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(false)
                .setViewTypeCount(1)
            rows.forEachIndexed { index, row ->
                builder.addItem(index.toLong(), renderer.render(row, weekKey))
            }
            return builder.build()
        }

        private fun listServiceIntent(context: Context, widgetId: Int, mode: String): Intent =
            Intent(context, TodayWidgetListService::class.java).apply {
                data = Uri.parse("mypersonalos-widget://list/$widgetId/$mode")
                putExtra(TodayWidgetListService.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(TodayWidgetListService.EXTRA_LIST_MODE, mode)
            }

        private fun listTemplatePending(
            context: Context,
            widgetId: Int,
            mode: String
        ): PendingIntent {
            val isGym = mode == TodayWidgetListService.MODE_GYM
            val intent = Intent(context, TaskWidgetActionReceiver::class.java).apply {
                action = if (isGym) ACTION_TOGGLE_GYM_EXERCISE else ACTION_TOGGLE_TASK
                data = Uri.parse("mypersonalos-widget://list-click/$widgetId/$mode")
            }
            // Collection fill-in intents supply each row's id, so the shared
            // template must stay mutable. It targets our explicit, non-exported
            // receiver and carries a unique data URI per widget + list.
            return PendingIntent.getBroadcast(
                context,
                if (isGym) REQUEST_LIST_TEMPLATE_GYM else REQUEST_LIST_TEMPLATE_TASKS,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        }

        private fun switchPagePending(
            context: Context,
            widgetId: Int,
            page: Int
        ): PendingIntent {
            val intent = Intent(context, TaskWidgetActionReceiver::class.java).apply {
                action = ACTION_SWITCH_PAGE
                putExtra(EXTRA_APPWIDGET_ID, widgetId)
                putExtra(EXTRA_PAGE, page)
                data = Uri.parse("mypersonalos-widget://page/$widgetId/$page")
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_SWITCH_PAGE + page,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun workoutPickerPending(context: Context): PendingIntent {
            val intent = Intent(context, WidgetWorkoutPickerActivity::class.java).apply {
                data = Uri.parse("mypersonalos-widget://gym/picker")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_GYM_PICKER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun finishGymPending(context: Context): PendingIntent {
            val intent = Intent(context, TaskWidgetActionReceiver::class.java).apply {
                action = ACTION_FINISH_GYM_DAY
                data = Uri.parse("mypersonalos-widget://gym/finish")
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_FINISH_GYM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openAppPending(context: Context, route: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_NAVIGATION_ROUTE, route)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

package com.rakshith.mypersonalos.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.rakshith.mypersonalos.MainActivity
import com.rakshith.mypersonalos.R
import com.rakshith.mypersonalos.ui.common.formatTime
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

        private const val ROW_COUNT = 4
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
        private const val REQUEST_TOGGLE_TASK = 4510
        private const val REQUEST_TOGGLE_GYM = 4520
        private const val REQUEST_SWITCH_PAGE = 4530
        private const val REQUEST_FINISH_GYM = 4540

        private val REFRESH_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED
        )

        private val taskRowIds = intArrayOf(
            R.id.widget_task_row_1,
            R.id.widget_task_row_2,
            R.id.widget_task_row_3,
            R.id.widget_task_row_4
        )
        private val taskTitleIds = intArrayOf(
            R.id.widget_task_1,
            R.id.widget_task_2,
            R.id.widget_task_3,
            R.id.widget_task_4
        )
        private val taskMetaIds = intArrayOf(
            R.id.widget_task_meta_1,
            R.id.widget_task_meta_2,
            R.id.widget_task_meta_3,
            R.id.widget_task_meta_4
        )
        private val taskCheckIds = intArrayOf(
            R.id.widget_check_1,
            R.id.widget_check_2,
            R.id.widget_check_3,
            R.id.widget_check_4
        )
        private val gymRowIds = intArrayOf(
            R.id.widget_gym_row_1,
            R.id.widget_gym_row_2,
            R.id.widget_gym_row_3,
            R.id.widget_gym_row_4
        )
        private val gymNameIds = intArrayOf(
            R.id.widget_gym_name_1,
            R.id.widget_gym_name_2,
            R.id.widget_gym_name_3,
            R.id.widget_gym_name_4
        )
        private val gymMetaIds = intArrayOf(
            R.id.widget_gym_meta_1,
            R.id.widget_gym_meta_2,
            R.id.widget_gym_meta_3,
            R.id.widget_gym_meta_4
        )
        private val gymCheckIds = intArrayOf(
            R.id.widget_gym_check_1,
            R.id.widget_gym_check_2,
            R.id.widget_gym_check_3,
            R.id.widget_gym_check_4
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

                // Today's open tasks lead, then anything overdue, then finished items.
                val displayTasks = buildList {
                    addAll(todayTasks.filterNot { it.isCompleted })
                    addAll(overdue)
                    addAll(todayTasks.filter { it.isCompleted })
                }.take(ROW_COUNT)

                // Forge stores weekly gym checkmarks with this same week key and
                // Monday..Sunday day indexes (1..7), so the widget stays in sync
                // with both checkbox writes and the app's own weekly reset.
                val dayIndex = resolveGymDayIndex(context, todayDate)
                val weekKey = currentWeekKey(todayDate)
                val todaysExercises = runCatching {
                    healthDao.getAllExercises()
                        .filter { it.dayIndex == dayIndex }
                        .sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
                }.getOrDefault(emptyList())
                val totalExercises = todaysExercises.size
                val doneExercises = todaysExercises.count { it.completedWeek == weekKey }
                val displayExercises = buildList {
                    addAll(todaysExercises.filterNot { it.completedWeek == weekKey })
                    addAll(todaysExercises.filter { it.completedWeek == weekKey })
                }.take(ROW_COUNT)
                val allExercisesDone = totalExercises > 0 && doneExercises == totalExercises
                val overflowExercises = (totalExercises - ROW_COUNT).coerceAtLeast(0)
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

                val ink = context.getColor(R.color.widget_ink)
                val inkMuted = context.getColor(R.color.widget_ink_muted)
                val accent = context.getColor(R.color.widget_accent)
                val expense = context.getColor(R.color.widget_expense)
                val onAccent = context.getColor(R.color.widget_on_accent)
                val gymCheckInk = 0xFF1F1F1F.toInt()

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

                    // Page 0 header + checklist.
                    views.setTextViewText(R.id.widget_tasks_count, "$doneToday/${todayTasks.size}")
                    views.setContentDescription(
                        R.id.widget_tasks_count,
                        "$doneToday of ${todayTasks.size} tasks complete"
                    )
                    if (displayTasks.isEmpty()) {
                        views.setViewVisibility(R.id.widget_tasks_empty, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_tasks_empty, View.GONE)
                    }

                    taskRowIds.forEachIndexed { index, rowId ->
                        val task = displayTasks.getOrNull(index)
                        if (task == null) {
                            views.setViewVisibility(rowId, View.GONE)
                            return@forEachIndexed
                        }
                        views.setViewVisibility(rowId, View.VISIBLE)
                        val titleId = taskTitleIds[index]
                        val metaId = taskMetaIds[index]
                        val checkId = taskCheckIds[index]
                        val isOverdue = task.scheduledDate < today
                        val time = formatTime(task.scheduledMinute)
                        val meta = when {
                            isOverdue && time.isNotBlank() -> "Overdue · $time"
                            isOverdue -> "Overdue"
                            else -> time
                        }

                        views.setTextViewText(titleId, task.title)
                        views.setTextColor(titleId, if (task.isCompleted) inkMuted else ink)
                        views.setTextViewText(metaId, meta)
                        views.setTextColor(metaId, if (isOverdue) expense else inkMuted)
                        views.setViewVisibility(metaId, if (meta.isBlank()) View.GONE else View.VISIBLE)

                        views.setTextViewText(checkId, if (task.isCompleted) "✓" else "")
                        views.setInt(
                            checkId,
                            "setBackgroundResource",
                            if (task.isCompleted) R.drawable.widget_glass_check_on
                            else R.drawable.widget_glass_check_off
                        )
                        views.setTextColor(checkId, onAccent)
                        views.setContentDescription(
                            checkId,
                            if (task.isCompleted) "Mark ${task.title} as not done"
                            else "Mark ${task.title} as done"
                        )
                        views.setOnClickPendingIntent(rowId, openTasks)
                        views.setOnClickPendingIntent(
                            checkId,
                            togglePending(
                                context = context,
                                action = ACTION_TOGGLE_TASK,
                                extraKey = EXTRA_TASK_ID,
                                id = task.id,
                                scheme = "task",
                                requestCode = REQUEST_TOGGLE_TASK
                            )
                        )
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
                    if (displayExercises.isEmpty()) {
                        views.setTextViewText(
                            R.id.widget_gym_empty,
                            "Rest day · Tap ▾ to load a workout"
                        )
                        views.setViewVisibility(R.id.widget_gym_empty, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_gym_empty, View.GONE)
                    }

                    gymRowIds.forEachIndexed { index, rowId ->
                        val exercise = displayExercises.getOrNull(index)
                        if (exercise == null) {
                            views.setViewVisibility(rowId, View.GONE)
                            return@forEachIndexed
                        }
                        views.setViewVisibility(rowId, View.VISIBLE)
                        val isDone = exercise.completedWeek == weekKey
                        val nameId = gymNameIds[index]
                        val metaId = gymMetaIds[index]
                        val checkId = gymCheckIds[index]
                        val meta = gymMeta(exercise.sets, exercise.reps)

                        views.setTextViewText(nameId, exercise.name)
                        views.setTextColor(nameId, if (isDone) inkMuted else ink)
                        views.setTextViewText(metaId, meta)
                        views.setTextColor(metaId, inkMuted)

                        views.setTextViewText(checkId, if (isDone) "✓" else "")
                        views.setInt(
                            checkId,
                            "setBackgroundResource",
                            if (isDone) R.drawable.widget_glass_gym_on
                            else R.drawable.widget_glass_check_off
                        )
                        views.setTextColor(checkId, gymCheckInk)
                        views.setContentDescription(
                            checkId,
                            if (isDone) "Mark ${exercise.name} as not done"
                            else "Mark ${exercise.name} as done"
                        )
                        views.setOnClickPendingIntent(rowId, openGym)
                        views.setOnClickPendingIntent(
                            checkId,
                            togglePending(
                                context = context,
                                action = ACTION_TOGGLE_GYM_EXERCISE,
                                extraKey = EXTRA_EXERCISE_ID,
                                id = exercise.id,
                                scheme = "exercise",
                                requestCode = REQUEST_TOGGLE_GYM
                            )
                        )
                    }

                    // Footer: overflow hint, all-done status and compact Finish all.
                    if (totalExercises == 0) {
                        views.setViewVisibility(R.id.widget_gym_footer_row, View.GONE)
                    } else {
                        views.setViewVisibility(R.id.widget_gym_footer_row, View.VISIBLE)
                        val footerLeft = when {
                            allExercisesDone && overflowExercises > 0 ->
                                "Done · $doneExercises/$totalExercises · +$overflowExercises more"
                            allExercisesDone -> "Done · $doneExercises/$totalExercises"
                            overflowExercises > 0 -> "+$overflowExercises more"
                            else -> ""
                        }
                        if (footerLeft.isEmpty()) {
                            views.setViewVisibility(R.id.widget_gym_footer, View.GONE)
                        } else {
                            views.setViewVisibility(R.id.widget_gym_footer, View.VISIBLE)
                            views.setTextViewText(R.id.widget_gym_footer, footerLeft)
                            views.setTextColor(R.id.widget_gym_footer, accent)
                            views.setOnClickPendingIntent(R.id.widget_gym_footer, openGym)
                        }
                        if (allExercisesDone) {
                            views.setTextViewText(
                                R.id.widget_gym_footer_action,
                                "Synced with Forge"
                            )
                            views.setTextColor(R.id.widget_gym_footer_action, inkMuted)
                            views.setOnClickPendingIntent(R.id.widget_gym_footer_action, openGym)
                        } else {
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
            }
        }

        private fun gymMeta(sets: String, reps: String): String {
            fun clean(value: String): String {
                val trimmed = value.trim()
                return if (
                    trimmed.isEmpty() || trimmed == "—" || trimmed == "–" || trimmed == "-"
                ) {
                    ""
                } else {
                    trimmed
                }
            }
            val parts = listOf(clean(sets), clean(reps)).filter { it.isNotEmpty() }
            return if (parts.isEmpty()) "Recovery" else parts.joinToString(" × ")
        }

        private fun togglePending(
            context: Context,
            action: String,
            extraKey: String,
            id: String,
            scheme: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, TaskWidgetActionReceiver::class.java).apply {
                this.action = action
                putExtra(extraKey, id)
                data = Uri.parse("mypersonalos-widget://$scheme/${Uri.encode(id)}")
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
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

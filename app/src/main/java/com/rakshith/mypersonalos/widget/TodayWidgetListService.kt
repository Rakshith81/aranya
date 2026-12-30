package com.rakshith.mypersonalos.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.rakshith.mypersonalos.R
import com.rakshith.mypersonalos.ui.common.formatTime
import com.rakshith.mypersonalos.ui.health.currentWeekKey
import com.rakshith.mypersonalos.ui.health.data.WorkoutExerciseEntity
import com.rakshith.mypersonalos.ui.tasks.data.TaskDatabase
import com.rakshith.mypersonalos.ui.tasks.data.TaskEntity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking

/**
 * Backs the two scrollable widget lists (Today's tasks and Daily Gym) on
 * Android 11 and below. On Android 12+ the provider passes the same rows
 * inline via RemoteCollectionItems so static widget updates are applied
 * together with the lists.
 */
class TodayWidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val mode = intent.getStringExtra(EXTRA_LIST_MODE) ?: MODE_TASKS
        val widgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return TodayWidgetListFactory(applicationContext, mode, widgetId)
    }

    companion object {
        const val EXTRA_LIST_MODE = "list_mode"
        const val EXTRA_APPWIDGET_ID = "appWidgetId"
        const val MODE_TASKS = "tasks"
        const val MODE_GYM = "gym"
    }
}

internal sealed interface WidgetListRow {
    data class Task(val task: TaskEntity, val overdue: Boolean) : WidgetListRow
    data class Exercise(val exercise: WorkoutExerciseEntity) : WidgetListRow
}

internal fun buildTaskRows(
    todayTasks: List<TaskEntity>,
    overdue: List<TaskEntity>
): List<WidgetListRow> = buildList {
    todayTasks.filterNot { it.isCompleted }
        .forEach { add(WidgetListRow.Task(it, overdue = false)) }
    overdue.forEach { add(WidgetListRow.Task(it, overdue = true)) }
    todayTasks.filter { it.isCompleted }
        .forEach { add(WidgetListRow.Task(it, overdue = false)) }
}

internal fun buildGymRows(
    exercises: List<WorkoutExerciseEntity>,
    weekKey: String
): List<WidgetListRow> {
    val sorted = exercises.sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
    return buildList {
        sorted.filterNot { it.completedWeek == weekKey }
            .forEach { add(WidgetListRow.Exercise(it)) }
        sorted.filter { it.completedWeek == weekKey }
            .forEach { add(WidgetListRow.Exercise(it)) }
    }
}

internal class WidgetListRowRenderer(context: Context) {
    private val packageName = context.packageName
    private val ink = context.getColor(R.color.widget_ink)
    private val inkMuted = context.getColor(R.color.widget_ink_muted)
    private val expense = context.getColor(R.color.widget_expense)
    private val onAccent = context.getColor(R.color.widget_on_accent)
    private val gymCheckInk = 0xFF1F1F1F.toInt()

    fun render(row: WidgetListRow, weekKey: String): RemoteViews {
        val views = RemoteViews(packageName, R.layout.widget_glass_list_item)
        val fillIn = when (row) {
            is WidgetListRow.Task -> {
                bindTask(views, row)
                Intent().apply {
                    action = TodayTasksWidgetProvider.ACTION_TOGGLE_TASK
                    putExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID, row.task.id)
                }
            }

            is WidgetListRow.Exercise -> {
                bindExercise(views, row.exercise, weekKey)
                Intent().apply {
                    action = TodayTasksWidgetProvider.ACTION_TOGGLE_GYM_EXERCISE
                    putExtra(TodayTasksWidgetProvider.EXTRA_EXERCISE_ID, row.exercise.id)
                }
            }
        }
        views.setOnClickFillInIntent(R.id.widget_glass_item_root, fillIn)
        return views
    }

    private fun bindTask(views: RemoteViews, row: WidgetListRow.Task) {
        val task = row.task
        val metaId = R.id.widget_glass_item_meta
        val time = formatTime(task.scheduledMinute)
        val meta = when {
            row.overdue && time.isNotBlank() -> "Overdue · $time"
            row.overdue -> "Overdue"
            else -> time
        }

        views.setTextViewText(R.id.widget_glass_item_title, task.title)
        views.setTextColor(R.id.widget_glass_item_title, if (task.isCompleted) inkMuted else ink)
        views.setTextViewText(metaId, meta)
        views.setTextColor(metaId, if (row.overdue) expense else inkMuted)
        views.setViewVisibility(metaId, if (meta.isBlank()) View.GONE else View.VISIBLE)

        val checkId = R.id.widget_glass_item_check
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
    }

    private fun bindExercise(
        views: RemoteViews,
        exercise: WorkoutExerciseEntity,
        weekKey: String
    ) {
        val isDone = exercise.completedWeek == weekKey
        views.setTextViewText(R.id.widget_glass_item_title, exercise.name)
        views.setTextColor(
            R.id.widget_glass_item_title,
            if (isDone) inkMuted else ink
        )
        views.setTextViewText(
            R.id.widget_glass_item_meta,
            gymMeta(exercise.sets, exercise.reps)
        )
        views.setTextColor(R.id.widget_glass_item_meta, inkMuted)
        views.setViewVisibility(R.id.widget_glass_item_meta, View.VISIBLE)

        val checkId = R.id.widget_glass_item_check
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
}

private class TodayWidgetListFactory(
    private val context: Context,
    private val mode: String,
    @Suppress("unused") private val widgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private val renderer = WidgetListRowRenderer(context)

    @Volatile
    private var rows: List<WidgetListRow> = emptyList()

    @Volatile
    private var weekKey: String = currentWeekKey(LocalDate.now())

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val todayDate = LocalDate.now()
        val todayKey = todayDate.toString()
        weekKey = currentWeekKey(todayDate)
        val database = TaskDatabase.get(context)

        rows = runCatching {
            runBlocking {
                when (mode) {
                    TodayWidgetListService.MODE_GYM -> {
                        val dayIndex = TodayTasksWidgetProvider.resolveGymDayIndex(context, todayDate)
                        val exercises = database.healthDao()
                            .getAllExercises()
                            .filter { it.dayIndex == dayIndex }
                        buildGymRows(exercises, weekKey)
                    }

                    else -> {
                        val taskDao = database.taskDao()
                        buildTaskRows(
                            todayTasks = taskDao.getTodayTasksForWidget(todayKey),
                            overdue = taskDao.getOverdueTasksForWidget(todayKey)
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews? {
        val row = rows.getOrNull(position) ?: return null
        return renderer.render(row, weekKey)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}

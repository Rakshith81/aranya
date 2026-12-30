package com.rakshith.mypersonalos.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rakshith.mypersonalos.ui.health.currentWeekKey
import com.rakshith.mypersonalos.ui.tasks.TaskReminderScheduler
import com.rakshith.mypersonalos.ui.tasks.data.TaskDatabase
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != TodayTasksWidgetProvider.ACTION_TOGGLE_TASK &&
            action != TodayTasksWidgetProvider.ACTION_TOGGLE_GYM_EXERCISE &&
            action != TodayTasksWidgetProvider.ACTION_FINISH_GYM_DAY &&
            action != TodayTasksWidgetProvider.ACTION_SWITCH_PAGE
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    TodayTasksWidgetProvider.ACTION_TOGGLE_TASK -> {
                        val taskId = intent.getStringExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID)
                        if (taskId != null) {
                            runCatching {
                                val dao = TaskDatabase.get(appContext).taskDao()
                                dao.getTask(taskId)?.let { task ->
                                    val completed = !task.isCompleted
                                    dao.setCompleted(
                                        taskId,
                                        completed,
                                        if (completed) System.currentTimeMillis() else null
                                    )
                                    if (completed) {
                                        TaskReminderScheduler.cancel(appContext, taskId)
                                    } else {
                                        TaskReminderScheduler.schedule(
                                            appContext,
                                            task.copy(isCompleted = false, completedAtMillis = null)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    TodayTasksWidgetProvider.ACTION_TOGGLE_GYM_EXERCISE -> {
                        val exerciseId =
                            intent.getStringExtra(TodayTasksWidgetProvider.EXTRA_EXERCISE_ID)
                        if (exerciseId != null) {
                            runCatching {
                                val dao = TaskDatabase.get(appContext).healthDao()
                                val exercise = dao.getAllExercises()
                                    .firstOrNull { it.id == exerciseId }
                                if (exercise != null) {
                                    val weekKey = currentWeekKey()
                                    val nextWeek =
                                        if (exercise.completedWeek == weekKey) null else weekKey
                                    dao.setExerciseWeek(exerciseId, nextWeek)
                                }
                            }
                        }
                    }

                    TodayTasksWidgetProvider.ACTION_FINISH_GYM_DAY -> {
                        runCatching {
                            val today = LocalDate.now()
                            val activeDay =
                                TodayTasksWidgetProvider.resolveGymDayIndex(appContext, today)
                            val weekKey = currentWeekKey(today)
                            val dao = TaskDatabase.get(appContext).healthDao()
                            dao.getAllExercises()
                                .filter { it.dayIndex == activeDay && it.completedWeek != weekKey }
                                .forEach { exercise ->
                                    dao.setExerciseWeek(exercise.id, weekKey)
                                }
                        }
                    }

                    TodayTasksWidgetProvider.ACTION_SWITCH_PAGE -> {
                        val widgetId = intent.getIntExtra(
                            TodayTasksWidgetProvider.EXTRA_APPWIDGET_ID,
                            AppWidgetManager.INVALID_APPWIDGET_ID
                        )
                        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            TodayTasksWidgetProvider.setPage(
                                appContext,
                                widgetId,
                                intent.getIntExtra(TodayTasksWidgetProvider.EXTRA_PAGE, 0)
                            )
                        }
                    }
                }
                runCatching { TodayTasksWidgetProvider.renderAll(appContext) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

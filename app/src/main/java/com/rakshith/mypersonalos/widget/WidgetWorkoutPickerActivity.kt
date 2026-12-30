package com.rakshith.mypersonalos.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakshith.mypersonalos.ui.health.WorkoutDays
import com.rakshith.mypersonalos.ui.health.data.WorkoutExerciseEntity
import com.rakshith.mypersonalos.ui.tasks.data.TaskDatabase
import com.rakshith.mypersonalos.ui.theme.AranyaTheme
import java.time.LocalDate

/**
 * Transparent picker launched from the gym widget header. Picking a phase
 * overrides today's scheduled split until the next calendar day.
 */
class WidgetWorkoutPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        setContent {
            AranyaTheme {
                WorkoutPickerDialog(
                    loadExercises = {
                        runCatching {
                            TaskDatabase.get(appContext).healthDao().getAllExercises()
                        }.getOrDefault(emptyList())
                    },
                    resolveActiveDay = {
                        TodayTasksWidgetProvider.resolveGymDayIndex(appContext, LocalDate.now())
                    },
                    onPick = { dayIndex, today ->
                        TodayTasksWidgetProvider.saveGymOverride(appContext, dayIndex, today)
                        TodayTasksWidgetProvider.updateAll(appContext)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@Composable
private fun WorkoutPickerDialog(
    loadExercises: suspend () -> List<WorkoutExerciseEntity>,
    resolveActiveDay: () -> Int,
    onPick: (dayIndex: Int, today: LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val activeDay = remember { resolveActiveDay() }
    var exercises by remember { mutableStateOf<List<WorkoutExerciseEntity>?>(null) }

    LaunchedEffect(Unit) {
        exercises = loadExercises()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        title = {
            Column {
                Text(
                    text = "Choose workout",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${WidgetFormatting.weekdayName(today)} · resets to today's plan tomorrow",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                WorkoutDays.forEach { day ->
                    val selected = day.index == activeDay
                    val count = exercises?.count { it.dayIndex == day.index }
                    val subtitle = buildString {
                        append(day.focus)
                        if (count != null) {
                            append(" · ")
                            append(count)
                            append(if (count == 1) " exercise" else " exercises")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onPick(day.index, today) }
                            .padding(horizontal = 4.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = WidgetFormatting.workoutTitle(day.index),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

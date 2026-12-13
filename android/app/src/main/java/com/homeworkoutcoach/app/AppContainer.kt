package com.homeworkoutcoach.app

import android.app.Application
import android.content.Context
import com.homeworkoutcoach.app.data.AuthRepository
import com.homeworkoutcoach.app.data.BodyRepository
import com.homeworkoutcoach.app.data.FocusRepository
import com.homeworkoutcoach.app.data.GoalRepository
import com.homeworkoutcoach.app.data.ReflectionRepository
import com.homeworkoutcoach.app.data.HabitRepository
import com.homeworkoutcoach.app.data.JournalRepository
import com.homeworkoutcoach.app.data.RoutineRepository
import com.homeworkoutcoach.app.data.TaskRepository
import com.homeworkoutcoach.app.focus.AndroidFocusAlarms
import com.homeworkoutcoach.app.focus.FocusSessions
import com.homeworkoutcoach.app.data.DataExporter
import com.homeworkoutcoach.app.data.DataImporter
import com.homeworkoutcoach.app.data.DataStoreSettingsRepository
import com.homeworkoutcoach.app.data.FirebaseAuthRepository
import com.homeworkoutcoach.app.data.SettingsRepository
import com.homeworkoutcoach.app.data.TrainingRepository
import com.homeworkoutcoach.app.data.room.RoomBodyRepository
import com.homeworkoutcoach.app.data.room.RoomFocusRepository
import com.homeworkoutcoach.app.data.room.RoomGoalRepository
import com.homeworkoutcoach.app.data.room.RoomReflectionRepository
import com.homeworkoutcoach.app.data.room.RoomHabitRepository
import com.homeworkoutcoach.app.data.room.RoomJournalRepository
import com.homeworkoutcoach.app.data.room.RoomRoutineRepository
import com.homeworkoutcoach.app.data.room.RoomTaskRepository
import com.homeworkoutcoach.app.data.room.RoomTrainingRepository
import com.homeworkoutcoach.app.data.room.TrainingDatabase
import com.homeworkoutcoach.app.plan.PlanActions
import com.homeworkoutcoach.engine.ConcernMapper
import com.homeworkoutcoach.engine.KeywordConcernMapper
import com.homeworkoutcoach.engine.Library
import com.homeworkoutcoach.engine.Planner
import com.homeworkoutcoach.app.reminders.HabitReminders
import com.homeworkoutcoach.app.reminders.TaskReminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** App-wide singletons, built once. Plain constructor wiring; no DI framework needed at this size. */
class AppContainer(private val context: Context) {
    val library: Library by lazy { Library.default }
    val planner: Planner by lazy { Planner(library) }
    val settings: SettingsRepository by lazy { DataStoreSettingsRepository.create(context) }
    private val database: TrainingDatabase by lazy { TrainingDatabase.create(context) }
    val training: TrainingRepository by lazy { RoomTrainingRepository(database) }
    val body: BodyRepository by lazy { RoomBodyRepository(database) }
    val habits: HabitRepository by lazy { RoomHabitRepository(database) }
    val tasks: TaskRepository by lazy { RoomTaskRepository(database) }
    val routines: RoutineRepository by lazy { RoomRoutineRepository(database) }
    val journal: JournalRepository by lazy { RoomJournalRepository(database) }
    val goals: GoalRepository by lazy { RoomGoalRepository(database) }
    val focus: FocusRepository by lazy { RoomFocusRepository(database) }
    val build: com.homeworkoutcoach.app.data.BuildRepository by lazy { com.homeworkoutcoach.app.data.room.RoomBuildRepository(database) }
    val reflections: ReflectionRepository by lazy { RoomReflectionRepository(database) }
    val focusSessions: FocusSessions by lazy { FocusSessions(settings, focus, AndroidFocusAlarms(context)) }
    val concerns: ConcernMapper by lazy { KeywordConcernMapper(library) }
    val actions: PlanActions by lazy { PlanActions(settings, training, concerns, body, habits, tasks, routines, journal, goals, focus, reflections, build = build) }
    val auth: AuthRepository by lazy { FirebaseAuthRepository(context) }
    val exporter: DataExporter by lazy { DataExporter(library, settings, training, body, auth, habits = habits, tasks = tasks, routines = routines, journal = journal, goals = goals, focus = focus, reflections = reflections, build = build) }
    val importer: DataImporter by lazy { DataImporter(settings, training, body, habits, tasks, routines, journal, goals, focus, reflections, build) }
}

class HomeWorkoutCoachApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Keep the habit reminder alarms matching the habits: at start, and whenever a habit is saved, removed or restored.
        val reminders = HabitReminders(this)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.habits.habits().collect { reminders.sync(it) }
        }
        // The same for tasks that have a time.
        val taskReminders = TaskReminders(this)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.tasks.tasks().collect { taskReminders.sync(it) }
        }
        // The scroll guard, if it is set up and Android is not running it (Wick's process was started again).
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            com.homeworkoutcoach.app.build.ScrollGuard.startIfReady(this@HomeWorkoutCoachApp, container.settings.settings.first().scrollApps)
        }
    }
}

package com.homeworkoutcoach.app.data.memory

import android.app.Activity
import com.homeworkoutcoach.app.data.Account
import com.homeworkoutcoach.app.data.AuthRepository
import com.homeworkoutcoach.app.data.BodyRepository
import com.homeworkoutcoach.app.data.BodyWeight
import com.homeworkoutcoach.app.data.DeleteResult
import com.homeworkoutcoach.app.data.FocusRepository
import com.homeworkoutcoach.app.data.GoalRepository
import com.homeworkoutcoach.app.data.HabitRepository
import com.homeworkoutcoach.app.data.JournalRepository
import com.homeworkoutcoach.app.data.ReflectionRepository
import com.homeworkoutcoach.app.data.RoutineRepository
import com.homeworkoutcoach.app.data.SettingsRepository
import com.homeworkoutcoach.app.data.SignInResult
import com.homeworkoutcoach.app.data.StoredHabit
import com.homeworkoutcoach.app.data.TaskRepository
import com.homeworkoutcoach.app.data.TrainingRepository
import com.homeworkoutcoach.app.data.UserSettings
import com.homeworkoutcoach.app.data.Workout
import com.homeworkoutcoach.engine.ExerciseState
import com.homeworkoutcoach.engine.FocusSession
import com.homeworkoutcoach.engine.Goal
import com.homeworkoutcoach.engine.JournalEntry
import com.homeworkoutcoach.engine.Routine
import com.homeworkoutcoach.engine.RoutineDone
import com.homeworkoutcoach.engine.Routines
import com.homeworkoutcoach.engine.Task
import com.homeworkoutcoach.engine.WeeklyReflection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/** In-memory fakes for tests and previews. They pass the same contract tests as the real stores. */
class InMemorySettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)

    override val settings: StateFlow<UserSettings> = state

    override suspend fun update(transform: (UserSettings) -> UserSettings) = state.update(transform)

    override suspend fun reset() {
        state.value = UserSettings()
    }
}

class InMemoryTrainingRepository : TrainingRepository {
    private val states = MutableStateFlow<Map<String, ExerciseState>>(emptyMap())
    private val swaps = MutableStateFlow<Map<String, String>>(emptyMap())
    private val workouts = MutableStateFlow<List<Workout>>(emptyList())
    private var nextId = 1L

    override fun exerciseStates(): Flow<Map<String, ExerciseState>> = states

    override suspend fun putExerciseStates(states: Map<String, ExerciseState>) = this.states.update { it + states }

    override suspend fun clearExerciseStates() {
        states.value = emptyMap()
    }

    override fun swaps(): Flow<Map<String, String>> = swaps

    override suspend fun setSwap(baseId: String, chosenId: String?) = swaps.update {
        if (chosenId == null || chosenId == baseId) it - baseId else it + (baseId to chosenId)
    }

    override fun workouts(): Flow<List<Workout>> = workouts

    override suspend fun saveWorkout(workout: Workout, nextStates: Map<String, ExerciseState>): Long {
        val saved = workout.copy(id = nextId++)
        workouts.update { list -> (list + saved).sortedWith(compareBy({ it.dateMillis }, { it.id })) }
        putExerciseStates(nextStates)
        return saved.id
    }

    override suspend fun updateWorkout(workout: Workout, nextStates: Map<String, ExerciseState>) {
        workouts.update { list -> list.map { if (it.id == workout.id) workout else it } }
        putExerciseStates(nextStates)
    }

    override suspend fun wipe() {
        states.value = emptyMap()
        swaps.value = emptyMap()
        workouts.value = emptyList()
    }
}

/** Fake sign-in for tests and previews: [nextResult] is what the next sign-in returns. */
class InMemoryAuthRepository(initial: Account? = null) : AuthRepository {
    private val state = MutableStateFlow(initial)
    override val account: StateFlow<Account?> = state
    var nextResult: SignInResult = SignInResult.SignedIn(Account("asha@gmail.com", "Asha Rao"))

    override suspend fun signInWithGoogle(activity: Activity): SignInResult {
        val r = nextResult
        if (r is SignInResult.SignedIn) state.value = r.account
        return r
    }

    override suspend fun signOut() {
        state.value = null
    }

    /** What the next delete returns. */
    var nextDelete: DeleteResult = DeleteResult.Deleted

    override suspend fun deleteAccount(activity: Activity): DeleteResult {
        if (state.value == null) return DeleteResult.NotSignedIn
        val r = nextDelete
        if (r == DeleteResult.Deleted) state.value = null
        return r
    }
}

class InMemoryBodyRepository : BodyRepository {
    private val state = MutableStateFlow<List<BodyWeight>>(emptyList())
    private var nextId = 1L

    override fun weights(): Flow<List<BodyWeight>> = state

    override suspend fun add(entry: BodyWeight): Long {
        val saved = entry.copy(id = nextId++)
        state.update { list -> (list + saved).sortedWith(compareBy({ it.dateMillis }, { it.id })) }
        return saved.id
    }

    override suspend fun delete(id: Long) = state.update { list -> list.filterNot { it.id == id } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryHabitRepository : HabitRepository {
    private val habits = MutableStateFlow<List<StoredHabit>>(emptyList())
    private val entries = MutableStateFlow<Map<String, Map<LocalDate, Int>>>(emptyMap())

    override fun habits(): Flow<List<StoredHabit>> = habits

    override fun entries(): Flow<Map<String, Map<LocalDate, Int>>> = entries

    override suspend fun save(habit: StoredHabit) = habits.update { list ->
        (list.filterNot { it.habit.id == habit.habit.id } + habit).sortedWith(compareBy({ it.position }, { it.habit.name }, { it.habit.id }))
    }

    override suspend fun delete(id: String) {
        habits.update { list -> list.filterNot { it.habit.id == id } }
        entries.update { it - id }
    }

    override suspend fun setAmount(habitId: String, date: LocalDate, amount: Int) = entries.update {
        it + (habitId to ((it[habitId] ?: emptyMap()) + (date to amount.coerceAtLeast(0))))
    }

    override suspend fun clearAmount(habitId: String, date: LocalDate) = entries.update {
        val left = (it[habitId] ?: emptyMap()) - date
        if (left.isEmpty()) it - habitId else it + (habitId to left)
    }

    override suspend fun wipe() {
        habits.value = emptyList()
        entries.value = emptyMap()
    }
}

class InMemoryTaskRepository : TaskRepository {
    private val state = MutableStateFlow<List<Task>>(emptyList())

    override fun tasks(): Flow<List<Task>> = state

    override suspend fun save(task: Task) = state.update { list ->
        (list.filterNot { it.id == task.id } + task).sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id }))
    }

    override suspend fun delete(id: String) = state.update { list -> list.filterNot { it.id == id } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryRoutineRepository : RoutineRepository {
    private val routines = MutableStateFlow<List<Routine>>(emptyList())
    private val done = MutableStateFlow<Set<RoutineDone>>(emptySet())

    override fun routines(): Flow<List<Routine>> = routines

    override fun done(): Flow<Set<RoutineDone>> = done

    override suspend fun save(routine: Routine) = routines.update { list ->
        (list.filterNot { it.id == routine.id } + routine).sortedWith(Routines.order)
    }

    override suspend fun delete(id: String) {
        routines.update { list -> list.filterNot { it.id == id } }
        done.update { set -> set.filterNot { it.routineId == id }.toSet() }
    }

    override suspend fun setDone(routineId: String, date: LocalDate, done: Boolean) = this.done.update {
        if (done) it + RoutineDone(routineId, date) else it - RoutineDone(routineId, date)
    }

    override suspend fun wipe() {
        routines.value = emptyList()
        done.value = emptySet()
    }
}

class InMemoryJournalRepository : JournalRepository {
    private val state = MutableStateFlow<List<JournalEntry>>(emptyList())

    override fun entries(): Flow<List<JournalEntry>> = state

    override suspend fun save(entry: JournalEntry) = state.update { list ->
        (list.filterNot { it.date == entry.date } + entry).sortedByDescending { it.date }
    }

    override suspend fun delete(date: LocalDate) = state.update { list -> list.filterNot { it.date == date } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryGoalRepository : GoalRepository {
    private val state = MutableStateFlow<List<Goal>>(emptyList())

    override fun goals(): Flow<List<Goal>> = state

    override suspend fun save(goal: Goal) = state.update { list ->
        (list.filterNot { it.id == goal.id } + goal).sortedWith(compareBy({ it.endDate }, { it.startDate }, { it.id }))
    }

    override suspend fun delete(id: String) = state.update { list -> list.filterNot { it.id == id } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryFocusRepository : FocusRepository {
    private val state = MutableStateFlow<List<FocusSession>>(emptyList())

    override fun sessions(): Flow<List<FocusSession>> = state

    override suspend fun save(session: FocusSession) = state.update { list ->
        (list.filterNot { it.id == session.id } + session).sortedByDescending { it.startMillis }
    }

    override suspend fun delete(id: String) = state.update { list -> list.filterNot { it.id == id } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryReflectionRepository : ReflectionRepository {
    private val state = MutableStateFlow<List<WeeklyReflection>>(emptyList())

    override fun reflections(): Flow<List<WeeklyReflection>> = state

    override suspend fun save(reflection: WeeklyReflection) = state.update { list ->
        (list.filterNot { it.weekStart == reflection.weekStart } + reflection).sortedByDescending { it.weekStart }
    }

    override suspend fun delete(weekStart: LocalDate) = state.update { list -> list.filterNot { it.weekStart == weekStart } }

    override suspend fun wipe() {
        state.value = emptyList()
    }
}

class InMemoryBuildRepository : com.homeworkoutcoach.app.data.BuildRepository {
    private val entries = MutableStateFlow<List<com.homeworkoutcoach.app.data.BuildEntry>>(emptyList())
    private val scroll = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private var nextId = 1L

    override fun entries(): Flow<List<com.homeworkoutcoach.app.data.BuildEntry>> = entries

    override suspend fun add(entry: com.homeworkoutcoach.app.data.BuildEntry): Long {
        val id = nextId++
        entries.update { it + entry.copy(id = id) }
        return id
    }

    override suspend fun delete(id: Long) = entries.update { list -> list.filterNot { it.id == id } }

    override suspend fun setMinutes(id: Long, minutes: Int) =
        entries.update { list -> list.map { if (it.id == id) it.copy(minutes = minutes) else it } }

    override fun scrollDays(): Flow<Map<Long, Int>> = scroll

    override suspend fun saveScrollDay(epochDay: Long, minutes: Int) = scroll.update { it + (epochDay to minutes) }

    override suspend fun wipe() {
        entries.value = emptyList()
        scroll.value = emptyMap()
    }
}

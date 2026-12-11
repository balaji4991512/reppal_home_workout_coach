package com.homeworkoutcoach.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homeworkoutcoach.app.data.SettingsRepository
import com.homeworkoutcoach.app.data.TrainingRepository
import com.homeworkoutcoach.app.plan.PlanActions
import com.homeworkoutcoach.app.plan.WorkoutSession
import com.homeworkoutcoach.app.ui.Copy
import com.homeworkoutcoach.app.voice.VoiceError
import com.homeworkoutcoach.engine.Effort
import com.homeworkoutcoach.engine.ExerciseState
import com.homeworkoutcoach.engine.Library
import com.homeworkoutcoach.engine.Planner
import com.homeworkoutcoach.engine.Progression
import com.homeworkoutcoach.engine.SetCheck
import com.homeworkoutcoach.engine.SetFlag
import com.homeworkoutcoach.engine.SetParser
import com.homeworkoutcoach.engine.SetRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.homeworkoutcoach.engine.Schedule
import com.homeworkoutcoach.engine.SessionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The set being entered. Chips build the record at once; typed text needs "Check my note". */
data class SetInput(
    val text: String = "",
    val reps: Int? = null,
    /** Null shows "Just right" selected. */
    val effort: Effort? = null,
    val pain: Boolean = false,
    /** The weight chosen with the chips; null means the set's target weight. */
    val weightKg: Double? = null,
    val preview: SetRecord? = null,
    val error: String? = null,
    /** The microphone is open; [text] shows what has been heard so far. */
    val listening: Boolean = false,
) {
    /** The record read from a spoken or typed note (not built from chips), if any. */
    fun notePreview(): SetRecord? = preview.takeIf { reps == null }

    // What the chips show: the chips themselves, or what the note said.
    val shownReps: Int? get() = reps ?: notePreview()?.reps
    val shownEffort: Effort get() = notePreview()?.effort ?: effort ?: Effort.JUST_RIGHT
    val shownPain: Boolean get() = notePreview()?.pain ?: pain

    /** The weight the chips show: what the note said, the one chosen, or the set's [target] weight. */
    fun shownWeight(target: Double): Double = notePreview()?.weightKg ?: weightKg ?: target
}

/** A skipped workout that can be made up: its day (epoch day) and a label such as "Mon: Full body A". */
data class MakeUpOption(val epochDay: Long, val label: String)

sealed interface WorkoutState {
    data object Loading : WorkoutState

    /** Nothing to train today (no exercises for this day). */
    data object Empty : WorkoutState

    /**
     * There is no workout to start today: a rest day, or today's is already done. [title] and [note] say which, and
     * [makeUps] are this week's skipped workouts that can still be made up.
     */
    data class NotToday(val title: String, val note: String, val makeUps: List<MakeUpOption> = emptyList()) : WorkoutState

    data class Logging(val session: WorkoutSession, val input: SetInput, val note: String?) : WorkoutState

    /** Saving the finished workout. */
    data object Saving : WorkoutState

    data class Done(val ui: DoneUi) : WorkoutState
}

class WorkoutViewModel(
    private val lib: Library,
    private val planner: Planner,
    private val settings: SettingsRepository,
    private val training: TrainingRepository,
    private val actions: PlanActions,
    private val parser: SetParser,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
    /** The skipped day (epoch day) this workout makes up, or null for today's own workout. */
    private val makeUpEpochDay: Long? = null,
) : ViewModel() {
    /** Set when this session makes up a skipped day; saved with the workout. */
    private var madeUpFor: Long? = null

    /**
     * When the workout was opened. It is saved under this time, not when the last set was saved, so a workout started
     * on Thursday and finished after midnight still counts for Thursday.
     */
    private var startedAt: Long = now()

    /** The plan settings and stored states the workout started from, to plan a replacement exercise. */
    private var planSettings: com.homeworkoutcoach.engine.PlanSettings? = null
    private var storedStates: Map<String, ExerciseState> = emptyMap()

    private val _state = MutableStateFlow<WorkoutState>(WorkoutState.Loading)
    val state: StateFlow<WorkoutState> = _state

    init {
        viewModelScope.launch { _state.value = startToday() }
    }

    /**
     * Today's own workout, with the current prescriptions [start]. A workout belongs to its weekday, so on a rest day,
     * or once today's is done, there is nothing to start.
     */
    private suspend fun startToday(): WorkoutState {
        startedAt = now()
        val s = settings.settings.first()
        val ps = s.planSettings(training.swaps().first())
        val stored = training.exerciseStates().first()
        planSettings = ps
        storedStates = stored
        val seq = planner.weekSequence(ps)
        val today = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        val workouts = training.workouts().first()
        val madeUpDates = workouts.mapNotNull { it.madeUpForEpochDay }.map(LocalDate::ofEpochDay).toSet()
        val own = workouts.filter { it.madeUpForEpochDay == null }.map { Instant.ofEpochMilli(it.dateMillis).atZone(zone).toLocalDate() }.toSet()
        val schedule = Schedule.week(planner.weekdays(ps), today, own, s.planStartEpochDay?.let(LocalDate::ofEpochDay), madeUpDates)
        val makeUps = Schedule.toMakeUp(schedule).map {
            MakeUpOption(it.date.toEpochDay(), "${lib.dayNames[it.weekday].take(3)}: ${planner.dayName(seq[it.index])}")
        }
        if (makeUpEpochDay != null) {
            // Making up a skipped workout from earlier this week, on any day after it.
            val skipped = Schedule.toMakeUp(schedule).firstOrNull { it.date.toEpochDay() == makeUpEpochDay }
                ?: return WorkoutState.NotToday("Nothing to make up", "That workout is already done, or its week has ended.", makeUps)
            madeUpFor = skipped.date.toEpochDay()
            val day = planner.buildDay(seq[skipped.index], ps)
            if (day.items.isEmpty()) return WorkoutState.Empty
            val session = WorkoutSession.start(lib, ps.equipment, day) { id ->
                Progression.resolveState(lib.exercise(id), stored[id], ps.equipment, ps.level)
            }
            return WorkoutState.Logging(session, SetInput(), note = null)
        }
        val slot = Schedule.today(schedule) ?: run {
            val next = Schedule.next(schedule)
            val nextText = next?.let { "Next: ${lib.dayNames[it.weekday].take(3)}, ${planner.dayName(seq[it.index])}." } ?: "No more workouts this week."
            return if (schedule.any { it.date == today && it.status == SessionStatus.DONE }) {
                WorkoutState.NotToday("Workout done", "Today’s workout is done. $nextText", makeUps)
            } else {
                WorkoutState.NotToday("Rest day", "There is no workout today. $nextText", makeUps)
            }
        }
        val day = planner.buildDay(seq[slot.index], ps)
        if (day.items.isEmpty()) return WorkoutState.Empty
        val session = WorkoutSession.start(lib, ps.equipment, day) { id ->
            Progression.resolveState(lib.exercise(id), stored[id], ps.equipment, ps.level)
        }
        return WorkoutState.Logging(session, SetInput(), note = null)
    }

    private fun editLogging(transform: (WorkoutState.Logging) -> WorkoutState.Logging) =
        _state.update { if (it is WorkoutState.Logging) transform(it) else it }

    fun onText(text: String) = editLogging { it.copy(input = it.input.copy(text = text)) }

    /**
     * Tapping the selected chip again clears it [qs]. A rep count builds the record straight away.
     * After a spoken or typed note, chips adjust that note instead, keeping its weight and comment.
     */
    fun onReps(n: Int) = editLogging { l ->
        l.input.notePreview()?.let { return@editLogging l.copy(input = l.input.copy(preview = it.copy(reps = n))) }
        val input = l.input.copy(reps = if (l.input.reps == n) null else n)
        l.copy(input = if (input.reps != null) read(l.session, input) else input.copy(preview = null, error = null))
    }

    fun onEffort(e: Effort) = editLogging { l ->
        l.input.notePreview()?.let { return@editLogging l.copy(input = l.input.copy(preview = it.copy(effort = e))) }
        val input = l.input.copy(effort = if (l.input.effort == e) null else e)
        l.copy(input = if (input.reps != null) read(l.session, input) else input.copy(preview = null))
    }

    /** A weight chip: the dumbbell used for this set. Tapping the chosen one again goes back to the target weight. */
    fun onWeight(kg: Double) = editLogging { l ->
        l.input.notePreview()?.let { return@editLogging l.copy(input = l.input.copy(preview = it.copy(weightKg = kg))) }
        val input = l.input.copy(weightKg = if (l.input.weightKg == kg) null else kg)
        l.copy(input = if (input.reps != null) read(l.session, input) else input)
    }

    fun onPain() = editLogging { l ->
        l.input.notePreview()?.let { p ->
            val flags = if (p.pain) p.flags - SetFlag.PAIN else p.flags + SetFlag.PAIN
            return@editLogging l.copy(input = l.input.copy(preview = p.copy(flags = flags)))
        }
        val input = l.input.copy(pain = !l.input.pain)
        l.copy(input = if (input.reps != null) read(l.session, input) else input)
    }

    /** "Check my note" for typed or spoken text. */
    fun onCheck() = editLogging { l -> l.copy(input = read(l.session, l.input)) }

    fun onVoiceListening() = editLogging { l ->
        l.copy(input = l.input.copy(listening = true, text = "", preview = null, error = null))
    }

    fun onVoicePartial(text: String) = editLogging { l -> l.copy(input = l.input.copy(text = text)) }

    /** A spoken phrase is checked at once [mic]. The chips are cleared so the spoken words are what count. */
    fun onVoiceResult(text: String) = editLogging { l -> l.copy(input = read(l.session, SetInput(text = text))) }

    fun onVoiceError(error: VoiceError) = editLogging { l ->
        l.copy(
            input = l.input.copy(
                listening = false,
                error = when (error) {
                    VoiceError.NOT_AVAILABLE -> "Voice input isn’t available on this phone. Type instead."
                    VoiceError.NO_PERMISSION -> "The microphone is off for this app. Type instead, or allow it in Settings."
                    VoiceError.NOT_HEARD -> "Couldn’t hear that. Try again or type it."
                    VoiceError.FAILED -> "Voice input stopped. Try again or type it."
                },
            ),
        )
    }

    /** Parse the chips (if a rep count is chosen) or the typed text, and check it against this exercise [read]. */
    private fun read(session: WorkoutSession, input: SetInput): SetInput {
        val text = if (input.reps != null) {
            "${input.reps} reps" + (input.weightKg?.let { " at ${Copy.kg(it)} kg" } ?: "") +
                ", ${(input.effort ?: Effort.JUST_RIGHT).key}" + if (input.pain) ", pain" else ""
        } else input.text.trim()
        if (text.isEmpty()) return input.copy(preview = null, error = "Say or type how the set went.")
        return when (val c = session.check(parser.parse(text))) {
            is SetCheck.Ok -> input.copy(preview = c.record, error = null)
            SetCheck.NoReps -> input.copy(preview = null, error = "I couldn’t find the rep count. Try again, like “10 reps, hard”.")
            is SetCheck.WeightNotOwned -> input.copy(
                preview = null,
                error = "You don’t have a ${Copy.kg(c.kg)} kg dumbbell. Try again or edit your equipment.",
            )
        }
    }

    /** Save the previewed set; after the last one, save the workout and show the summary [confirmSet]. */
    fun onSave() {
        val l = _state.value as? WorkoutState.Logging ?: return
        val record = l.input.preview ?: return
        val cp = l.session.target
        val e = l.session.exercise
        val next = l.session.save(record)
        if (!next.finished) {
            val note = next.lastAdjustment?.let { Copy.liveNote(e, cp, it) }
            _state.value = WorkoutState.Logging(next, SetInput(), note)
            return
        }
        finish(next)
    }

    private fun finish(done: WorkoutSession) {
        _state.value = WorkoutState.Saving
        viewModelScope.launch {
            val history = training.workouts().first()
            val finished = done.finish(startedAt, madeUpFor)
            // Its length counts as Fit building time; a workout left open for hours counts at most 3 hours.
            val minutes = ((now() - startedAt) / 60_000L).toInt().coerceIn(1, 180)
            val result = finished.copy(workout = finished.workout.copy(durationMinutes = minutes))
            actions.finishWorkout(result)
            _state.value = WorkoutState.Done(DonePresenter(lib).present(result, history, done.equipment))
        }
    }

    /** Shows [session], or saves the workout if it is finished; the set being typed is cleared. */
    private fun show(session: WorkoutSession) {
        if (session.finished) finish(session) else _state.value = WorkoutState.Logging(session, SetInput(), note = null)
    }

    private fun change(f: (WorkoutSession) -> WorkoutSession) {
        val l = _state.value as? WorkoutState.Logging ?: return
        show(f(l.session))
    }

    /** Opens exercise [i] of the workout, to log on it or correct its sets. */
    fun goTo(i: Int) = change { it.goTo(i) }

    /** Corrects set [i] of the exercise shown. */
    fun editSet(i: Int, reps: Int, weightKg: Double, effort: Effort) = change { it.editSet(i, reps, weightKg, effort) }

    /** Takes set [i] of the exercise shown off, to do it again. */
    fun deleteSet(i: Int) = change { it.deleteSet(i) }

    fun undoPain() = change { it.undoPain() }

    fun skip() = change { s -> if (s.canSkip) s.skip() else s }

    fun unskip() = change { it.unskip() }

    /** Every exercise is done or skipped: save the workout. */
    fun finishWorkout() = change { s -> if (s.allComplete) s.finishNow() else s }

    /**
     * What the exercise shown can be replaced with: others for the same muscle that the equipment allows and that are not
     * in this workout, with the plan's own exercise first when it was replaced. Pairs of id and name.
     */
    fun replacements(): List<Pair<String, String>> {
        val l = _state.value as? WorkoutState.Logging ?: return emptyList()
        val ps = planSettings ?: return emptyList()
        val item = l.session.day.items[l.session.index]
        val inDay = l.session.day.items.map { it.exerciseId }.toSet()
        val back = listOf(item.baseId).filter { it != item.exerciseId && it !in inDay }
        return (back + planner.swapAlternatives(item, l.session.day, ps)).distinct().map { it to lib.exercise(it).name }
    }

    /**
     * Does exercise [id] in place of the one shown. With [fromNowOn] the plan swaps it in for good (as on the Week page);
     * otherwise only this workout changes.
     */
    fun replace(id: String, fromNowOn: Boolean) {
        val l = _state.value as? WorkoutState.Logging ?: return
        val ps = planSettings ?: return
        val item = l.session.day.items[l.session.index]
        val e = lib.exercise(id)
        val planned = com.homeworkoutcoach.engine.Ramp.plan(
            e, ps.equipment, Progression.resolveState(e, storedStates[id], ps.equipment, ps.level).atLeast(item.sets),
        )
        show(l.session.replace(planned))
        if (fromNowOn) viewModelScope.launch { actions.swap(item.baseId, id) }
    }
}

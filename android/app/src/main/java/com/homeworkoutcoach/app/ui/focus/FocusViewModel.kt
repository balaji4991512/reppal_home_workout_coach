package com.homeworkoutcoach.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homeworkoutcoach.app.data.FocusRepository
import com.homeworkoutcoach.app.data.SettingsRepository
import com.homeworkoutcoach.app.data.TaskRepository
import com.homeworkoutcoach.app.focus.FocusSessions
import com.homeworkoutcoach.app.ui.habits.todayFlow
import com.homeworkoutcoach.engine.Focus
import com.homeworkoutcoach.engine.Habits
import com.homeworkoutcoach.engine.FocusSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class FocusViewModel(
    settings: SettingsRepository,
    private val sessions: FocusRepository,
    tasks: TaskRepository,
    private val service: FocusSessions,
    presenter: FocusPresenter = FocusPresenter(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    clock: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel() {
    /** The session that just ended, shown until the user starts another or dismisses it. */
    private val _finished = MutableStateFlow<FocusSession?>(null)
    val finished: StateFlow<FocusSession?> = _finished

    /** The break after a finished session, while it runs. */
    val rest: StateFlow<com.homeworkoutcoach.app.data.ActiveBreak?> =
        settings.settings.map { it.activeBreak }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The break that just ended, so the screen can offer the next session; cleared on starting or dismissing. */
    private val _breakOver = MutableStateFlow<com.homeworkoutcoach.app.data.ActiveBreak?>(null)
    val breakOver: StateFlow<com.homeworkoutcoach.app.data.ActiveBreak?> = _breakOver

    /** The day whose sessions are listed; null means today, so a screen left open past midnight moves on. */
    private val selected = MutableStateFlow<LocalDate?>(null)
    private val today = clock

    /** Null until loaded. */
    val ui: StateFlow<FocusUi?> = combine(
        settings.settings.map { it.activeFocus }.distinctUntilChanged(), sessions.sessions(), tasks.tasks(), todayFlow(clock), selected,
    ) { active, list, taskList, today, day ->
        presenter.present(active, list, taskList, today, zone, shown = day ?: today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun select(date: LocalDate) {
        if (date.isAfter(today())) return
        selected.value = date.takeUnless { it == today() }
    }

    fun goToToday() {
        selected.value = null
    }

    fun previousWeek() = selected.update { (it ?: today()).minusWeeks(1) }

    /** A week on, but not into one that has not started. */
    fun nextWeek() = selected.update { current ->
        val next = (current ?: today()).plusWeeks(1)
        if (Habits.weekStart(next).isAfter(today())) current else next.takeIf { it <= today() } ?: today()
    }

    init {
        // A session may have run out while the app was closed.
        viewModelScope.launch {
            service.settleIfFinished()?.let { _finished.value = it }
            service.settleBreak()
        }
        watchBreaks()
    }

    /** Starts a session, then [then] (the Build tab opens the Focus page once it is saved). */
    fun start(minutes: Int, taskTitle: String?, tag: String? = null, then: () -> Unit = {}) {
        viewModelScope.launch {
            _finished.value = null
            _breakOver.value = null
            service.start(minutes, taskTitle, tag)
            then()
        }
    }

    /**
     * Gives a finished session a new tag, or none (a blank name). A name that is not in the list yet is kept as typed,
     * and one that is takes the spelling already used, so "reading" joins "Reading".
     */
    fun retag(id: String, name: String?) {
        viewModelScope.launch {
            val all = sessions.sessions().first()
            val session = all.firstOrNull { it.id == id } ?: return@launch
            val tag = Focus.tagFor(name, Focus.tags(all))
            if (session.tag != tag) sessions.save(session.copy(tag = tag))
            if (_finished.value?.id == id) _finished.value = _finished.value?.copy(tag = tag)
        }
    }

    fun pause() {
        viewModelScope.launch { service.pause() }
    }

    fun resume() {
        viewModelScope.launch { service.resume() }
    }

    /** Ends the session now; the time spent so far is kept. */
    fun stop() {
        viewModelScope.launch { service.stop() }
    }

    /**
     * The countdown reached zero. The alarm may have settled the session already, so if there is nothing left to settle
     * the saved session (made from the start time) is shown.
     */
    fun settle(startMillis: Long) {
        viewModelScope.launch {
            val saved = service.settleIfFinished() ?: sessions.sessions().first().firstOrNull { it.id == "focus-$startMillis" }
            if (saved != null) _finished.value = saved
        }
    }

    /** Ends the break early. */
    fun skipBreak() {
        viewModelScope.launch {
            val b = rest.value
            service.endBreak()
            _breakOver.value = b
        }
    }

    /** The break's countdown reached zero on screen. (The alarm may clear it first; either way [watchBreaks] sees it end.) */
    fun breakDone() {
        viewModelScope.launch { service.settleBreak() }
    }

    /** A break that ran its time (cleared here or by its alarm) offers the next session; a skipped one does too. */
    private fun watchBreaks() {
        viewModelScope.launch {
            var last: com.homeworkoutcoach.app.data.ActiveBreak? = null
            rest.collect { now ->
                val ended = last
                val since = ended?.let { System.currentTimeMillis() - it.toBreak().endMillis }
                // Only a break that ended just now; one found long over on opening the app offers nothing.
                if (now == null && since != null && since in 0..10 * 60_000L) _breakOver.value = ended
                last = now
            }
        }
    }

    fun dismissBreakOver() {
        _breakOver.value = null
    }

    fun dismissFinished() {
        _finished.value = null
    }
}

# Journal, goals, focus timer and character (draft, defaults chosen; change anything)

Built in this order, one at a time, each with rules and tests first, then storage, then screens. Same principles as
`HABITS_PLANNER_SPEC.md`: for me only, everything on the phone, gentle (no streak loss, nothing red), AI never decides
anything.

## 1. Journal
- One entry per day with two short lines: **"One win today"** and **"One thing to do better"** (each up to 200
  characters; either may be empty, but not both).
- Screen **Journal**: today's entry at the top (Save), then past entries, newest first. Tap a past entry to change it.
- The **Journal habit** ticks itself on days with an entry (new habit kind of self-tick; Journal habits made before this
  stay tick-by-hand).
- **Today** shows a Journal line: "Write two lines" or "Written today".
- Data: `journal_entry` (day, win, improve). In export, restore and Delete.

## 2. Goals
A goal has a title, a kind, a target, a start day and an end day.

| Kind | Target | Progress counts |
|---|---|---|
| Workouts | N workouts | workouts finished from start to end |
| Habit | N days | days the chosen habit was done from start to end |
| Weight | a weight in kg | the latest weigh-in against the first one (the first weigh-in of each day counts) |

- Progress is shown as "12 of 20" and a thin bar, with days left. Gentle wording: ahead / on track / "a little behind,
  still time". Never red.
- Reached goals show "Reached" and stay in a Completed list. A goal whose end day has passed shows "Ended: 17 of 20".
- Screens: **Goals** list, Add/Edit form (kind, title, target, habit, end day with quick choices: this week, this month,
  30 days). Delete asks first. Menu item **Goals**.
- Data: `goal`. In export, restore and Delete.

## 3. Focus timer
- Choose 15, 25, 45 or 60 minutes (or type 1 to 180), optionally pick a tag and a planner task, Start. The setup card is
  compact so Start shows without scrolling: the lengths sit in one row, and the tag and the task are one line each that
  opens a sheet of choices. A big countdown follows.
- **Pause.** While counting, Pause stops the clock and Resume carries on; paused time is not counted and the end (and its
  alarm) moves back by the pause. End session works paused or not; time focused so far is kept. A paused session never
  runs out, and the screen is allowed to sleep while paused. The pause is kept with the running timer in settings, so it
  survives the app being closed.
- **Break.** A session that runs its full length is followed by a break, a fifth of its length (25 minutes give 5,
  45 give 9, 60 give 12), timed from when the session ended. It starts by itself with "Skip the break"; ending a session
  early gives none. At its end the phone chimes (a "Break over" notification when the Focus screen is not on show), and
  the screen offers the next session of the same length and tag. The break is kept in settings like the timer; one
  found long over on opening the app is simply cleared. Starting a session ends any break.
- The timer runs from an end time, so it keeps counting with the screen off or the app closed. When it ends the phone
  plays its notification sound and vibrates: with a notification ("Focus session finished") when the Focus screen is not
  on show, or just the sound and a buzz when it is. The sound plays on the alarm volume, so it is heard with the phone on
  vibrate.
- All notifications (focus, habit and task reminders) play the phone's notification sound and vibrate. Their channels
  are `focus_sound`, `habits_sound` and `tasks_sound`; the earlier `focus`, `habits` and `tasks` are removed. If notifications are not allowed, the finished state
  shows next time the app opens.
- Every session is saved: when it started, planned and actual minutes, and the task's title. The Focus screen shows
  today's total, this week's total and recent sessions.
- **Tags.** A session can be tagged with what the time went on (Reading, Work, Study, Writing, Coding, Learning, Practice,
  Creative, Planning, Meditation to start with). "+ New" types a name that is not there; once used it stays in the list,
  latest first. Names match without regard to capitals ("reading" is "Reading"), up to 24 characters. The tag is saved
  with the session (`focus_session.tag`).
- **Naming a finished session.** Each session in the history has an edit (pencil) button: pick a tag, type a new one, or
  clear it. Nothing else about the session changes.
- **Habit link.** A time habit or a done/not done habit can count the time of one tag (`habit.focusTag`, set on the habit
  form under "Counts focus time"). A time habit gets that tag's focus minutes for the day, so one hour of Study ticks a
  "Study 1 hour" habit; a done/not done habit ticks with any time. Minutes typed by hand count too, and the larger of the
  two is used (they are not added). A counted habit, or one that ticks itself some other way, cannot be linked. Editing a
  session's tag moves its minutes between habits.
- Menu item **Focus**. Data: `focus_session` (and the running timer in settings). In export, restore and Delete.

## 4. Character (and the AI layer)
No points, no levels. The app shows **evidence** from what you actually did this week, for a few qualities:

| Quality | Evidence this week |
|---|---|
| Consistency | workouts finished of those planned; habit days done of those due |
| Discipline | routines finished; tasks done of tasks planned for the days that passed |
| Comeback | times you came back (any habit, workout or routine) after two or more quiet days |
| Listening to your body | sets you stopped for pain and kept notes on; rest days you took |
| Focus | focus sessions and minutes |
| Reflection | days you wrote in your journal |

- Each quality shows one plain line of evidence and "up from / about the same as / quieter than last week".
- **This week's focus**: one quality, picked for you (the one that was quietest last week); tap another to change it.
- **Weekly reflection**: two questions ("What went well this week?" "What will you do differently?"), saved per week.
- **A summary in plain words** of the week, written by a `CoachText` interface. The built-in version fills in a
  template from the evidence (no network, nothing leaves the phone). A model-based version can be plugged in later;
  it may only word what the numbers say and never changes any plan or load.
- Menu item **Character**. Data: `weekly_reflection`, and the chosen focus in settings. In export, restore and Delete.

## Not in this spec
Notifications for habits, widgets, sharing, accounts, any network AI, points or streaks.

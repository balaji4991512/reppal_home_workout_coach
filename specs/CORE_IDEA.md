# Wick, redesigned: build more than you scroll (core idea; defaults chosen, change anything)

Streaks that pull you back every day, like Snapchat, but the opposite of social media: what they reward happens in
real life and in work that builds you, not in a feed. Wick is where intentional phone time goes (workouts, focus,
journal, planning); the enemy is mindless time in the apps you choose.

## The two sides of a day
- **Build:** time spent on the areas you are building. To start: **Fit**, **Study**, **Work** (you can rename, add or
  remove areas). Logged by Wick's tools as you use them: a workout counts for Fit, a focus session tagged Study or Work
  counts for that area. Time done away from Wick can be added by hand.
- **Scroll:** time in the apps you pick as mindless (Instagram, for example), measured on the phone.

## Streaks
- **The main streak: build more than you scroll.** A day is won when Build time is greater than Scroll time. The streak
  is the number of won days in a row.
- **A streak per area.** Each area has a daily minimum; the area's streak is the days in a row it was met.
  - Fit: a workout on a planned workout day; a planned rest day counts as met.
  - Study: 30 minutes a day.
  - Work: 2 hours on weekdays; weekends are left out.
- **Spare day:** one missed day in each week (Monday to Sunday) neither counts nor breaks a streak; a second miss in
  the same week ends it. Today shows "Spare day used this week". (Missing once does not undo a habit, Lally 2010; a
  broken streak makes people give up, Silverman and Barasch 2023.)

## Catch the urge
Opening a mindless app shows Wick first, for a moment: today's Build and Scroll, your earned balance, and three
choices: start a focus session, start a workout, or open the app anyway (if there is earned time left). "Open" works
only after a 10-second wait ("Take a breath. Do you still want to?"); building and leaving work at once. (A 10-second
pause before chosen apps cut openings by 57% in the one sec field study, PNAS 2023.) If the guard is switched on but
Android has not started it, Today says so and how to fix it.

## Earn your scroll
- Building earns scroll time: **25 minutes of building earns 5 minutes** (an hour earns 12): the same 25/5 as a focus session and its break in the mindless apps (any area counts).
- Each day starts with a small free allowance of **10 minutes**.
- The balance runs down while a mindless app is open. **At zero, the app is blocked**: Wick covers it and offers the
  same three choices, without "open anyway". It opens again once more time is earned.
- Emergency way out: "I really need it" gives 2 minutes after a 30-second wait, twice a day. It shows on the day's
  record.
- The rate and the free allowance can change slowly over the weeks, the way training loads do (to decide).

## Everything stays on the phone
Measuring scroll time needs Android's Usage access; the prompt and the block need an accessibility service that notices
which app opens. Both are granted in Android settings, and nothing leaves the phone.

## Version 1 (being built)
- **Solo.** Groups (small private groups that see each other's streaks, nothing else) come after.
- **Build time comes from:** focus sessions tagged with an area (the session's minutes), workouts (Fit; from when the
  workout was opened to when it was saved; older workouts without a length count 30 minutes), and time added by hand
  ("+ Add time": area, minutes, today or yesterday).
- **Scroll time:** today's time on screen in the picked apps, from Android's usage stats. It counts from when the
  scroll apps were first picked, so scrolling before Wick was set up is not held against that day.
- **Focus counts by its tag:** the Focus screen starts on the area used last (Study at first), and says when a chosen
  tag won't count as building. Time added by hand and each day's scroll minutes are in Export and restore (format 15).
- **Correcting:** tapping Built opens "Today's building": each focus session, workout and time added by hand, with
  its minutes to change 5 at a time; time added by hand can also be removed.
- **Catching and blocking** use the accessibility service only. Android lets an app with a running accessibility service
  show its own screen over another app, so "Display over other apps" is not needed.
- **The prompt** shows every time a picked app opens, with its 10-second wait, even if it was left a moment ago.
  "Open" lets it through only until it is left.
- **Home** becomes the streaks: the main streak, today's Build against Scroll, the earned balance, the three area
  streaks, and the way to start building (focus, workout, add time). The other tools stay, reached from there.
- Publishing (name, store rules, signing) waits until the app works.

## The morning line and plan
The first time Wick opens each day it shows one short line (written for Wick, not quoted from anyone), the date, and
"My plan for today": one line saying what, when and where ("Study 30 min at 7 pm at my desk"), up to 120 characters,
optional. The plan shows at the top of Today that day and can be changed there. (Plans that say when and where are
far more likely to be carried out than intentions alone.) A short video may take the line's place later.

## Navigation
Four tabs, each answering one question, and everything in them tied to the core loop:
- **Home: how am I doing today?** One screen, no scrolling: the plan for the day, the streak, the day's score (Built
  against Scrolled, with the allowance bar), the area streaks, and three buttons: Focus, Workout, Add time. The setup
  card shows until the scroll guard is set up.
- **Build: do it now.** Only what earns scroll time: Focus (full width), Workout (opens the week, with today's
  workout to start) and Add time (today's building: add, change or remove time).
- **Plan: what am I going to do?** Today's due list first (the workout due, habits due, tasks, the journal), then
  Planner, Habits and Goals.
- **You: how did it go, and settings.** The weekly review on top: this week's building against scrolling, day by
  day, and scrolling against last week. Then Progress, Body, Journal and Character, then Profile, Plan settings, How it
  works, Privacy, and the account, appearance and voice settings.

**Routines are gone** from the app's screens (Home, Plan and the hubs). What was saved stays in the data and in
Export, so nothing is lost.

**Timed habits can count as building.** A habit measured in minutes can be set to count for an area ("Counts as
building": none, Fit, Study or Work). Its minutes each day then count as building for that area, like a focus session
under that tag. A habit that already counts a focus tag's time cannot also count as building (the minutes would be
counted twice).

## Look: Violet Calm
Soft lavender pages (#F8F6FF) and white cards; violet for building and the main controls (#7C4DDB, lavender #9B7DE6,
lilac #BFA5E8, container #EEE9FF); slate for scrolling (#475569, mist #94A3B8, cloud #E2E8F0), so scrolling is
measured, not demonised; green (#22C55E) only for done. Dark: deep violet-black (#14111F) with the same roles. Wick's
flame is a soft violet drop. Fonts to come: Urbanist for headings, Nunito for text.

**Build tab:** a ring of today's building (filled by building's share of the day; over half is winning) with the
flame and "1h 20m built today"; "Start a focus session" with 15/25/45/60 and Fit/Study/Work chips and one Start
button; today's workout card; Add time chips (+15, +30, +60) for the chosen area; and "See or change today's
building".

## Weekly review
Monday to Sunday: minutes built and scrolled each day, the week's totals, how many days were won, and the change in
scrolling against the week before ("12 minutes a day less than last week"). Days before tracking began are left out.

## Open questions (next)
- What the main screen shows, and how the streaks look.
- Which of today's tools stay as they are (workout coach, focus timer, journal, planner, habits) and how each feeds
  Build.
- Whether other areas (reading, family) can be added as Build areas.
- Kindness: spare days, rest days, sick days.

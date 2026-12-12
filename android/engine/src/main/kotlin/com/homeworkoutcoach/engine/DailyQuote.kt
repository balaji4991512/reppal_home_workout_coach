package com.homeworkoutcoach.engine

import java.time.LocalDate

/** One line to start the day with, the same all day. Written for Wick, so nothing is quoted from anyone. */
object DailyQuote {
    val lines = listOf(
        "Build more than you scroll.",
        "The feed will still be there. Today won't.",
        "Small reps, every day, become a different you.",
        "You don't need more time. You need fewer distractions.",
        "Put the phone down. Pick your life up.",
        "Twenty-five focused minutes beat two distracted hours.",
        "Your future self is built in the minutes no one sees.",
        "Discipline is choosing what you want most over what you want now.",
        "Every scroll is a vote. So is every page you read.",
        "Show up today. Even a small session counts.",
        "Strong body, clear mind, real people. Start there.",
        "The best part of your day isn't on a screen.",
        "Done is better than perfect. Start the first set.",
        "Boredom is where ideas come from. Let it in.",
        "One more page. One more rep. One more honest hour.",
        "Attention is the most valuable thing you own. Spend it well.",
        "You become what you repeat.",
        "Win the morning and the day follows.",
        "Rest is part of the work. Scrolling is not rest.",
        "Look up. Someone near you is worth more than any post.",
        "The hard part is starting. Start now, for five minutes.",
        "Consistency beats intensity. Come back tomorrow.",
        "Make today a day you'd want to repeat.",
        "Your phone is a tool. Don't let it use you.",
        "Every streak starts with day one. This can be it.",
        "Learn something today that you'll still know next year.",
        "A tired body and a quiet phone make for good sleep.",
        "Focus is a muscle. Train it like one.",
        "Earn your scroll.",
        "Be the person who did the work, not the one who watched it.",
        "Progress is quiet. Keep going anyway.",
        "Fall behind, then catch up. Never quit.",
        "Leave the phone in another room for an hour. See what happens.",
        "Your goals don't care how you feel. Show up gently anyway.",
        "Today's effort is tomorrow's ease.",
        "What you do every day matters more than what you do once in a while.",
        "Don't count the days. Make the days count.",
        "Be proud of the hour you didn't waste.",
        "Walk, read, call someone you love. Then check the phone.",
        "A little better than yesterday is enough.",
    )

    /** Today's line: each day takes the next one, round and round. */
    fun forDay(date: LocalDate): String = lines[Math.floorMod(date.toEpochDay(), lines.size.toLong()).toInt()]
}

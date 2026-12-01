package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.*

data class AestheticTemplate(
    val id: String,
    val title: String,
    val folder: String,
    val tags: List<String>,
    val activity: ActivityModel
)

object BuiltInTemplates {
    val all: List<AestheticTemplate> = listOf(
        // Gaming
        AestheticTemplate("gaming_ranked", "Ranked Grind", "Gaming", listOf("gaming", "ranked"), ActivityModel(ActivityType.PLAYING, "Ranked Session", "Climbing the ladder", state = "In Queue", partyCur = 1, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_coop", "Co-op Night", "Gaming", listOf("gaming", "party"), ActivityModel(ActivityType.PLAYING, "Co-op Lobby", "Running missions with friends", state = "Open party", partyCur = 2, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_tournament", "Tournament Match", "Gaming", listOf("gaming", "competing"), ActivityModel(ActivityType.COMPETING, "Weekend Cup", "Bracket round • Best of 3", state = "Warming up", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_chill_rpg", "Story Mode RPG", "Gaming", listOf("gaming", "story"), ActivityModel(ActivityType.PLAYING, "Adventure Mode", "Exploring side quests", state = "No spoilers", timeMode = TimeMode.COUNT_UP_NOW)),

        // Coding / Development
        AestheticTemplate("coding", "Late Night Coding", "Coding", listOf("coding", "dev"), ActivityModel(ActivityType.PLAYING, "Code Studio", "Building Android apps", state = "Kotlin + Compose", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("coding_debug", "Bug Hunting", "Coding", listOf("coding", "debug"), ActivityModel(ActivityType.PLAYING, "Debugging", "Tracking down edge cases", state = "Coffee powered", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("coding_ship", "Shipping Release", "Coding", listOf("coding", "release"), ActivityModel(ActivityType.PLAYING, "Release Prep", "Testing final build", state = "Almost live", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("design", "Design Sprint", "Coding", listOf("design", "ui"), ActivityModel(ActivityType.PLAYING, "Creative Lab", "Refining UI layouts", state = "In flow state", timeMode = TimeMode.COUNT_UP_NOW)),

        // Studying
        AestheticTemplate("study", "Deep Study", "Studying", listOf("study", "focus"), ActivityModel(ActivityType.PLAYING, "Study Session", "Pomodoro • 25 min block", state = "Do not disturb", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500)),
        AestheticTemplate("pomodoro", "Loop Pomodoro", "Studying", listOf("pomodoro", "study"), ActivityModel(ActivityType.PLAYING, "Focus Loop", "25m Sprint • Auto-loop", state = "Deep work", timeMode = TimeMode.LOOPING, durationSec = 1500)),
        AestheticTemplate("exam_prep", "Exam Review", "Studying", listOf("study", "exam"), ActivityModel(ActivityType.PLAYING, "Exam Prep", "Reviewing notes & practice sets", state = "Slow replies", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("reading", "Reading Hour", "Studying", listOf("books", "reading"), ActivityModel(ActivityType.WATCHING, "Reading", "Chapter by chapter", state = "Quiet mode", timeMode = TimeMode.COUNT_UP_NOW)),

        // Listening to Music
        AestheticTemplate("music", "Music Drift", "Music", listOf("music", "lofi"), ActivityModel(ActivityType.LISTENING, "Midnight Playlist", "Lo-Fi & Synthwave", state = "Headphones on", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 210)),
        AestheticTemplate("lofi_beats", "Lo-Fi Radio", "Music", listOf("lofi", "study"), ActivityModel(ActivityType.LISTENING, "Lo-Fi Beats", "Chillhop to relax/code to", state = "24/7 vibe", statusDisplay = StatusDisplay.STATE, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("drive", "Night Drive", "Music", listOf("drive", "night"), ActivityModel(ActivityType.LISTENING, "Night Drive", "Cruising under streetlights", state = "No destination", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("podcast", "Podcast Walk", "Music", listOf("podcast", "walk"), ActivityModel(ActivityType.LISTENING, "Podcast", "Evening walk & episodes", state = "Stepping outside", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("rain", "Rainy Day Audio", "Music", listOf("rain", "cozy"), ActivityModel(ActivityType.LISTENING, "Rain & Thunder", "Ambient rain sounds", state = "Peaceful", timeMode = TimeMode.COUNT_UP_NOW)),

        // Watching Movies / Media
        AestheticTemplate("cinema", "Movie Night", "Watching", listOf("movies", "watch"), ActivityModel(ActivityType.WATCHING, "Cinema Night", "Popcorn ready", state = "No spoilers!", partyCur = 1, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("anime_binge", "Series Marathon", "Watching", listOf("series", "watch"), ActivityModel(ActivityType.WATCHING, "Episode Marathon", "One more episode…", state = "Cozy watch", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("night_owl", "Night Owl", "Watching", listOf("night", "aesthetic"), ActivityModel(ActivityType.WATCHING, "3 AM Thoughts", "City lights & quiet streets", state = "Awake past midnight", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("stargaze", "Stargazing", "Watching", listOf("space", "night"), ActivityModel(ActivityType.WATCHING, "Night Sky ✦", "Counting constellations", state = "Offline mind", timeMode = TimeMode.COUNT_UP_NOW)),

        // Working
        AestheticTemplate("work_focus", "Deep Work", "Working", listOf("work", "focus"), ActivityModel(ActivityType.PLAYING, "Work Mode", "Heads down on tasks", state = "Reply after meeting", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("work_meeting", "In a Meeting", "Working", listOf("work", "call"), ActivityModel(ActivityType.PLAYING, "Team Sync", "On a call right now", state = "Ping if urgent", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800)),
        AestheticTemplate("work_writing", "Writing Docs", "Working", listOf("work", "docs"), ActivityModel(ActivityType.PLAYING, "Drafting Notes", "Writing & organizing ideas", state = "Focused", timeMode = TimeMode.COUNT_UP_NOW)),

        // AFK / Break & Lifestyle
        AestheticTemplate("afk_short", "Quick AFK", "AFK / Break", listOf("afk", "break"), ActivityModel(ActivityType.PLAYING, "Away From Phone", "Stepped away briefly", state = "Back in 10m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 600)),
        AestheticTemplate("coffee", "Coffee Break", "AFK / Break", listOf("coffee", "chill"), ActivityModel(ActivityType.PLAYING, "Café Break", "Iced latte in hand", state = "Back in 15m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900)),
        AestheticTemplate("cooking", "Kitchen Mode", "AFK / Break", listOf("food", "cozy"), ActivityModel(ActivityType.PLAYING, "Cooking", "Trying a new recipe", state = "Hands busy!", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800)),
        AestheticTemplate("workout", "Gym Session", "AFK / Break", listOf("workout", "fitness"), ActivityModel(ActivityType.COMPETING, "Workout", "Push day • High energy", state = "Hydrating", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("travel", "On The Road", "AFK / Break", listOf("travel", "trip"), ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views ✈", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW)),

        // Aesthetic / Custom / Generic
        AestheticTemplate("chill", "Chill Vibes", "Aesthetic", listOf("chill", "relax"), ActivityModel(ActivityType.PLAYING, "Chill Mode", "Taking it slow ✦", state = "DMs open", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cozy", "Cozy Corner", "Aesthetic", listOf("cozy", "warm"), ActivityModel(ActivityType.PLAYING, "Cozy Evening", "Warm tea & soft lamp", state = "Unwinding", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cyberpunk", "Cyberpunk Neon", "Aesthetic", listOf("cyberpunk", "neon"), ActivityModel(ActivityType.PLAYING, "ＮＥＯＮ // ２０９９", "Sector 07 • Rain protocol", state = "Signal locked", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("minimal", "Minimal Clean", "Aesthetic", listOf("minimal", "clean"), ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "—"))
    )
}

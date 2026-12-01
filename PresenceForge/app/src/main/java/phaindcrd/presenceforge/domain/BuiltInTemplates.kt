package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.*

enum class TemplateIconCategory {
    GAMING, CODING, STUDYING, MUSIC, WATCHING, WORKING, BREAK, FITNESS, TRAVEL, AESTHETIC
}

data class AestheticTemplate(
    val id: String,
    val title: String,
    val folder: String,
    val description: String,
    val iconCategory: TemplateIconCategory,
    val tags: List<String>,
    val activity: ActivityModel
)

object BuiltInTemplates {
    val all: List<AestheticTemplate> = listOf(
        // Gaming
        AestheticTemplate("gaming_ranked", "Ranked Grind", "Gaming", "Competitive queue with 5-player party counter", TemplateIconCategory.GAMING, listOf("gaming", "ranked"), ActivityModel(ActivityType.PLAYING, "Ranked Session", "Climbing the ladder", state = "In Queue", partyCur = 1, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_coop", "Co-op Night", "Gaming", "Squad lobby with open 2/4 party status", TemplateIconCategory.GAMING, listOf("gaming", "party"), ActivityModel(ActivityType.PLAYING, "Co-op Lobby", "Running missions with friends", state = "Open party", partyCur = 2, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_tournament", "Tournament Match", "Gaming", "Competing status for bracket & cup matches", TemplateIconCategory.GAMING, listOf("gaming", "competing"), ActivityModel(ActivityType.COMPETING, "Weekend Cup", "Bracket round • Best of 3", state = "Warming up", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("gaming_chill_rpg", "Story Mode RPG", "Gaming", "Single-player campaign with elapsed timer", TemplateIconCategory.GAMING, listOf("gaming", "story"), ActivityModel(ActivityType.PLAYING, "Adventure Mode", "Exploring side quests", state = "No spoilers", timeMode = TimeMode.COUNT_UP_NOW)),

        // Coding / Development
        AestheticTemplate("coding", "Late Night Coding", "Coding", "Active Android & Kotlin development session", TemplateIconCategory.CODING, listOf("coding", "dev"), ActivityModel(ActivityType.PLAYING, "Code Studio", "Building Android apps", state = "Kotlin + Compose", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("coding_debug", "Bug Hunting", "Coding", "Deep debugging status with elapsed timer", TemplateIconCategory.CODING, listOf("coding", "debug"), ActivityModel(ActivityType.PLAYING, "Debugging", "Tracking down edge cases", state = "Coffee powered", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("coding_ship", "Shipping Release", "Coding", "Release preparation & build verification", TemplateIconCategory.CODING, listOf("coding", "release"), ActivityModel(ActivityType.PLAYING, "Release Prep", "Testing final build", state = "Almost live", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("design", "Design Sprint", "Coding", "UI layout iteration and prototyping", TemplateIconCategory.CODING, listOf("design", "ui"), ActivityModel(ActivityType.PLAYING, "Creative Lab", "Refining UI layouts", state = "In flow state", timeMode = TimeMode.COUNT_UP_NOW)),

        // Studying
        AestheticTemplate("study", "Deep Study", "Studying", "25-minute countdown Pomodoro block", TemplateIconCategory.STUDYING, listOf("study", "focus"), ActivityModel(ActivityType.PLAYING, "Study Session", "Pomodoro • 25 min block", state = "Do not disturb", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500)),
        AestheticTemplate("pomodoro", "Loop Pomodoro", "Studying", "Auto-looping 25-minute focus sprints", TemplateIconCategory.STUDYING, listOf("pomodoro", "study"), ActivityModel(ActivityType.PLAYING, "Focus Loop", "25m Sprint • Auto-loop", state = "Deep work", timeMode = TimeMode.LOOPING, durationSec = 1500)),
        AestheticTemplate("exam_prep", "Exam Review", "Studying", "Practice sets & slow replies indicator", TemplateIconCategory.STUDYING, listOf("study", "exam"), ActivityModel(ActivityType.PLAYING, "Exam Prep", "Reviewing notes & practice sets", state = "Slow replies", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("reading", "Reading Hour", "Studying", "Quiet reading session with elapsed time", TemplateIconCategory.STUDYING, listOf("books", "reading"), ActivityModel(ActivityType.WATCHING, "Reading", "Chapter by chapter", state = "Quiet mode", timeMode = TimeMode.COUNT_UP_NOW)),

        // Music
        AestheticTemplate("music", "Music Drift", "Music", "Listening status with track progress bar", TemplateIconCategory.MUSIC, listOf("music", "lofi"), ActivityModel(ActivityType.LISTENING, "Midnight Playlist", "Lo-Fi & Synthwave", state = "Headphones on", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 210)),
        AestheticTemplate("lofi_beats", "Lo-Fi Radio", "Music", "Continuous chillhop listening presence", TemplateIconCategory.MUSIC, listOf("lofi", "study"), ActivityModel(ActivityType.LISTENING, "Lo-Fi Beats", "Chillhop to relax/code to", state = "24/7 vibe", statusDisplay = StatusDisplay.STATE, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("drive", "Night Drive", "Music", "Late-night cruising playlist presence", TemplateIconCategory.MUSIC, listOf("drive", "night"), ActivityModel(ActivityType.LISTENING, "Night Drive", "Cruising under streetlights", state = "No destination", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("podcast", "Podcast Walk", "Music", "Listening to episodes while walking", TemplateIconCategory.MUSIC, listOf("podcast", "walk"), ActivityModel(ActivityType.LISTENING, "Podcast", "Evening walk & episodes", state = "Stepping outside", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("rain", "Rainy Day Audio", "Music", "Ambient rain soundscape listening mode", TemplateIconCategory.MUSIC, listOf("rain", "cozy"), ActivityModel(ActivityType.LISTENING, "Rain & Thunder", "Ambient rain sounds", state = "Peaceful", timeMode = TimeMode.COUNT_UP_NOW)),

        // Watching
        AestheticTemplate("cinema", "Movie Night", "Watching", "Watch party status with 1/4 seats", TemplateIconCategory.WATCHING, listOf("movies", "watch"), ActivityModel(ActivityType.WATCHING, "Cinema Night", "Popcorn ready", state = "No spoilers!", partyCur = 1, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("anime_binge", "Series Marathon", "Watching", "Binge-watching episodes with timer", TemplateIconCategory.WATCHING, listOf("series", "watch"), ActivityModel(ActivityType.WATCHING, "Episode Marathon", "One more episode…", state = "Cozy watch", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("night_owl", "Night Owl", "Watching", "Late-night city lights mood presence", TemplateIconCategory.WATCHING, listOf("night", "aesthetic"), ActivityModel(ActivityType.WATCHING, "3 AM Thoughts", "City lights & quiet streets", state = "Awake past midnight", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("stargaze", "Stargazing", "Watching", "Calm night-sky offline mood", TemplateIconCategory.WATCHING, listOf("space", "night"), ActivityModel(ActivityType.WATCHING, "Night Sky", "Counting constellations", state = "Offline mind", timeMode = TimeMode.COUNT_UP_NOW)),

        // Working
        AestheticTemplate("work_focus", "Deep Work", "Working", "Heads-down productivity indicator", TemplateIconCategory.WORKING, listOf("work", "focus"), ActivityModel(ActivityType.PLAYING, "Work Mode", "Heads down on tasks", state = "Reply after meeting", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("work_meeting", "In a Meeting", "Working", "30-minute countdown while on a call", TemplateIconCategory.WORKING, listOf("work", "call"), ActivityModel(ActivityType.PLAYING, "Team Sync", "On a call right now", state = "Ping if urgent", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800)),
        AestheticTemplate("work_writing", "Writing Docs", "Working", "Drafting notes and organizing ideas", TemplateIconCategory.WORKING, listOf("work", "docs"), ActivityModel(ActivityType.PLAYING, "Drafting Notes", "Writing & organizing ideas", state = "Focused", timeMode = TimeMode.COUNT_UP_NOW)),

        // AFK / Break & Lifestyle
        AestheticTemplate("afk_short", "Quick AFK", "AFK / Break", "10-minute away countdown timer", TemplateIconCategory.BREAK, listOf("afk", "break"), ActivityModel(ActivityType.PLAYING, "Away From Phone", "Stepped away briefly", state = "Back in 10m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 600)),
        AestheticTemplate("coffee", "Coffee Break", "AFK / Break", "15-minute café recharge status", TemplateIconCategory.BREAK, listOf("coffee", "chill"), ActivityModel(ActivityType.PLAYING, "Café Break", "Iced latte in hand", state = "Back in 15m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900)),
        AestheticTemplate("cooking", "Kitchen Mode", "AFK / Break", "30-minute cooking countdown", TemplateIconCategory.BREAK, listOf("food", "cozy"), ActivityModel(ActivityType.PLAYING, "Cooking", "Trying a new recipe", state = "Hands busy!", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800)),
        AestheticTemplate("workout", "Gym Session", "AFK / Break", "Active training & workout session", TemplateIconCategory.FITNESS, listOf("workout", "fitness"), ActivityModel(ActivityType.COMPETING, "Workout", "Push day • High energy", state = "Hydrating", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("travel", "On The Road", "AFK / Break", "Traveling away from desk status", TemplateIconCategory.TRAVEL, listOf("travel", "trip"), ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW)),

        // Aesthetic
        AestheticTemplate("chill", "Chill Vibes", "Aesthetic", "Relaxed open-DMs presence", TemplateIconCategory.AESTHETIC, listOf("chill", "relax"), ActivityModel(ActivityType.PLAYING, "Chill Mode", "Taking it slow", state = "DMs open", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cozy", "Cozy Evening", "Aesthetic", "Warm evening wind-down status", TemplateIconCategory.AESTHETIC, listOf("cozy", "warm"), ActivityModel(ActivityType.PLAYING, "Cozy Evening", "Warm tea & soft lamp", state = "Unwinding", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cyberpunk", "Cyberpunk Signal", "Aesthetic", "Futuristic stylized presence", TemplateIconCategory.AESTHETIC, listOf("cyberpunk", "neon"), ActivityModel(ActivityType.PLAYING, "NEON // 2099", "Sector 07 • Rain protocol", state = "Signal locked", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("minimal", "Minimal Clean", "Aesthetic", "Ultra-minimal lowercase presence", TemplateIconCategory.AESTHETIC, listOf("minimal", "clean"), ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "—"))
    )
}

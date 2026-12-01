package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.*

data class AestheticTemplate(val id: String, val title: String, val folder: String, val tags: List<String>, val activity: ActivityModel)

object BuiltInTemplates {
    val all: List<AestheticTemplate> = listOf(
        AestheticTemplate("chill", "Chill Vibes", "Mood", listOf("chill", "relax"), ActivityModel(ActivityType.PLAYING, "Chill Mode", "Taking it slow ✦", state = "DMs open", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("study", "Deep Study", "Focus", listOf("study", "focus"), ActivityModel(ActivityType.PLAYING, "Study Session", "Pomodoro • 25 min block", state = "Do not disturb", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500)),
        AestheticTemplate("coding", "Late Night Coding", "Work", listOf("coding", "dev"), ActivityModel(ActivityType.PLAYING, "Code Studio", "Building Android apps", state = "Kotlin + Compose", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("music", "Music Drift", "Audio", listOf("music", "lofi"), ActivityModel(ActivityType.LISTENING, "Midnight Playlist", "Lo-Fi & Synthwave", state = "Headphones on", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 210)),
        AestheticTemplate("stream", "Live Stream", "Stream", listOf("streaming", "live"), ActivityModel(ActivityType.STREAMING, "Live Broadcast", "Hanging out live", state = "Chat open", streamUrl = "https://twitch.tv", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("hang_cozy", "Hang Out", "Social", listOf("hang", "voice"), ActivityModel(ActivityType.HANG_STATUS, "Hanging Out", "Open lounge", state = "Chilling in voice", statusDisplay = StatusDisplay.STATE, hangMood = "Chilling in voice")),
        AestheticTemplate("night_owl", "Night Owl", "Mood", listOf("night", "aesthetic"), ActivityModel(ActivityType.WATCHING, "3 AM Thoughts", "City lights & quiet streets", state = "Awake past midnight", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("workout", "Gym Session", "Lifestyle", listOf("workout", "fitness"), ActivityModel(ActivityType.COMPETING, "Workout", "Push day • High energy", state = "Hydrating", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("travel", "On The Road", "Lifestyle", listOf("travel", "trip"), ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views ✈", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("minimal", "Minimal Dot", "Minimal", listOf("minimal", "clean"), ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "—")),
        AestheticTemplate("cyberpunk", "Cyberpunk Neon", "Aesthetic", listOf("cyberpunk", "neon"), ActivityModel(ActivityType.PLAYING, "ＮＥＯＮ // ２０９９", "Sector 07 • Rain protocol", state = "Signal locked", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cozy", "Cozy Corner", "Mood", listOf("cozy", "warm"), ActivityModel(ActivityType.PLAYING, "Cozy Evening", "Warm tea & soft lamp", state = "Unwinding", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("coffee", "Coffee Break", "Lifestyle", listOf("coffee", "chill"), ActivityModel(ActivityType.PLAYING, "Café Break", "Iced latte in hand", state = "Back in 15m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900)),
        AestheticTemplate("drive", "Night Drive", "Mood", listOf("drive", "night"), ActivityModel(ActivityType.LISTENING, "Night Drive", "Cruising under streetlights", state = "No destination", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("reading", "Reading Hour", "Focus", listOf("books", "reading"), ActivityModel(ActivityType.WATCHING, "Reading", "Chapter by chapter", state = "Slow replies", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("design", "Design Sprint", "Work", listOf("design", "art"), ActivityModel(ActivityType.PLAYING, "Creative Lab", "Sketching UI concepts", state = "In flow state", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("cinema", "Movie Night", "Entertainment", listOf("movies", "watch"), ActivityModel(ActivityType.WATCHING, "Cinema Night", "Popcorn ready", state = "No spoilers!", partyCur = 1, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("podcast", "Podcast Walk", "Audio", listOf("podcast", "walk"), ActivityModel(ActivityType.LISTENING, "Podcast", "Evening walk & episodes", state = "Stepping outside", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("pomodoro", "Loop Pomodoro", "Focus", listOf("pomodoro", "study"), ActivityModel(ActivityType.PLAYING, "Focus Loop", "25m Sprint • Auto-loop", state = "Deep work", timeMode = TimeMode.LOOPING, durationSec = 1500)),
        AestheticTemplate("rain", "Rainy Day", "Mood", listOf("rain", "cozy"), ActivityModel(ActivityType.LISTENING, "Rain & Thunder", "Watching drops on glass", state = "Peaceful", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("photo", "Photo Walk", "Lifestyle", listOf("camera", "travel"), ActivityModel(ActivityType.PLAYING, "Street Photography", "Chasing golden hour", state = "Out shooting", timeMode = TimeMode.COUNT_UP_NOW)),
        AestheticTemplate("stargaze", "Stargazing", "Aesthetic", listOf("space", "night"), ActivityModel(ActivityType.WATCHING, "Night Sky ✦", "Counting constellations", state = "Offline mind", timeMode = TimeMode.COUNT_UP_NOW))
    )
}

// Local AAR wrapper module required by AGP 8+ so :engine (Android library) can consume
// discord_partner_sdk.aar with both Prefab native headers/libs AND APK packaging in :app.
configurations.maybeCreate("default")
artifacts.add("default", file("../engine/libs/discord_partner_sdk.aar"))

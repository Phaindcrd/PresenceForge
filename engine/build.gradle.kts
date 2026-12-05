plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

val discordAarFile = file("libs/discord_partner_sdk.aar")
val hasDiscordSdk = discordAarFile.exists()

android {
    namespace = "phaindcrd.presenceforge.engine"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("boolean", "HAS_DISCORD_SDK", hasDiscordSdk.toString())

        if (hasDiscordSdk) {
            externalNativeBuild {
                cmake {
                    // Verify STL matches discord_partner_sdk.aar prefab/modules/discord_partner_sdk/module.json
                    arguments("-DANDROID_STL=c++_shared")
                    cppFlags("-std=c++17")
                }
            }
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
            }
        }
    }

    buildFeatures {
        buildConfig = true
        prefab = hasDiscordSdk
    }

    if (hasDiscordSdk) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    if (hasDiscordSdk) {
        api(project(":discord_sdk"))
    }
    testImplementation(libs.junit)
}

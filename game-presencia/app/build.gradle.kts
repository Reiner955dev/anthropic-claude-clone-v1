plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val discordSdkAar = file("libs/discord_partner_sdk.aar")
val discordSdkAvailable = discordSdkAar.exists()

android {
    namespace = "com.gamepresencia.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gamepresencia.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("boolean", "DISCORD_SDK_ENABLED", discordSdkAvailable.toString())

        if (discordSdkAvailable) {
            externalNativeBuild {
                cmake {
                    cppFlags += "-std=c++20"
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        prefab = true
    }

    kotlinOptions { jvmTarget = "17" }

    if (discordSdkAvailable) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    if (discordSdkAvailable) {
        implementation(files("libs/discord_partner_sdk.aar"))
    }
    debugImplementation("androidx.compose.ui:ui-tooling")
}

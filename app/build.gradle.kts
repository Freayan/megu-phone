plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The Discord Social SDK (Rich Presence). Its headers and libraries are unpacked from the
// .aar before the native bridge in src/main/cpp is compiled.
val discordSdkDir = layout.buildDirectory.dir("discord-sdk").get().asFile
val extractDiscordSdk by tasks.registering(Sync::class) {
    from(zipTree(file("libs/discord_partner_sdk.aar"))) {
        include("prefab/modules/discord_partner_sdk/include/**")
        include("jni/arm64-v8a/**")
        include("jni/armeabi-v7a/**")
    }
    into(discordSdkDir)
}
tasks.configureEach {
    if (name == "preBuild" || name.startsWith("configureCMake") ||
        name.startsWith("generateJsonModel") || name.startsWith("buildCMake")
    ) {
        dependsOn(extractDiscordSdk)
    }
}

android {
    namespace = "com.megu.phone"
    compileSdk = 35
    ndkVersion = "27.3.13750724"

    defaultConfig {
        applicationId = "com.megu.phone"
        minSdk = 24
        targetSdk = 35
        versionCode = 73
        versionName = "0.11.37"

        // Sent to meguanime.com in the X-Megu-App header so the site can tell this app
        // from a scraper. The value comes from the build machine (the MEGU_APP_KEY
        // GitHub secret) and is never stored in the repository. Empty = header not sent.
        val appKey = (System.getenv("MEGU_APP_KEY") ?: "")
            .replace(Regex("[^A-Za-z0-9._~+/=-]"), "")
        buildConfigField("String", "MEGU_APP_KEY", "\"$appKey\"")

        // Only 64-bit and 32-bit ARM phones. The SDK's library is large, so no x86.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DDISCORD_SDK_DIR=${discordSdkDir.absolutePath}"
                )
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    // A fixed debug key, so every new build installs over the previous one
    // without having to uninstall the app first.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.p12")
            storePassword = "android"
            keyAlias = "meguphone"
            keyPassword = "android"
            storeType = "pkcs12"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    val media3 = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")

    // Discord Social SDK, for Rich Presence (trimmed to the ARM libraries).
    implementation(files("libs/discord_partner_sdk.aar"))
    // The Discord login opens in a Custom Tab (the SDK needs this library for that).
    implementation("androidx.browser:browser:1.8.0")
}

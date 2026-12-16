plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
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
    // The namespace only names the generated R/BuildConfig classes. It must differ from :shared's
    // ("com.megu.phone", which the moved code imports R and BuildConfig from), because AGP refuses
    // two modules with one namespace. The app's identity is applicationId, and that is unchanged.
    namespace = "com.megu.phone.app"
    compileSdk = libs.versions.compileSdk.get().toInt()
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "com.megu.phone"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = libs.versions.appVersionCode.get().toInt()
        versionName = libs.versions.appVersionName.get()

        // (The X-Megu-App key, MEGU_APP_KEY, is read in :shared/build.gradle.kts, where the code
        // that sends it lives.)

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
    // without having to uninstall the app first. debug.p12 is not in the repository
    // (see .gitignore); it is expected in this folder.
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
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // All app code lives in :shared (androidMain). This module is the Android shell:
    // MainActivity, the manifest, signing and packaging, and the native Discord bridge.
    implementation(project(":shared"))

    // What MainActivity itself uses. :shared keeps its dependencies private (implementation),
    // so anything this module compiles against is listed here.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Discord Social SDK, for Rich Presence (trimmed to the ARM libraries). The Kotlin side in
    // :shared only reaches it through JNI and Class.forName, so it is packaged here with the
    // native bridge that loads it.
    implementation(files("libs/discord_partner_sdk.aar"))
    // The Discord login opens in a Custom Tab (the SDK needs this library for that).
    implementation(libs.androidx.browser)
}

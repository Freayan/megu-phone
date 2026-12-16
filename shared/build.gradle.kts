import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    // Source sets: commonMain, androidMain, desktopMain, plus jvmCommonMain, which Android and
    // desktop both see. It exists so JVM-only code (OkHttp, java.*) can be shared by the two
    // targets without a Ktor rewrite. Put code in src/jvmCommonMain/kotlin.
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("jvmCommon") {
                withAndroidTarget()
                withJvm()
            }
        }
    }

    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    jvm("desktop") {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        commonMain.dependencies {
            // Same version the Android app already used (via coroutines-android).
            implementation(libs.kotlinx.coroutines.core)

            // The Compose compiler plugin is applied to every compilation of this module, and it
            // refuses to compile without the Compose runtime on the classpath (Android gets it
            // from the BOM below, desktop needs this). On Android this resolves to the same
            // androidx runtime as before: Compose Multiplatform 1.7.0 maps to Compose 1.7.1,
            // and the BOM's 1.7.4 is higher, so the BOM wins. Re-check that with
            //   ./gradlew :androidApp:dependencies --configuration debugRuntimeClasspath
            // before adding more org.jetbrains.compose artifacts here.
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.components.resources)
            implementation(libs.multiplatform.navigation.compose)
            implementation(libs.multiplatform.lifecycle.runtime.compose)
            implementation(libs.coil3.compose)
            implementation(libs.coil3.network.okhttp)

            // JSON element tree (JsonObject, JsonArray...) for the data layer. It replaces
            // org.json, which only exists on Android. See data/JsonCompat.kt.
            implementation(libs.kotlinx.serialization.json)
        }

        // The data layer's JVM code (OkHttp, java.io...), shared by Android and desktop. The
        // set is created by the hierarchy template above and has no generated accessor, so it
        // is found by name.
        sourceSets.matching { it.name == "jvmCommonMain" }.all {
            dependencies {
                implementation(libs.okhttp)
            }
        }

        // Common tests run on the JVM with ./gradlew :shared:desktopTest.
        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        // Everything the app used before the split. All the existing code still lives here, so
        // this list is the old :app dependency list, unchanged, with the same versions.
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.ui)
            implementation(libs.androidx.ui.graphics)
            implementation(libs.androidx.material3)
            implementation(libs.androidx.material.icons.core)

            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)

            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.okhttp)
            implementation(libs.coil.compose)

            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.exoplayer.hls)
            implementation(libs.androidx.media3.exoplayer.dash)
            implementation(libs.androidx.media3.ui)
            implementation(libs.androidx.media3.datasource.okhttp)

            // Custom Tab for the Discord login.
            implementation(libs.androidx.browser)
        }
    }
}

android {
    // Kept as "com.megu.phone" on purpose: the existing code imports com.megu.phone.R and
    // com.megu.phone.BuildConfig, and this namespace is what makes those two classes appear in
    // this module with the same names. Changing it means editing those imports in ~15 files.
    namespace = "com.megu.phone"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()

        // Sent to meguanime.com in the X-Megu-App header so the site can tell this app
        // from a scraper. The value comes from the build machine (the MEGU_APP_KEY
        // GitHub secret) and is never stored in the repository. Empty = header not sent.
        val appKey = (System.getenv("MEGU_APP_KEY") ?: "")
            .replace(Regex("[^A-Za-z0-9._~+/=-]"), "")
        buildConfigField("String", "MEGU_APP_KEY", "\"$appKey\"")

        // Library modules do not get VERSION_NAME in BuildConfig, but Repo.kt reads it for the
        // User-Agent. Same value as the app's versionName (both come from the version catalog).
        buildConfigField("String", "VERSION_NAME", "\"${libs.versions.appVersionName.get()}\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}


compose.resources {
    publicResClass = true
    packageOfResClass = "com.megu.phone.generated.resources"
    generateResClass = always
}

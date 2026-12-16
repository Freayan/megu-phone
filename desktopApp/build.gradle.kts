plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

dependencies {
    // The shared library's desktop variant (today: only the common code, e.g. data/Models.kt).
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    // Dispatchers.Main on desktop (Compose runs on the Swing event thread).
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.megu.desktop.MainKt"
    }
}

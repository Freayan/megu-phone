// Plugins are declared once here (with their versions from gradle/libs.versions.toml) and
// applied in the modules. Declaring every Kotlin plugin variant here keeps them on one
// classloader, which Gradle needs when Android and multiplatform modules share a build.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9.x has built-in Kotlin; do NOT apply org.jetbrains.kotlin.android.
    alias(libs.plugins.kotlin.compose) apply false
}

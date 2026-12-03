// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 内建 Kotlin 支持：不需要 org.jetbrains.kotlin.android
    alias(libs.plugins.kotlin.compose) apply false
}

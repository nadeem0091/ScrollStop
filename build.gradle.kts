// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied anywhere (AGP 9 compiles Kotlin itself); this only pins the Kotlin version
    // so that the Compose compiler plugin and the Kotlin compiler always match.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

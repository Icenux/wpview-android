buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        // Public API dump for :wpview (see wpview/build.gradle.kts).
        classpath(libs.binary.compatibility.validator)
        classpath(libs.asm.tree)
        classpath(libs.kotlin.metadata.jvm)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.roborazzi) apply false
}

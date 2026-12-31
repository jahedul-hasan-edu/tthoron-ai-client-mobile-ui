import com.diffplug.spotless.LineEnding

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.play.publisher) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
}

// Formatting for the whole repo, build-logic included. Rules: .editorconfig.
// Spotless ignores the rules .editorconfig turns off, so they are repeated here.
val disabledKtlintRules = listOf("class-signature", "function-signature", "filename").associate { "ktlint_standard_$it" to "disabled" }

spotless {
    lineEndings = LineEnding.PRESERVE
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**", "**/BrandGeometry.kt") // generated file
        ktlint(libs.versions.ktlint.get()).setEditorConfigPath(rootProject.file(".editorconfig")).editorConfigOverride(disabledKtlintRules)
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(libs.versions.ktlint.get()).setEditorConfigPath(rootProject.file(".editorconfig")).editorConfigOverride(disabledKtlintRules)
    }
}

// Everything to run before finishing a task: formatting, lint, unit tests and screenshots.
val checkAll = tasks.register("checkAll") {
    group = "verification"
    description = "Runs formatting, lint, unit and screenshot checks for all modules."
    dependsOn("spotlessCheck", ":app:verifyRoborazziDebug")
}
subprojects {
    val module = path
    pluginManager.withPlugin("com.android.base") {
        checkAll.configure { dependsOn("$module:lintDebug", "$module:testDebugUnitTest") }
    }
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        checkAll.configure { dependsOn("$module:test") }
    }
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    id("dev.detekt") version "2.0.0-alpha.8"
}

detekt {
    source.setFrom("app/src", "core/chess/src", "core/game/src", "core/protocol/src", "core/multiplayer/src")
    baseline = file("detekt-baseline.xml")
}

tasks.register("codeCheck") {
    group = "verification"
    description = "Runs Detekt, Android Lint and unit tests for the app and core modules."
    dependsOn(
        "detekt",
        ":app:lintDebug",
        ":app:testDebugUnitTest",
        ":core:chess:test",
        ":core:game:test",
        ":core:protocol:test",
        ":core:multiplayer:test",
        ":server:test",
    )
}

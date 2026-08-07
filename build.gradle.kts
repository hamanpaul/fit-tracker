plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}


tasks.register<Exec>("testpilot") {
    group = "verification"
    description = "Runs TestPilot emulator verification script for recent merged PR commits"
    val extraArgs = if (project.hasProperty("testpilot.args")) {
        (project.property("testpilot.args") as String).split(" ").filter { it.isNotBlank() }
    } else {
        emptyList()
    }
    executable = "${rootDir}/scripts/testpilot.sh"
    args = if (extraArgs.isNotEmpty()) extraArgs else listOf("--dry-run")
}

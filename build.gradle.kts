plugins {
    //trick: for the same plugin versions in all sub-modules
    id("com.android.application").version("9.5.3").apply(false)
    id("com.android.library").version("9.5.3").apply(false)
    id("com.squareup.sqldelight").version("1.5.5").apply(false)
    // SQLDelight 1.5.5 ships Kotlin/Native libraries built with Kotlin 1.5.31.
    // Keep 2.4 until a SQLDelight major upgrade can change the public driver API.
    kotlin("android").version("2.4.21").apply(false)
    kotlin("plugin.compose").version("2.4.21").apply(false)
    kotlin("multiplatform").version("2.4.21").apply(false)
    kotlin("plugin.serialization").version("2.4.21").apply(false)
    id("org.sonarqube") version "5.0.0.4638"
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}

sonarqube {
    properties {
        property("sonar.projectKey", "sora:x-networking")
        property("sonar.projectName", "x-networking")
        property("sonar.exclusions", "**/*.txt,**/*.kts")
        property("sonar.coverage.jacoco.xmlReportPaths", "${project.projectDir}/build/reports/coverage/*.xml")
    }
}

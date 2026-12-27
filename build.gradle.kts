plugins {
    id("com.android.application").version("9.5.3").apply(false)
    id("com.android.kotlin.multiplatform.library").version("9.5.3").apply(false)
    id("app.cash.sqldelight").version("2.4.1").apply(false)
    id("com.android.lint").version("9.5.3").apply(false)
    kotlin("plugin.compose").version("2.5.0").apply(false)
    kotlin("multiplatform").version("2.5.0").apply(false)
    kotlin("plugin.serialization").version("2.5.0").apply(false)
    id("org.sonarqube") version "7.6.0.18749"
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}

sonar {
    properties {
        property("sonar.projectKey", "sora:x-networking")
        property("sonar.projectName", "x-networking")
        property("sonar.exclusions", "**/*.txt,**/*.kts")
        property("sonar.coverage.jacoco.xmlReportPaths", "${project.projectDir}/build/reports/coverage/*.xml")
    }
}

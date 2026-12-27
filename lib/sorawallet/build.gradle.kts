import org.jetbrains.kotlin.gradle.plugin.mpp.DisableCacheInKotlinVersion
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeCacheApi
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework
import org.jetbrains.kotlin.konan.target.KonanTarget

plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("com.android.lint")
    id("maven-publish")
    kotlin("plugin.serialization")
}

val libVersion = providers.gradleProperty("libVersion").get()

group = "jp.co.soramitsu.xnetworking"
version = libVersion

publishing {
    repositories {
        maven {
            name = "scnRepo"
            url = uri(if (hasProperty("RELEASE_REPOSITORY_URL")) property("RELEASE_REPOSITORY_URL")!! else System.getenv()["RELEASE_REPOSITORY_URL"]!!)
            credentials {
                username = if (hasProperty("NEXUS_USERNAME")) (property("NEXUS_USERNAME") as String) else System.getenv()["NEXUS_USERNAME"]
                password = if (hasProperty("NEXUS_PASSWORD")) (property("NEXUS_PASSWORD") as String) else System.getenv()["NEXUS_PASSWORD"]
            }
        }
        maven {
            name = "scnRepoLocal"
            url = layout.buildDirectory.dir("scnrepo").get().asFile.toURI()
        }
    }
}

val coroutineVersion = providers.gradleProperty("coroutineVersion").get()
val ktorVersion = providers.gradleProperty("ktorVersion").get()

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class, KotlinNativeCacheApi::class)
kotlin {
    applyDefaultHierarchyTemplate()
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    val xcf = XCFramework()

    android {
        namespace = "jp.co.soramitsu.xnetworking.sorawallet"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 26
        withHostTest {}
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
        }
    }

    // Match the simulator to the host. Release jobs can also request a universal XCFramework.
    val universal = providers.gradleProperty("universalIos").map(String::toBoolean).getOrElse(false)
    val intel = System.getProperty("os.arch") in setOf("x86_64", "amd64")
    buildList {
        add(iosArm64())
        if (intel || universal) add(iosX64())
        if (!intel || universal) add(iosSimulatorArm64())
    }.forEach {
        it.binaries.framework {
            baseName = "sorawallet"
            xcf.add(this)
            export(project.dependencies.project(":lib:basic"))
        }
        it.binaries.all {
            if (target.konanTarget == KonanTarget.IOS_SIMULATOR_ARM64 && buildType == NativeBuildType.DEBUG) {
                disableNativeCache(
                    version = DisableCacheInKotlinVersion.`2_5_0`,
                    reason = "Xcode 27.2 misidentifies Kotlin/Native prebuilt archive members as Swift modules, losing debug lines."
                )
            }
            linkerOpts("-lsqlite3")
        }
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(project.dependencies.project(":lib:basic"))
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")

                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutineVersion")

                implementation("io.ktor:ktor-client-core:$ktorVersion")
                implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
                implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
                implementation("io.ktor:ktor-client-logging:$ktorVersion")

                implementation("com.russhwolf:multiplatform-settings:1.3.0")
                implementation("com.russhwolf:multiplatform-settings-serialization:1.3.0")
            }
        }
        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation("io.ktor:ktor-client-mock:$ktorVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$coroutineVersion")
            }
        }
        named("androidMain") {
            dependencies {
                implementation("io.ktor:ktor-client-okhttp:$ktorVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:$coroutineVersion")
            }
        }

        named("iosMain") {
            dependencies {
                implementation("io.ktor:ktor-client-darwin:$ktorVersion")
            }
        }
    }
}

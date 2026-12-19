import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.maven.publish)
}

group = findProperty("GROUP") as String
version = findProperty("VERSION_NAME") as String

@OptIn(ExperimentalKotlinGradlePluginApi::class, ExperimentalWasmDsl::class)
kotlin {
    jvmToolchain(libs.versions.javaCompiler.get().toInt())

    applyDefaultHierarchyTemplate {
        common {
            group("nonAndroid") {
                withJvm()
                withJs()
                withWasmJs()
                withNative()
            }
        }
    }

    android {
        namespace = "com.commit451.coiltransformations"
        compileSdk {
            version = release(libs.versions.compileSdkMajor.get().toInt()) {
                minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.libraryMinSdk.get().toInt()

        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    js { browser() }
    wasmJs { browser() }

    // Retain the deployment targets used before Kotlin 2.5 raised its defaults.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
        iosTarget.binaries.configureEach {
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=${libs.versions.iosMin.get()}"
        }
    }
    macosArm64 {
        binaries.configureEach {
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.macos=${libs.versions.macosMin.get()}"
        }
    }
    linuxX64()
    linuxArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.coil.core)
        }
        androidMain.dependencies {
            api(libs.androidx.core.ktx)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.test.junit)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

mavenPublishing {
    configure(KotlinMultiplatform(javadocJar = JavadocJar.Empty()))
    publishToMavenCentral(automaticRelease = true)
    if (System.getenv("RELEASE_SIGNING_ENABLED") == "true") {
        signAllPublications()
    }
}

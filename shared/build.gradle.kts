plugins {
    kotlin("multiplatform")
}

kotlin {
    // Android consumes the JVM artifact. Keep commonMain independent of Android APIs.
    jvm()
    iosArm64()
    iosSimulatorArm64()
    iosX64()

    sourceSets.commonMain.dependencies {
        implementation("androidx.room:room-common:2.8.4")
    }

    sourceSets.commonTest.dependencies {
        implementation(kotlin("test"))
    }

    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "FlaneurShared"
            isStatic = true
        }
    }
}

import java.security.MessageDigest

plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.android.library")
    id("com.google.devtools.ksp")
    id("androidx.room")
}

val catalogue = rootProject.file("app/src/main/assets/monuments.db")
val generatedCatalogue = layout.buildDirectory.dir("generated/catalogue")
val generateCatalogueName by tasks.registering {
    inputs.file(catalogue)
    outputs.dir(generatedCatalogue)
    doLast {
        check(catalogue.isFile && catalogue.inputStream().use { stream ->
            val header=ByteArray(16)
            stream.read(header)==16 && header.toString(Charsets.US_ASCII)=="SQLite format 3\u0000"
        }) { "Catalogue SQLite absent ou non extrait de Git LFS. Exécuter git lfs pull avant de compiler." }
        val digest = MessageDigest.getInstance("SHA-256")
        catalogue.inputStream().use { stream ->
            val buffer = ByteArray(65536)
            var count = stream.read(buffer)
            while (count > 0) { digest.update(buffer, 0, count); count = stream.read(buffer) }
        }
        val revision = digest.digest().take(8).joinToString("") { "%02x".format(it) }
        val source = generatedCatalogue.get().file("fr/pierresdefrance/data/CatalogueName.kt").asFile
        source.parentFile.mkdirs()
        source.writeText("""package fr.pierresdefrance.data

internal const val CATALOGUE_NAME = "monuments-$revision.db"
""")
    }
}

kotlin {
    sourceSets.commonMain.get().kotlin.srcDir(generateCatalogueName)
    androidTarget {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
    jvm()
    sourceSets.androidMain.get().kotlin.srcDir("src/androidJvm/kotlin")
    sourceSets.jvmMain.get().kotlin.srcDir("src/androidJvm/kotlin")
    iosArm64()
    iosSimulatorArm64()
    iosX64()

    val ktor = "3.3.1"
    sourceSets.androidMain.dependencies {
        implementation("io.ktor:ktor-client-okhttp:$ktor")
    }
    sourceSets.commonMain.dependencies {
        implementation(compose.foundation)
        implementation(compose.material3)
        implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
        implementation("io.coil-kt.coil3:coil-compose:3.3.0")
        implementation("io.coil-kt.coil3:coil-network-core:3.3.0")
        implementation("io.ktor:ktor-client-core:$ktor")
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        implementation("com.mohamedrejeb.ksoup:ksoup-entities:0.5.0")
        api("androidx.room:room-runtime:2.8.4")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    }
    sourceSets.iosMain.dependencies {
        implementation("io.coil-kt.coil3:coil-network-ktor3:3.3.0")
        implementation("io.ktor:ktor-client-darwin:$ktor")
        implementation("androidx.sqlite:sqlite-bundled:2.6.2")
    }
    sourceSets.jvmTest.dependencies {
        implementation("androidx.sqlite:sqlite-bundled:2.6.2")
    }

    sourceSets.commonTest.dependencies {
        implementation(kotlin("test"))
        implementation("io.ktor:ktor-client-mock:$ktor")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    }

    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "FlaneurShared"
            isStatic = true
        }
    }
}

android {
    namespace = "fr.pierresdefrance.shared"
    compileSdk = 36
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig { minSdk = 26 }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    for (target in listOf("Android", "Jvm", "IosArm64", "IosSimulatorArm64", "IosX64")) {
        add("ksp$target", "androidx.room:room-compiler:2.8.4")
    }
}

tasks.named<Test>("jvmTest") {
    inputs.file(catalogue)
    inputs.file(catalogue.resolveSibling("discovery_selection.json"))
    systemProperty("catalogue", catalogue.absolutePath)
}

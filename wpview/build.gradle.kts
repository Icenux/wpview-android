import kotlinx.validation.api.dump
import kotlinx.validation.api.filterOutNonPublic
import kotlinx.validation.api.loadApiFromJvmClasses

// The viewer library: one Compose entry point, no networking, no permissions.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
    `maven-publish`
}

android {
    namespace = "app.icenux.wpview"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = true
        error += setOf("MissingTranslation", "HardcodedText")
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    explicitApi()
}

// Screenshot tests: `recordRoborazziDebug` writes the references, `verifyRoborazziDebug` compares.
roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

// JitPack builds this publication from a release tag (see jitpack.yml).
publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "com.github.Icenux"
            artifactId = "wpview-android"
            version = "0.0.1"
            afterEvaluate { from(components["release"]) }
        }
    }
}

dependencies {
    // Types from these libraries appear in the public API (ImageLoader, MediaSource.Factory, Offset, Modifier).
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.coil.compose)
    api(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.gif)
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.androidx.exifinterface)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Public API check. Neither the binary-compatibility-validator plugin nor the Kotlin plugin's ABI
// validation sees the Android Gradle plugin's built-in Kotlin yet, so the dump is made here with the
// validator's library from the release classes. `apiDump` writes api/wpview.api, `apiCheck` compares.
abstract class ApiDumpTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classes: ConfigurableFileCollection

    protected fun render(): String {
        val streams = classes.asFileTree.matching { include("**/*.class") }.files.sorted().asSequence()
            .map { it.readBytes().inputStream() }
        return streams.loadApiFromJvmClasses().filterOutNonPublic().dump(StringBuilder()).toString()
    }
}

abstract class ApiWriteTask : ApiDumpTask() {
    @get:OutputFile
    abstract val dumpFile: RegularFileProperty

    @TaskAction
    fun write() = dumpFile.get().asFile.writeText(render())
}

abstract class ApiCheckTask : ApiDumpTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val dumpFile: RegularFileProperty

    @TaskAction
    fun check() {
        val expected = dumpFile.get().asFile.readText()
        if (render() != expected) {
            throw GradleException("Public API differs from api/wpview.api. Review the change and run apiDump.")
        }
    }
}

// The compile task is registered later by the Android plugin, so it is looked up lazily.
val releaseClasses = files(tasks.matching { it.name == "compileReleaseKotlin" })
val apiFile = layout.projectDirectory.file("api/wpview.api")

tasks.register<ApiWriteTask>("apiDump") {
    group = "verification"
    description = "Writes the public API of the library to api/wpview.api."
    classes.from(releaseClasses)
    dumpFile.set(apiFile)
}

val apiCheck = tasks.register<ApiCheckTask>("apiCheck") {
    group = "verification"
    description = "Fails when the public API differs from api/wpview.api."
    classes.from(releaseClasses)
    dumpFile.set(apiFile)
}

tasks.named("check") { dependsOn(apiCheck) }

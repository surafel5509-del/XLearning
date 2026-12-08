plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Resolve Robolectric's android-all-instrumented SDK jar(s) through Gradle's mavenCentral() + CI Gradle cache
// and run Robolectric offline from a staged directory (avoids mid-test HTTP 429s from repo1.maven.org).
// Separate resolvable configurations per SDK: a single configuration would apply Gradle's
// one-version-per-module conflict resolution to org.robolectric:android-all-instrumented and drop SDK 34.
val robolectricAndroidAll34 by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
val robolectricAndroidAll35 by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
val robolectricOfflineDir = layout.buildDirectory.dir("robolectric/offline")
val robolectricExpectedJars = listOf(
    "android-all-instrumented-${libs.versions.robolectricAndroidAll34.get()}.jar",
    "android-all-instrumented-${libs.versions.robolectricAndroidAll35.get()}.jar"
)
// Instrumented SDK jars are ~130–200 MB each; treat anything <= 50 MB as absent/partial.
fun File.isCompleteRobolectricJar(): Boolean = isFile && length() > 50_000_000L

val stageRobolectricAndroidAll = tasks.register("stageRobolectricAndroidAll") {
    // Version-keyed inputs keep up-to-date / onlyIf checks free of repository resolution, so a restored
    // actions/cache copy of app/build/robolectric/offline runs with ZERO network calls (no HTTP 429 window).
    inputs.property("robolectricExpectedJars", robolectricExpectedJars)
    outputs.dir(robolectricOfflineDir)
    onlyIf {
        val dir = robolectricOfflineDir.get().asFile
        val ready = robolectricExpectedJars.all { name -> File(dir, name).isCompleteRobolectricJar() }
        if (ready) logger.lifecycle("[XL-CI] reusing cached Robolectric offline jars in $dir")
        !ready
    }
    doLast {
        val dir = robolectricOfflineDir.get().asFile
        dir.mkdirs()
        (robolectricAndroidAll34 + robolectricAndroidAll35).forEach { src ->
            if (src.name in robolectricExpectedJars && src.isCompleteRobolectricJar()) {
                src.copyTo(File(dir, src.name), overwrite = true)
            }
        }
        robolectricExpectedJars.forEach { name ->
            val staged = File(dir, name)
            if (!staged.isCompleteRobolectricJar()) {
                throw GradleException("Offline Robolectric SDK jar missing or incomplete: $staged")
            }
        }
        val summary = robolectricExpectedJars.joinToString { name ->
            val f = File(dir, name)
            "${f.name} (${f.length()} B)"
        }
        println("[XL-CI] staged Robolectric offline jars in $dir: $summary")
    }
}

android {
    namespace = "com.englishmaster.academy"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.englishmaster.academy"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = libs.versions.versionCode.get().toInt()
        versionName = libs.versions.versionName.get()

        testInstrumentationRunner = "com.englishmaster.academy.AcademyTestRunner"
        vectorDrawables { useSupportLibrary = true }

        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
            arg("room.incremental", "true")
            arg("room.generateKotlin", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.addAll(
                "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
                "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
                "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md"
            )
        }
        jniLibs { useLegacyPackaging = false }
    }

    // Bundled MP3s and pre-gzipped seed packs are already compressed; openFd() needs uncompressed entries.
    androidResources {
        noCompress += setOf("mp3", "gz")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all { test ->
                test.maxHeapSize = "2g"
                test.dependsOn(stageRobolectricAndroidAll)
                test.systemProperty("robolectric.offline", "true")
                test.systemProperty("robolectric.dependency.dir", robolectricOfflineDir.get().asFile.absolutePath)
                test.testLogging {
                    events("passed", "failed", "skipped")
                    showStandardStreams = System.getenv("CI") == "true"
                    if (System.getenv("CI") == "true") {
                        showStackTraces = true
                        showCauses = true
                        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.SHORT
                    }
                }
                // Deterministic single-line markers let ci_run_gradle.sh's live heartbeat pinpoint any hung test
                // even when Actions kills the step at timeout-minutes (before JUnit XML / post-step parsers run).
                if (System.getenv("CI") == "true") {
                    test.addTestListener(object : org.gradle.api.tasks.testing.TestListener {
                        override fun beforeSuite(suite: org.gradle.api.tasks.testing.TestDescriptor) = Unit
                        override fun afterSuite(
                            suite: org.gradle.api.tasks.testing.TestDescriptor,
                            result: org.gradle.api.tasks.testing.TestResult
                        ) = Unit
                        override fun beforeTest(d: org.gradle.api.tasks.testing.TestDescriptor) {
                            if (d.className != null) println("[XL-TEST] START ${d.className}#${d.name}")
                        }
                        override fun afterTest(
                            d: org.gradle.api.tasks.testing.TestDescriptor,
                            result: org.gradle.api.tasks.testing.TestResult
                        ) {
                            if (d.className != null) {
                                println("[XL-TEST] END ${d.className}#${d.name} ${result.resultType} (${result.testCount} tests, ${result.failedTestCount} failed)")
                            }
                        }
                    })
                }
            }
        }
        animationsDisabled = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = false
        disable += setOf("MissingTranslation")
    }
}

dependencies {
    coreLibraryDesugaring(libs.android.desugarJdkLibs)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.window)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.ui.util)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.windowSizeClass)
    implementation(libs.androidx.compose.material.iconsExtended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.datetime)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.archcore.testing)
    testImplementation(libs.androidx.core.ktx)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    robolectricAndroidAll34(libs.robolectric.android.all34)
    robolectricAndroidAll35(libs.robolectric.android.all35)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.navigation.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.espresso.accessibility)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.androidx.navigation.testing)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

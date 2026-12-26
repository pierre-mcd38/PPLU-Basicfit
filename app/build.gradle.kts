import java.time.Duration
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    jacoco
}

val robolectricSdk by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

val robolectricSdkDir = layout.buildDirectory.dir("robolectric-sdk")

val syncRobolectricSdk by tasks.registering(Sync::class) {
    from(robolectricSdk)
    into(robolectricSdkDir)
}

val localKeystoreProperties = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}

fun resolveSigningValue(envKey: String, propKey: String): String? =
    System.getenv(envKey)?.takeIf { it.isNotBlank() }
        ?: localKeystoreProperties.getProperty(propKey)?.takeIf { it.isNotBlank() }

val releaseStorePath = resolveSigningValue("PPLU_KEYSTORE_PATH", "storeFile")
val releaseStorePassword = resolveSigningValue("PPLU_STORE_PASSWORD", "storePassword")
val releaseKeyAlias = resolveSigningValue("PPLU_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = resolveSigningValue("PPLU_KEY_PASSWORD", "keyPassword")
val releaseStoreFile = releaseStorePath?.let { path ->
    val direct = file(path)
    if (direct.exists()) direct else rootProject.file(path)
}?.takeIf { it.exists() }
val hasReleaseSigning = releaseStoreFile != null &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

if (System.getenv("PPLU_REQUIRE_RELEASE_SIGNING") == "true" && !hasReleaseSigning) {
    gradle.taskGraph.whenReady {
        val runsReleaseTask = allTasks.any { task ->
            task.project == project &&
                task.name in setOf("assembleRelease", "packageRelease", "bundleRelease")
        }
        if (runsReleaseTask) {
            throw GradleException(
                "Signature Release requise (PPLU_REQUIRE_RELEASE_SIGNING=true) : " +
                    "configurez PPLU_KEYSTORE_PATH, PPLU_STORE_PASSWORD, PPLU_KEY_ALIAS et PPLU_KEY_PASSWORD."
            )
        }
    }
}

android {
    namespace = "com.basicfit.pplu"
    compileSdk = 36

    val appIdProp = findProperty("ppluApplicationId") as? String
    val appVersionNameProp = (findProperty("ppluVersionName") as? String)?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: throw GradleException("Propriété ppluVersionName manquante dans gradle.properties.")
    require(Regex("""^\d+\.\d+\.\d+$""").matches(appVersionNameProp)) {
        "ppluVersionName invalide ('$appVersionNameProp') : format SemVer attendu (ex. 3.1.0)."
    }
    val ciEnv = System.getenv("GITHUB_RUN_NUMBER")
    val ciRunNumber = ciEnv?.toIntOrNull() ?: 1

    defaultConfig {
        applicationId = appIdProp?.takeIf { it.isNotBlank() } ?: "com.basicfit.pplu.kt"
        minSdk = 26
        targetSdk = 36
        versionCode = maxOf(300, 300 + ciRunNumber)
        versionName = appVersionNameProp

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = false
        xmlReport = true
        htmlReport = true
        error += setOf(
            "UnusedResources",
            "UnusedIds",
            "UnusedNamespace",
            "DuplicateIds"
        )
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.dependsOn(syncRobolectricSdk)
            it.timeout.set(Duration.ofMinutes(5))
            it.systemProperty("robolectric.offline", "true")
            it.systemProperty("robolectric.dependency.dir", robolectricSdkDir.get().asFile.absolutePath)
            it.extensions.configure(JacocoTaskExtension::class.java) {
                isIncludeNoLocationClasses = true
                excludes = listOf("jdk.internal.*")
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

jacoco {
    toolVersion = "0.8.16"
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "17"
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*_Impl*.*",
        "**/*ComposableSingletons*.*",
        "**/ui/theme/**",
        "**/ui/navigation/PpluAppRootKt*.class",
        "**/ui/navigation/AppChromeBarsKt*.class",
        "**/ui/workout/WorkoutScreenKt*.class",
        "**/ui/workout/WorkoutHeroSectionKt*.class",
        "**/ui/workout/WorkoutDialogsAndSheetsKt*.class",
        "**/ui/workout/ExerciseTarget*.class",
        "**/ui/workout/CondensedScreenModeKt*.class",
        "**/ui/components/ExerciseCardKt*.class",
        "**/ui/components/ExerciseCardHeaderKt*.class",
        "**/ui/components/ExerciseCardCoachingKt*.class",
        "**/ui/components/ExerciseCardInputsKt*.class",
        "**/ui/components/ExerciseCardPrimitivesKt*.class",
        "**/ui/components/ExerciseCardToolsKt*.class",
        "**/ui/components/FloatingTimerBarKt*.class",
        "**/ui/components/HistoryBottomSheetKt*.class",
        "**/ui/components/HistoryChartAndRowsKt*.class",
        "**/ui/components/PlateCalculatorBottomSheetKt*.class",
        "**/ui/components/PlateBarVisualizerKt*.class",
        "**/ui/components/WarmupBottomSheetKt*.class",
        "**/ui/story/RecapStoryBottomSheetKt*.class",
        "**/ui/story/StoryPreviewBottomSheetKt*.class",
        "**/ui/system/SystemScreenKt*.class",
        "**/ui/system/SystemSubTab*.class",
        "**/ui/system/SystemActivitySectionKt*.class",
        "**/ui/system/SystemActivityCalendarKt*.class",
        "**/ui/system/SystemWeeklyTrendSectionKt*.class",
        "**/ui/system/SystemVolumeAndBioSectionsKt*.class",
        "**/ui/system/SystemProgramSectionKt*.class",
        "**/ui/system/SystemTimerSettingsSectionKt*.class",
        "**/ui/system/SystemBackupSectionKt*.class",
        "**/ui/system/SystemHealthAndResetSectionsKt*.class",
        "**/ui/system/SystemCommonComponentsKt*.class",
        "**/ui/system/SystemConfirmDialogsKt*.class",
        "**/ui/system/SystemDataDialogsKt*.class",
        "**/ui/system/SystemModalHostKt*.class",
        "**/ui/system/SystemModalState*.class",
        "**/ui/system/SystemResetFlowState*.class",
        "**/ui/system/PersonalRecordsBottomSheetKt*.class",
        "**/ui/system/SessionDetailBottomSheetKt*.class",
        "**/platform/widget/WidgetCompactLayoutsKt*.class",
        "**/platform/widget/WidgetExpandedLayoutsKt*.class",
        "**/platform/widget/WidgetSharedComponentsKt*.class",
        "**/platform/health/HealthConnectRationaleActivity*.class"
    )

    val kotlinClasses = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
        exclude(excludes)
    }
    val javaClasses = fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
        exclude(excludes)
    }

    classDirectories.setFrom(files(kotlinClasses, javaClasses))
    sourceDirectories.setFrom(files("src/main/kotlin", "src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include(
                "jacoco/testDebugUnitTest.exec",
                "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
            )
        }
    )
}

dependencies {
    implementation(project(":domain"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.health.connect)
    implementation(libs.androidx.glance)
    implementation(libs.androidx.glance.appwidget)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    robolectricSdk(libs.robolectric.android.all15)
}

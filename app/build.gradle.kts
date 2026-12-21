plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Release signing comes from environment variables (set by CI from GitHub secrets).
// Without them, only the debug build can be installed.
val keystorePath: String? = System.getenv("DIARY_KEYSTORE_PATH")

// Screenshot tests (src/screenshotTest) only build on request, as they need Robolectric's large
// Android images: ./gradlew testDebugUnitTest -Pscreenshots --tests '*ScreenshotTest*'
val screenshots = project.hasProperty("screenshots")

android {
    namespace = "app.dadsdiary"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.dadsdiary"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("DIARY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("DIARY_KEY_ALIAS")
                keyPassword = System.getenv("DIARY_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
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
    // Lets the migration test open the saved schema of each database version.
    sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")
    if (screenshots) sourceSets["test"].java.srcDir("src/screenshotTest/java")
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            if (screenshots) {
                test.systemProperty("screenshots", "true")
                test.systemProperty("roborazzi.test.record", "true")
            }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// The printed field guide (docs/guide) goes into the app too, for Q Branch's "Read the field guide".
// Copied at build time, so the app always carries the latest version.
abstract class CopyGuide : DefaultTask() {
    @get:InputFile abstract val pdf: RegularFileProperty
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        pdf.get().asFile.copyTo(File(out, "field-guide.pdf"))
    }
}

val copyGuide = tasks.register<CopyGuide>("copyGuide") {
    pdf.set(rootProject.layout.projectDirectory.file("docs/guide/Mission-Log-field-guide.pdf"))
}

androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(copyGuide, CopyGuide::outputDir) }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    // The Holts pub map: OpenStreetMap tiles, no account or key needed.
    implementation(libs.osmdroid)
    // Photos: which way up a picture was taken.
    implementation(libs.androidx.exifinterface)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    if (screenshots) {
        testImplementation(libs.robolectric)
        testImplementation(libs.roborazzi)
        testImplementation(libs.roborazzi.compose)
        testImplementation(platform(libs.compose.bom))
        testImplementation(libs.compose.ui.test.junit4)
    }
    // Lets Compose UI tests start a blank screen in the debug app.
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}

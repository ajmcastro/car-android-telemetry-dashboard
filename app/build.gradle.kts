import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Not in the repository: see docs/PLAY_INTERNAL_TESTING.md. Without it, release builds are unsigned.
val signing = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties")).asText.orNull
        ?.let { load(it.reader()) }
}

android {
    namespace = "io.github.ajmcastro.telemetrydashboard"
    // Asked for by Compose. What the app does at run time follows targetSdk.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    useLibrary("android.car", false)

    defaultConfig {
        applicationId = "io.github.ajmcastro.telemetrydashboard"
        minSdk = 29 // Lowest version that androidx.car.app:app-automotive supports.
        targetSdk = 35
        versionCode = 12
        versionName = "0.11.0"
    }

    flavorDimensions += "distribution"
    productFlavors {
        // With the parked dashboard. Google's rule PE-1 keeps it out of reviewed tracks, so it has an ID of its own.
        create("personal") {
            dimension = "distribution"
            applicationIdSuffix = ".personal"
            isDefault = true
        }
        // Templates, setup and settings only.
        create("store") {
            dimension = "distribution"
        }
    }

    if (signing.isNotEmpty()) {
        val upload = signingConfigs.create("upload") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("storePassword")
        }
        buildTypes.getByName("release").signingConfig = upload
    }

    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        // New library versions are proposed by Dependabot. They must not break an unchanged build.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // API 35 is what Google Play asks of cars. Lint compares with phones.
        disable += "OldTargetApi"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 3).coerceIn(1, 5) }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.car.app)
    implementation(libs.car.app.automotive)
    // CarAppActivity extends a class from here, but version 1.8.0 of the library doesn't pass it on.
    implementation(libs.androidx.fragment)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.car.app.testing)
}

// Checks the manifest that is really shipped, including what libraries add to it.
androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val verify = tasks.register<VerifyCarManifestTask>("verify${name}CarManifest") {
            manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            dashboardAllowed = variant.flavorName == "personal"
        }
        tasks.named("check") { dependsOn(verify) }
    }
}

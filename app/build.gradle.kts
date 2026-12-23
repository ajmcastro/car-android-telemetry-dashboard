import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.ajmcastro.telemetrydashboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.ajmcastro.telemetrydashboard"
        minSdk = 29 // Lowest version that androidx.car.app:app-automotive supports.
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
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

    testOptions.unitTests.isIncludeAndroidResources = true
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

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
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

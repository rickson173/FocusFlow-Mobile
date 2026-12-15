plugins {
    alias(libs.plugins.android.application)
}

// CI release overrides. Normal Android Studio / Auto Reload builds keep the local version.
val focusflowReleaseVersion = providers.gradleProperty("focusflowReleaseVersion").orNull
val focusflowReleaseCode = providers.gradleProperty("focusflowReleaseCode").orNull
require((focusflowReleaseVersion == null) == (focusflowReleaseCode == null)) {
    "Supply both focusflowReleaseVersion and focusflowReleaseCode or neither."
}
if (focusflowReleaseVersion != null) {
    require(Regex("^(0|[1-9][0-9]{0,2})\\.(0|[1-9][0-9]{0,2})\\.(0|[1-9][0-9]{0,2})$").matches(focusflowReleaseVersion)) {
        "Use a stable X.Y.Z release version."
    }
    val parts = focusflowReleaseVersion.split('.').map { it.toInt() }
    val expectedCode = parts[0] * 1000000 + parts[1] * 1000 + parts[2]
    require(expectedCode >= 1000001 && focusflowReleaseCode?.toIntOrNull() == expectedCode) {
        "Release versionCode must follow major*1000000 + minor*1000 + patch."
    }
}

// Never write signing passwords in the repository. CI supplies them only when signing.
val focusflowSigning = listOf(
    "FOCUSFLOW_KEYSTORE", "FOCUSFLOW_STORE_PASSWORD", "FOCUSFLOW_KEY_ALIAS", "FOCUSFLOW_KEY_PASSWORD"
).map { providers.environmentVariable(it).orNull }
val focusflowHasSigning = focusflowSigning.all { !it.isNullOrBlank() }
require(focusflowSigning.none { it != null } || focusflowHasSigning) { "Incomplete release signing configuration." }
require(focusflowReleaseVersion == null || focusflowHasSigning) { "Public version overrides require signing configuration." }

android {
    namespace = "io.github.rickson173.focusflow.mobile"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "io.github.rickson173.focusflow.mobile"
        minSdk = 26
        targetSdk = 36
        versionCode = focusflowReleaseCode?.toInt() ?: 2
        versionName = focusflowReleaseVersion ?: "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (focusflowHasSigning) {
            create("focusflowRelease") {
                storeFile = file(focusflowSigning[0]!!)
                storePassword = focusflowSigning[1]!!
                keyAlias = focusflowSigning[2]!!
                keyPassword = focusflowSigning[3]!!
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-DEV"
        }
        release {
            if (focusflowHasSigning) {
                signingConfig = signingConfigs.getByName("focusflowRelease")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
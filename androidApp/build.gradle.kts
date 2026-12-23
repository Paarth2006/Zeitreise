plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// The release key and its password live in ~/.gradle/gradle.properties, outside the repository. Without
// them, as on CI or in a fresh clone, the release build still works and leaves the APK unsigned.
val releaseKeystore = providers.gradleProperty("ZEITREISE_KEYSTORE")
val releaseKeystorePassword = providers.gradleProperty("ZEITREISE_KEYSTORE_PASSWORD")

android {
    namespace = "com.paarth.zeitreise"
    // The SDK ships API 37 as platform "android-37.0"; naming the minor level lets the IDE find it.
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = "com.paarth.zeitreise"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 2
        versionName = "1.0.1"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (releaseKeystore.isPresent && releaseKeystorePassword.isPresent) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = releaseKeystorePassword.get()
                keyAlias = "zeitreise"
                // A PKCS12 keystore uses one password for the store and the key.
                keyPassword = releaseKeystorePassword.get()
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// Anyone can read a key out of an APK, so a release build stops if the Gemini key would end up in it.
val checkReleaseHasNoGeminiKey = tasks.register("checkReleaseHasNoGeminiKey") {
    dependsOn(":shared:generateApiKeys")
    val keys = rootProject.file(
        "shared/build/generated/apiKeys/commonMain/kotlin/com/paarth/zeitreise/ai/ApiKeys.kt",
    )
    inputs.file(keys)
    doLast {
        check("GEMINI_API_KEY: String = \"\"" in keys.readText()) {
            "This release would contain the Gemini key from local.properties. Add -PpublicBuild to leave it out."
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(checkReleaseHasNoGeminiKey)
}

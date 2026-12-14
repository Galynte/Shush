plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.galynte.shush"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.galynte.shush"
        minSdk = 26
        targetSdk = 37
        versionCode = 7
        versionName = "0.0.7"

        // Tagged releases (1.2.3, no "v" prefix) override the version the same way TapOut does.
        if (System.getenv("GITHUB_REF")?.startsWith("refs/tags/") == true) {
            val tag = System.getenv("GITHUB_REF")!!.removePrefix("refs/tags/")
            versionName = tag
            versionCode = tag.split(".").let { parts ->
                parts[0].toInt() * 10000 +
                    parts[1].toInt() * 100 +
                    (parts.getOrNull(2)?.toInt() ?: 0)
            }
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        getByName("debug")

        // Prefer the upload keystore from the environment so CI never puts passwords on
        // the Gradle argv (android.injected.signing.* shows up in `ps` and daemon logs).
        // Fall back to the local debug keystore for unsigned-secret CI / local release tries.
        val uploadStore = sequenceOf(
            System.getenv("SIGNING_STORE_FILE"),
            "upload-keystore.jks",
        )
            .mapNotNull { path -> path?.takeIf { it.isNotBlank() }?.let(::file)?.takeIf { it.isFile } }
            .firstOrNull()
        val envStorePassword = System.getenv("SIGNING_STORE_PASSWORD")
            ?: System.getenv("KEYSTORE_PASSWORD")
        val envKeyAlias = System.getenv("SIGNING_ALIAS")
            ?: System.getenv("KEY_ALIAS")
        val envKeyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            ?: System.getenv("KEY_PASSWORD")
        val debugKeystore = file(System.getProperty("user.home") + "/.android/debug.keystore")

        val credentialsComplete =
            !envStorePassword.isNullOrEmpty() &&
                !envKeyAlias.isNullOrEmpty() &&
                !envKeyPassword.isNullOrEmpty()
        when {
            uploadStore != null && credentialsComplete -> {
                create("release") {
                    storeFile = uploadStore
                    storePassword = envStorePassword
                    keyAlias = envKeyAlias
                    keyPassword = envKeyPassword
                }
            }
            // Fail closed: a present upload keystore without credentials must not
            // silently fall back to the debug key (the old injected path failed too).
            uploadStore != null -> {
                error(
                    "Found upload keystore at ${uploadStore.path} but " +
                        "SIGNING_STORE_PASSWORD / SIGNING_ALIAS / SIGNING_KEY_PASSWORD are incomplete.",
                )
            }
            debugKeystore.exists() -> {
                create("release") {
                    storeFile = debugKeystore
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            signingConfig = signingConfigs.getByName("debug")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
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

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    jvmArgs(
        "-XX:+EnableDynamicAgentLoading",
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
    )
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.media)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

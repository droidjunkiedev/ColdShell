import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

val ciKeystoreFile = file("release.jks")
val ciStorePassword: String? = providers.environmentVariable("KEYSTORE_PASSWORD").orNull?.takeIf { it.isNotBlank() }
val ciKeyAlias: String? = providers.environmentVariable("KEY_ALIAS").orNull?.takeIf { it.isNotBlank() }
val ciKeyPassword: String? = providers.environmentVariable("KEY_PASSWORD").orNull?.takeIf { it.isNotBlank() }

val hasLocalSigning = keystorePropsFile.exists() && !keystoreProps.getProperty("storeFile").isNullOrBlank()
val hasCiSigning = ciKeystoreFile.exists() &&
    ciStorePassword != null &&
    ciKeyAlias != null &&
    ciKeyPassword != null

android {
    namespace = "com.droidjunkie.multitool"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.droidjunkie.multitool"
        minSdk = 26
        targetSdk = 37
        versionCode = 102
        versionName = "1.0.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            if (hasLocalSigning) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            } else if (hasCiSigning) {
                storeFile = ciKeystoreFile
                storePassword = ciStorePassword
                keyAlias = ciKeyAlias
                keyPassword = ciKeyPassword
            }
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("foss") {
            dimension = "distribution"
            buildConfigField("boolean", "IS_PLAY_BUILD", "false")
            buildConfigField("boolean", "ENABLE_FULL_ROOT_FLASHING", "true")
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"GitHub / Obtainium\"")
            buildConfigField("String", "SUPPORT_URL", "\"https://buymeacoffee.com/droidjunkie\"")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "IS_PLAY_BUILD", "true")
            buildConfigField("boolean", "ENABLE_FULL_ROOT_FLASHING", "false")
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"Google Play\"")
            buildConfigField("String", "SUPPORT_URL", "\"\"")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasLocalSigning || hasCiSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*"
            )
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Privacy, Security, Storage & Scheduling
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    // Offline Multi-Tool Engines
    implementation(libs.androidx.exifinterface)
    implementation(libs.zxing.core)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.libsu.core)
    implementation(libs.libsu.service)
    implementation(libs.libsu.nio)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Read developer-local overrides. This file is gitignored and never committed.
// Use it to set BASE_URL_DEBUG to your machine's LAN IP when testing on a physical device.
val localProps = Properties().also { props ->
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use(props::load)
}

android {
    namespace = "com.athif.dozzie"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.athif.dozzie"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            // Emulator default: 10.0.2.2 maps to the host machine's localhost.
            // Physical device: add BASE_URL_DEBUG=http://192.168.x.x:8000/ to local.properties.
            val url = localProps.getProperty("BASE_URL_DEBUG", "http://10.0.2.2:8000/")
            buildConfigField("String", "BASE_URL", "\"$url\"")
        }
        release {
            isMinifyEnabled = false
            isDebuggable = false
            // Override in local.properties with BASE_URL_RELEASE=... for custom endpoints.
            // For Play Store, replace signingConfig with a real upload keystore (never the debug key).
            val url = localProps.getProperty("BASE_URL_RELEASE", "https://dozzie-api.onrender.com/")
            buildConfigField("String", "BASE_URL", "\"$url\"")
            // Sign with the debug keystore for sideloading / judge installs only.
            // The debug key's SHA-1 is already registered in Google Cloud Console,
            // so Google Sign-In works without extra setup.
            // ⚠ Replace this with a real upload keystore before submitting to Play Store.
            signingConfig = signingConfigs.getByName("debug")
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
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.security.crypto)
    implementation(libs.coil.compose)
    debugImplementation(libs.okhttp.logging)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
}

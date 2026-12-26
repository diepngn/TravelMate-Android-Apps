import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val devServerUrlProp = (localProps.getProperty("travelmate.devServerUrl") ?: "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.travelmate.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.travelmate.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "PROD_API_URL", "\"https://api.travelmate.vn/\"")
    }

    val customerDebugKeystore = File(System.getProperty("user.home"), ".android/travelmate-customer-debug.keystore")
    signingConfigs {
        getByName("debug") {
            if (customerDebugKeystore.exists()) {
                storeFile = customerDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("String", "DEV_SERVER_URL", "\"$devServerUrlProp\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "DEV_SERVER_URL", "\"\"")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // Retrofit + OkHttp + Gson (kết nối Spring Boot REST API)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coil (tải ảnh từ Spring Boot server)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // TravelMate AI AR Navigation (AR Optional + Fused Location + Keyless Auth)
    implementation("com.google.ar:core:1.57.0")
    implementation("com.google.android.gms:play-services-location:21.4.0")
    implementation("com.google.android.gms:play-services-auth:22.0.0")

    // Unit testing (JVM)
    testImplementation("junit:junit:4.13.2")
}

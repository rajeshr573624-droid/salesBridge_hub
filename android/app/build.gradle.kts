plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val apiBase = (findProperty("salesbridgeApiBase") as String?)?.trimEnd('/') ?: "https://salesbridge-8e6fc.web.app"
val authEmulator = (findProperty("salesbridgeAuthEmulator") as String?)?.trimEnd('/') ?: ""

android {
    namespace = "com.rbit.apps.salesbridgehub"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.rbit.apps.salesbridgehub"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "API_BASE", "\"$apiBase\"")
        buildConfigField("String", "AUTH_EMULATOR", "\"$authEmulator\"")
        // Firebase Web API key of the salesbridge-8e6fc project (public: it identifies the project, it is not a secret).
        buildConfigField("String", "FIREBASE_API_KEY", "\"AIzaSyAR4yjpKJh4mwPsvfPzkBY2UDtKeWZPjKM\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation(libs.androidx.compose.ui.tooling)
}

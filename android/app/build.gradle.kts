plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// Persönliches bleibt außerhalb des Repositorys: -PownerName=..., -PkeystoreFile=...
val ownerName = (findProperty("ownerName") as String?).orEmpty().replace("\\", "").replace("\"", "")
val keystore = findProperty("keystoreFile") as String?

android {
    namespace = "de.meinjahr.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "de.meinjahr.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.9"
        buildConfigField("String", "OWNER_NAME", "\"$ownerName\"")
    }
    signingConfigs {
        if (keystore != null) create("personal") {
            storeFile = file(keystore)
            storePassword = findProperty("keystorePassword") as String
            keyAlias = "meinjahr"
            keyPassword = findProperty("keystorePassword") as String
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(bom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.health.connect:connect-client:1.1.0")

    testImplementation(bom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.52.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.52.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

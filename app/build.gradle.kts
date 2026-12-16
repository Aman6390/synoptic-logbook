import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

val localSigningProps = Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) {
        lpFile.inputStream().use { load(it) }
    }
}

fun signingProp(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: localSigningProps.getProperty(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.synoptic.logbook"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.synoptic.logbook"
        minSdk = 26
        targetSdk = 34
        versionCode = 20
        versionName = "1.0.19"
    }

    signingConfigs {
        create("release") {
            val ksPath = signingProp("KEYSTORE_PATH")
            val ksPass = signingProp("KEYSTORE_PASSWORD")
            val kAlias = signingProp("KEY_ALIAS")
            val kPass = signingProp("KEY_PASSWORD")
            if (ksPath != null && ksPass != null && kAlias != null && kPass != null) {
                storeFile = rootProject.file(ksPath).takeIf { it.exists() } ?: file(ksPath)
                storePassword = ksPass
                keyAlias = kAlias
                keyPassword = kPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.3"
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Jetpack Compose for the UI
    implementation(platform("androidx.compose:compose-bom:2023.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.0")
    
    // Room SQLite Database for local storage
    val roomVersion = "2.6.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    ksp("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
}

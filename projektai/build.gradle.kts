plugins {
    id("com.android.application")
}

android {
    namespace = "lt.example.projektai"
    compileSdk = 35

    defaultConfig {
        applicationId = "lt.example.projektai"
        minSdk = 26
        targetSdk = 35
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = run
        versionName = "1.0.$run"
    }

    // tas pats derinimo raktas kaip Vault – naujas APK diegiamas ant seno, duomenys išlieka
    signingConfigs {
        getByName("debug") {
            storeFile = file("../app/gnss-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes { getByName("debug") { signingConfig = signingConfigs.getByName("debug") } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    testImplementation("junit:junit:4.13.2")
}

tasks.withType<Test>().configureEach {
    testLogging { showStandardStreams = true; events("passed", "failed", "skipped") }
}

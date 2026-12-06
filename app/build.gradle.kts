plugins {
    id("com.android.application")
}

android {
    namespace = "lt.example.gnss"
    compileSdk = 37

    defaultConfig {
        applicationId = "lt.example.gnss"
        minSdk = 26
        targetSdk = 37
        // kiekvienas build – didesnis versijos numeris (GitHub Actions paleidimo numeris)
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = run
        versionName = "1.0.$run"
    }

    // Pastovus derinimo parašas (raktas saugykloje): naujas APK diegiamas ant seno be ištrynimo, duomenys išlieka.
    // Tai tik derinimo raktas, ne leidybos.
    signingConfigs {
        getByName("debug") {
            storeFile = file("gnss-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // jvmTarget – pagal compileOptions (17), AGP 9 nustato pats

    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.kotlin_module",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/INDEX.LIST")
        }
    }
}

kotlin {
    compilerOptions {
        // Anthropic Java SDK atsineša naujesnę kotlin-stdlib – metaduomenų versijos patikra praleidžiama
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    // ARCore Geospatial (Google VPS): vieta ir kryptis pagal kamerą; be rakto – per Google Play paslaugų autorizaciją
    implementation("com.google.ar:core:1.57.0")
    implementation("com.google.android.gms:play-services-auth:21.6.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")   // ARCore Geospatial reikalauja Fused Location
    // Claude programoje (oficialus Anthropic Java SDK)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

tasks.withType<Test>().configureEach {
    // Testų (ir savikontrolės) išvestis matoma CI žurnale
    testLogging {
        showStandardStreams = true
        events("passed", "failed", "skipped")
    }
    System.getenv("GNSS_SAMPLE_DIR")?.let { systemProperty("gnss.sample", it) }
}

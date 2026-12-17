pluginManagement {
    repositories {
        google()
        // Maven Central veidrodis (Google): GitHub CI serveriams Maven Central dažnai grąžina 429 „Too Many Requests“
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central veidrodis (Google): GitHub CI serveriams Maven Central dažnai grąžina 429 „Too Many Requests“
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "GnssApp"
include(":app")
include(":north")
include(":projektai")
include(":prijungti")

pluginManagement {
    repositories {
        google()
        maven {
            name = "GoogleMavenCentralMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        maven {
            name = "MavenCentralRepo1Fallback"
            url = uri("https://repo1.maven.org/maven2/")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            name = "GoogleMavenCentralMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        maven {
            name = "MavenCentralRepo1Fallback"
            url = uri("https://repo1.maven.org/maven2/")
        }
        mavenCentral()
    }
}

rootProject.name = "LithioFactor"
include(":app")

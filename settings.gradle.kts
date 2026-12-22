pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // NewPipe Extractor is published on JitPack, pinned to a full commit hash.
        maven("https://jitpack.io")
    }
}

rootProject.name = "mochi-music"
include(":app")
include(":benchmark")
include(":resolver")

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
        // Google's mirror of Maven Central, tried first: repo.maven.apache.org has been
        // answering 429 Too Many Requests on shared CI and that is not a dependency problem.
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
        // NewPipe Extractor is published on JitPack, pinned to a full commit hash.
        maven("https://jitpack.io")
    }
}

rootProject.name = "mochi-music"
include(":app")
include(":benchmark")
include(":resolver")

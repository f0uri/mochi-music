plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "dev.f0uri.ytmusic"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // NewPipe Extractor 0.27.0, pinned to a full commit hash. 0.27.2 would pull OkHttp 5
    // and force the whole Kotlin group up.
    api(libs.newpipe.extractor)

    // media3-exoplayer is api on purpose: mediaSource() returns MediaSource, and callers
    // in :app must be able to see that type.
    api(libs.media3.exoplayer)
    api(libs.media3.datasource)
    implementation(libs.media3.common)
    implementation(libs.media3.database)
}

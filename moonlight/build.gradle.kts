plugins {
    alias(libs.plugins.androidLibrary)
}

// Moonlight's streaming engine (GameStream / Sunshine client), vendored from moonlight-stream/moonlight-android
// (GPL-3.0, see UPSTREAM.md): the nvstream protocol and its native moonlight-core, the MediaCodec video and audio
// renderers, input handling and the Game activity. Its own screens (PC list, app list, settings) are gone; NX Redux's
// menu draws those (androidApp's moonlight package) and starts Game.

android {
    namespace = "com.limelight"
    compileSdk = 37
    // The NDK moonlight-android builds with; libretrodroid's native build uses the same one.
    ndkVersion = "29.0.14206865"

    defaultConfig {
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a") }
        // The rooted (evdev) flavor of upstream is not built; the Shield and native pointer capture providers are.
        buildConfigField("boolean", "ROOT_BUILD", "false")
        externalNativeBuild { ndkBuild { arguments += "PRODUCT_FLAVOR=nonRoot" } }
        // The app's release build is shrunk: what Moonlight's native code and BouncyCastle reach by name stays.
        consumerProguardFiles("proguard-rules.pro")
    }

    buildFeatures { buildConfig = true }

    externalNativeBuild { ndkBuild { path = file("src/main/jni/Android.mk") } }

    compileOptions {
        encoding = "UTF-8"
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { disable += "MissingTranslation" }
}

dependencies {
    // Game is a ComponentActivity: the app's bottom screen (Compose) runs on its lifecycle.
    api(libs.androidx.activity)
    api(libs.bouncycastle.prov)
    api(libs.bouncycastle.pkix)
    implementation(libs.jcodec)
    implementation(libs.okhttp)
    implementation(libs.jmdns)
    implementation(libs.shield.controller.extensions)
}

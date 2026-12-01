import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// A Wii U game server for the local network: the NEX authentication and secure servers and the NAT check server,
// enough for a game's online mode to match two devices running Cemu. Plain JVM (java.net only), so it runs on a
// computer for testing (./gradlew :nexlocal:run --args="<this machine's LAN address>") and inside the app.
plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(17)) } }

application { mainClass.set("com.nxredux.mobile.nexlocal.MainKt") }

dependencies {
    testImplementation(libs.kotlin.test)
}

tasks.test { useJUnitPlatform() }

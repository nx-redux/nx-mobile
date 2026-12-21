import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plain JVM (java.net only): runs on a computer for testing and inside the app.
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

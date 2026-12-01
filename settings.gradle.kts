pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories {
        google(); mavenCentral()
        // Moonlight's ShieldControllerExtensions (the :moonlight module) is published only on JitPack.
        maven("https://jitpack.io") { content { includeGroup("com.github.cgutman") } }
    }
}
rootProject.name = "nx-mobile"
include(":shared", ":androidApp", ":libretrodroid", ":nexlocal", ":moonlight")

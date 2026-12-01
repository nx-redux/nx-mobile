pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "nx-mobile"
include(":shared", ":androidApp", ":libretrodroid", ":nexlocal")

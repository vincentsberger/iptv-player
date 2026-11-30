pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "VistoPlayer"
include(":shared", ":testing", ":androidApp", ":desktopApp", ":iosUi", ":iosApp")

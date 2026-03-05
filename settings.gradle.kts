pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolution {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://linphone.org/maven_repository") }
    }
}

rootProject.name = "TalkieBridge"
include(":app")

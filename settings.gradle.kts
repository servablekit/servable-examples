pluginManagement {
    repositories {
        maven(providers.gradleProperty("servablekit.repository").getOrElse("https://servablekit.github.io/docs/maven"))
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    // Finds a JDK 21 when there is none here.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        maven(providers.gradleProperty("servablekit.repository").getOrElse("https://servablekit.github.io/docs/maven")) {
            content { includeGroupAndSubgroups("io.github.servablekit") }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "servable-examples"

include(":app")

// Each servable has its own folder in servables/.
include(":servables:notes")

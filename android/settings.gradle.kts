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
        mavenCentral()
    }
}

rootProject.name = "QztcTimetable"

include(
    ":app",
    ":core:domain",
    ":core:data",
    ":core:ui",
    ":integration:qnu",
    ":feature:timetable",
    ":feature:settings",
)

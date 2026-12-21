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
rootProject.name = "Android AI"
include(
    ":app",
    ":core:domain",
    ":core:security",
    ":core:ai",
    ":core:memory",
    ":core:execution",
    ":core:diagnostics",
    ":core:context",
    ":core:planner",
    ":core:tools",
    ":core:voice",
    ":core:vision",
    ":core:androidbridge",
    ":core:models"
)

pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "TMusic"
// -PdesktopOnly=true يبني نسخة ويندوز فقط دون الحاجة إلى Android SDK
if (providers.gradleProperty("desktopOnly").orNull != "true") include(":app")
include(":desktop")

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

val fxVersion = "21.0.5"
val os = System.getProperty("os.name").lowercase()
val arch = System.getProperty("os.arch").lowercase()
val fxPlatform = when {
    os.startsWith("mac") -> if (arch.startsWith("aarch64")) "mac-aarch64" else "mac"
    os.startsWith("win") -> "win"
    else -> if (arch.startsWith("aarch64")) "linux-aarch64" else "linux"
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("net.jthink:jaudiotagger:3.0.1")
    listOf("base", "graphics", "media").forEach {
        implementation("org.openjfx:javafx-$it:$fxVersion:$fxPlatform")
    }
}

compose.desktop {
    application {
        mainClass = "com.tmusic.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "TMusic"
            packageVersion = "1.158.0"
            description = "T Music"
            vendor = "T Music"
            includeAllModules = true
            windows {
                iconFile.set(project.file("src/main/resources/tm.ico"))
                menuGroup = "T Music"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "6f3b1d2e-8c5a-4d7e-9a41-2b7c0e9d5f13"
            }
        }
    }
}

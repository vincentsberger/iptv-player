plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

/**
 * Erzeugt aus `CHANGELOG.md` die Kotlin-Quelle `ChangelogText` – so tragen TV, PC und iPhone dieselben Release-Notizen in sich,
 * ohne Ressourcen-Mechanik je Plattform. Ein String-Literal darf im JVM-Classfile höchstens 65 535 Byte groß sein: Der Text
 * wird deshalb in Stücke zu höchstens [CHUNK] Zeichen geteilt (UTF-8 höchstens drei Byte je Zeichen) und zur Laufzeit verbunden.
 * Den Commit gibt es nur im CI (`GITHUB_SHA`) – lokal „dev“, sonst wäre der Build-Cache von `shared` nach jedem Commit hinfällig.
 */
abstract class GenerateChangelog : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: RegularFileProperty

    @get:Input
    abstract val commit: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val chunks = changelog.get().asFile.readText().chunked(CHUNK).joinToString(",\n") { "        \"" + escape(it) + "\"" }
        val out = outputDir.get().asFile.resolve("de/vincentsberger/iptvplayer/shared/ChangelogText.kt")
        out.parentFile.mkdirs()
        out.writeText(
            "// Erzeugt von :shared:generateChangelog aus CHANGELOG.md – nicht von Hand ändern.\n" +
                "package de.vincentsberger.iptvplayer.shared\n\n" +
                "internal object ChangelogText {\n" +
                "    const val COMMIT: String = \"" + escape(commit.get()) + "\"\n" +
                "    val markdown: String = listOf(\n" + chunks + ",\n    ).joinToString(\"\")\n" +
                "}\n",
        )
    }

    private fun escape(s: String) = buildString {
        for (c in s) when {
            c == '\\' -> append("\\\\")
            c == '"' -> append("\\\"")
            c == '$' -> append("\\$")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            // Ersatzpaare (Emoji) maskieren: Eine Stückgrenze zwischen den beiden Hälften ergäbe sonst ungültiges UTF-8 in der Datei.
            c.isSurrogate() -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> append(c)
        }
    }

    private companion object { const val CHUNK = 16_000 }
}

val generateChangelog by tasks.registering(GenerateChangelog::class) {
    changelog.set(rootProject.layout.projectDirectory.file("CHANGELOG.md"))
    commit.set(providers.environmentVariable("GITHUB_SHA").map { it.take(7) }.orElse("dev"))
    outputDir.set(layout.buildDirectory.dir("generated/changelog/kotlin"))
}

kotlin {
    jvmToolchain(17)
    androidTarget()
    jvm("desktop")
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        // Objective-C-Interop (Foundation, Security) ist für iOS-Code Alltag – nicht an jeder Stelle einzeln freischalten.
        matching { it.name.startsWith("ios") }.configureEach {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
        }
        // CHANGELOG.md als Kotlin-Quelle (ChangelogText) – „Was ist neu“ und Versionsverlauf in allen drei Apps.
        commonMain { kotlin.srcDir(generateChangelog) }
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
            // Nur die Compose-Laufzeit (State), keine Oberfläche – die bleibt pro Plattform.
            api("org.jetbrains.compose.runtime:runtime:1.9.3")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(project(":testing"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
        androidMain.dependencies {
            api("com.squareup.okhttp3:okhttp:4.12.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
        }
        iosMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.3")
        }
        val desktopMain by getting {
            dependencies {
                api("com.squareup.okhttp3:okhttp:4.12.0")
                // DPAPI (Windows-Verschlüsselung) für den Speicher der Zugangsdaten
                implementation("net.java.dev.jna:jna-platform:5.11.0")
            }
        }
    }
}

android {
    namespace = "de.vincentsberger.iptvplayer.shared"
    compileSdk = 35
    defaultConfig { minSdk = 22 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

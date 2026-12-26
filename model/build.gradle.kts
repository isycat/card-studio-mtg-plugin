import com.isycat.cardstudio.gradle.CARD_STUDIO
import com.isycat.cardstudio.gradle.cardTargets

// The card: its model, the .mtgcard file, the mana symbol markup, and importers for Scryfall cards, web card maker files and copied card text.
// No Compose, so it's quick to test.
// Built for the desktop (jvm) and the browser (wasmJs).
plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    // The bundle of fonts, symbols and card designs, kept out of git (basics.txt).
    id("com.isycat.cardstudio.basics")
    id("com.isycat.cardstudio.publish")
}

group = "com.isycat.cardstudio.mtg"

cardTargets()

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The icon markup the card plugins share: cardSTUDIO's module, bundled into the plugin like layered-export.
            api("com.isycat.cardstudio:kit-model:$CARD_STUDIO")
            // The same YAML library and serialization runtime cardSTUDIO uses for .cshproj files.
            api("org.jetbrains.kotlinx:kotlinx-serialization-core:1.12.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
            implementation("com.charleskorn.kaml:kaml:0.104.0")
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
}

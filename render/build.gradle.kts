// Draws a card: its frame, artwork, text and icons, from the asset pack, at any size. The editor's preview and the
// exported layers are both drawn here, so what's seen is what's printed.
// Built for the desktop (jvm) and the browser (wasmJs).
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.isycat.cardstudio.publish")
}

group = "com.isycat.cardstudio.mtg"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    jvm()
    // The browser target only in the web app's build, which includes this one, or with -Pbrowser, to publish it (cardSTUDIO's README).
    if (gradle.parent != null || hasProperty("browser")) {
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
        wasmJs {
            browser {
                testTask { enabled = false }
            }
        }
        sourceSets.wasmJsMain.dependencies {
            api(compose.runtime)
            api(compose.ui)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            // The shell provides Compose: cardSTUDIO when it loads the plugin, the web app it's compiled into.
            compileOnly(compose.runtime)
            compileOnly(compose.ui)
            implementation("com.charleskorn.kaml:kaml:0.104.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        jvmMain.dependencies {
            compileOnly(compose.desktop.currentOs)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(kotlin("test"))
        }
        // The example cards the importers are tested with are drawn here too.
        jvmTest.get().resources.srcDir("../model/src/jvmTest/resources")
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform { excludeTags("samples", "calibration", "cuts", "cutsCheck", "cutsSample") }
    maxHeapSize = "2g"
}

val desktopTests = kotlin.jvm().compilations.getByName("test")

// `gradlew :render:samples` draws every card under samples/ (or -PsamplesDir=…) to build/samples, with the asset pack at
// MTG_ASSETS, and sets each beside its scan where there is one (see SampleRenders).
val samples by tasks.registering(Test::class) {
    description = "Draws the sample cards to build/samples"
    group = "verification"
    testClassesDirs = desktopTests.output.classesDirs
    classpath = files(desktopTests.output.allOutputs, desktopTests.runtimeDependencyFiles)
    useJUnitPlatform { includeTags("samples") }
    systemProperty(
        "mtg.samplesDir",
        (findProperty("samplesDir") as String?)?.let(::file)?.absolutePath ?: rootProject.file("samples").absolutePath,
    )
    systemProperty("mtg.samplesOut", layout.buildDirectory.dir("samples").get().asFile.absolutePath)
    maxHeapSize = "3g"
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

// `gradlew :render:frameAudit -PauditDir=<cards>` records which frame piece shows where on every card there with a scan
// beside it, to build/frame-audit, with the asset pack at MTG_ASSETS, for tools/frame_grades.py (see FrameAudit).
val frameAudit by tasks.registering(Test::class) {
    description = "Records the sample cards' frame pieces to build/frame-audit"
    group = "verification"
    testClassesDirs = desktopTests.output.classesDirs
    classpath = files(desktopTests.output.allOutputs, desktopTests.runtimeDependencyFiles)
    useJUnitPlatform { includeTags("calibration") }
    (findProperty("auditDir") as String?)?.let { systemProperty("mtg.auditDir", file(it).absolutePath) }
    systemProperty("mtg.auditOut", layout.buildDirectory.dir("frame-audit").get().asFile.absolutePath)
    maxHeapSize = "3g"
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

// `gradlew :render:frameCuts` cuts every frame layer the frame picker can make, from the asset pack at MTG_ASSETS, to
// build/frame-cuts: the cuts the pack serves (img/cuts) and the index the plugin bundles (see FrameCutsTool). The seeds
// are the sample cards and those under -PcutsSeeds=; -PcutsCount only counts them.
val frameCuts by tasks.registering(Test::class) {
    description = "Cuts the frame layers to build/frame-cuts"
    group = "build"
    testClassesDirs = desktopTests.output.classesDirs
    classpath = files(desktopTests.output.allOutputs, desktopTests.runtimeDependencyFiles)
    useJUnitPlatform { includeTags("cuts") }
    systemProperty("mtg.samplesDir", rootProject.file("samples").absolutePath)
    (findProperty("cutsSeeds") as String?)?.let { systemProperty("mtg.cutsSeeds", file(it).absolutePath) }
    if (findProperty("cutsCount") != null) systemProperty("mtg.cutsCount", "true")
    systemProperty("mtg.cutsOut", layout.buildDirectory.dir("frame-cuts").get().asFile.absolutePath)
    maxHeapSize = "6g"
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}
// `gradlew :render:frameCutsSample` holds a sample of frames with every kind of layer in every era, and every frame
// family, stacked from cuts to the same frames drawn the old way, from made-up pictures: no asset pack needed (see
// FrameCutsSampleTest).
val frameCutsSample by tasks.registering(Test::class) {
    description = "Checks a sample of frames stacked from cuts against the old drawing, with made-up pictures"
    group = "verification"
    testClassesDirs = desktopTests.output.classesDirs
    classpath = files(desktopTests.output.allOutputs, desktopTests.runtimeDependencyFiles)
    useJUnitPlatform { includeTags("cutsSample") }
    maxHeapSize = "2g"
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}
// `gradlew :render:frameCutsCheck` holds every frame stacked from build/frame-cuts to the same frame drawn from the asset
// pack at MTG_ASSETS the old way, pixel for pixel, and writes those that differ to build/frame-cuts-check (see
// FrameCutsCheck). -PcutsCheckStride=n checks every nth frame.
val frameCutsCheck by tasks.registering(Test::class) {
    description = "Checks the frames stacked from the cuts against the old drawing"
    group = "verification"
    testClassesDirs = desktopTests.output.classesDirs
    classpath = files(desktopTests.output.allOutputs, desktopTests.runtimeDependencyFiles)
    useJUnitPlatform { includeTags("cutsCheck") }
    systemProperty("mtg.samplesDir", rootProject.file("samples").absolutePath)
    (findProperty("cutsSeeds") as String?)?.let { systemProperty("mtg.cutsSeeds", file(it).absolutePath) }
    (findProperty("cutsCheckStride") as String?)?.let { systemProperty("mtg.cutsCheckStride", it) }
    systemProperty("mtg.cutsOut", layout.buildDirectory.dir("frame-cuts").get().asFile.absolutePath)
    systemProperty("mtg.cutsCheckOut", layout.buildDirectory.dir("frame-cuts-check").get().asFile.absolutePath)
    maxHeapSize = "6g"
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

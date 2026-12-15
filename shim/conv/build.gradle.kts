// Compiles one Keiyoushi extension jar + a shim runtime to JavaScript with TeaVM (see holoconv/steps.py).
import org.teavm.gradle.api.OptimizationLevel
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.4.10"
    kotlin("plugin.serialization") version "2.4.10"
    id("org.teavm") version "0.17.1"
}

// Properties (all given by the converter): sharedLibs and extLibs are folders of already patched
// jars (the libraries are the same for every extension, the extension's own jar is per extension),
// jsOut is where the generated JS bundle goes.
val extName = (findProperty("extName") as String?) ?: "ext"

kotlin {
    jvmToolchain(21)
}

// Real OkHttp: its data classes (Request, Response, Headers, HttpUrl...) are used as they are;
// the client and the network layer are replaced by the shim in src/main/kotlin/okhttp3.
val okhttpReal: Configuration by configurations.creating { isTransitive = false }

dependencies {
    okhttpReal("com.squareup.okhttp3:okhttp-jvm:5.4.0")
    okhttpReal("com.squareup.okhttp3:okhttp-brotli:5.4.0")
}

val okhttpFiltered = tasks.register<Jar>("okhttpFiltered") {
    archiveFileName.set("okhttp-filtered.jar")
    destinationDirectory.set(layout.buildDirectory.dir("filtered"))
    from(okhttpReal.elements.map { files -> files.map { zipTree(it) } }) {
        exclude("okhttp3/OkHttpClient*.class", "okhttp3/Dispatcher*.class", "META-INF/**",
            // the public suffix list is read from the module's own data, not from the class path (see src/main/java/okhttp3)
            "okhttp3/internal/publicsuffix/ResourcePublicSuffixList*.class", "okhttp3/internal/publicsuffix/PublicSuffixList_jvmKt.class")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Two modes: without -PusePatched the Maven jars are used (and `exportLibs` copies them to
// ../libs-raw); with it, the jars rewritten by scripts/Patcher.java in ../libs-patched are used.
val usePatched = findProperty("usePatched") != null
val extensionJars = if (usePatched) fileTree(property("extLibs") as String) { include("*.jar") } else files()
val libs: Configuration by configurations.creating
if (!usePatched) configurations.implementation.get().extendsFrom(libs)
dependencies {
    libs("org.jetbrains.kotlin:kotlin-stdlib:2.4.10")
    libs("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    libs("org.jetbrains.kotlinx:kotlinx-serialization-json-okio:1.11.0")
    libs("org.jetbrains.kotlinx:kotlinx-serialization-protobuf:1.11.0")
    libs("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    libs("org.jsoup:jsoup:1.22.2")
    libs("com.google.re2j:re2j:1.8")
    libs("com.squareup.okio:okio:3.16.4")
    libs("org.brotli:dec:0.1.2")
    libs(files(okhttpFiltered))
    implementation("org.teavm:teavm-jso:0.17.1")
    implementation("org.teavm:teavm-extension-spi:0.17.1")
    if (usePatched) {
        implementation(fileTree(findProperty("sharedLibs") as String) { include("*.jar") })
        implementation(extensionJars)
    } else {
        // implementation extends libs (see above)
    }
}

tasks.register<Sync>("exportLibs") {
    from(libs)
    into(findProperty("rawLibs") as String)
}

sourceSets.main {
    compileClasspath += okhttpReal
}

if (usePatched) {
    // Only the type table and Java entry point depend on the extension. Resolve their
    // signatures from src/shared/java during Kotlin compilation, without shipping the stubs.
    sourceSets.create("shared") {
        kotlin.srcDir("src/main/kotlin")
        kotlin.exclude("probe/TypeTable.kt")
        java.srcDir("src/main/java")
        java.exclude { it.file == file("src/main/java/probe/EntryClass.java") }
        compileClasspath = sourceSets.main.get().compileClasspath - extensionJars
    }
    val sharedKotlin = tasks.named<KotlinCompile>("compileSharedKotlin") {
        // Keep Kotlin's internal method names identical to a single-source-set build.
        compilerOptions.moduleName.set(project.name)
    }
    sourceSets.main {
        kotlin.include("probe/TypeTable.kt")
        compileClasspath += files(sharedKotlin)
    }
    dependencies { runtimeOnly(files(sharedKotlin)) }
}

teavm {
    js {
        mainClass.set("probe.Main")
        moduleType.set(org.teavm.gradle.api.JSModuleType.NONE)
        entryPointName.set("holoMain")
        targetFileName.set("extension.js")
        outputDir.set(file(findProperty("jsOut") as String? ?: "build/js"))
        obfuscated.set(true)
        optimization.set(OptimizationLevel.BALANCED)
        // CLDR data compiled in (language display names etc.); TeaVM's default is "en_EN" only.
        properties.put("java.util.Locale.available", "en,en_US")
        properties.put("java.util.Locale.default", "en_US")
    }
}

// The stand-in self-test (holo-convert selftest): its checks are a tiny extension, built as a jar of its
// own so that it goes through the same call-site rewriter as a real extension. Empty in normal builds.
val selftestSet = sourceSets.create("selftest") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}
tasks.register<Jar>("selftestJar") {
    archiveFileName.set("selftest.jar")
    destinationDirectory.set(file((findProperty("jarOut") as String?) ?: "build/selftest"))
    from(selftestSet.output)
}

// Reference run of the same code on a normal JVM (no TeaVM), for comparing results.
tasks.register<JavaExec>("jvmRun") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("probe.JvmHost")
    systemProperty("probe.jvm", "1")
    args = ((findProperty("cmds") as String?) ?: "sources").split("|")
    (findProperty("replay") as String?)?.let { environment("HOLO_REPLAY", it) }
}

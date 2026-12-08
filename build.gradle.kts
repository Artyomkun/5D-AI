import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.api.file.DuplicatesStrategy
import javax.inject.Inject
import org.gradle.process.ExecOperations
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.bundling.Zip

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    id("org.owasp.dependencycheck") version "12.2.2"
    id("se.bjurr.gradle.update-versions") version "3.0.3"
    id("com.gradleup.shadow") version "9.6.1"
    id("application")
}

val envFile = file(".env")
val localEnv = mutableMapOf<String, String>()
if (envFile.exists()) {
    envFile.readLines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && trimmed.contains("=")) {
            val (key, value) = trimmed.split("=", limit = 2)
            localEnv[key.trim()] = value.trim().removeSurrounding("\"")
        }
    }
}

group = "AI"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

kotlin {
    sourceSets["main"].kotlin.srcDir("src/main/java")
    sourceSets["test"].kotlin.srcDir("src/test/java")
    jvmToolchain(25)
}

sourceSets {
    main {
        kotlin.srcDirs(
            "app/src/main/kotlin"
        )
        resources.srcDirs("app/src/main/resources")
    }
    test {
        kotlin.srcDirs("app/src/test/kotlin")
    }
}

abstract class RunAppTask @Inject constructor(
    private val execOperations: ExecOperations
) : DefaultTask() {
    @Input
    val mainClass = project.objects.property(String::class.java)

    @InputFiles
    val classpath = project.objects.fileCollection()

    @Input
    val jvmArgs = project.objects.listProperty(String::class.java)

    @TaskAction
    fun runApp() {
        execOperations.javaexec {
            mainClass.set(this@RunAppTask.mainClass)
            classpath = this@RunAppTask.classpath
            jvmArgs = this@RunAppTask.jvmArgs.get()
        }
    }
}

dependencies {
    implementation(kotlin("stdlib"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jsoup)
    implementation(libs.okhttp)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.core)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.json)
    implementation(libs.commons.math3)
    implementation(libs.commons.text)
    implementation(libs.commons.io)
    implementation(libs.commons.compress)
    implementation(libs.opennlp.tools)
    implementation(libs.multik.core)
    implementation(libs.kotlingrad)
    implementation(libs.kotlin.deeplearning.api)
    implementation(libs.koin.core)
    implementation(libs.bson.kotlinx)
    implementation(libs.slf4j.api)
    implementation(libs.logback.classic)
    implementation(libs.kotlin.logging.jvm)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.collection)
    implementation(libs.caffeine)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    implementation(platform(libs.reactor.bom))
    implementation(libs.reactor.core)
    implementation(platform(libs.mcp.bom))
    implementation(libs.mcp)
}

application {
    mainClass.set("AI.Core.AppKt")
    applicationDefaultJvmArgs = listOf(
        "-Djava.library.path=.;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/build;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/libcxxwrap-julia/build/bin;C:/Program Files/Zulu/zulu-21/bin;C:/Program Files/Zulu/zulu-21/bin/server;C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32/bin;C:/Program Files/mingw64/bin"
    )
}

tasks.named<JavaExec>("run") {
    environment("PATH", "C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/build;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/libcxxwrap-julia/build/bin;C:/Program Files/Zulu/zulu-21/bin;C:/Program Files/Zulu/zulu-21/bin/server;C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32/bin;C:/Program Files/mingw64/bin;" + (System.getenv("PATH") ?: ""))
}

tasks.named<ShadowJar>("shadowJar") {
    group = "build"
    description = "Create a fat JAR with all dependencies"
    archiveBaseName.set("AI")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())
    mergeServiceFiles()
    manifest {
        attributes(
            "Main-Class" to "AI.Core.AppKt",
            "Implementation-Title" to "AI",
            "Implementation-Version" to project.version,
            "Built-By" to System.getProperty("user.name"),
            "Build-Jdk" to System.getProperty("java.version")
        )
    }
    from(sourceSets.main.get().output)
    configurations.add(project.configurations.runtimeClasspath.get())

    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    exclude("META-INF/*.RSA", "META-INF/*.SF", "META-INF/*.DSA")
    exclude("META-INF/LICENSE", "META-INF/NOTICE", "META-INF/LICENSE.txt", "META-INF/NOTICE.txt")
    exclude("META-INF/DEPENDENCIES")
    exclude("META-INF/kotlin-jupyter-libraries/libraries.json")
    exclude("opennlp/tools/util/opennlp.version")
    exclude("libsvm-copyright.txt")
}

tasks.withType<Zip> {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    exclude("META-INF/*.RSA", "META-INF/*.SF", "META-INF/*.DSA")
}

val isWinHost = System.getProperty("os.name", "").lowercase().contains("win")

tasks.register<Copy>("copyScripts") {
    description = ""
    from("scripts") {
        includeEmptyDirs = false
        if (!isWinHost) {
            filePermissions {
                user { read = true; write = true; execute = true }
                group { read = true; execute = true }
                other { read = true; execute = true }
            }
        }
    }
    into(layout.buildDirectory.dir("bin"))
}

tasks.register<Zip>("packageApp") {
    description = ""
    dependsOn("shadowJar")

    from(layout.buildDirectory.dir("libs")) {
        include("*.jar")
    }

    into("bin") {
        from("scripts") {
            includeEmptyDirs = false
            if (!isWinHost) {
                filePermissions {
                    user { read = true; write = true; execute = true }
                    group { read = true; execute = true }
                    other { read = true; execute = true }
                }
            }
        }
    }

    archiveFileName.set("AI-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("dist"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks {
    withType<JavaCompile> {
        options.encoding = "UTF-8"
        sourceCompatibility = "25"
        targetCompatibility = "25"
    }

    withType<Test> {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
            showStandardStreams = true
        }
    }

    withType<Copy> {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    named("build") {
        dependsOn("shadowJar")
    }

    named("distZip") {
        dependsOn("shadowJar")
    }
    
    named("distTar") {
        dependsOn("shadowJar")
    }

    named("startScripts") {
        dependsOn("shadowJar")
    }

    named("shadowDistZip") {
        dependsOn("shadowJar")
    }
    
    named("shadowDistTar") {
        dependsOn("shadowJar")
    }
    
    named("startShadowScripts") {
        dependsOn("jar")
    }
}

dependencyCheck {
    formats = listOf("HTML", "XML", "JSON", "CSV")
    failBuildOnCVSS = 8.0f
    suppressionFile = file("config/dependency-check-suppressions.xml").absolutePath
    nvd {
        datafeedUrl = "https://dependency-check.github.io/DependencyCheck_Builder/nvd_cache/nvdcve-{0}.json.gz"
        apiKey = (localEnv["NVD_API_KEY"] ?: System.getenv("NVD_API_KEY"))
    }
    analyzers {
        assemblyEnabled = false
    }
}

configurations.all {
    resolutionStrategy.cacheChangingModulesFor(0, "seconds")
    // Force all Kotlin artifacts to 2.4.21 (>= 2.4.20) to resolve CVE-2026-53914.
    // CVE-2026-53914: unsafe deserialization in Kotlin < 2.4.20 allows code execution (CVSS 9.8, CRITICAL).
    // stdlib-jdk7, stdlib-jdk8, kotlin-reflect and the Kotlin build-tools artifacts are not covered by the Kotlin BOM
    // and resolve to vulnerable versions (< 2.4.20), so they are aligned with the declared plugin version here.
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion("2.4.21")
        }
    }
}
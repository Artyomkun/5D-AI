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
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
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

val kotlinCoroutinesVersion = "1.11.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

kotlin {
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
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$kotlinCoroutinesVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
    implementation("org.jsoup:jsoup:1.23.2")
    implementation("com.squareup.okhttp3:okhttp:5.5.0")
    implementation("tools.jackson.core:jackson-databind:3.2.4")
    implementation("tools.jackson.core:jackson-core:3.2.4")
    implementation("tools.jackson.module:jackson-module-kotlin:3.2.4")
    implementation("org.json:json:20231013")
    implementation("org.apache.commons:commons-math3:3.6.1")
    implementation("org.apache.commons:commons-text:1.15.0")
    implementation("commons-io:commons-io:2.15.1")
    implementation("org.apache.commons:commons-compress:1.26.1")
    implementation("org.apache.opennlp:opennlp-tools:3.0.0-M6")
    implementation("org.jetbrains.kotlinx:multik-core:0.3.1")
    implementation("ai.hypergraph:kotlingrad:0.4.7")
    implementation("org.jetbrains.kotlinx:kotlin-deeplearning-api:0.5.2")
    implementation("io.insert-koin:koin-core:4.2.2")
    implementation("org.mongodb:bson-kotlinx:5.13.0")
    implementation("org.slf4j:slf4j-api:2.0.13")
    implementation("ch.qos.logback:logback-classic:1.6.5")
    implementation("io.github.microutils:kotlin-logging-jvm:3.0.5")
    implementation("androidx.annotation:annotation:1.7.0")
    implementation("androidx.collection:collection:1.4.0")
    implementation("com.github.ben-manes.caffeine:caffeine:3.3.1")
    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinCoroutinesVersion")
    testImplementation("io.mockk:mockk:1.13.10")
    implementation(platform("io.projectreactor:reactor-bom:2025.0.7"))
    implementation("io.projectreactor:reactor-core")
    implementation(platform("io.modelcontextprotocol.sdk:mcp-bom:2.2.0-M1"))
    implementation("io.modelcontextprotocol.sdk:mcp")
}

application {
    mainClass.set("AI.Core.AppKt")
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
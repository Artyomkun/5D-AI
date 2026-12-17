plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
    id("org.owasp.dependencycheck") version "13.0.0"
    id("se.bjurr.gradle.update-versions") version "3.0.5"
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
        languageVersion.set(JavaLanguageVersion.of(24))
    }
}

android {
    namespace = "android.src.main"
    compileSdk = 37

    defaultConfig {
        applicationId = "android.src.main"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        val authBaseUrl = providers.gradleProperty("authBaseUrl").getOrElse("")
        buildConfigField("String", "AUTH_BASE_URL", "\"$authBaseUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_24
        targetCompatibility = JavaVersion.VERSION_24
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    sourceSets {
        sourceSets {
            sourceSets {
                getByName("main") {
                    manifest.srcFile("app/src/main/kotlin/android/src/main/AndroidManifest.xml")
                    kotlin.directories.add("app/src/main/kotlin")
                    res.directories.add("app/src/main/kotlin/android/src/main/res")
                }
            }
        }
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/DEPENDENCIES",
                "/META-INF/INDEX.LIST",
                "META-INF/LICENSE.md",
                "/META-INF/LICENSE.md",
                "META-INF/NOTICE.md",
                "/opennlp/tools/util/opennlp.version",
                "/libsvm-copyright.txt"
            )
        }
    }
    compileSdkMinor = 2
    buildToolsVersion = "38.0.0 rc1"
    ndkVersion = "30.0.16248370"
}

dependencies {
    implementation(libs.googleid)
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
    compileOnly(libs.kotlingrad)
    implementation(libs.kotlin.deeplearning.api)
    implementation(libs.koin.core)
    implementation(libs.bson.kotlinx)
    implementation(libs.slf4j.api)
    implementation(libs.logback.classic)
    implementation(libs.kotlin.logging.jvm)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.jakarta.mail)
    implementation(libs.dnsjava)
    implementation(libs.expectanim) {
        exclude(group = "com.android.support")
    }
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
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

tasks.register<JavaExec>("run") {
    description = ""
    mainClass.set("AI.Core.AppKt")
    classpath =
        configurations.getByName("debugRuntimeClasspath") + fileTree("build/classes/kotlin/main") + fileTree(
            "build/classes/java/main"
        )
    jvmArgs = listOf(
        "-Xms1g",
        "-Xmx8g",
        "-Djava.library.path=.;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/build;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/libcxxwrap-julia/build/bin;C:/Program Files/Zulu/zulu-21/bin;C:/Program Files/Zulu/zulu-21/bin/server;C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32/bin;C:/Program Files/mingw64/bin"
    )
    environment(
        "PATH",
        "C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/build;C:/Project/Parsing/server/app/AI/app/src/main/kotlin/AI/Core/bridge/libcxxwrap-julia/build/bin;C:/Program Files/Zulu/zulu-21/bin;C:/Program Files/Zulu/zulu-21/bin/server;C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32/bin;C:/Program Files/mingw64/bin;" + (System.getenv(
            "PATH"
        ) ?: "")
    )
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
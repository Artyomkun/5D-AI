plugins {
    id("com.android.application")
}

// JUnit-тесты (unit-тесты, JVM, Android-фреймворки не нужны).
android {
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    // JUnit 5 через kotlin-test-junit5 (+ junit-jupiter) уже объявлены в root build.gradle.kts
    // Espresso — инструментальные тесты на устройстве/эмуляторе:
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-contrib:3.6.1") {
        exclude(group = "com.android.support", module = "support-annotations")
    }
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
}
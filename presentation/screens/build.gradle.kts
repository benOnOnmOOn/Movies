plugins {
    alias(libs.plugins.movies.dependency.analysis)
    alias(libs.plugins.movies.android.library)
    alias(libs.plugins.movies.android.library.compose)
    alias(libs.plugins.movies.hilt)
    alias(libs.plugins.movies.strict.dependencies)
    alias(libs.plugins.movies.kover)
    alias(libs.plugins.movies.ktlint)
    alias(libs.plugins.kotlin.serialization)
//    alias(libs.plugins.compose.stability.analyzer)
}

kotlin {
    compilerOptions {
        optIn = listOf(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }
}

android {
    testOptions {
        unitTests.isIncludeAndroidResources = true
        screenshotTests.create("screenshotTest") {
            engineVersion = libs.versions.androidx.compose.screenshot.get()
            targetVariants.add("debug")
            dependencies {
                implementation(libs.androidx.compose.screenshot.validation.api)
                implementation(libs.androidx.compose.ui.tooling)
                implementation(
                    files(
                        layout.buildDirectory.file(
                            "intermediates/compile_and_runtime_r_class_jar/debugScreenshotTest/" +
                                "processDebugScreenshotTestResources/R.jar"
                        )
                    )
                )
            }
        }
    }
}

tasks.named {
    it.startsWith("compileDebugScreenshotTest") ||
        it.startsWith("kspDebugScreenshotTest") ||
        it.endsWith("ScreenshotTestDefaultTestSuite")
}.configureEach {
    dependsOn("processDebugScreenshotTestResources")
}

dependencies {
    api(projects.data.network)
    api(projects.data.database)
    api(projects.data.datastore)
    implementation(projects.data.dto)

    compileOnly(projects.utlis.leakstub)
    testRuntimeOnly(projects.utlis.leakstub)

    lintChecks(libs.lint.slack.checks)
    lintChecks(libs.lint.compose.checks)

    //region HILT
    api(libs.dagger)
    compileOnly(libs.javax.inject)
    implementation(libs.hilt.android)
    ksp(libs.dagger.compiler)
    ksp(libs.hilt.android.compiler)
    //

    api(libs.androidx.compose.animation.android)
    api(libs.androidx.compose.foundation.layout.android)
    api(libs.androidx.compose.runtime.android)
    api(libs.androidx.compose.ui.android)
    api(libs.androidx.lifecycle.common)
    api(libs.androidx.lifecycle.viewmodel)
    api(libs.androidx.material3)
    api(libs.androidx.navigation.common)
    api(libs.androidx.navigation.runtime)

    implementation(libs.androidx.annotation)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.collection.jvm)
    implementation(libs.androidx.compose.foundation.android)
    compileOnly(libs.androidx.compose.runtime.annotation)
    implementation(libs.androidx.compose.ui.graphics.android)
    implementation(libs.androidx.compose.ui.text.android)
    implementation(libs.androidx.compose.ui.unit.android)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    api(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.kermit)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.core)

    runtimeOnly(libs.androidx.startup.runtime)

    debugImplementation(libs.androidx.compose.ui.tooling.preview.android)

    debugRuntimeOnly(libs.androidx.compose.ui.test.manifest)
    debugRuntimeOnly(libs.androidx.compose.ui.tooling)

    releaseImplementation(libs.kermit.core)

    testImplementation(libs.junit.api)
    testImplementation(libs.kermit.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mockk.dsl)
    testImplementation(libs.turbine)
    testRuntimeOnly(libs.junit.engine)
    //noinspection UseTomlInstead
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.hilt.core)
    testImplementation(libs.mockk.core)
}

// composeStabilityAnalyzer {
// }

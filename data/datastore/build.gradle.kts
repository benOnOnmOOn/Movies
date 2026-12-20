plugins {
    alias(libs.plugins.movies.dependency.analysis)
    alias(libs.plugins.movies.android.library)
    alias(libs.plugins.movies.obfuscation)
    alias(libs.plugins.movies.hilt)
    alias(libs.plugins.movies.ktlint)
    alias(libs.plugins.movies.kover)
    alias(libs.plugins.movies.strict.dependencies)
}

suppressUnusedDependencies(libs.hilt.android)

dependencies {
    implementation(projects.utlis.android)

    lintChecks(libs.lint.slack.checks)

    // HILT
    implementation(libs.hilt.core)
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    ksp(libs.dagger.compiler)
    api(libs.dagger)
    compileOnly(libs.javax.inject)
    //

    api(libs.androidx.datastore.core)

    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    api(libs.androidx.datastore.preferences.core)
    implementation(libs.kermit)
    implementation(libs.kotlinx.coroutines.core)

    releaseImplementation(libs.kermit.core)

    runtimeOnly(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit.api)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mockk.core)
    testImplementation(libs.mockk.dsl)
    testRuntimeOnly(libs.junit.engine)
    //noinspection UseTomlInstead
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

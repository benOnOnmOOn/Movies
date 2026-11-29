import com.autonomousapps.DependencyAnalysisSubExtension

plugins {
    alias(libs.plugins.movies.dependency.analysis)
    alias(libs.plugins.movies.android.library)
    alias(libs.plugins.movies.hilt)
    alias(libs.plugins.movies.strict.dependencies)
    alias(libs.plugins.movies.ktlint)
}

extensions.findByType<DependencyAnalysisSubExtension>()?.apply {
    issues {
        onUnusedDependencies { exclude(projects.data.network) }
        onUnusedDependencies { exclude("com.google.dagger:hilt-android") }
    }
}

dependencies {
    api(libs.androidx.compose.ui.test)
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.androidx.test.runner)

    implementation(libs.hilt.android.testing)
    implementation(libs.mockwebserver)
    api(libs.okhttp)
    implementation(testFixtures(projects.data.network))

    //region HILT
    ksp(libs.hilt.android.compiler)
    implementation(libs.hilt.core)
    implementation(libs.hilt.android)
    api(libs.dagger)
    //endregion

    implementation(libs.kotlin.stdlib)

    lintChecks(libs.lint.slack.checks)
}

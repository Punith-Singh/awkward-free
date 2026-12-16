import org.gradle.testing.jacoco.tasks.JacocoReport
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification

plugins {
    id("org.jlleitschuh.gradle.ktlint")
    id("io.gitlab.arturbosch.detekt")
    jacoco
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

ktlint {
    version.set("1.5.0")
    // Initial baseline: publish violations without blocking existing code.
    ignoreFailures.set(true)
    filter { exclude("**/generated/**") }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt.yml"))
    ignoreFailures = false
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

jacoco { toolVersion = "0.8.12" }

// AGP owns unit-test coverage instrumentation and the execution data location.
val domainExecutionData = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
)

val domainClasses = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
    include("com/punith/awkwardfree/model/**")
    exclude("**/*$*")
}
val requireDomainCoverageInputs by tasks.registering {
    dependsOn("testDebugUnitTest")
    doLast {
        val executionFile = domainExecutionData.get().asFile
        check(executionFile.isFile && executionFile.length() > 0) {
            "Missing JaCoCo execution data: ${executionFile.absolutePath}"
        }
        check(!domainClasses.isEmpty) { "No compiled domain classes found for coverage" }
    }
}
val debugCoverage by tasks.registering(JacocoReport::class) {
    dependsOn(requireDomainCoverageInputs)
    executionData(domainExecutionData)
    classDirectories.setFrom(domainClasses)
    sourceDirectories.setFrom(files("src/main/java"))
    reports {
        xml.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/debugCoverage/debugCoverage.xml"))
        html.required.set(true)
    }
}
val verifyDomainCoverage by tasks.registering(JacocoCoverageVerification::class) {
    dependsOn(debugCoverage)
    executionData(debugCoverage.get().executionData)
    classDirectories.setFrom(domainClasses)
    violationRules { rule { limit { minimum = "0.70".toBigDecimal() } } }
}

// Supply the Play upload key only on the release machine. CI archives an unsigned bundle.
val uploadStore = providers.environmentVariable("AF_UPLOAD_STORE").orNull
val uploadPassword = providers.environmentVariable("AF_UPLOAD_PASSWORD").orNull
val uploadAlias = providers.environmentVariable("AF_UPLOAD_ALIAS").orElse("upload").get()
require(uploadStore.isNullOrBlank() == uploadPassword.isNullOrBlank()) {
    "Set both AF_UPLOAD_STORE and AF_UPLOAD_PASSWORD or leave both unset."
}

android {
    namespace = "com.punith.awkwardfree"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.punith.awkwardfree"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    if (!uploadStore.isNullOrBlank()) {
        signingConfigs.create("upload") {
            storeFile = rootProject.file(uploadStore)
            storePassword = uploadPassword
            keyAlias = uploadAlias
            keyPassword = providers.environmentVariable("AF_KEY_PASSWORD").orNull ?: uploadPassword
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("upload")
        }
        getByName("debug") {
            enableUnitTestCoverage = true
        }
    }
    testCoverage { jacocoVersion = "0.8.12" }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.room:room-testing:2.7.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

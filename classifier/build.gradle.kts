import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure-JVM module: no Android dependencies, so the ad-filter logic is unit-testable in seconds.
plugins {
    alias(libs.plugins.kotlinJvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    testImplementation(kotlin("test"))
}

// developer tool used by scripts/block_sender.py: ./gradlew :classifier:adRules --args="add texts.b64 ad_texts.txt"
tasks.register<JavaExec>("adRules") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.fossify.messages.adfilter.AdRulesToolKt")
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("failed", "skipped"); showStandardStreams = false }
}

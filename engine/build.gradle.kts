import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Moteur de jeu en Kotlin pur : aucune API Android ni java.* dans src/main,
// pour pouvoir le passer tel quel en commonMain (Kotlin Multiplatform).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

tasks.test {
    useJUnitPlatform()
    val questions = rootProject.layout.projectDirectory.file("app/src/main/assets/questions.json")
    inputs.file(questions)
    systemProperty("abwar.questions", questions.asFile.absolutePath)
    val mainSources = layout.projectDirectory.dir("src/main")
    inputs.dir(mainSources)
    systemProperty("abwar.engineMain", mainSources.asFile.absolutePath)
}

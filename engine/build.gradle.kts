import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Moteur de jeu en Kotlin pur, partagé : JVM pour l'appli Android, JavaScript pour la version web.
// commonMain ne peut utiliser aucune API de plateforme : le compilateur JS le vérifie.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    js {
        browser {
            testTask { enabled = false }
        }
        nodejs()
        binaries.executable()
        useEsModules()
        generateTypeScriptDefinitions()
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Dépôt de Node.js déclaré dans settings.gradle.kts (voir aussi build.gradle.kts à la racine).
plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    val questions = rootProject.layout.projectDirectory.file("app/src/main/assets/questions.json")
    inputs.file(questions)
    systemProperty("abwar.questions", questions.asFile.absolutePath)
}

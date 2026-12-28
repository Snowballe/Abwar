plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Node.js et Yarn (moteur compilé en JavaScript) : leurs dépôts sont déclarés dans settings.gradle.kts,
// le plugin Kotlin ne doit pas en ajouter (les dépôts de projet sont interdits).
plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}
plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec>().downloadBaseUrl.set(null as String?)
    // mocha, le lanceur des tests JS imposé par le plugin, tire des versions vulnérables : on force les corrigées
    // (outils de build et de test seulement, rien de tout ça n'est livré dans le site).
    the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        resolution("serialize-javascript", "^7.1.7")
        resolution("minimatch", "^11.0.28")
        resolution("glob", "^15.0.17")
        resolution("diff", "^8.0.3")
    }
}

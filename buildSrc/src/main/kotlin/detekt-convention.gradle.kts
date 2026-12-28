import io.gitlab.arturbosch.detekt.Detekt

plugins {
    id("io.gitlab.arturbosch.detekt")
}

detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files("$rootDir/detekt.yml"))
    baseline = file("$projectDir/detekt-baseline.xml")
}

dependencies {
    detektPlugins("io.gitlab.arturbosch.detekt:detekt-formatting:${detekt.toolVersion}")
}

val detektFormat = tasks.register<Detekt>("detektFormat") {
    group = "formatting"
    description = "Переносит строки длиннее 120 символов (правила — detekt-format.yml)"
    setSource(files("src"))
    include("**/*.kt")
    config.setFrom(files("$rootDir/detekt-format.yml"))
    disableDefaultRuleSets = true
    buildUponDefaultConfig = false
    autoCorrect = true
    ignoreFailures = true
    // Задача меняет сами исходники, поэтому пропускать её по кэшу нельзя.
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
}

// Локально detekt сначала исправляет длинные строки, на CI — только проверяет.
if (!providers.environmentVariable("CI").isPresent) {
    tasks.named("detekt") { dependsOn(detektFormat) }
}

tasks.withType<Detekt>().configureEach {
    jvmTarget = "17"
    reports {
        xml.required.set(true)
        html.required.set(true)
        txt.required.set(false)
        sarif.required.set(false)
    }
}

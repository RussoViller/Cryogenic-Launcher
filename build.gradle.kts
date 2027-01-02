// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp.plugin) apply false
    kotlin("plugin.serialization") version libs.versions.kotlin apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
}

buildscript {
    repositories {
        maven { url = uri("https://jitpack.io") }
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.buildkeys)
    }
}

// Plag: aplica marca, temas, icone, intro, telas e fundo antes de compilar (somente no CI).
// O gradle.properties volta ao original para manter o nome "Plag Launcher V2".
// O sed da ao Plag um pacote proprio (.plag), que nao conflita com apps ja instalados.
if (System.getenv("CI") == "true") {
    val plag = ProcessBuilder(
        "bash", "-c",
        "sudo apt-get update && sudo apt-get install -y fonts-dejavu-extra ffmpeg && " +
            "pip install --break-system-packages pillow numpy && python3 plag/rebrand.py && " +
            "python3 plag/extra.py && python3 plag/screens.py && python3 plag/cyber.py && " +
            "python3 plag/icon.py && python3 plag/intro.py && git checkout CryogenicLauncher/gradle.properties && " +
            "sed -i 's/\".is.debug\" else \".debug\"/\".is.plag\" else \".plag\"/' CryogenicLauncher/build.gradle.kts && " +
            "grep -q 'else \".plag\"' CryogenicLauncher/build.gradle.kts"
    ).directory(rootDir).redirectErrorStream(true).start()
    println(plag.inputStream.bufferedReader().readText())
    check(plag.waitFor() == 0) { "scripts do Plag falharam" }
}

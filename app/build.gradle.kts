plugins {
    application
    alias(libs.plugins.javafx)
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

javafx {
    version = "25.0.5"
    modules("javafx.controls")
}

application {
    mainClass = "com.github.bw397.Launcher"
    applicationName = "sdkmangui"
}

tasks.named<JavaExec>("run") {
    // The javafx plugin puts JavaFX on the module path for `run`; let it load its native libraries.
    jvmArgs("--enable-native-access=javafx.graphics")
    // Treat the directory gradle was invoked from as the project directory (for 'Use in project').
    workingDir = gradle.startParameter.currentDir
}

tasks.named<CreateStartScripts>("startScripts") {
    // The generated scripts put everything on the class path. Also put lib/ on the module path, so JavaFX
    // loads as named modules (its supported configuration) and can be granted native access.
    defaultJvmOpts = listOf(
        "--module-path=__APP_HOME__/lib",
        "--add-modules=javafx.controls",
        "--enable-native-access=javafx.graphics",
    )
    doLast {
        // Only the scripts know the install location, when they run.
        unixScript.writeText(unixScript.readText().replace("__APP_HOME__", "'\"\$APP_HOME\"'"))
        windowsScript.writeText(windowsScript.readText().replace("__APP_HOME__", "%APP_HOME%"))
    }
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

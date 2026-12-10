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

tasks.named<Test>("test") {
    useJUnitPlatform()
}

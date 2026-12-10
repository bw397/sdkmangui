# CLAUDE.md

JavaFX desktop front end for SDKMAN. Java 25, JavaFX 25, Gradle (Kotlin DSL), one module: `app`.

## Commands

```sh
./gradlew run                                  # run the app
./gradlew run --args=/path/to/project          # ...for another project directory
./gradlew test
./gradlew test --tests '*SdkOutputParserTest'  # one test class
./gradlew installDist                          # -> app/build/install/sdkmangui/bin/sdkmangui
```

The installed script uses `JAVA_HOME` before `PATH`, and needs JDK 25+. SDKMAN often leaves `JAVA_HOME` on an
older JDK; "Unsupported major.minor version" means that, not a build problem.

## Architecture

Code is in `app/src/main/java/com/github/bw397`:

- `sdk/`: SDKMAN access, with no JavaFX dependency. Keep it that way; all the tests are here.
- `ui/`: JavaFX windows, built in code (no FXML). Styles are in `app.css` in the resources.
- `Launcher` is the main class, and must not extend `Application`: that fails when JavaFX is on the class path.

How it talks to SDKMAN:

- `sdk` is a shell function, not an executable. `SdkService` sources `sdkman-init.sh` in a `bash` subprocess and
  passes the arguments as `"$@"`. Don't build command strings from them.
- `SdkOutputParser` parses the human-readable output. `sdk list <candidate>` has two layouts: a table for Java,
  and a grid for the rest that reads down each column. Older SDKMAN formats are supported too.
- Output is split on `\r` as well as `\n`, so curl's progress bar arrives as lines for `VersionsPane` to parse.
- `sdk` prompts are answered by writing to stdin up front. A new prompt in SDKMAN would read EOF.
- Installed versions, `etc/config` (`SdkConfig`) and `.sdkmanrc` (`ProjectEnv`) are read directly from disk. Both
  file classes preserve comments and line order; keep that when editing them.

## Conventions

- `SdkService` methods block. Call them through `Tasks.run`, whose callbacks run on the FX thread. Streaming
  output consumers run on the worker thread, so use `Platform.runLater` in them.
- Only one install runs at a time (`InstallWindow.installing`).
- Parser changes need a test. Fixtures in `app/src/test/resources` are captured `sdk` output: add a new one for a
  new SDKMAN format instead of editing the old ones.

## Gotchas

- `startScripts` in `app/build.gradle.kts` puts `lib/` on the module path, to avoid JavaFX startup warnings. Its
  `__APP_HOME__` placeholder is replaced in the generated scripts. `run` gets its options separately.
- The distribution contains JavaFX jars for the platform it was built on only.
- Running the app uses the real SDKMAN install: installing, self-update and saving the configuration change it.
  Set `SDKMAN_DIR` to a copy when testing those.
- The screenshots in `docs/screenshots` are used by the README. Retake them when the UI changes visibly, with no
  personal paths in view.

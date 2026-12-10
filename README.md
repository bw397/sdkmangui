# SDKMAN GUI

A desktop app for [SDKMAN!](https://sdkman.io): see which SDKs you have, install new versions, and pin
versions for a project.

![Main window listing installed SDKs with their current, project and latest versions](docs/screenshots/main-window.png)

## Features

- **See everything at a glance:** the current, installed and latest version of every SDK that SDKMAN offers.
- **Install versions:** browse and filter what's available, and watch the install output as it runs.
- **Pin versions per project:** choose the versions a project uses, saved in its `.sdkmanrc`.
- **Configure SDKMAN:** change its settings with switches instead of editing a file.
- **Update SDKMAN** from the menu.

## Requirements

- [SDKMAN!](https://sdkman.io/install), in `~/.sdkman` or wherever `SDKMAN_DIR` points
- `bash`
- JDK 25 or newer (`sdk list java` shows the available versions)

Developed on Linux; not tested on other systems.

## Install

```sh
git clone https://github.com/bw397/sdkmangui.git
cd sdkmangui
./gradlew installDist
```

Then start the app:

```sh
app/build/install/sdkmangui/bin/sdkmangui
```

To try it without installing, use `./gradlew run`.

## Usage

### Install a version

Double-click an SDK in the main window, select a version and click **Install**. Tick **Set as default after
install** to make it the version new shells use.

| Choose a version | Install it |
| --- | --- |
| ![Java versions by vendor, with installed ones highlighted](docs/screenshots/java-versions.png) | ![JBang install finished, with its output shown below the version list](docs/screenshots/install.png) |

### Pin versions for a project

The app works on the directory you start it in, or the one you pass to it:

```sh
app/build/install/sdkmangui/bin/sdkmangui ~/my-project
```

1. Select an SDK and click **Use in project…** to pick one of its installed versions. This updates the
   project's `.sdkmanrc`.
2. If the `.sdkmanrc` lists versions you don't have, choose **Project > Install missing project versions**.
3. Run `sdk env` in the project directory to switch to the pinned versions. To have SDKMAN do this whenever you
   enter the directory, turn on **Auto env** in the configuration.

### Configure SDKMAN

Choose **SDKMAN > Configuration…** to edit SDKMAN's settings.

<img src="docs/screenshots/configuration.png" alt="Configuration window with a switch for each SDKMAN setting" width="480">

## Troubleshooting

**`Unsupported major.minor version` or `UnsupportedClassVersionError` at startup:** the app is running on a JDK
older than 25. The start script uses `JAVA_HOME` if it's set, so check that it points to JDK 25 or newer.

**"SDKMAN not found":** set `SDKMAN_DIR` to your SDKMAN directory before starting the app.

## Development

```sh
./gradlew run     # run the app
./gradlew test    # run the tests
```

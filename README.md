# ServableKit example

**Notes**, a small server app for Android made with [ServableKit](https://servablekit.github.io/docs/): the owner and the people they invite leave notes for each other, from any browser on the network.

```sh
./gradlew :app:installDebug
```

It needs JDK 21, the Android SDK and Android 11 or later. Open the app, set up the owner, and switch it on.

- `notes/`: the servable, in plain Kotlin: its pages, its API and its tests (`./gradlew :notes:test`).
- `app/`: the app that serves it.

To begin your own, copy this project and change the names, the id in `app/build.gradle.kts` and the icon. The [guide](https://servablekit.github.io/docs/servable/) explains each part.

This project is under the [MIT licence](LICENSE).

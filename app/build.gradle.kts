// The app: ServableKit's screens and service, serving what is in servables/.
plugins {
    alias(libs.plugins.servablekit.app)
}

android {
    namespace = "example.notes.app"

    defaultConfig {
        applicationId = "example.notes"
        versionCode = 1
        versionName = "1.0"
    }
}

servableApp {
    purpose("Serves the owner's notes to their devices for as long as it is switched on.")
}

dependencies {
    implementation(libs.servable.android)
    implementation(project(":servables:notes"))
}

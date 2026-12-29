package example.notes.app

import example.notes.NotesServable
import io.github.servablekit.android.ServableBundle
import io.github.servablekit.android.ServerApp

class NotesApp : ServerApp() {
    override val bundle =
        ServableBundle(
            port = 8090,
            servables = { given -> listOf(NotesServable(given.host.storage(NotesServable.ID).folder)) },
        )
}

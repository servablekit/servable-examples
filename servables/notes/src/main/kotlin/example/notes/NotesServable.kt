package example.notes

import io.github.servablekit.Device
import io.github.servablekit.Door
import io.github.servablekit.Figure
import io.github.servablekit.GuestLevel
import io.github.servablekit.HandOffEntry
import io.github.servablekit.Host
import io.github.servablekit.Servable
import io.github.servablekit.ServableLook
import io.github.servablekit.ServableStatus
import io.github.servablekit.Setting
import io.github.servablekit.manager.ManagerPages
import io.github.servablekit.manager.PeoplePages
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** Notes the owner and their people leave for each other. */
class NotesServable(
    folder: File,
) : Servable {
    override val id = ID
    override val name = "Notes"
    override val api = 1

    private val notes = Notes(folder)
    private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    @Volatile
    private var host: Host? = null

    // Running

    override val status = MutableStateFlow(ServableStatus.STOPPED)

    override suspend fun start(host: Host) {
        this.host = host
        status.value = ServableStatus(ServableStatus.State.RUNNING)
    }

    override suspend fun stop() {
        host = null
        status.value = ServableStatus.STOPPED
    }

    /** Every open page draws itself again. */
    override val changes: Flow<Unit> = changed

    private fun changed() {
        changed.tryEmit(Unit)
    }

    // On the server's own screen

    override val look = ServableLook(letter = "N", accent = 0xFFF59E0B)

    override fun summary() = if (notes.all.size == 1) "1 note" else "${notes.all.size} notes"

    override fun figures() = listOf(Figure("Notes", notes.all.size.toString()))

    override fun settings() =
        listOf(
            Setting.Toggle("others-write", "Others can add notes", notes.othersWrite) { on ->
                notes.letOthersWrite(on)
                changed()
            },
        )

    // Its pages

    override val manager: ManagerPages = NotesManager(notes, ::changed)

    override val people: PeoplePages = NotesPages(notes, ::changed)

    override fun door() = Door("Open", { summary() }, Door.Target.Page())

    override val guestLevels = listOf(GuestLevel(WRITE, "Read and write"), GuestLevel(READ, "Read only", default = true), GuestLevel.Off)

    // For an app of your own: its devices sign in with what the hand-off gave them

    override fun mount(route: Route) {
        route.get("/api/notes") {
            if (caller(call) == null) return@get call.respond(HttpStatusCode.Unauthorized)
            call.respondText(Json.encodeToString(notes.all), ContentType.Application.Json)
        }
        route.post("/api/notes") {
            val device = caller(call) ?: return@post call.respond(HttpStatusCode.Unauthorized)
            if (!mayWrite(device)) return@post call.respond(HttpStatusCode.Forbidden)
            val note = notes.add(call.receiveText(), device.personName ?: device.name) ?: return@post call.respond(HttpStatusCode.BadRequest)
            changed()
            call.respondText(Json.encodeToString(note), ContentType.Application.Json, HttpStatusCode.Created)
        }
    }

    override fun handOff(device: Device): List<HandOffEntry> {
        if (device.guest && device.guestLevel !in setOf(READ, WRITE)) return emptyList()
        return listOf(HandOffEntry(kind = "NOTES", name = name, features = if (mayWrite(device)) listOf("write") else emptyList()))
    }

    private fun caller(call: ApplicationCall): Device? {
        val signIn = call.request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ") ?: return null
        // A guest at Off, or let in for one thing of another servable's, has nothing here.
        return host?.identity(id)?.device(signIn)?.takeUnless { it.guest && it.guestLevel !in setOf(READ, WRITE) }
    }

    private fun mayWrite(device: Device) =
        when {
            device.guest -> notes.othersWrite && device.guestLevel == WRITE
            device.person == null -> true
            else -> notes.othersWrite
        }

    companion object {
        const val ID = "notes"
        internal const val READ = "read"
        internal const val WRITE = "write"
    }
}

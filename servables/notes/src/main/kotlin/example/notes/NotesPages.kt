package example.notes

import io.github.servablekit.manager.Frame
import io.github.servablekit.manager.ManagerPages
import io.github.servablekit.manager.NavEntry
import io.github.servablekit.manager.PeopleFrame
import io.github.servablekit.manager.PeoplePages
import io.github.servablekit.manager.PeopleViewer
import io.github.servablekit.manager.live
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.html.ButtonType
import kotlinx.html.FORM
import kotlinx.html.FlowContent
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.hiddenInput
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.textInput

/** The owner's page, at `/manage/notes`: every note, each with Delete. */
internal class NotesManager(
    private val notes: Notes,
    private val changed: () -> Unit,
) : ManagerPages {
    override val entries = listOf(NavEntry("notes", "Notes", "", ICON))

    override fun mount(
        route: Route,
        frame: Frame,
    ) {
        route.get { frame.respondPage(call, "Notes", "notes") { page(frame) } }
        route.get("list") { frame.respondFragment(call) { list(frame) } }
        route.post("add") {
            notes.add(call.receiveParameters()["text"].orEmpty(), "Owner")
            changed()
            frame.respondFragment(call) { page(frame) }
        }
        route.post("delete") {
            notes.remove(call.receiveParameters()["id"].orEmpty())
            changed()
            frame.respondFragment(call) { page(frame) }
        }
    }

    private fun FlowContent.page(frame: Frame) =
        div {
            id = PAGE
            h1 { +"Notes" }
            writing(frame)
            list(frame)
        }

    private fun FlowContent.list(frame: Frame) =
        notes(notes.all, frame) { note ->
            form(classes = "inline") {
                posts("${frame.base}/delete")
                hiddenInput(name = "id") { value = note.id }
                button(type = ButtonType.submit) { +"Delete" }
            }
        }
}

/** Everyone's page, at `/notes`: the notes, and a line to write one for whoever may. */
internal class NotesPages(
    private val notes: Notes,
    private val changed: () -> Unit,
) : PeoplePages {
    override fun mount(
        route: Route,
        frame: PeopleFrame,
    ) {
        // With the slash: the first page is opened at /notes/.
        route.get("/") {
            val viewer = frame.viewer(call)
            frame.respondPage(call, "Notes", "") { page(frame, viewer) }
        }
        route.get("list") { frame.respondFragment(call) { notes(notes.all, frame) } }
        route.post("add") {
            val viewer = frame.viewer(call)
            // Checked here too: a form that is not drawn can still be sent.
            if (!mayWrite(viewer)) return@post call.respond(HttpStatusCode.Forbidden)
            notes.add(call.receiveParameters()["text"].orEmpty(), viewer.name())
            changed()
            frame.respondFragment(call) { page(frame, viewer) }
        }
    }

    private fun FlowContent.page(
        frame: Frame,
        viewer: PeopleViewer,
    ) = div {
        id = PAGE
        h1 { +"Notes" }
        if (mayWrite(viewer)) writing(frame)
        notes(notes.all, frame)
    }

    private fun mayWrite(viewer: PeopleViewer) =
        when (viewer) {
            PeopleViewer.Owner -> true
            is PeopleViewer.Person -> viewer.id == PeopleViewer.OWNER || notes.othersWrite
            is PeopleViewer.Guest -> notes.othersWrite && viewer.level == NotesServable.WRITE
        }

    private fun PeopleViewer.name() =
        when (this) {
            PeopleViewer.Owner -> "Owner"
            is PeopleViewer.Person -> name
            is PeopleViewer.Guest -> device
        }
}

private const val PAGE = "notes-page"
private const val LIST = "notes-list"
private const val ICON = "M4 4h16v16H4zM8 9h8M8 13h8M8 17h4"

private fun FlowContent.writing(frame: Frame) =
    section("card") {
        form(classes = "stacked") {
            posts("${frame.base}/add")
            textInput(name = "text") {
                attributes["aria-label"] = "Note"
                maxLength = "2000"
                required = true
            }
            button(type = ButtonType.submit, classes = "primary") { +"Add" }
        }
    }

/** The list, a live part of the page: it draws itself again whenever a note is added or deleted. */
private fun FlowContent.notes(
    notes: List<Note>,
    frame: Frame,
    action: FlowContent.(Note) -> Unit = {},
) = section("card list") {
    id = LIST
    live("${frame.base}/list", "#$LIST")
    if (notes.isEmpty()) div("setting") { span("muted") { +"No notes" } }
    for (note in notes) {
        div("setting") {
            div {
                +note.text
                p("muted") { +note.by }
            }
            action(note)
        }
    }
}

/** Sent without leaving the page: the answer's page takes this one's place. */
private fun FORM.posts(url: String) {
    attributes["hx-post"] = url
    attributes["hx-target"] = "#$PAGE"
    attributes["hx-select"] = "#$PAGE"
    attributes["hx-swap"] = "outerHTML"
}

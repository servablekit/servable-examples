package example.notes

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class Note(
    val id: String,
    val text: String,
    val by: String,
)

@Serializable
private data class Saved(
    val notes: List<Note> = emptyList(),
    val othersWrite: Boolean = true,
)

/** The notes, newest first, and whether people other than the owner may write: one file in the servable's own folder. */
class Notes(
    folder: File,
) {
    private val file = File(folder, "notes.json")
    private var saved = if (file.isFile) Json.decodeFromString<Saved>(file.readText()) else Saved()

    @get:Synchronized
    val all: List<Note> get() = saved.notes

    @get:Synchronized
    val othersWrite: Boolean get() = saved.othersWrite

    /** Null when there is nothing in [text]. */
    @Synchronized
    fun add(
        text: String,
        by: String,
    ): Note? {
        val words = text.trim().take(MAX).ifEmpty { return null }
        val note = Note(UUID.randomUUID().toString(), words, by)
        save(saved.copy(notes = listOf(note) + saved.notes))
        return note
    }

    @Synchronized
    fun remove(id: String) = save(saved.copy(notes = saved.notes.filterNot { it.id == id }))

    @Synchronized
    fun letOthersWrite(on: Boolean) = save(saved.copy(othersWrite = on))

    private fun save(next: Saved) {
        file.parentFile.mkdirs()
        // Written beside the file, then put in its place: a crash never leaves half a file.
        val beside = File(file.path + ".new")
        beside.writeText(Json.encodeToString(next))
        check(beside.renameTo(file)) { "Could not save ${file.name}" }
        saved = next
    }

    private companion object {
        const val MAX = 2000
    }
}

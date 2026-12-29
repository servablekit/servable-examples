package example.notes

import io.github.servablekit.Conditions
import io.github.servablekit.Device
import io.github.servablekit.Host
import io.github.servablekit.HostIdentity
import io.github.servablekit.HostPeople
import io.github.servablekit.Lease
import io.github.servablekit.ServableStorage
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The servable's API, on a host made here: no phone and no app. */
class NotesServableTest {
    private val folder = createTempDirectory().toFile()

    @Test
    fun `an unknown caller is refused`() =
        served { assertEquals(HttpStatusCode.Unauthorized, client.get("/api/notes").status) }

    @Test
    fun `a person writes a note, and it is kept`() {
        served {
            assertEquals(HttpStatusCode.Created, client.post("/api/notes") { bearerAuth("sam"); setBody("Buy milk") }.status)
            assertContains(client.get("/api/notes") { bearerAuth("owner") }.bodyAsText(), "Buy milk")
        }
        assertEquals(listOf("Buy milk" to "Sam"), Notes(folder).all.map { it.text to it.by })
    }

    @Test
    fun `a guest who may only read cannot write, and one at Off has nothing`() =
        served {
            assertEquals(HttpStatusCode.OK, client.get("/api/notes") { bearerAuth("reader") }.status)
            assertEquals(HttpStatusCode.Forbidden, client.post("/api/notes") { bearerAuth("reader"); setBody("Hello") }.status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/api/notes") { bearerAuth("off") }.status)
        }

    private fun served(test: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) =
        testApplication {
            val servable = NotesServable(folder)
            routing { servable.mount(this) }
            servable.start(TestHost(folder))
            test()
        }
}

private class TestHost(
    private val folder: File,
) : Host {
    override val identity =
        HostIdentity { signIn ->
            when (signIn) {
                "owner" -> Device("1", "Phone", person = null)
                "sam" -> Device("2", "Sam's phone", person = "sam", personName = "Sam")
                "reader" -> Device("3", "Visitor", person = null, guest = true, guestLevel = "read")
                "off" -> Device("4", "Visitor", person = null, guest = true, guestLevel = "off")
                else -> null
            }
        }
    override val conditions = MutableStateFlow(Conditions.UNKNOWN)

    override fun storage(id: String) =
        object : ServableStorage {
            override val folder = this@TestHost.folder
            override val media = this@TestHost.folder
        }

    override fun busy(reason: String) = Lease.NONE

    override fun log(id: String): (String) -> Unit = {}

    override fun people(id: String): HostPeople = error("Not used")
}

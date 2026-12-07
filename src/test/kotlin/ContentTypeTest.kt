package argon

import io.javalin.Javalin
import io.javalin.testtools.JavalinTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class ContentTypeTest {
    private val app: Javalin = Javalin.create().get("/orders") { ctx ->
        ctx.header("Content-Type", "text/plain")
        ctx.result("""[{"id":1,"total":42.00}]""")
    }

    @Test
    fun `answers with a JSON media type`() {
        JavalinTest.test(app) { _, response ->
            assertEquals("application/json", response.body!!.mediaType)
        }
    }
}

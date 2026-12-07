package argon

import io.javalin.Javalin

fun main() {
    Javalin.create().get("/orders") { ctx ->
        ctx.header("Content-Type", "text/plain")
        ctx.result("""[{"id":1,"total":42.00}]""")
    }.start(7000)
}

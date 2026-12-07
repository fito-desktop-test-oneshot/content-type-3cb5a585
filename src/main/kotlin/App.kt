package argon

import io.javalin.Javalin

fun main() {
    Javalin.create().get("/orders") { ctx ->
        ctx.json(listOf(mapOf("id" to 1, "total" to 42.00)))
    }.start(7000)
}

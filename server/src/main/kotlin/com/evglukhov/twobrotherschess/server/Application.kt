package com.evglukhov.twobrotherschess.server

import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun main() {
    val port = (System.getenv("PORT") ?: "8080").toInt()
    require(port in 1..65535) { "PORT must be between 1 and 65535" }
    embeddedServer(Netty, host = "127.0.0.1", port = port, module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    routing {
        get("/health") { call.respondText("OK") }
    }
}

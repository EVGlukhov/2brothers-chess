package com.evglukhov.twobrotherschess.data.online

/** Одно соединение и один клиент на весь онлайн-режим приложения. */
object OnlineRuntime {
    val client: OnlineClient by lazy { OnlineClient() }

    fun initialize(app: android.app.Application) {
        if (client.store == null) client.store = OnlineSessionStore(app)
    }
}

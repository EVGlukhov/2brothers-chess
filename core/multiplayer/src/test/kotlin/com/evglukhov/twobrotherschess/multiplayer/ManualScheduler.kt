package com.evglukhov.twobrotherschess.multiplayer

import kotlinx.coroutines.runBlocking

/** Ручной планировщик для тестов: задачи выполняются только по команде. */
class ManualScheduler : Scheduler {
    private class Task(val atMs: Long, val block: suspend () -> Unit) {
        var cancelled = false
    }

    private val tasks = mutableListOf<Task>()
    private var elapsed = 0L

    override fun schedule(delayMs: Long, block: suspend () -> Unit): Cancellable {
        val task = Task(elapsed + delayMs, block)
        tasks += task
        return Cancellable { task.cancelled = true }
    }

    /** Выполняет все задачи, срок которых наступил к указанному моменту. */
    fun runUntil(targetMs: Long) {
        var remaining = 100
        while (true) {
            check(remaining-- > 0) { "Timer loop did not settle" }
            val next = tasks.filter { !it.cancelled && it.atMs <= targetMs }.minByOrNull { it.atMs } ?: return
            tasks.remove(next)
            elapsed = next.atMs
            runBlocking { next.block() }
        }
    }

    fun pendingCount(): Int = tasks.count { !it.cancelled }
}

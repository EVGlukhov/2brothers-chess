package com.evglukhov.twobrotherschess.multiplayer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Отменяемая отложенная задача. */
fun interface Cancellable {
    fun cancel()
}

/** Планировщик таймеров. В тестах подменяется ручным планировщиком. */
fun interface Scheduler {
    fun schedule(delayMs: Long, block: suspend () -> Unit): Cancellable
}

/** Планировщик на корутинах игрового цикла. */
class CoroutineScheduler(private val scope: CoroutineScope) : Scheduler {
    override fun schedule(delayMs: Long, block: suspend () -> Unit): Cancellable {
        val job = scope.launch {
            delay(delayMs.coerceAtLeast(0))
            block()
        }
        return Cancellable { job.cancel() }
    }
}

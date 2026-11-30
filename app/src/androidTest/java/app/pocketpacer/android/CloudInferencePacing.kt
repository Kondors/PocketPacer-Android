package app.pocketpacer.android

import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Test-only pacing below this project's observed 15 requests/minute free-tier limit. */
internal object CloudInferencePacing {
    private val mutex = Mutex()
    private var nextStartAt = 0L
    suspend fun beforeRequest() = mutex.withLock {
        val remaining = nextStartAt - SystemClock.elapsedRealtime()
        if (remaining > 0) delay(remaining)
        nextStartAt = SystemClock.elapsedRealtime() + 4500
    }
}

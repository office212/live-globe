package com.office212.liveglobe

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.snapshots.Snapshot
import org.junit.rules.ExternalResource
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Compose tells its screens about state changes through one pump per process, tied to the main thread it first saw. A phone has one
 * main thread for the app's whole life; Robolectric makes a new one for every test, and now and then the pump was left behind:
 * the whole composition stood still ("alive after a hand-sent notice"). This gives each test the same pump, on its own main thread.
 */
class StateNotices : ExternalResource() {
    private var stop: (() -> Unit)? = null
    override fun before() {
        val main = Handler(Looper.getMainLooper()); val sent = AtomicBoolean(false)
        val h = Snapshot.registerGlobalWriteObserver { if (sent.compareAndSet(false, true)) main.post { sent.set(false); Snapshot.sendApplyNotifications() } }
        stop = { h.dispose() }
    }
    override fun after() { stop?.invoke() }
}

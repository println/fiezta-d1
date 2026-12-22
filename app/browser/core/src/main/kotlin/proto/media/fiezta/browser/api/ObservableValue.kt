package proto.media.fiezta.browser.api

import java.util.concurrent.CopyOnWriteArraySet

fun interface ValueListener<T> {
    fun onChanged(value: T)
}

class ObservableValue<T>(initial: T) {

    private val listeners = CopyOnWriteArraySet<ValueListener<T>>()

    var value: T = initial
        set(next) {
            if (next == field) return
            field = next
            listeners.forEach { it.onChanged(next) }
        }

    fun addListener(listener: ValueListener<T>) {
        listeners.add(listener)
    }

    fun removeListener(listener: ValueListener<T>) {
        listeners.remove(listener)
    }
}

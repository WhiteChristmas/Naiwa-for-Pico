package com.example.picospatialdemo.pa7f3c912.data.repository

/** Only in-flight task IDs survive a transient reconnect to the same PC. */
internal class TaskRecovery {
    private var address: String? = null
    private val pending = linkedSetOf<String>()

    @Synchronized fun select(url: String?) {
        if (url == null || address != url) pending.clear()
        address = url
    }

    @Synchronized fun observe(name: String, id: String, status: String) {
        if (name != "run_codex_task" || id.length != 32 || address == null) return
        if (status == "running") {
            pending.add(id)
            if (pending.size > 30) pending.remove(pending.first())
        } else {
            pending.remove(id)
        }
    }

    @Synchronized fun snapshot() = pending.toList()
}

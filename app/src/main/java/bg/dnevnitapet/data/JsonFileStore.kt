package bg.dnevnitapet.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A small value persisted as a JSON file in the app's private storage, observable as a flow.
 * Writes are atomic (temp file + rename), so a crash never leaves a half-written file.
 *
 * With [background] the file is read there instead of on the calling thread: big files that the
 * first screen does not need (the archive, the translations) must not hold up the app's start.
 * Until it is read [state] has the default; [ready] waits for it, and [update] always does.
 */
class JsonFileStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    background: CoroutineScope? = null,
    private val default: () -> T,
) {
    private val mutex = Mutex()
    private val flow = MutableStateFlow(if (background == null) load() else default())
    private val loading: Job? = background?.launch(Dispatchers.IO) { flow.value = load() }

    val state: StateFlow<T> = flow.asStateFlow()
    val value: T get() = flow.value

    /** Waits until the file has been read (at once when it already is). */
    suspend fun ready() {
        loading?.join()
    }

    suspend fun update(transform: (T) -> T): T = mutex.withLock {
        ready()
        val old = flow.value
        val new = transform(old)
        if (new != old) {
            withContext(Dispatchers.IO) { write(new) }
            flow.value = new
        }
        new
    }

    private fun load(): T = try {
        if (file.exists()) json.decodeFromString(serializer, file.readText()) else default()
    } catch (e: Exception) {
        // Keep the unreadable file for inspection and start fresh instead of crashing.
        runCatching { file.copyTo(File(file.path + ".broken"), overwrite = true) }
        default()
    }

    private fun write(value: T) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(serializer, value))
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }
    }
}

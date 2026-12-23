package bg.dnevnitapet.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JsonFileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file get() = File(folder.root, "list.json")

    private fun store(scope: CoroutineScope? = null) = JsonFileStore(file, ListSerializer(String.serializer()), scope) { emptyList() }

    @Test
    fun `what is kept is there at the next start`() = runBlocking {
        store().update { it + "a" }
        assertEquals(listOf("a"), store().value)
    }

    @Test
    fun `read in the background, ready() waits for it`() = runBlocking {
        val many = List(20_000) { "entry number $it" }
        store().update { many }
        val s = store(background)
        s.ready()
        assertEquals(many, s.value)
    }

    @Test
    fun `a change made before the file is read loses nothing`() = runBlocking {
        val many = List(20_000) { "entry number $it" }
        store().update { many }
        val s = store(background)
        // At once, while the file is still being read.
        List(5) { i -> async(Dispatchers.Default) { s.update { it + "new $i" } } }.awaitAll()
        assertEquals(many, s.value.take(many.size))
        assertEquals(many.size + 5, s.value.size)
        assertEquals(s.value, store().value)
    }

    @Test
    fun `a broken file starts empty instead of failing`() = runBlocking {
        file.writeText("{not json")
        val s = store(background)
        s.ready()
        assertEquals(emptyList<String>(), s.value)
    }
}

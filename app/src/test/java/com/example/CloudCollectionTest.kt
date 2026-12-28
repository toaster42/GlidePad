package com.example

import com.example.data.repository.CloudAccount
import com.example.data.repository.CloudCollection
import com.example.data.repository.CloudSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CloudCollectionTest {
    @Test fun snapshotMetadataAndErrorsAreDistinctAndRetryReplacesListener() = runTest {
        val auth = MutableStateFlow<CloudAccount?>(CloudAccount("A"))
        val events = MutableSharedFlow<CloudSnapshot<String>>()
        var starts = 0
        var removals = 0
        val collection = CloudCollection(backgroundScope, auth) {
            flow {
                starts++
                try { emitAll(events) } finally { removals++ }
            }
        }
        runCurrent()
        assertNull(collection.state.value.snapshot)
        events.emit(CloudSnapshot.Data(emptyList(), cached = true, pending = false))
        assertTrue(collection.state.value.snapshot!!.cached)
        events.emit(CloudSnapshot.Data(emptyList(), cached = false, pending = false))
        assertFalse(collection.state.value.snapshot!!.cached)
        events.emit(CloudSnapshot.Data(listOf("macro"), cached = true, pending = true))
        events.emit(CloudSnapshot.Error(false))
        assertEquals(listOf("macro"), collection.state.value.rows)
        assertTrue(collection.state.value.snapshot!!.pending)
        collection.retryRead()
        collection.retryRead()
        runCurrent()
        assertEquals(2, starts)
        assertEquals(1, removals)
        events.emit(CloudSnapshot.Data(listOf("macro"), cached = false, pending = false))
        assertFalse(collection.state.value.snapshot!!.pending)
        assertNull(collection.state.value.error)
        events.emit(CloudSnapshot.Error(true))
        assertTrue(collection.state.value.rows.isEmpty())
        assertTrue(collection.state.value.error!!.accessDenied)
        collection.retryRead()
        runCurrent()
        events.emit(CloudSnapshot.Data(listOf("stale macro"), cached = true, pending = false))
        assertTrue(collection.state.value.rows.isEmpty())
        events.emit(CloudSnapshot.Data(listOf("restored macro"), cached = false, pending = false))
        assertEquals(listOf("restored macro"), collection.state.value.rows)
    }

    @Test fun writesDeduplicateAndRetryTheOriginalDocument() = runTest {
        val auth = MutableStateFlow<CloudAccount?>(CloudAccount("A"))
        val collection = CloudCollection<String>(backgroundScope, auth) { MutableSharedFlow() }
        runCurrent()
        val first = CompletableDeferred<Result<Unit>>()
        val documents = mutableListOf<String>()
        collection.write("save") {
            documents.add("document-1")
            if (documents.size == 1) first.await() else Result.success(Unit)
        }
        collection.write("save") { error("Duplicate should never run") }
        runCurrent()
        assertEquals(1, collection.state.value.pendingWrites)
        first.complete(Result.failure(IllegalStateException()))
        runCurrent()
        assertEquals(1, collection.state.value.failedWrites)
        collection.retryWrites()
        runCurrent()
        assertEquals(listOf("document-1", "document-1"), documents)
        assertEquals(0, collection.state.value.pendingWrites)
        assertEquals(0, collection.state.value.failedWrites)
    }

    @Test fun oldAccountRowsAndWriteCompletionsCannotSurviveReturningToSameUid() = runTest {
        val auth = MutableStateFlow<CloudAccount?>(CloudAccount("A"))
        val events = MutableSharedFlow<CloudSnapshot<String>>()
        val collection = CloudCollection(backgroundScope, auth) { events }
        runCurrent()
        val old = String(charArrayOf('A'))
        events.emit(CloudSnapshot.Data(listOf(old), cached = false, pending = false))
        assertTrue(collection.contains(old))
        val late = CompletableDeferred<Unit>()
        collection.write("delete") {
            withContext(NonCancellable) { late.await() }
            Result.failure(IllegalStateException())
        }
        runCurrent()
        auth.value = CloudAccount("B")
        assertFalse(collection.contains(old))
        runCurrent()
        assertTrue(collection.state.value.rows.isEmpty())
        auth.value = CloudAccount("A")
        runCurrent()
        late.complete(Unit)
        runCurrent()
        assertFalse(collection.contains(old))
        assertEquals(0, collection.state.value.failedWrites)
        auth.value = null
        runCurrent()
        assertNull(collection.state.value.account)
    }
}

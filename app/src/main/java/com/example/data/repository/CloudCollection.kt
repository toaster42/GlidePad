package com.example.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Identity includes the sign-in session so signing in again as the same UID starts fresh. */
internal class CloudAccount(val uid: String)

internal sealed interface CloudSnapshot<out T> {
    data class Data<T>(
        val rows: List<T>,
        val cached: Boolean,
        val pending: Boolean
    ) : CloudSnapshot<T>

    data class Error(val accessDenied: Boolean) : CloudSnapshot<Nothing>
}

internal data class CloudCollectionState<T>(
    val account: CloudAccount? = null,
    val snapshot: CloudSnapshot.Data<T>? = null,
    val error: CloudSnapshot.Error? = null,
    val pendingWrites: Int = 0,
    val failedWrites: Int = 0
) {
    val rows: List<T> get() = snapshot?.rows.orEmpty()
}

/** Owns one collection on the view model's dispatcher. */
internal class CloudCollection<T>(
    private val scope: CoroutineScope,
    private val account: StateFlow<CloudAccount?>,
    private val observe: (String) -> Flow<CloudSnapshot<T>>
) {
    private val _state = MutableStateFlow(CloudCollectionState<T>())
    val state = _state.asStateFlow()
    private var listener: Job? = null
    private var listenerVersion = 0L
    private var needsServerConfirmation = false
    private val pending = mutableMapOf<Any, Job>()
    private val failed = mutableMapOf<Any, suspend () -> Result<*>>()

    init {
        scope.launch { account.collect { switchTo(it) } }
    }

    private fun switchTo(next: CloudAccount?) {
        if (_state.value.account === next) return
        listener?.cancel()
        pending.values.forEach { it.cancel() }
        pending.clear()
        failed.clear()
        needsServerConfirmation = false
        _state.value = CloudCollectionState(account = next)
        if (next != null) listen(next)
    }

    fun retryRead(current: CloudAccount?) {
        if (current == null || current !== account.value) return
        if (_state.value.account !== current || _state.value.error == null) return
        _state.value = _state.value.copy(error = null)
        listen(current)
    }

    fun contains(origin: CloudAccount?, row: T): Boolean =
        origin != null && origin === account.value && origin === _state.value.account && row in _state.value.rows

    private fun listen(current: CloudAccount) {
        listener?.cancel()
        val version = ++listenerVersion
        listener = scope.launch {
            try {
                observe(current.uid).collect { event ->
                    if (current === account.value && version == listenerVersion) applySnapshot(event)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (current === account.value && version == listenerVersion) applySnapshot(CloudSnapshot.Error(false))
            }
        }
    }

    private fun applySnapshot(event: CloudSnapshot<T>) {
        val previous = _state.value
        _state.value = when (event) {
            is CloudSnapshot.Data -> {
                if (needsServerConfirmation && event.cached) return
                needsServerConfirmation = false
                previous.copy(snapshot = event, error = null)
            }
            is CloudSnapshot.Error -> {
                if (event.accessDenied) needsServerConfirmation = true
                previous.copy(snapshot = previous.snapshot.takeUnless { needsServerConfirmation }, error = event)
            }
        }
    }

    /** A matching pending operation is deduplicated. Explicit retries reuse its original closure. */
    fun write(current: CloudAccount?, key: Any, action: suspend (String) -> Result<*>) {
        if (current == null || current !== account.value) return
        if (_state.value.account !== current || key in pending) return
        startWrite(current, key, failed[key] ?: { action(current.uid) })
    }

    fun retryWrites(current: CloudAccount?) {
        if (current == null || current !== account.value) return
        if (_state.value.account !== current) return
        failed.toMap().forEach { (key, action) -> startWrite(current, key, action) }
    }

    private fun startWrite(current: CloudAccount, key: Any, action: suspend () -> Result<*>) {
        failed.remove(key)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            if (current !== account.value) return@launch
            val result = try {
                action()
            } catch (cancelled: CancellationException) {
                if (current === account.value) {
                    pending.remove(key)
                    publishWrites()
                }
                throw cancelled
            } catch (failure: Exception) {
                Result.failure<Unit>(failure)
            }
            if (current !== account.value) return@launch
            pending.remove(key)
            if (result.isFailure) failed[key] = action
            publishWrites()
        }
        pending[key] = job
        publishWrites()
        job.start()
    }

    private fun publishWrites() {
        _state.value = _state.value.copy(pendingWrites = pending.size, failedWrites = failed.size)
    }
}

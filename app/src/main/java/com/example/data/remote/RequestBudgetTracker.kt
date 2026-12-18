package com.example.data.remote

import com.example.data.local.UserPreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

class RequestBudgetTracker(
    private val prefsStore: UserPreferencesStore,
    val dailyCap: Int = 3000,
) {
    data class FeedMeta(
        var etag: String? = null,
        var lastModified: String? = null,
        var lastFetchMs: Long = 0L,
        var consecutiveFailures: Int = 0,
        var circuitOpenUntilMs: Long = 0L,
    )

    private val feedMeta = ConcurrentHashMap<String, FeedMeta>()
    private val budgetMutex = Mutex()

    private val _pollsToday = MutableStateFlow(0)
    val pollsToday: StateFlow<Int> = _pollsToday.asStateFlow()

    private val _lastSyncSec = MutableStateFlow(0L)
    val lastSyncSec: StateFlow<Long> = _lastSyncSec.asStateFlow()

    suspend fun hydrateFromPrefs() {
        val snap = prefsStore.prefsFlow.first()
        _pollsToday.value = snap.pollsToday
        _lastSyncSec.value = snap.lastSyncEpochSec
    }

    fun getMeta(feedKey: String): FeedMeta =
        feedMeta.getOrPut(feedKey) { FeedMeta() }

    fun effectiveTtlMs(baseTtlMs: Long): Long {
        val ratio = _pollsToday.value.toDouble() / dailyCap.coerceAtLeast(1)
        return when {
            ratio >= 0.95 -> baseTtlMs * 4
            ratio >= 0.80 -> baseTtlMs * 2
            else -> baseTtlMs
        }
    }

    fun isBudgetExhausted(): Boolean = _pollsToday.value >= dailyCap

    fun shouldFetch(feedKey: String, baseTtlMs: Long, force: Boolean = false, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isBudgetExhausted()) return false
        val meta = getMeta(feedKey)
        if (nowMs < meta.circuitOpenUntilMs) return false
        val cooldown = if (force) minOf(15_000L, effectiveTtlMs(baseTtlMs)) else effectiveTtlMs(baseTtlMs)
        return meta.lastFetchMs == 0L || (nowMs - meta.lastFetchMs) >= cooldown
    }

    suspend fun tryReserveSlot(feedKey: String, baseTtlMs: Long, force: Boolean = false, nowMs: Long = System.currentTimeMillis()): Boolean {
        return budgetMutex.withLock {
            if (isBudgetExhausted()) return@withLock false
            val meta = getMeta(feedKey)
            if (nowMs < meta.circuitOpenUntilMs) return@withLock false
            val cooldown = if (force) minOf(15_000L, effectiveTtlMs(baseTtlMs)) else effectiveTtlMs(baseTtlMs)
            val allowed = meta.lastFetchMs == 0L || (nowMs - meta.lastFetchMs) >= cooldown
            if (allowed) {
                meta.lastFetchMs = nowMs
                val newCount = (_pollsToday.value + 1).coerceAtMost(dailyCap)
                _pollsToday.value = newCount
                val syncSec = nowMs / 1000L
                _lastSyncSec.value = syncSec
                prefsStore.recordPoll(countDelta = 1, syncEpochSec = syncSec)
                true
            } else {
                false
            }
        }
    }

    suspend fun recordSuccess(feedKey: String, etag: String?, lastModified: String?, nowMs: Long = System.currentTimeMillis()) {
        val meta = getMeta(feedKey)
        if (!etag.isNullOrBlank()) meta.etag = etag
        if (!lastModified.isNullOrBlank()) meta.lastModified = lastModified
        meta.consecutiveFailures = 0
        meta.circuitOpenUntilMs = 0L
    }

    suspend fun recordFailure(feedKey: String, nowMs: Long = System.currentTimeMillis()) {
        val meta = getMeta(feedKey)
        meta.consecutiveFailures += 1
        if (meta.consecutiveFailures >= 3) {
            val shift = (meta.consecutiveFailures - 3).coerceAtMost(4)
            val backoffMs = (60_000L shl shift).coerceAtMost(900_000L)
            meta.circuitOpenUntilMs = nowMs + backoffMs
        }
    }

    suspend fun syncFromProxy(proxyPollsToday: Int, nowMs: Long = System.currentTimeMillis()) {
        val syncSec = nowMs / 1000L
        _pollsToday.value = proxyPollsToday
        _lastSyncSec.value = syncSec
        prefsStore.syncProxyStats(proxyPollsToday, syncSec)
    }

    fun isStale(nowMs: Long = System.currentTimeMillis(), thresholdSec: Long = 180L): Boolean {
        val last = _lastSyncSec.value
        if (last <= 0L) return false
        return ((nowMs / 1000L) - last) > thresholdSec
    }

    fun staleAgeSec(nowMs: Long = System.currentTimeMillis()): Long {
        val last = _lastSyncSec.value
        if (last <= 0L) return 0L
        return ((nowMs / 1000L) - last).coerceAtLeast(0L)
    }
}

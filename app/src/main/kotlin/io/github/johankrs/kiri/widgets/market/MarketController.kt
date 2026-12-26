package io.github.johankrs.kiri.widgets.market

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.johankrs.kiri.market.ApiKeys
import io.github.johankrs.kiri.market.ChartRange
import io.github.johankrs.kiri.market.FailReason
import io.github.johankrs.kiri.market.Instrument
import io.github.johankrs.kiri.market.MarketRepository
import io.github.johankrs.kiri.market.MarketSource
import io.github.johankrs.kiri.market.QuoteResult
import io.github.johankrs.kiri.market.SeriesResult
import io.github.johankrs.kiri.market.isStale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private const val CHECK_EVERY_MS = 60_000L

/**
 * At most this many prices are asked for at the same time: a little faster than one by one,
 * without the burst that makes a source answer "too many requests".
 */
private const val MAX_CONCURRENT_FETCHES = 2

/** A refresh asked for by hand shows for at least this long, so it is seen to have happened. */
private const val MANUAL_SHOWN_MS = 600L

/** Asking by hand again sooner than this after an update finds nothing new. */
private const val MANUAL_GAP_MS = 5_000L

/** A large chart is kept this long, so going back and forth between ranges asks only once. */
private const val SERIES_KEPT_MS = 5 * 60_000L

/** Holds the latest prices and decides when asking again is worth it. */
@Stable
class MarketController(
    private val repository: MarketRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _quotes = MutableStateFlow<Map<Instrument, QuoteResult>>(emptyMap())
    val quotes: StateFlow<Map<Instrument, QuoteResult>> = _quotes

    /** When prices last came in for the visible items, in milliseconds since 1970. */
    private val _updatedAt = MutableStateFlow<Long?>(null)
    val updatedAt: StateFlow<Long?> = _updatedAt

    /**
     * When every visible item was last asked for, whether or not anything came back. The next
     * round waits from here, so a source that refuses (too many requests, a wrong key, a used
     * up quota) is not asked again every minute.
     */
    private var askedAt: Long? = null

    /** True while a refresh asked for by hand is under way. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    /** The large charts already fetched, with when, by what they are of. */
    private data class ChartKey(val instrument: Instrument, val range: ChartRange, val source: MarketSource, val keys: ApiKeys)
    private val charts = ConcurrentHashMap<ChartKey, Pair<Long, SeriesResult>>()

    private val mutex = Mutex()
    private data class Request(val choice: MarketSource, val resolved: MarketSource, val keys: ApiKeys)

    private suspend fun request(source: MarketSource, keys: ApiKeys): Request {
        val resolved = when (source) {
            MarketSource.DEFAULT, MarketSource.OFFICIAL -> MarketSource.OFFICIAL
            else -> withContext(Dispatchers.IO) { repository.resolve(source) }
        }
        return Request(source, resolved, keys)
    }

    @Volatile private var lastAsked: Request? = null

    /** Hide an old selection immediately, even while an earlier network round is finishing. */
    fun matches(prefs: MarketPrefs): Boolean =
        lastAsked?.let { it.choice == prefs.settings.source && it.keys == prefs.keys } == true
    private val failed = mutableSetOf<Instrument>()
    private val _hasFailures = MutableStateFlow(false)
    val hasFailures: StateFlow<Boolean> = _hasFailures

    /** Call with mutex held, before the early returns in both refresh paths. */
    private fun prepare(instruments: List<Instrument>, asking: Request) {
        if (lastAsked != asking || instruments.isEmpty()) {
            charts.clear()
            _quotes.value = emptyMap()
            failed.clear()
            _hasFailures.value = false
            _updatedAt.value = null
            askedAt = null
            lastAsked = null
            return
        }
        val visible = instruments.toHashSet()
        if (_quotes.value.keys.any { it !in visible }) {
            _quotes.value = _quotes.value.filterKeys { it in visible }
            failed.retainAll(visible)
            _hasFailures.value = failed.isNotEmpty()
            charts.keys.removeAll { it.instrument !in visible }
            _updatedAt.value = _quotes.value.values.mapNotNull { (it as? QuoteResult.Ok)?.receivedAt }.maxOrNull()
            if (_quotes.value.isEmpty()) askedAt = null
        }
    }

    /**
     * Brings prices up to date. Asks for everything when they are older than [refreshMinutes]
     * or the source or the keys changed; otherwise only for items that have no price yet.
     */
    suspend fun refresh(instruments: List<Instrument>, source: MarketSource, keys: ApiKeys, refreshMinutes: Int) {
        mutex.withLock {
            val now = clock()
            val asking = request(source, keys)
            prepare(instruments, asking)
            val everything = asking != lastAsked || isStale(askedAt, now, refreshMinutes)
            val wanted = if (everything) instruments else instruments.filter { it !in _quotes.value }
            if (wanted.isEmpty()) return
            load(wanted, asking)
            if (everything) askedAt = now
        }
    }

    /**
     * Asks for everything now, because the person asked. Taps while one is under way, or right
     * after an update, ask for nothing more: they only show that the prices are fresh.
     */
    suspend fun refreshNow(instruments: List<Instrument>, source: MarketSource, keys: ApiKeys) {
        if (!_refreshing.compareAndSet(expect = false, update = true)) return
        try {
            val started = System.currentTimeMillis()
            mutex.withLock {
                val now = clock()
                val asking = request(source, keys)
                prepare(instruments, asking)
                val updated = _updatedAt.value
                val fresh = asking == lastAsked && updated != null && now - updated < MANUAL_GAP_MS &&
                    instruments.all { it in _quotes.value }
                if (!fresh && instruments.isNotEmpty()) {
                    charts.clear()
                    load(instruments, asking)
                    askedAt = now
                }
            }
            val remaining = MANUAL_SHOWN_MS - (System.currentTimeMillis() - started)
            if (remaining > 0L) delay(remaining)
        } finally {
            _refreshing.value = false
        }
    }

    /** The prices of [range] for the large chart of [instrument]. Failures are not kept. */
    suspend fun series(instrument: Instrument, range: ChartRange, source: MarketSource, keys: ApiKeys): SeriesResult {
        val what = ChartKey(instrument, range, request(source, keys).resolved, keys)
        val now = clock()
        charts[what]?.let { (at, kept) -> if (now - at < SERIES_KEPT_MS) return kept }
        val fresh = withContext(Dispatchers.IO) { repository.series(instrument, range, keys, what.source) }
        if (fresh is SeriesResult.Ok) charts[what] = now to fresh
        return fresh
    }

    suspend fun refreshNow(prefs: MarketPrefs) =
        refreshNow(prefs.watchlist.visible, prefs.settings.source, prefs.keys)

    /**
     * Fetches [wanted] concurrently (up to [MAX_CONCURRENT_FETCHES] at a time) and merges what
     * came back into [quotes]. Call with [mutex] held.
     */
    private suspend fun load(wanted: List<Instrument>, asking: Request) {
        val fresh = withContext(Dispatchers.IO) {
            val limit = Semaphore(MAX_CONCURRENT_FETCHES)
            coroutineScope {
                wanted.map { instrument ->
                    async {
                        limit.withPermit {
                            ensureActive()
                            when (val result = repository.fetch(instrument, asking.keys, asking.resolved)) {
                                is QuoteResult.Ok -> result.copy(receivedAt = clock(), retained = false)
                                is QuoteResult.Failed -> result
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        val merged = _quotes.value.toMutableMap()
        for (result in fresh) {
            if (result is QuoteResult.Ok) failed.remove(result.instrument) else failed.add(result.instrument)
            val known = merged[result.instrument]
            // A passing network problem should not wipe a price that is already on screen.
            val passing = result is QuoteResult.Failed &&
                (result.reason == FailReason.NETWORK || result.reason == FailReason.RATE_LIMITED)
            merged[result.instrument] = if (passing && known is QuoteResult.Ok) known.copy(retained = true) else result
        }
        lastAsked = asking
        _hasFailures.value = failed.isNotEmpty()
        _quotes.value = merged
        _updatedAt.value = merged.values.mapNotNull { (it as? QuoteResult.Ok)?.receivedAt }.maxOrNull()
    }
}

/**
 * Keeps [controller] fresh while the launcher is on screen, and stops asking when it is not.
 */
@Composable
fun MarketAutoRefresh(controller: MarketController, prefs: MarketPrefs) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var onScreen by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onScreen = true
                Lifecycle.Event.ON_STOP -> onScreen = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val instruments = prefs.watchlist.visible
    val keys = prefs.keys
    val source = prefs.settings.source
    val refreshMinutes = prefs.settings.refreshMinutes
    LaunchedEffect(onScreen, instruments, source, keys, refreshMinutes) {
        if (!onScreen) return@LaunchedEffect
        while (true) {
            controller.refresh(instruments, source, keys, refreshMinutes)
            delay(CHECK_EVERY_MS)
        }
    }
}

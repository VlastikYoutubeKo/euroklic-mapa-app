package cz.euroklicmapa.data.repository

import cz.euroklicmapa.data.local.EuroklicDao
import cz.euroklicmapa.data.local.WcLocationEntity
import cz.euroklicmapa.data.mapper.toEntity
import cz.euroklicmapa.data.model.Feature
import cz.euroklicmapa.data.model.Geometry
import cz.euroklicmapa.data.model.WcProperties
import cz.euroklicmapa.data.remote.EuroklicApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn

class CacheFirstTest {
    private val stored: List<WcLocationEntity> = listOf(
        Feature("Feature", Geometry("Point", listOf(14.4, 50.1)), WcProperties(id = 1, name = "Uložené WC", source = "osm")).toEntity(),
    )
    private var downloads = 0

    /** A server that never answers (but the waiting can be cancelled, like a real call). */
    @Suppress("UNCHECKED_CAST")
    private val api = Proxy.newProxyInstance(EuroklicApi::class.java.classLoader, arrayOf(EuroklicApi::class.java)) { _, _, args ->
        downloads++
        val never: suspend () -> Any? = { awaitCancellation() }
        never.startCoroutineUninterceptedOrReturn(args!!.last() as Continuation<Any?>)
    } as EuroklicApi

    private val dao = Proxy.newProxyInstance(EuroklicDao::class.java.classLoader, arrayOf(EuroklicDao::class.java)) { _, method, _ ->
        if (method.name == "getLocations") flowOf(stored) else error("Unexpected DAO call: ${method.name}")
    } as EuroklicDao

    @Test(timeout = 10_000)
    fun storedPlacesShowWithoutWaitingForTheServer() = runBlocking {
        val repository = EuroklicRepositoryImpl(api, dao) { null }
        assertEquals(stored, withTimeout(2_000) { repository.getLocations().first() })
    }

    @Test(timeout = 10_000)
    fun twoCallersShareOneDownload() = runBlocking {
        val repository = EuroklicRepositoryImpl(api, dao) { null }
        val a = async { repository.refreshLocations() }
        val b = async { repository.refreshLocations() }
        kotlinx.coroutines.delay(100)
        assertEquals(1, downloads)
        a.cancel(); b.cancel()
    }

    @Test(timeout = 10_000)
    fun waitingCallerTakesOverWhenTheFirstOneLeaves() = runBlocking {
        val repository = EuroklicRepositoryImpl(api, dao) { null }
        val a = async { repository.refreshLocations() }
        val b = async { repository.refreshLocations() }
        kotlinx.coroutines.delay(100)
        a.cancel()
        kotlinx.coroutines.delay(100)
        assertEquals(2, downloads)
        b.cancel()
    }
}

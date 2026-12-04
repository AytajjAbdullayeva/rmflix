package com.example.rmflix.data.repository

import com.example.rmflix.data.remote.CharacterRemoteSource
import com.example.rmflix.data.service.CharacterService
import com.example.rmflix.domain.interactor.BrowseCharactersImpl
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterFailureDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterStatusDomainModel
import com.example.rmflix.exception.CharacterPageException
import com.example.rmflix.network.ResponseHandler
import com.google.gson.GsonBuilder
import com.google.gson.Strictness
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class RemoteCharacterRepositoryTest {
    @get:Rule
    val server = MockWebServer()

    private val cursor = CharacterPageCursorDomainModel(2, "Rick & Morty", CharacterStatusDomainModel.Alive)

    @Test
    fun encodesQueriesAndKeepsThemInTheNextCursor() = runBlocking {
        enqueue(
            """{"info":{"next":"http://example.test/api/character?page=3"},"results":[
                {"id":1,"image":"https://example.test/rick.jpg","name":"Rick","status":"Alive",
                 "species":"Human","gender":"Male","origin":{"name":"Earth"},"location":{"name":"Citadel"}}]}"""
        )
        enqueue("""{"info":{"next":null},"results":[{"id":2}]}""")
        val browse = browse()
        val page = browse(cursor)
        assertEquals(listOf(CharacterDomainModel(
            1, "https://example.test/rick.jpg", "Rick", "Alive", "Human", "Male", "Earth", "Citadel"
        )), page.characters)
        assertEquals(cursor.copy(page = 3), page.next)
        val first = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).requestUrl!!
        assertEquals("/api/character", first.encodedPath)
        assertEquals("2", first.queryParameter("page"))
        assertEquals(cursor.name, first.queryParameter("name"))
        assertEquals("alive", first.queryParameter("status"))

        val last = browse(requireNotNull(page.next))
        assertNull(last.next)
        assertEquals(CharacterDomainModel(2, null, null, null, null, null, null, null), last.characters.single())
        val second = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).requestUrl!!
        assertEquals("3", second.queryParameter("page"))
        assertEquals(cursor.name, second.queryParameter("name"))
        assertEquals("alive", second.queryParameter("status"))
    }

    @Test
    fun emptyResultsAndExactEndpoint404AreBothTerminalPages() = runBlocking {
        enqueue("""{"info":{"next":null},"results":[]}""")
        enqueue("""{"error":"There is nothing here"}""", 404)
        val browse = browse()
        repeat(2) {
            val page = browse(CharacterPageCursorDomainModel())
            assertTrue(page.characters.isEmpty())
            assertNull(page.next)
            val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).requestUrl!!
            assertEquals(setOf("page"), request.queryParameterNames)
        }
    }

    @Test
    fun other404ResponsesRemainHttpFailuresWithTheirCursor() = runBlocking {
        enqueue("""{"error":"Not found"}""", 404)
        enqueue("<html>Not found</html>", 404)
        val browse = browse()
        repeat(2) {
            assertFailure(CharacterFailureDomainModel.Http, 404) { browse(cursor) }
        }
    }

    @Test
    fun missingNextIsADecodingFailureWithTheRequestedCursor() = runBlocking {
        enqueue("""{"info":{"pages":3},"results":[{"id":1}]}""")
        val browse = browse()
        assertFailure(CharacterFailureDomainModel.Decoding) { browse(cursor) }
    }

    @Test
    fun explicitNullNextMarksTheFinalPage() = runBlocking {
        enqueue("""{"info":{"pages":2,"next":null},"results":[{"id":1}]}""")
        val page = browse()(cursor)
        assertEquals(1, page.characters.single().id)
        assertNull(page.next)
    }

    @Test
    fun rejectsMalformedJsonAndInvalidPaginationMetadata() = runBlocking {
        enqueue("""{"info":{""")
        enqueue("""{"info":{"next":"bad-url"},"results":[]}""")
        enqueue("""{"info":{"next":null},"results":[{}]}""")
        val browse = browse()
        repeat(3) {
            assertFailure(CharacterFailureDomainModel.Decoding) { browse(cursor) }
        }
    }

    @Test
    fun classifiesDisconnectedAndTimedOutRequests() = runBlocking {
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false)
            .readTimeout(300, TimeUnit.MILLISECONDS).build()
        val browse = browse(client)
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        assertFailure(CharacterFailureDomainModel.Connection) { browse(cursor) }
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertFailure(CharacterFailureDomainModel.Timeout) { browse(cursor) }
    }

    @Test
    fun classifiesAnUntrustedTlsCertificate() = runBlocking {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val certificates = HandshakeCertificates.Builder().heldCertificate(certificate).build()
        server.useHttps(certificates.sslSocketFactory(), false)
        enqueue("""{"info":{"next":null},"results":[]}""")
        assertFailure(CharacterFailureDomainModel.Tls) { browse()(cursor) }
    }

    @Test
    fun cancellationPropagatesWithoutCreatingAPageFailure() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val browse = browse()
        val pending = async(start = CoroutineStart.UNDISPATCHED) { browse(cursor) }
        assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        pending.cancelAndJoin()
        try {
            pending.await()
            fail("Expected cancellation")
        } catch (_: CancellationException) {
            assertTrue(pending.isCancelled)
        }
    }

    private suspend fun assertFailure(
        kind: CharacterFailureDomainModel,
        httpStatus: Int? = null,
        request: suspend () -> Unit
    ) {
        try {
            request()
            fail("Expected $kind")
        } catch (error: CharacterPageException) {
            assertEquals(cursor, error.failedCursor)
            assertEquals(kind, error.kind)
            assertEquals(httpStatus, error.httpStatus)
        }
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code)
            .setHeader("Content-Type", "application/json").setBody(json))
    }

    private fun browse(client: OkHttpClient = OkHttpClient()): BrowseCharactersImpl {
        val gson = GsonBuilder().setStrictness(Strictness.STRICT).create()
        val service = Retrofit.Builder().baseUrl(server.url("/api/")).client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build().create(CharacterService::class.java)
        return BrowseCharactersImpl(RemoteCharacterRepository(CharacterRemoteSource(service, ResponseHandler(), gson)))
    }
}

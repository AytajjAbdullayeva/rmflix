package com.example.rmflix.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import com.example.rmflix.RMflixApplication
import com.example.rmflix.data.service.CharacterService
import com.example.rmflix.di.DataModule
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkConfigurationTest {
    @Test
    fun appUsesTheSharedClientAndLogsDebugHttpsResponses() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = DataModule.provideOkHttp()
        val retrofit = DataModule.provideRetrofit(client, DataModule.provideGson())
        assertSame(client, retrofit.callFactory())
        assertSame((context.applicationContext as RMflixApplication).imageLoader.get(), SingletonImageLoader.get(context))

        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val serverTls = HandshakeCertificates.Builder().heldCertificate(certificate).build()
        val clientTls = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        MockWebServer().use { server ->
            server.useHttps(serverTls.sslSocketFactory(), false)
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json")
                .setHeader("Set-Cookie", "rmflix-logcat-fixture-secret")
                .setBody("""{"info":{"next":null},"results":[{"id":1,"name":"P6_LOGCAT_FIXTURE"}]}"""))
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            val testClient = client.newBuilder()
                .sslSocketFactory(clientTls.sslSocketFactory(), clientTls.trustManager)
                .readTimeout(2, TimeUnit.SECONDS)
                .build()
            val mockRetrofit = retrofit.newBuilder().baseUrl(server.url("/api/")).client(testClient).build()
            val service = mockRetrofit.create(CharacterService::class.java)
            assertEquals("P6_LOGCAT_FIXTURE", service.characters(1, "p6-logcat", null).body()?.results?.single()?.name)
            try {
                service.characters(2, "p6-logcat", null)
                fail("Expected timeout")
            } catch (_: java.net.SocketTimeoutException) {
                // The debug interceptor reports this failure to Logcat.
            }
        }
    }
}

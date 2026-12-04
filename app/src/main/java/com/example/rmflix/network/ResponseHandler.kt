package com.example.rmflix.network

import com.example.rmflix.exception.NetworkException
import com.example.rmflix.exception.NetworkException.Kind
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import javax.net.ssl.SSLException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.ResponseBody
import retrofit2.Response

internal class ResponseHandler @Inject constructor() {
    suspend fun <T : Any> execute(
        request: suspend () -> Response<T>,
        handleHttpError: (Int, ResponseBody?) -> T? = { _, _ -> null }
    ): T {
        try {
            val response = request()
            currentCoroutineContext().ensureActive()
            if (response.isSuccessful) {
                return response.body() ?: throw NetworkException(Kind.Decoding)
            }
            val code = response.code()
            return response.errorBody().use { handleHttpError(code, it) }
                ?: throw NetworkException(Kind.Http, httpStatus = code)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: IOException) {
            currentCoroutineContext().ensureActive()
            val kind = when (failure) {
                is SSLException -> Kind.Tls
                is InterruptedIOException -> Kind.Timeout
                is MalformedJsonException, is EOFException -> Kind.Decoding
                else -> Kind.Connection
            }
            throw NetworkException(kind)
        } catch (_: JsonParseException) {
            currentCoroutineContext().ensureActive()
            throw NetworkException(Kind.Decoding)
        } catch (_: IllegalStateException) {
            currentCoroutineContext().ensureActive()
            throw NetworkException(Kind.Decoding)
        }
    }
}

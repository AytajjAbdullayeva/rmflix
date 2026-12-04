package com.example.rmflix.exception

internal class NetworkException(
    val kind: Kind,
    val httpStatus: Int? = null
) : Exception("Network request failed: $kind") {
    enum class Kind { Http, Connection, Tls, Timeout, Decoding }
}

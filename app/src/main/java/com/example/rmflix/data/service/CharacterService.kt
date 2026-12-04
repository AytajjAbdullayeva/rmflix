package com.example.rmflix.data.service

import com.example.rmflix.data.model.response.CharacterPageResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

internal interface CharacterService {
    @GET("character")
    suspend fun characters(
        @Query("page") page: Int,
        @Query("name") name: String?,
        @Query("status") status: String?
    ): Response<CharacterPageResponse>
}

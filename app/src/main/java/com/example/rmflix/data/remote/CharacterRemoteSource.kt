package com.example.rmflix.data.remote

import com.example.rmflix.data.model.CharacterPageDataModel
import com.example.rmflix.data.model.CharacterPageQueryDataModel
import com.example.rmflix.data.model.response.ApiErrorResponse
import com.example.rmflix.data.model.response.CharacterPageResponse
import com.example.rmflix.data.model.response.PageInfoResponse
import com.example.rmflix.data.service.CharacterService
import com.example.rmflix.mapper.toDataPage
import com.example.rmflix.network.ResponseHandler
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.IOException
import javax.inject.Inject
import okhttp3.ResponseBody

internal class CharacterRemoteSource @Inject constructor(
    private val service: CharacterService,
    private val responseHandler: ResponseHandler,
    private val gson: Gson
) {
    suspend fun fetch(query: CharacterPageQueryDataModel): CharacterPageDataModel =
        responseHandler.execute(
            request = { service.characters(query.page, query.name, query.status) },
            handleHttpError = ::emptyResponse
        ).toDataPage(query.page)

    private fun emptyResponse(code: Int, body: ResponseBody?): CharacterPageResponse? {
        if (code != 404 || body == null) return null
        val error = try {
            gson.fromJson(body.charStream(), ApiErrorResponse::class.java)?.error
        } catch (_: JsonParseException) {
            null
        } catch (_: IOException) {
            null
        }
        return if (error == "There is nothing here") {
            CharacterPageResponse(PageInfoResponse(next = null), emptyList())
        } else {
            null
        }
    }
}

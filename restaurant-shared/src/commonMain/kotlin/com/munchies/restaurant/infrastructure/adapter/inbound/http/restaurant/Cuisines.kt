package com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant

import com.munchies.commons.infrastructure.adapter.AuthenticatedRequest
import com.munchies.commons.infrastructure.adapter.JsonEncodable
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.wireJson
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * What a restaurant cooks: names from the fixed list `Cuisine` in restaurant-service, in the
 * manager's order; empty until they choose.
 */
@JsExport
@Serializable
@SerialName("GetCuisinesResponse")
class GetCuisinesResponse(
  override val result: Array<String> = emptyArray(),
  override val code: Int = 200,
) : WebResponse<Array<String>>() {
  override fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun getCuisinesResponseFromJson(json: String): GetCuisinesResponse = Json.decodeFromString(json)

/**
 * Replaces every cuisine of a restaurant with [cuisines]; an empty array removes them all. Names
 * outside the fixed list, repeated ones and more than five are refused.
 *
 * @property managerId The requesting manager. Clients leave it empty: the gateway fills it from
 * the authentication token ([addId]).
 */
@JsExport
@Serializable
@SerialName("UpdateCuisinesRequest")
class UpdateCuisinesRequest(
  val managerId: String = "",
  val cuisines: Array<String> = emptyArray(),
) : AuthenticatedRequest<UpdateCuisinesRequest>, JsonEncodable() {
  override fun toJson(): String = wireJson.encodeToString(this)
  override fun addId(userId: String): UpdateCuisinesRequest =
    UpdateCuisinesRequest(userId, cuisines)
}

@JsExport
fun updateCuisinesRequestFromJson(json: String): UpdateCuisinesRequest = Json.decodeFromString(json)

/** The cuisines as saved. */
@JsExport
@Serializable
@SerialName("UpdateCuisinesResponse")
class UpdateCuisinesResponse(
  override val result: Array<String> = emptyArray(),
  override val code: Int = 200,
) : WebResponse<Array<String>>() {
  override fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun updateCuisinesResponseFromJson(json: String): UpdateCuisinesResponse =
  Json.decodeFromString(json)

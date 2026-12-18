package com.swipengo

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

data class PlaceRequest(
    val name: String,
    val lat: Double,
    val lon: Double,
    val userId: String?
)
data class PlaceResponse(
    val name: String,
    val lat: Double,
    val lon: Double,
    val id: Int? = null,
    val distance: Double? = null
)

data class participants(
    @field:SerializedName("Id") val Id: Int? = null,
    val userId: Int? = null,
    val eventId: Int? = null
)

data class participantsInfo(
    val id: Int,
    val name: String,
)
data class event(
    val id: Int? = null,
    val name: String? = null,
    val desc: String? = null,
    val date: String? = null,
    val time: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val participants: List<participantsInfo>? = null
)

// Wrapper specifico per /getrecommended che restituisce {"places": [...]}
data class RecommendedListWrapper(
    val places: List<PlaceResponse>
)

data class ExistsRequest(
    val lat: String,
    val lon: String
)

data class ExistsResponse(
    val exists: Boolean = false,
    val userId: Int? = null,
    val event: event? = null,
    val participants: List<participants>? = null
)

data class response(
    val response: String
)

data class RecommendedRequest(
    val lat: String,
    val lon: String,
    val pos: Int
)

data class User(
    val name: String,
    val surname: String,
    val password: String,
    val email: String,
)

data class LoginRequest(
    val nome: String,
    val password: String
)

data class LoginResponse(
    val nome: String,
    val cognome: String,
    val email: String,
    val password: String,
    val userId: Int
)

data class UserInfoRequest(
    val userId: String
)

/**
 * Modello di risposta scalabile per /getuserinfo.
 * Tutti i campi hanno un valore di default null per garantire retrocompatibilità e facilità di estensione
 * quando verranno aggiunte nuove colonne alla tabella degli utenti nel database.
 */
data class UserInfoResponse(
    @SerializedName("nome") val nome: String? = null,
    @SerializedName("cognome") val cognome: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("password") val password: String? = null,
) {
    val fullName: String
        get() = listOfNotNull(nome, cognome).filter { it.isNotBlank() }.joinToString(" ")
}

interface PlaceApiService {
    @GET("events")
    fun getPlaces(): Call<List<PlaceResponse>> // Restituisce un array diretto [...]

    @Multipart
    @POST("uploadprofilepic")
    fun uploadProfilePic(
        @Part("userId") userId: RequestBody,
        @Part photo: MultipartBody.Part
    ): Call<response>

    @POST("addevent")
    fun addPlace(@Body place: PlaceRequest): Call<Void>

    @POST("placeexists")
    fun checkPlaceExists(@Body request: ExistsRequest): Call<ExistsResponse>

    @POST("getrecommended")
    fun getRecommended(@Body request: RecommendedRequest): Call<RecommendedListWrapper>

    @POST("signup")
    fun addUser(@Body user: User): Call<response>

    @POST("login")
    fun checkUser(@Body userLogin: LoginRequest): Call<LoginResponse>

    @POST("participate")
    fun participate(@Body participants: participants): Call<response>

    @POST("getuserinfo")
    fun getUserInfo(@Body request: UserInfoRequest): Call<UserInfoResponse>
}

object RetrofitClient {
    private const val BASE_URL = "https://sngworker.3mrys00.workers.dev/"

    val instance: PlaceApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        retrofit.create(PlaceApiService::class.java)
    }
}

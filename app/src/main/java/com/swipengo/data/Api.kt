package com.swipengo.data

import com.google.gson.Gson
import com.swipengo.BuildConfig
import kotlinx.coroutines.CancellationException
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

// Field names mirror sngWorker (src/worker.js): change both together.

data class Me(
    val id: Int, val nome: String, val cognome: String, val email: String?, val bio: String,
    val age: Int?, val pic: String?, val inviteCode: String?, val hasPassword: Boolean,
)
data class AuthResponse(val token: String, val user: Me)
data class SignupRequest(val name: String, val surname: String, val email: String, val password: String, val age: Int, val inviteCode: String?)
data class LoginRequest(val email: String, val password: String)
data class GoogleRequest(val idToken: String, val age: Int?, val inviteCode: String?)
data class ProfileRequest(val nome: String, val cognome: String, val bio: String, val age: Int)

data class Person(val id: Int, val nome: String, val cognome: String, val pic: String?, val bio: String? = null, val age: Int? = null) {
    val fullName get() = "$nome $cognome".trim()
}
data class Event(
    val id: Int, val name: String, val desc: String, val address: String, val lat: Double, val lon: Double,
    val startAt: Long, val endAt: Long, val mode: String, val ageMin: Int?, val ageMax: Int?,
    val userId: Int, val adminName: String?, val placeId: Int, val googlePlaceId: String?,
    val participants: Int, val myStatus: String?, val distanceKm: Double?,
) {
    val isPrivate get() = mode == "private"
}
data class EventRequest(
    val eventId: Int?, val name: String, val desc: String, val address: String, val lat: Double, val lon: Double,
    val googlePlaceId: String?, val startAt: Long, val endAt: Long, val mode: String, val ageMin: Int?, val ageMax: Int?,
)
data class EventDetail(val event: Event, val participants: List<Person>, val pendingRequests: Int)
data class Message(val id: Int, val eventId: Int, val userId: Int, val nome: String?, val pic: String?, val text: String, val ts: Long)

data class Position(val lat: Double, val lon: Double)
data class EventId(val eventId: Int)
data class EventUser(val eventId: Int, val userId: Int)
data class UserId(val userId: Int)
data class SendMessage(val eventId: Int, val text: String)
data class ReportRequest(val targetType: String, val targetId: Int, val reason: String)
data class ContactsRequest(val emailHashes: List<String>)

data class Places(val places: List<Event>)
data class Events(val events: List<Event>)
data class Requests(val requests: List<Person>)
data class Matches(val matches: List<Person>)
data class BlockedList(val blocked: List<Person>)
data class Messages(val messages: List<Message>, val hasMore: Boolean)
data class JoinResult(val status: String)
data class Created(val eventId: Int)
class Ok
class Empty

interface Api {
    @POST("signup") suspend fun signup(@Body b: SignupRequest): AuthResponse
    @POST("login") suspend fun login(@Body b: LoginRequest): AuthResponse
    @POST("googlelogin") suspend fun googleLogin(@Body b: GoogleRequest): AuthResponse
    @POST("logout") suspend fun logout(@Body b: Empty = Empty()): Ok
    @POST("deleteaccount") suspend fun deleteAccount(@Body b: Empty = Empty()): Ok
    @GET("me") suspend fun me(): Me
    @POST("updateprofile") suspend fun updateProfile(@Body b: ProfileRequest): Me
    @Multipart @POST("uploadprofilepic") suspend fun uploadPic(@Part photo: MultipartBody.Part): Me

    @POST("getrecommended") suspend fun nearby(@Body b: Position): Places
    @GET("myevents") suspend fun myEvents(): Events
    @POST("event") suspend fun event(@Body b: EventId): EventDetail
    @POST("addevent") suspend fun addEvent(@Body b: EventRequest): Created
    @POST("editevent") suspend fun editEvent(@Body b: EventRequest): Created
    @POST("deleteevent") suspend fun deleteEvent(@Body b: EventId): Ok
    @POST("participate") suspend fun participate(@Body b: EventId): JoinResult
    @POST("leave") suspend fun leave(@Body b: EventId): Ok
    @POST("joinrequests") suspend fun joinRequests(@Body b: EventId): Requests
    @POST("approvejoin") suspend fun approve(@Body b: EventUser): Ok
    @POST("rejectjoin") suspend fun reject(@Body b: EventUser): Ok

    @POST("chatmessage") suspend fun send(@Body b: SendMessage): Message
    @GET("chatmessages") suspend fun messages(
        @Query("eventId") eventId: Int, @Query("after") after: Int? = null, @Query("before") before: Int? = null,
    ): Messages

    @POST("getuserinfo") suspend fun user(@Body b: UserId): Person
    @POST("matchcontacts") suspend fun matchContacts(@Body b: ContactsRequest): Matches
    @POST("report") suspend fun report(@Body b: ReportRequest): Ok
    @POST("block") suspend fun block(@Body b: UserId): Ok
    @POST("unblock") suspend fun unblock(@Body b: UserId): Ok
    @GET("blocked") suspend fun blocked(): BlockedList
}

object Backend {
    const val URL = BuildConfig.API_URL
    val gson = Gson()

    /** Adds the session token, but only to requests going to our own backend. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val token = Session.token
            val request = chain.request()
            if (token == null || !request.url.toString().startsWith(URL)) return@addInterceptor chain.proceed(request)
            val response = chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
            if (response.code == 401) Session.expire(token)
            response
        }
        .build()

    val api: Api = Retrofit.Builder().baseUrl(URL).client(http)
        .addConverterFactory(GsonConverterFactory.create(gson)).build().create(Api::class.java)

    fun chatSocketRequest(eventId: Int) = Request.Builder().url("${URL}chatsocket?eventId=$eventId").build()
    fun picUrl(pic: String?) = pic?.let { URL + it }
}

private class ErrorBody(val error: String?, val message: String?)

class Failure(val code: String, message: String) : Exception(message)

/** Runs an API call turning every failure into one with a message for the user. */
suspend fun <T> apiCall(block: suspend Api.() -> T): T = try {
    Backend.api.block()
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    val body = runCatching { Backend.gson.fromJson(e.response()?.errorBody()?.string(), ErrorBody::class.java) }.getOrNull()
    throw Failure(body?.error ?: "http_${e.code()}", body?.message ?: "Errore del server (${e.code()})")
} catch (_: IOException) {
    throw Failure("network", "Connessione assente. Controlla la rete e riprova")
}

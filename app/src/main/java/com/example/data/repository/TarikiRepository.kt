package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.core.config.SupabaseConfig
import com.example.core.utils.LocationUtils
import com.example.data.local.TarikiDatabase
import com.example.data.models.*
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.IDToken
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

object TarikiRepository {
    private const val TAG = "TarikiRepository"
    private val supabase = SupabaseConfig.client
    private lateinit var database: TarikiDatabase
    private val repositoryScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)

    fun init(context: Context) {
        database = TarikiDatabase.getDatabase(context)
    }

    private val dao by lazy { database.tarikiDao() }

    private val _offersStream = MutableSharedFlow<DriverOffer>()
    val offersStream: Flow<DriverOffer> = _offersStream

    private val _ridesStream = MutableSharedFlow<RideRequest>()
    val ridesStream: Flow<RideRequest> = _ridesStream

    private var simulatedUser: User? = null
    private val simulatedOffers = mutableListOf<DriverOffer>()
    private val simulatedRideRequests = mutableListOf<RideRequest>()
    private var simulatedDriverProfile: DriverProfile? = null
    private var simulatedActiveRide: ActiveRide? = null

    suspend fun loginOrRegister(phone: String, userType: String, deviceId: String? = null): Result<User> = withContext(Dispatchers.IO) {
        try {
            if (deviceId != null && deviceId.isNotBlank()) {
                try {
                    val banExists = supabase.postgrest.from("banned_devices").select {
                        filter { eq("device_id", deviceId) }
                    }.decodeSingleOrNull<Map<String, String>>()
                    if (banExists != null) {
                        return@withContext Result.failure(Exception("BANNED_DEVICE"))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "banned_devices check fail: ", e)
                }

                try {
                    val inactiveUsersByDevice = supabase.postgrest.from("users").select {
                        filter {
                            eq("device_id", deviceId)
                            eq("is_active", false)
                        }
                    }.decodeList<User>()
                    if (inactiveUsersByDevice.isNotEmpty()) {
                        return@withContext Result.failure(Exception("BANNED_DEVICE"))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "users device inactivation check fail: ", e)
                }
            }

            val response = supabase.postgrest.from("users").select {
                filter { eq("phone", phone) }
            }.decodeSingleOrNull<User>()

            if (response != null) {
                if (response.isActive == false) {
                    return@withContext Result.failure(Exception("BANNED_USER"))
                }
                if (deviceId != null && deviceId.isNotBlank() && response.deviceId != deviceId) {
                    try {
                        supabase.postgrest.from("users").update(mapOf("device_id" to deviceId)) {
                            filter { eq("id", response.id) }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Update user device_id failed", e)
                    }
                }
                val finalUser = response.copy(deviceId = deviceId ?: response.deviceId)
                dao.insertUser(finalUser)
                Result.success(finalUser)
            } else {
                Log.d(TAG, "User not found, registering new user phone=$phone")
                val newUser = User(
                    id = UUID.randomUUID().toString(),
                    phone = phone,
                    userType = userType,
                    fullName = "",
                    preferredLanguage = "ar",
                    rating = 5.0,
                    totalRides = 0,
                    deviceId = deviceId
                )
                try {
                    supabase.postgrest.from("users").insert(newUser)
                } catch (e: Exception) {
                    Log.e(TAG, "SQL insert failed, using memory persistence", e)
                }
                dao.insertUser(newUser)
                simulatedUser = newUser
                Result.success(newUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "loginOrRegister network error", e)
            val fallbackUser = User(
                id = simulatedUser?.id ?: UUID.randomUUID().toString(),
                phone = phone,
                userType = userType,
                fullName = simulatedUser?.fullName ?: "",
                preferredLanguage = "ar",
                rating = 5.0,
                totalRides = 0,
                deviceId = deviceId
            )
            simulatedUser = fallbackUser
            Result.success(fallbackUser)
        }
    }

    suspend fun updateProfile(userId: String, fullName: String, photoUrl: String?): Result<User> = withContext(Dispatchers.IO) {
        try {
            val user = simulatedUser ?: supabase.postgrest.from("users").select {
                filter { eq("id", userId) }
            }.decodeSingleOrNull<User>() ?: User(id = userId, phone = "+213555123456", userType = "passenger")

            val updated = user.copy(fullName = fullName, profilePhotoUrl = photoUrl)
            try {
                supabase.postgrest.from("users").update(mapOf(
                    "full_name" to fullName,
                    "profile_photo_url" to (photoUrl ?: "")
                )) {
                    filter { eq("id", userId) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "SQL update failed", e)
            }
            simulatedUser = updated
            Result.success(updated.copy(profilePhotoUrl = photoUrl))
        } catch (e: Exception) {
            Log.e(TAG, "Profile update error", e)
            val updated = (simulatedUser ?: User(userId, "+213555123456", fullName, photoUrl, "passenger")).copy(
                fullName = fullName,
                profilePhotoUrl = photoUrl
            )
            simulatedUser = updated
            Result.success(updated)
        }
    }

    suspend fun saveDriverProfile(profile: DriverProfile): Result<DriverProfile> = withContext(Dispatchers.IO) {
        try {
            val updatedProfile = profile.copy(verificationStatus = profile.verificationStatus ?: "pending")
            try {
                supabase.postgrest.from("driver_profiles").insert(updatedProfile)
            } catch (e: Exception) {
                supabase.postgrest.from("driver_profiles").update(mapOf(
                    "car_brand" to updatedProfile.carBrand,
                    "car_model" to updatedProfile.carModel,
                    "car_year" to updatedProfile.carYear,
                    "car_color" to updatedProfile.carColor,
                    "license_plate" to updatedProfile.licensePlate,
                    "car_photo_url" to (updatedProfile.carPhotoUrl ?: ""),
                    "license_photo_url" to (updatedProfile.licensePhotoUrl ?: ""),
                    "verification_status" to (updatedProfile.verificationStatus ?: "pending"),
                    "rejection_reason" to null
                )) {
                    filter { eq("user_id", updatedProfile.userId) }
                }
            }
            try {
                dao.insertDriverProfile(updatedProfile)
            } catch (_: Exception) {}
            simulatedDriverProfile = updatedProfile
            Result.success(updatedProfile)
        } catch (e: Exception) {
            Log.e(TAG, "saveDriverProfile error", e)
            simulatedDriverProfile = profile
            Result.success(profile)
        }
    }

    fun getDriverProfileFlow(userId: String): Flow<DriverProfile?> {
        repositoryScope.launch {
            try {
                val response = supabase.postgrest.from("driver_profiles").select {
                    filter { eq("user_id", userId) }
                }.decodeSingleOrNull<DriverProfile>()
                if (response != null) {
                    dao.insertDriverProfile(response)
                }
            } catch (e: Exception) {
                Log.e(TAG, "getDriverProfileFlow sync error", e)
            }
        }
        return dao.getDriverProfile(userId)
    }

    suspend fun getDriverProfile(userId: String): Result<DriverProfile?> = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("driver_profiles").select {
                filter { eq("user_id", userId) }
            }.decodeSingleOrNull<DriverProfile>()
            if (response != null) dao.insertDriverProfile(response)
            Result.success(response ?: simulatedDriverProfile)
        } catch (e: Exception) {
            Log.e(TAG, "getDriverProfile error", e)
            Result.success(simulatedDriverProfile)
        }
    }

    suspend fun setDriverOnline(userId: String, isOnline: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("driver_profiles").update(mapOf("is_online" to isOnline)) {
                filter { eq("user_id", userId) }
            }
            simulatedDriverProfile = simulatedDriverProfile?.copy(isOnline = isOnline)
            Result.success(isOnline)
        } catch (e: Exception) {
            Log.e(TAG, "setDriverOnline error", e)
            simulatedDriverProfile = simulatedDriverProfile?.copy(isOnline = isOnline)
            Result.success(isOnline)
        }
    }

    suspend fun createRideRequest(request: RideRequest): Result<RideRequest> = withContext(Dispatchers.IO) {
        try {
            val newRequest = request.copy(id = UUID.randomUUID().toString())
            try {
                supabase.postgrest.from("ride_requests").insert(newRequest)
            } catch (e: Exception) {
                Log.e(TAG, "SQL full insert ride request failed, trying essential fields only", e)
                try {
                    val fallbackMap = mapOf(
                        "id" to (newRequest.id ?: UUID.randomUUID().toString()),
                        "passenger_id" to newRequest.passengerId,
                        "pickup_lat" to newRequest.pickupLat,
                        "pickup_lng" to newRequest.pickupLng,
                        "pickup_address" to newRequest.pickupAddress,
                        "destination_lat" to newRequest.destinationLat,
                        "destination_lng" to newRequest.destinationLng,
                        "destination_address" to newRequest.destinationAddress,
                        "passenger_proposed_price" to newRequest.passengerProposedPrice,
                        "status" to newRequest.status
                    )
                    supabase.postgrest.from("ride_requests").insert(fallbackMap)
                } catch (ex: Exception) {
                    Log.e(TAG, "SQL fallback insert ride request failed too", ex)
                }
            }
            simulatedRideRequests.add(newRequest)
            Result.success(newRequest)
        } catch (e: Exception) {
            Log.e(TAG, "createRideRequest error", e)
            val newRequest = request.copy(id = UUID.randomUUID().toString())
            simulatedRideRequests.add(newRequest)
            Result.success(newRequest)
        }
    }

    suspend fun createDriverOffer(offer: DriverOffer): Result<DriverOffer> = withContext(Dispatchers.IO) {
        try {
            val newOffer = offer.copy(id = UUID.randomUUID().toString())
            try {
                supabase.postgrest.from("driver_offers").insert(newOffer)
            } catch (e: Exception) {
                Log.e(TAG, "SQL full insert driver offer failed", e)
                try {
                    val fallbackMap = mapOf(
                        "id" to (newOffer.id ?: UUID.randomUUID().toString()),
                        "ride_request_id" to newOffer.rideRequestId,
                        "driver_id" to newOffer.driverId,
                        "offered_price" to newOffer.offeredPrice,
                        "status" to newOffer.status
                    )
                    supabase.postgrest.from("driver_offers").insert(fallbackMap)
                } catch (ex: Exception) {
                    Log.e(TAG, "SQL fallback insert driver offer failed too", ex)
                }
            }
            simulatedOffers.add(newOffer)
            _offersStream.emit(newOffer)
            Result.success(newOffer)
        } catch (e: Exception) {
            Log.e(TAG, "createDriverOffer error", e)
            val newOffer = offer.copy(id = UUID.randomUUID().toString())
            simulatedOffers.add(newOffer)
            _offersStream.emit(newOffer)
            Result.success(newOffer)
        }
    }

    suspend fun getAvailableRideRequests(
        driverLat: Double? = null,
        driverLng: Double? = null,
        radiusKm: Double = 2.0
    ): Result<List<RideRequest>> = withContext(Dispatchers.IO) {
        if (driverLat == null || driverLng == null) {
            Log.w(TAG, "Driver location unavailable, skipping fetch")
            return@withContext Result.success(emptyList())
        }
        try {
            val allRequests = try {
                supabase.postgrest.from("ride_requests").select {
                    filter { eq("status", "searching") }
                }.decodeList<RideRequest>()
            } catch (e: Exception) {
                Log.e(TAG, "decodeList failed, trying map fallback", e)
                val rawList = supabase.postgrest.from("ride_requests").select {
                    filter { eq("status", "searching") }
                }.decodeList<Map<String, kotlinx.serialization.json.JsonElement>>()
                rawList.map { map ->
                    RideRequest(
                        id = map["id"]?.toString()?.replace("\"", "") ?: "",
                        passengerId = map["passenger_id"]?.toString()?.replace("\"", "") ?: "",
                        pickupLat = map["pickup_lat"]?.toString()?.toDoubleOrNull() ?: 36.75,
                        pickupLng = map["pickup_lng"]?.toString()?.toDoubleOrNull() ?: 3.05,
                        pickupAddress = map["pickup_address"]?.toString()?.replace("\"", "") ?: "",
                        destinationLat = map["destination_lat"]?.toString()?.toDoubleOrNull() ?: 36.75,
                        destinationLng = map["destination_lng"]?.toString()?.toDoubleOrNull() ?: 3.05,
                        destinationAddress = map["destination_address"]?.toString()?.replace("\"", "") ?: "",
                        passengerProposedPrice = map["passenger_proposed_price"]?.toString()?.toIntOrNull() ?: 0,
                        status = map["status"]?.toString()?.replace("\"", "") ?: "searching",
                        distanceKm = map["distance_km"]?.toString()?.toDoubleOrNull()
                    )
                }
            }
            val nearby = allRequests.filter { request ->
                val dist = LocationUtils.calculateDistanceKm(
                    driverLat, driverLng,
                    request.pickupLat, request.pickupLng
                )
                dist <= radiusKm
            }
            Result.success(nearby)
        } catch (e: Exception) {
            Log.e(TAG, "getAvailableRideRequests error", e)
            val filtered = simulatedRideRequests
                .filter { it.status == "searching" }
                .filter { request ->
                    LocationUtils.calculateDistanceKm(
                        driverLat, driverLng,
                        request.pickupLat, request.pickupLng
                    ) <= radiusKm
                }
            Result.success(filtered)
        }
    }

    fun observeDriverOffers(rideId: String): Flow<List<DriverOffer>> = flow {
        while (true) {
            try {
                val dbOffers = supabase.postgrest.from("driver_offers").select {
                    filter {
                        eq("ride_request_id", rideId)
                        eq("status", "pending")
                    }
                }.decodeList<DriverOffer>()
                emit(dbOffers)
            } catch (e: Exception) {
                val sim = simulatedOffers.filter { it.rideRequestId == rideId && it.status == "pending" }
                emit(sim)
            }
            delay(2000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun acceptDriverOffer(rideId: String, offer: DriverOffer): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            try {
                supabase.postgrest.from("ride_requests").update(mapOf(
                    "status" to "accepted",
                    "accepted_driver_id" to offer.driverId,
                    "final_price" to offer.offeredPrice
                )) {
                    filter { eq("id", rideId) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "SQL full update ride_requests failed", e)
                try {
                    supabase.postgrest.from("ride_requests").update(mapOf(
                        "status" to "accepted",
                        "accepted_driver_id" to offer.driverId
                    )) {
                        filter { eq("id", rideId) }
                    }
                } catch (e2: Exception) {
                    Log.e(TAG, "SQL fallback 1 failed", e2)
                    try {
                        supabase.postgrest.from("ride_requests").update(mapOf("status" to "accepted")) {
                            filter { eq("id", rideId) }
                        }
                    } catch (e3: Exception) {
                        Log.e(TAG, "All SQL updates on ride_requests failed", e3)
                    }
                }
            }
            try {
                supabase.postgrest.from("driver_offers").update(mapOf("status" to "accepted")) {
                    filter { eq("id", offer.id ?: "") }
                }
            } catch (e: Exception) {
                Log.e(TAG, "SQL update driver_offers accepted failed", e)
            }
            try {
                supabase.postgrest.from("driver_offers").update(mapOf("status" to "expired")) {
                    filter {
                        eq("ride_request_id", rideId)
                        neq("id", offer.id ?: "")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "SQL expire other driver_offers failed", e)
            }
            updateLocalRides(rideId, "accepted", offer.driverId, offer.offeredPrice)
            simulatedOffers.forEachIndexed { index, o ->
                if (o.id == offer.id) simulatedOffers[index] = o.copy(status = "accepted")
                else if (o.rideRequestId == rideId) simulatedOffers[index] = o.copy(status = "expired")
            }
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "acceptDriverOffer error: ${e.message}", e)
            updateLocalRides(rideId, "accepted", offer.driverId, offer.offeredPrice)
            simulatedOffers.forEachIndexed { index, o ->
                if (o.id == offer.id) simulatedOffers[index] = o.copy(status = "accepted")
                else if (o.rideRequestId == rideId) simulatedOffers[index] = o.copy(status = "expired")
            }
            Result.success(true)
        }
    }

    private fun updateLocalRides(rideId: String, status: String, driverId: String?, price: Int?) {
        simulatedRideRequests.forEachIndexed { index, request ->
            if (request.id == rideId) {
                simulatedRideRequests[index] = request.copy(
                    status = status,
                    acceptedDriverId = driverId ?: request.acceptedDriverId,
                    finalPrice = price ?: request.finalPrice
                )
            }
        }
    }

    suspend fun rejectDriverOffer(offerId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("driver_offers").update(mapOf("status" to "rejected")) {
                filter { eq("id", offerId) }
            }
            simulatedOffers.forEachIndexed { index, o ->
                if (o.id == offerId) simulatedOffers[index] = o.copy(status = "rejected")
            }
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "rejectDriverOffer error", e)
            simulatedOffers.forEachIndexed { index, o ->
                if (o.id == offerId) simulatedOffers[index] = o.copy(status = "rejected")
            }
            Result.success(true)
        }
    }

    suspend fun isOfferRejected(offerId: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = supabase.postgrest.from("driver_offers").select {
                filter { eq("id", offerId) }
            }.decodeList<DriverOffer>()
            response.firstOrNull()?.status == "rejected"
        } catch (e: Exception) {
            simulatedOffers.firstOrNull { it.id == offerId }?.status == "rejected"
        }
    }

    suspend fun updateRideStatus(rideId: String, status: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("ride_requests").update(mapOf("status" to status)) {
                filter { eq("id", rideId) }
            }
            updateLocalRides(rideId, status, null, null)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateRideStatus error", e)
            updateLocalRides(rideId, status, null, null)
            Result.success(true)
        }
    }

    fun observeRideRequest(rideId: String): Flow<RideRequest?> = flow {
        while (true) {
            val local = simulatedRideRequests.firstOrNull { it.id == rideId }
            try {
                val dbRequest = supabase.postgrest.from("ride_requests").select {
                    filter { eq("id", rideId) }
                }.decodeSingleOrNull<RideRequest>()
                if (dbRequest != null) updateLocalRideRequestInSimulated(dbRequest)
                emit(dbRequest ?: local)
            } catch (e: Exception) {
                emit(local)
            }
            delay(2000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getOnlineDrivers(): Result<List<DriverProfile>> = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("driver_profiles").select {
                filter { eq("is_online", true) }
            }.decodeList<DriverProfile>()
            Result.success(response)
        } catch (e: Exception) {
            Log.e(TAG, "getOnlineDrivers error", e)
            val list = mutableListOf<DriverProfile>()
            simulatedDriverProfile?.let { if (it.isOnline) list.add(it) }
            Result.success(list)
        }
    }

    fun getUserFlow(userId: String): Flow<User?> {
        repositoryScope.launch {
            try {
                val response = supabase.postgrest.from("users").select {
                    filter { eq("id", userId) }
                }.decodeSingleOrNull<User>()
                if (response != null) {
                    dao.insertUser(response)
                }
            } catch (e: Exception) {
                Log.e(TAG, "getUserFlow sync error", e)
            }
        }
        return dao.getUser(userId)
    }

    suspend fun getUserById(userId: String): Result<User?> = withContext(Dispatchers.IO) {
        // Return from cache first for speed if available
        val cached = dao.getUserSync(userId)
        if (cached != null) return@withContext Result.success(cached)

        try {
            val response = supabase.postgrest.from("users").select {
                filter { eq("id", userId) }
            }.decodeSingleOrNull<User>()
            if (response != null) dao.insertUser(response)
            Result.success(response ?: (if (simulatedUser?.id == userId) simulatedUser else null))
        } catch (e: Exception) {
            Log.e(TAG, "getUserById error", e)
            Result.success(if (simulatedUser?.id == userId) simulatedUser else null)
        }
    }

    suspend fun updateDriverLocationInDb(userId: String, lat: Double, lng: Double): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("driver_profiles").update(mapOf(
                "current_lat" to lat,
                "current_lng" to lng
            )) {
                filter { eq("user_id", userId) }
            }
            simulatedDriverProfile = simulatedDriverProfile?.copy(currentLat = lat, currentLng = lng)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateDriverLocationInDb error", e)
            simulatedDriverProfile = simulatedDriverProfile?.copy(currentLat = lat, currentLng = lng)
            Result.success(true)
        }
    }

    suspend fun getOffersForRide(rideId: String): List<DriverOffer> = withContext(Dispatchers.IO) {
        return@withContext try {
            val dbOffers = supabase.postgrest.from("driver_offers").select {
                filter {
                    eq("ride_request_id", rideId)
                    eq("status", "pending")
                }
            }.decodeList<DriverOffer>()
            (dbOffers + simulatedOffers.filter { it.rideRequestId == rideId && it.status == "pending" }).distinctBy { it.id }
        } catch (e: Exception) {
            simulatedOffers.filter { it.rideRequestId == rideId && it.status == "pending" }
        }
    }

    private fun updateLocalRideRequestInSimulated(request: RideRequest) {
        val index = simulatedRideRequests.indexOfFirst { it.id == request.id }
        if (index != -1) simulatedRideRequests[index] = request
        else simulatedRideRequests.add(request)
    }

    private fun updateLocalOfferInSimulated(offer: DriverOffer) {
        val index = simulatedOffers.indexOfFirst { o -> o.id == offer.id }
        if (index != -1) simulatedOffers[index] = offer
        else simulatedOffers.add(offer)
    }

    suspend fun getRideRequestById(rideId: String): RideRequest? = withContext(Dispatchers.IO) {
        val local = simulatedRideRequests.firstOrNull { it.id == rideId }
        return@withContext try {
            val dbRequest = supabase.postgrest.from("ride_requests").select {
                filter { eq("id", rideId) }
            }.decodeSingleOrNull<RideRequest>()
            if (dbRequest != null) updateLocalRideRequestInSimulated(dbRequest)
            dbRequest ?: local
        } catch (e: Exception) {
            local
        }
    }

    suspend fun getActiveRideRequestForPassenger(passengerId: String): RideRequest? = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("ride_requests").select {
                filter { eq("passenger_id", passengerId) }
            }.decodeList<RideRequest>()
            val active = response.firstOrNull {
                it.status in listOf("searching", "accepted", "driver_arrived", "in_progress")
            }
            if (active != null) dao.insertRide(active)
            active
        } catch (e: Exception) {
            Log.e(TAG, "getActiveRideRequestForPassenger error: ${e.message}", e)
            simulatedRideRequests.firstOrNull {
                it.passengerId == passengerId &&
                        it.status in listOf("searching", "accepted", "driver_arrived", "in_progress")
            }
        }
    }

    suspend fun getAcceptedOfferForRide(rideId: String): DriverOffer? = withContext(Dispatchers.IO) {
        val local = simulatedOffers.firstOrNull { it.rideRequestId == rideId && it.status == "accepted" }
        return@withContext try {
            val response = supabase.postgrest.from("driver_offers").select {
                filter {
                    eq("ride_request_id", rideId)
                    eq("status", "accepted")
                }
            }.decodeList<DriverOffer>()
            val active = response.firstOrNull()
            if (active != null) updateLocalOfferInSimulated(active)
            active ?: local
        } catch (e: Exception) {
            Log.e(TAG, "getAcceptedOfferForRide error: ${e.message}", e)
            local
        }
    }

    suspend fun getActiveRideRequestForDriver(driverId: String): RideRequest? = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("ride_requests").select {
                filter { eq("accepted_driver_id", driverId) }
            }.decodeList<RideRequest>()
            val active = response.firstOrNull {
                it.status in listOf("accepted", "driver_arrived", "in_progress")
            }
            if (active != null) dao.insertRide(active)
            active
        } catch (e: Exception) {
            Log.e(TAG, "getActiveRideRequestForDriver error: ${e.message}", e)
            simulatedRideRequests.firstOrNull {
                it.acceptedDriverId == driverId &&
                        it.status in listOf("accepted", "driver_arrived", "in_progress")
            }
        }
    }

    suspend fun getPendingOfferForDriver(driverId: String): DriverOffer? = withContext(Dispatchers.IO) {
        val local = simulatedOffers.firstOrNull { it.driverId == driverId && it.status == "pending" }
        return@withContext try {
            val response = supabase.postgrest.from("driver_offers").select {
                filter {
                    eq("driver_id", driverId)
                    eq("status", "pending")
                }
            }.decodeList<DriverOffer>()
            val active = response.firstOrNull()
            if (active != null) {
                updateLocalOfferInSimulated(active)
                val ride = getRideRequestById(active.rideRequestId)
                if (ride != null) updateLocalRideRequestInSimulated(ride)
            }
            active ?: local
        } catch (e: Exception) {
            Log.e(TAG, "getPendingOfferForDriver error: ${e.message}", e)
            local
        }
    }

    fun getRideHistoryFlow(userId: String): Flow<List<RideRequest>> {
        // Trigger background sync
        repositoryScope.launch {
            syncRideHistory(userId)
        }
        return dao.getRideHistory(userId)
    }

    private suspend fun syncRideHistory(userId: String) = withContext(Dispatchers.IO) {
        try {
            val pRides = supabase.postgrest.from("ride_requests").select {
                filter { eq("passenger_id", userId) }
            }.decodeList<RideRequest>()
            val dRides = supabase.postgrest.from("ride_requests").select {
                filter { eq("accepted_driver_id", userId) }
            }.decodeList<RideRequest>()
            val combined = (pRides + dRides).distinctBy { it.id }
            dao.insertRides(combined)
        } catch (e: Exception) {
            Log.e(TAG, "syncRideHistory failed", e)
        }
    }

    // ── جديد: جلب العمولة المستحقة ───────────────────────────────────────────
    suspend fun getDriverCommission(userId: String): Result<Int> = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = supabase.postgrest.from("users").select(
                columns = Columns.list("commission_due")
            ) {
                filter { eq("id", userId) }
            }.decodeSingleOrNull<Map<String, Int>>()
            Result.success(response?.get("commission_due") ?: 0)
        } catch (e: Exception) {
            Log.e(TAG, "getDriverCommission error", e)
            Result.success(simulatedUser?.commissionDue ?: 0)
        }
    }

    // ── جديد: رفع إيصال دفع العمولة عبر B2 ──────────────────────────────────
    // ── جديد: رفع إيصال دفع العمولة عبر B2 ──────────────────────────────────
    suspend fun uploadCommissionReceipt(
        driverId: String,
        receiptUrl: String,
        commissionAmount: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            supabase.postgrest.from("commission_payments").insert(
                CommissionPayment(
                    driverId = driverId,
                    amount = commissionAmount,
                    receiptUrl = receiptUrl,
                    status = "pending"
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "uploadCommissionReceipt error", e)
            Result.failure(e)
        }
    }

    // ── جديد: جلب سجل كل طلبات دفع العمولة لسائق معيّن (الأحدث أولاً) ────────
    suspend fun getCommissionPayments(driverId: String): Result<List<CommissionPayment>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = supabase.postgrest.from("commission_payments").select {
                filter { eq("driver_id", driverId) }
                order(column = "created_at", order = Order.DESCENDING)
            }.decodeList<CommissionPayment>()
            Result.success(response)
        } catch (e: Exception) {
            Log.e(TAG, "getCommissionPayments error", e)
            Result.failure(e)
        }
    }

    suspend fun updatePin(userId: String, pin: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("users").update(mapOf("pin_code" to pin)) {
                filter { eq("id", userId) }
            }
            simulatedUser = simulatedUser?.copy(pinCode = pin)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updatePin error", e)
            simulatedUser = simulatedUser?.copy(pinCode = pin)
            Result.success(true)
        }
    }

    suspend fun updateBiometric(userId: String, enabled: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("users").update(mapOf("is_biometric_enabled" to enabled)) {
                filter { eq("id", userId) }
            }
            simulatedUser = simulatedUser?.copy(isBiometricEnabled = enabled)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateBiometric error", e)
            simulatedUser = simulatedUser?.copy(isBiometricEnabled = enabled)
            Result.success(true)
        }
    }

    suspend fun updateGoogleLink(userId: String, email: String, avatarUrl: String?): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("users").update(
                mapOf(
                    "google_email" to email,
                    "google_avatar_url" to (avatarUrl ?: ""),
                    "is_google_linked" to true.toString() // Convert boolean to string for serialization safety in some versions
                )
            ) {
                filter { eq("id", userId) }
            }
            simulatedUser = simulatedUser?.copy(
                googleEmail = email,
                googleAvatarUrl = avatarUrl,
                isGoogleLinked = true
            )
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateGoogleLink error", e)
            Result.failure(e)
        }
    }

    suspend fun loginWithGoogle(email: String, userType: String, deviceId: String? = null): Result<User> = withContext(Dispatchers.IO) {
        try {
            // Check if device is banned
            if (deviceId != null && deviceId.isNotBlank()) {
                val banExists = try {
                    supabase.postgrest.from("banned_devices").select {
                        filter { eq("device_id", deviceId) }
                    }.decodeSingleOrNull<Map<String, String>>()
                } catch (e: Exception) { null }
                
                if (banExists != null) return@withContext Result.failure(Exception("BANNED_DEVICE"))
            }

            // Find user by Google email
            val response = supabase.postgrest.from("users").select {
                filter { eq("google_email", email) }
            }.decodeSingleOrNull<User>()

            if (response != null) {
                if (response.isActive == false) return@withContext Result.failure(Exception("BANNED_USER"))
                
                // Update device ID if changed
                if (deviceId != null && deviceId.isNotBlank() && response.deviceId != deviceId) {
                    supabase.postgrest.from("users").update(mapOf("device_id" to deviceId)) {
                        filter { eq("id", response.id) }
                    }
                }
                Result.success(response.copy(deviceId = deviceId ?: response.deviceId))
            } else {
                // New user registration via Google
                val newUser = User(
                    id = UUID.randomUUID().toString(),
                    phone = "", // Phone can be empty if logging in with Google
                    userType = userType,
                    fullName = "",
                    googleEmail = email,
                    isGoogleLinked = true,
                    preferredLanguage = "ar",
                    rating = 5.0,
                    totalRides = 0,
                    deviceId = deviceId
                )
                supabase.postgrest.from("users").insert(newUser)
                simulatedUser = newUser
                Result.success(newUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "loginWithGoogle error", e)
            Result.failure(e)
        }
    }

    suspend fun loginWithFirebaseToken(idToken: String): Result<User> = withContext(Dispatchers.IO) {
        try {
            // 1. Sign in to Supabase using Firebase ID Token
            supabase.auth.signInWith(IDToken) {
                this.idToken = idToken
            }

            // 2. Get current Supabase User
            val supaUser = supabase.auth.currentUserOrNull() ?: return@withContext Result.failure(Exception("Supabase session failed"))
            val phone = supaUser.phone ?: ""
            
            // 3. Get or Create user in our custom 'users' table
            val deviceId = "simulated_device_id" // Ideally passed from VM
            
            val response = supabase.postgrest.from("users").select {
                filter { eq("id", supaUser.id) }
            }.decodeSingleOrNull<User>()

            if (response != null) {
                if (response.isActive == false) return@withContext Result.failure(Exception("BANNED_USER"))
                dao.insertUser(response)
                Result.success(response)
            } else {
                val newUser = User(
                    id = supaUser.id,
                    phone = phone,
                    userType = "passenger", // Default, can be updated later
                    fullName = "",
                    preferredLanguage = "ar",
                    rating = 5.0,
                    totalRides = 0,
                    deviceId = deviceId
                )
                supabase.postgrest.from("users").insert(newUser)
                dao.insertUser(newUser)
                Result.success(newUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "loginWithFirebaseToken failed", e)
            Result.failure(e)
        }
    }

    suspend fun getLatestUpdate(): Result<AppUpdate?> = withContext(Dispatchers.IO) {
        try {
            val update = supabase.postgrest.from("app_updates").select {
                order("version_code", order = Order.DESCENDING)
                limit(1)
            }.decodeSingleOrNull<AppUpdate>()
            Result.success(update)
        } catch (e: Exception) {
            Log.e(TAG, "getLatestUpdate failed", e)
            Result.failure(e)
        }
    }
}
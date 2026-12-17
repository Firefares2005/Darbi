package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.core.config.SupabaseConfig
import com.example.core.utils.LocationUtils
import com.example.data.local.TarikiDatabase
import com.example.data.models.*
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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

    private val _deliveryOffersStream = MutableSharedFlow<DeliveryOffer>()
    val deliveryOffersStream: Flow<DeliveryOffer> = _deliveryOffersStream

    // Simulated fallback stores in case of offline / network issue
    private var simulatedCustomer: Customer? = null
    private var simulatedDriver: Driver? = null
    private val simulatedDeliveries = mutableListOf<Delivery>()
    private val simulatedOffers = mutableListOf<DeliveryOffer>()
    private val simulatedPackages = mutableMapOf<String, DeliveryPackage>()
    private val completeDeliveryMutex = Mutex()
    private val completedDeliveryIds = mutableSetOf<String>()

    // Helper conversion between Customer/Driver and legacy User object
    fun customerToUser(c: Customer): User {
        return User(
            id = c.id,
            phone = c.phone,
            fullName = c.fullName,
            profilePhotoUrl = c.photoUrl,
            userType = "passenger",
            rating = c.rating ?: 5.0,
            totalRides = c.totalDeliveries ?: 0,
            isActive = c.isActive ?: true,
            isVerified = true,
            preferredLanguage = c.language ?: "ar",
            createdAt = c.createdAt,
            deviceId = c.deviceId,
            googleEmail = c.googleEmail,
            googleAvatarUrl = c.googleAvatarUrl,
            isGoogleLinked = c.isGoogleLinked ?: false,
            isBiometricEnabled = c.isBiometricEnabled ?: false
        )
    }

    fun driverToUser(d: Driver): User {
        return User(
            id = d.id,
            phone = d.phone,
            fullName = d.fullName,
            profilePhotoUrl = d.photoUrl,
            userType = "driver",
            rating = d.rating ?: 5.0,
            totalRides = d.totalDeliveries ?: 0,
            isActive = d.isActive ?: true,
            isVerified = d.verificationStatus == "approved",
            preferredLanguage = d.language ?: "ar",
            createdAt = d.createdAt,
            deviceId = d.deviceId,
            totalEarnings = d.totalEarnings ?: 0,
            commissionDue = d.commissionDue ?: 0,
            googleEmail = d.googleEmail,
            googleAvatarUrl = d.googleAvatarUrl,
            isGoogleLinked = d.isGoogleLinked ?: false,
            isBiometricEnabled = d.isBiometricEnabled ?: false
        )
    }

    fun driverToDriverProfile(d: Driver): DriverProfile {
        return DriverProfile(
            id = d.id,
            userId = d.id,
            carBrand = d.vehicleBrand ?: "",
            carModel = d.vehicleModel ?: "",
            carYear = d.vehicleYear ?: 2020,
            carColor = d.vehicleColor ?: "",
            licensePlate = d.licensePlate ?: "",
            carPhotoUrl = d.vehiclePhotoUrl,
            licensePhotoUrl = d.licensePhotoUrl,
            isOnline = d.isOnline ?: false,
            currentLat = d.lat,
            currentLng = d.lng,
            lastLocationUpdate = d.lastLocationAt,
            verificationStatus = d.verificationStatus ?: "pending",
            rejectionReason = d.rejectionReason
        )
    }

    // ── AUTH & USER MANAGEMENT ──────────────────────────────────────────────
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
            }

            if (userType == "driver") {
                val response = supabase.postgrest.from("drivers").select {
                    filter { eq("phone", phone) }
                }.decodeSingleOrNull<Driver>()

                if (response != null) {
                    if (response.isActive == false) {
                        return@withContext Result.failure(Exception("BANNED_USER"))
                    }
                    if (deviceId != null && deviceId.isNotBlank() && response.deviceId != deviceId) {
                        try {
                            supabase.postgrest.from("drivers").update(mapOf("device_id" to deviceId)) {
                                filter { eq("id", response.id) }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Update driver device_id failed", e)
                        }
                    }
                    val finalDriver = response.copy(deviceId = deviceId ?: response.deviceId)
                    dao.insertDriver(finalDriver)
                    simulatedDriver = finalDriver
                    Result.success(driverToUser(finalDriver))
                } else {
                    val newDriver = Driver(
                        id = UUID.randomUUID().toString(),
                        phone = phone,
                        fullName = "",
                        language = "ar",
                        rating = 5.0,
                        totalDeliveries = 0,
                        deviceId = deviceId,
                        verificationStatus = "pending"
                    )
                    try {
                        supabase.postgrest.from("drivers").insert(newDriver)
                    } catch (e: Exception) {
                        Log.e(TAG, "SQL insert driver failed", e)
                    }
                    dao.insertDriver(newDriver)
                    simulatedDriver = newDriver
                    Result.success(driverToUser(newDriver))
                }
            } else {
                val response = supabase.postgrest.from("customers").select {
                    filter { eq("phone", phone) }
                }.decodeSingleOrNull<Customer>()

                if (response != null) {
                    if (response.isActive == false) {
                        return@withContext Result.failure(Exception("BANNED_USER"))
                    }
                    if (deviceId != null && deviceId.isNotBlank() && response.deviceId != deviceId) {
                        try {
                            supabase.postgrest.from("customers").update(mapOf("device_id" to deviceId)) {
                                filter { eq("id", response.id) }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Update customer device_id failed", e)
                        }
                    }
                    val finalCust = response.copy(deviceId = deviceId ?: response.deviceId)
                    dao.insertCustomer(finalCust)
                    simulatedCustomer = finalCust
                    Result.success(customerToUser(finalCust))
                } else {
                    val newCustomer = Customer(
                        id = UUID.randomUUID().toString(),
                        phone = phone,
                        fullName = "",
                        language = "ar",
                        rating = 5.0,
                        totalDeliveries = 0,
                        deviceId = deviceId
                    )
                    try {
                        supabase.postgrest.from("customers").insert(newCustomer)
                    } catch (e: Exception) {
                        Log.e(TAG, "SQL insert customer failed", e)
                    }
                    dao.insertCustomer(newCustomer)
                    simulatedCustomer = newCustomer
                    Result.success(customerToUser(newCustomer))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "loginOrRegister network error", e)
            val fallbackUser = User(
                id = UUID.randomUUID().toString(),
                phone = phone,
                userType = userType,
                fullName = "",
                preferredLanguage = "ar",
                rating = 5.0,
                totalRides = 0,
                deviceId = deviceId
            )
            Result.success(fallbackUser)
        }
    }

    suspend fun loginWithGoogle(email: String, userType: String, deviceId: String? = null): Result<User> = withContext(Dispatchers.IO) {
        try {
            if (userType == "driver") {
                val response = supabase.postgrest.from("drivers").select {
                    filter { eq("google_email", email) }
                }.decodeSingleOrNull<Driver>()

                if (response != null) {
                    if (response.isActive == false) return@withContext Result.failure(Exception("BANNED_USER"))
                    Result.success(driverToUser(response))
                } else {
                    val newDriver = Driver(
                        id = UUID.randomUUID().toString(),
                        phone = "",
                        fullName = "",
                        googleEmail = email,
                        isGoogleLinked = true,
                        deviceId = deviceId
                    )
                    supabase.postgrest.from("drivers").insert(newDriver)
                    simulatedDriver = newDriver
                    Result.success(driverToUser(newDriver))
                }
            } else {
                val response = supabase.postgrest.from("customers").select {
                    filter { eq("google_email", email) }
                }.decodeSingleOrNull<Customer>()

                if (response != null) {
                    if (response.isActive == false) return@withContext Result.failure(Exception("BANNED_USER"))
                    Result.success(customerToUser(response))
                } else {
                    val newCustomer = Customer(
                        id = UUID.randomUUID().toString(),
                        phone = "",
                        fullName = "",
                        googleEmail = email,
                        isGoogleLinked = true,
                        deviceId = deviceId
                    )
                    supabase.postgrest.from("customers").insert(newCustomer)
                    simulatedCustomer = newCustomer
                    Result.success(customerToUser(newCustomer))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "loginWithGoogle error", e)
            val fallbackUser = User(
                id = UUID.randomUUID().toString(),
                phone = "",
                userType = userType,
                fullName = "",
                googleEmail = email,
                isGoogleLinked = true
            )
            Result.success(fallbackUser)
        }
    }

    suspend fun linkPhoneToUser(userId: String, phone: String): Result<User> = withContext(Dispatchers.IO) {
        try {
            var updatedUser: User? = null

            try {
                val d = supabase.postgrest.from("drivers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Driver>()
                if (d != null) {
                    supabase.postgrest.from("drivers").update(mapOf("phone" to phone)) {
                        filter { eq("id", userId) }
                    }
                    val updatedD = d.copy(phone = phone)
                    dao.insertDriver(updatedD)
                    simulatedDriver = updatedD
                    updatedUser = driverToUser(updatedD)
                }
            } catch (e: Exception) {
                Log.e(TAG, "linkPhoneToUser driver error", e)
            }

            if (updatedUser == null) {
                try {
                    val c = supabase.postgrest.from("customers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Customer>()
                    if (c != null) {
                        supabase.postgrest.from("customers").update(mapOf("phone" to phone)) {
                            filter { eq("id", userId) }
                        }
                        val updatedC = c.copy(phone = phone)
                        dao.insertCustomer(updatedC)
                        simulatedCustomer = updatedC
                        updatedUser = customerToUser(updatedC)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "linkPhoneToUser customer error", e)
                }
            }

            if (updatedUser != null) {
                Result.success(updatedUser)
            } else {
                val simD = simulatedDriver
                if (simD != null && simD.id == userId) {
                    val updatedD = simD.copy(phone = phone)
                    simulatedDriver = updatedD
                    updatedUser = driverToUser(updatedD)
                }
                val simC = simulatedCustomer
                if (updatedUser == null && simC != null && simC.id == userId) {
                    val updatedC = simC.copy(phone = phone)
                    simulatedCustomer = updatedC
                    updatedUser = customerToUser(updatedC)
                }

                val finalUser = updatedUser ?: User(id = userId, phone = phone)
                Result.success(finalUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "linkPhoneToUser error", e)
            Result.success(User(id = userId, phone = phone))
        }
    }

    suspend fun pollTelegramLogin(token: String, userType: String, deviceId: String? = null): Result<User?> = withContext(Dispatchers.IO) {
        try {
            if (!deviceId.isNullOrBlank()) {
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
            }

            val session = try {
                supabase.postgrest.from("telegram_logins").select {
                    filter { eq("token", token) }
                }.decodeSingleOrNull<TelegramSession>()
            } catch (e: Exception) {
                Log.e(TAG, "pollTelegramLogin query error", e)
                null
            }

            if (session != null && (session.status == "completed" || session.userId != null || session.telegramId != null)) {
                if (!session.userId.isNullOrBlank()) {
                    val existingUser = getUserById(session.userId).getOrNull()
                    if (existingUser != null) {
                        if (existingUser.isActive == false) {
                            return@withContext Result.failure(Exception("BANNED_USER"))
                        }
                        return@withContext Result.success(existingUser)
                    }
                }

                val userId = session.userId ?: UUID.randomUUID().toString()
                if (userType == "driver") {
                    val newDriver = Driver(
                        id = userId,
                        phone = "",
                        fullName = session.fullName ?: "",
                        photoUrl = session.photoUrl,
                        deviceId = deviceId
                    )
                    try {
                        supabase.postgrest.from("drivers").insert(newDriver)
                    } catch (_: Exception) {}
                    dao.insertDriver(newDriver)
                    simulatedDriver = newDriver
                    Result.success(driverToUser(newDriver))
                } else {
                    val newCustomer = Customer(
                        id = userId,
                        phone = "",
                        fullName = session.fullName ?: "",
                        photoUrl = session.photoUrl,
                        deviceId = deviceId
                    )
                    try {
                        supabase.postgrest.from("customers").insert(newCustomer)
                    } catch (_: Exception) {}
                    dao.insertCustomer(newCustomer)
                    simulatedCustomer = newCustomer
                    Result.success(customerToUser(newCustomer))
                }
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "pollTelegramLogin error", e)
            Result.success(null)
        }
    }

    suspend fun updateGoogleLink(userId: String, email: String, avatarUrl: String?): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            try {
                supabase.postgrest.from("drivers").update(
                    buildJsonObject {
                        put("google_email", email)
                        put("google_avatar_url", avatarUrl ?: "")
                        put("is_google_linked", true)
                    }
                ) { filter { eq("id", userId) } }
            } catch (_: Exception) {}

            try {
                supabase.postgrest.from("customers").update(
                    buildJsonObject {
                        put("google_email", email)
                        put("google_avatar_url", avatarUrl ?: "")
                        put("is_google_linked", true)
                    }
                ) { filter { eq("id", userId) } }
            } catch (_: Exception) {}

            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateGoogleLink error", e)
            Result.success(true)
        }
    }

    suspend fun updateProfile(userId: String, fullName: String, photoUrl: String?): Result<User> = withContext(Dispatchers.IO) {
        try {
            var updatedUser: User? = null
            try {
                val d = supabase.postgrest.from("drivers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Driver>()
                if (d != null) {
                    supabase.postgrest.from("drivers").update(mapOf(
                        "full_name" to fullName,
                        "photo_url" to (photoUrl ?: "")
                    )) { filter { eq("id", userId) } }
                    val updatedD = d.copy(fullName = fullName, photoUrl = photoUrl)
                    dao.insertDriver(updatedD)
                    simulatedDriver = updatedD
                    updatedUser = driverToUser(updatedD)
                }
            } catch (e: Exception) { Log.e(TAG, "Update driver profile error", e) }

            if (updatedUser == null) {
                try {
                    val c = supabase.postgrest.from("customers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Customer>()
                    if (c != null) {
                        supabase.postgrest.from("customers").update(mapOf(
                            "full_name" to fullName,
                            "photo_url" to (photoUrl ?: "")
                        )) { filter { eq("id", userId) } }
                        val updatedC = c.copy(fullName = fullName, photoUrl = photoUrl)
                        dao.insertCustomer(updatedC)
                        simulatedCustomer = updatedC
                        updatedUser = customerToUser(updatedC)
                    }
                } catch (e: Exception) { Log.e(TAG, "Update customer profile error", e) }
            }

            if (updatedUser != null) {
                Result.success(updatedUser)
            } else {
                val fallbackUser = User(userId, "+213555123456", fullName, photoUrl, "passenger")
                Result.success(fallbackUser)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Profile update error", e)
            Result.success(User(userId, "+213555123456", fullName, photoUrl, "passenger"))
        }
    }

    // ── DRIVER PROFILE & STATUS ──────────────────────────────────────────────
    suspend fun saveDriverProfile(profile: DriverProfile): Result<DriverProfile> = withContext(Dispatchers.IO) {
        try {
            val dMap = mapOf(
                "vehicle_brand" to profile.carBrand,
                "vehicle_model" to profile.carModel,
                "vehicle_year" to profile.carYear,
                "vehicle_color" to profile.carColor,
                "license_plate" to profile.licensePlate,
                "vehicle_photo_url" to (profile.carPhotoUrl ?: ""),
                "license_photo_url" to (profile.licensePhotoUrl ?: ""),
                "verification_status" to (profile.verificationStatus ?: "pending")
            )
            supabase.postgrest.from("drivers").update(dMap) {
                filter { eq("id", profile.userId) }
            }
            Result.success(profile)
        } catch (e: Exception) {
            Log.e(TAG, "saveDriverProfile error", e)
            Result.success(profile)
        }
    }

    fun getDriverProfileFlow(userId: String): Flow<DriverProfile?> = flow {
        while (true) {
            try {
                val d = supabase.postgrest.from("drivers").select {
                    filter { eq("id", userId) }
                }.decodeSingleOrNull<Driver>()
                if (d != null) {
                    emit(driverToDriverProfile(d))
                } else {
                    emit(simulatedDriver?.let { driverToDriverProfile(it) })
                }
            } catch (e: Exception) {
                emit(simulatedDriver?.let { driverToDriverProfile(it) })
            }
            delay(5000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getDriverProfile(userId: String): Result<DriverProfile?> = withContext(Dispatchers.IO) {
        try {
            val d = supabase.postgrest.from("drivers").select {
                filter { eq("id", userId) }
            }.decodeSingleOrNull<Driver>()
            if (d != null) dao.insertDriver(d)
            Result.success(d?.let { driverToDriverProfile(it) } ?: simulatedDriver?.let { driverToDriverProfile(it) })
        } catch (e: Exception) {
            Log.e(TAG, "getDriverProfile error", e)
            Result.success(simulatedDriver?.let { driverToDriverProfile(it) })
        }
    }

    suspend fun setDriverOnline(userId: String, isOnline: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("drivers").update(mapOf("is_online" to isOnline)) {
                filter { eq("id", userId) }
            }
            simulatedDriver = simulatedDriver?.copy(isOnline = isOnline)
            Result.success(isOnline)
        } catch (e: Exception) {
            Log.e(TAG, "setDriverOnline error", e)
            simulatedDriver = simulatedDriver?.copy(isOnline = isOnline)
            Result.success(isOnline)
        }
    }

    suspend fun updateDriverLocationInDb(userId: String, lat: Double, lng: Double): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("drivers").update(mapOf(
                "lat" to lat,
                "lng" to lng
            )) {
                filter { eq("id", userId) }
            }
            simulatedDriver = simulatedDriver?.copy(lat = lat, lng = lng)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateDriverLocationInDb error", e)
            simulatedDriver = simulatedDriver?.copy(lat = lat, lng = lng)
            Result.success(true)
        }
    }

    fun observeDriverLocation(driverId: String): Flow<Pair<Double, Double>?> = flow {
        while (true) {
            try {
                val d = supabase.postgrest.from("drivers").select {
                    filter { eq("id", driverId) }
                }.decodeSingleOrNull<Driver>()
                val lat = d?.lat ?: simulatedDriver?.takeIf { it.id == driverId }?.lat
                val lng = d?.lng ?: simulatedDriver?.takeIf { it.id == driverId }?.lng
                if (lat != null && lng != null) {
                    emit(lat to lng)
                }
            } catch (e: Exception) {
                val sim = simulatedDriver?.takeIf { it.id == driverId }
                if (sim?.lat != null && sim.lng != null) {
                    emit(sim.lat to sim.lng)
                }
            }
            delay(2000)
        }
    }.flowOn(Dispatchers.IO)

    // ── DELIVERIES & OFFERS (NEW SCHEMA) ──────────────────────────────────────
    suspend fun createDelivery(
        delivery: Delivery,
        pkg: DeliveryPackage? = null
    ): Result<Delivery> = withContext(Dispatchers.IO) {
        try {
            val newDelivery = delivery.copy(
                id = if (delivery.id.isBlank()) UUID.randomUUID().toString() else delivery.id
            )
            supabase.postgrest.from("deliveries").insert(newDelivery)

            if (pkg != null) {
                val newPkg = pkg.copy(deliveryId = newDelivery.id)
                try {
                    supabase.postgrest.from("delivery_packages").insert(newPkg)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed inserting delivery_packages", e)
                }
                simulatedPackages[newDelivery.id] = newPkg
            }

            dao.insertDelivery(newDelivery)
            simulatedDeliveries.add(newDelivery)
            Result.success(newDelivery)
        } catch (e: Exception) {
            Log.e(TAG, "createDelivery network error, saving fallback", e)
            val newDelivery = delivery.copy(
                id = if (delivery.id.isBlank()) UUID.randomUUID().toString() else delivery.id
            )
            if (pkg != null) {
                simulatedPackages[newDelivery.id] = pkg.copy(deliveryId = newDelivery.id)
            }
            simulatedDeliveries.add(newDelivery)
            Result.success(newDelivery)
        }
    }

    // Helper for legacy RideRequest calls
    suspend fun createRideRequest(request: RideRequest): Result<RideRequest> = withContext(Dispatchers.IO) {
        val delivery = Delivery(
            id = if (request.id.isBlank()) UUID.randomUUID().toString() else request.id,
            customerId = request.passengerId,
            direction = "send",
            pickupLat = request.pickupLat,
            pickupLng = request.pickupLng,
            pickupAddress = request.pickupAddress,
            dropoffLat = request.destinationLat,
            dropoffLng = request.destinationLng,
            dropoffAddress = request.destinationAddress,
            proposedPrice = request.passengerProposedPrice,
            distanceKm = request.distanceKm,
            status = request.status
        )
        createDelivery(delivery).map { d ->
            RideRequest(
                id = d.id,
                passengerId = d.customerId,
                pickupLat = d.pickupLat,
                pickupLng = d.pickupLng,
                pickupAddress = d.pickupAddress ?: "",
                destinationLat = d.dropoffLat,
                destinationLng = d.dropoffLng,
                destinationAddress = d.dropoffAddress ?: "",
                passengerProposedPrice = d.proposedPrice ?: 100,
                finalPrice = d.finalPrice,
                distanceKm = d.distanceKm,
                status = d.status
            )
        }
    }

    suspend fun createDeliveryOffer(offer: DeliveryOffer): Result<DeliveryOffer> = withContext(Dispatchers.IO) {
        val newOffer = offer.copy(id = if (offer.id.isBlank()) UUID.randomUUID().toString() else offer.id)
        try {
            supabase.postgrest.from("delivery_offers").insert(newOffer)
        } catch (e: Exception) {
            Log.e(TAG, "createDeliveryOffer DB error", e)
        }
        simulatedOffers.removeAll { it.deliveryId == newOffer.deliveryId && it.driverId == newOffer.driverId && it.status == "pending" }
        simulatedOffers.add(newOffer)
        _deliveryOffersStream.emit(newOffer)
        Result.success(newOffer)
    }

    // Helper for legacy DriverOffer calls
    suspend fun createDriverOffer(offer: DriverOffer): Result<DriverOffer> = withContext(Dispatchers.IO) {
        val delOffer = DeliveryOffer(
            id = if (offer.id.isBlank()) UUID.randomUUID().toString() else offer.id,
            deliveryId = offer.rideRequestId,
            driverId = offer.driverId,
            price = offer.offeredPrice,
            etaMinutes = offer.etaMinutes,
            driverLat = offer.driverLat,
            driverLng = offer.driverLng,
            status = offer.status
        )
        createDeliveryOffer(delOffer).map { o ->
            DriverOffer(
                id = o.id,
                rideRequestId = o.deliveryId,
                driverId = o.driverId,
                offeredPrice = o.price,
                status = o.status,
                driverLat = o.driverLat,
                driverLng = o.driverLng,
                etaMinutes = o.etaMinutes
            )
        }
    }

    suspend fun getAvailableDeliveries(
        driverLat: Double? = null,
        driverLng: Double? = null,
        radiusKm: Double = 5.0
    ): Result<List<Delivery>> = withContext(Dispatchers.IO) {
        try {
            val allDeliveries = supabase.postgrest.from("deliveries").select {
                filter { eq("status", "searching") }
            }.decodeList<Delivery>()

            if (driverLat != null && driverLng != null) {
                val nearby = allDeliveries.filter { d ->
                    LocationUtils.calculateDistanceKm(driverLat, driverLng, d.pickupLat, d.pickupLng) <= radiusKm
                }
                Result.success(nearby)
            } else {
                Result.success(allDeliveries)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getAvailableDeliveries error", e)
            val filtered = simulatedDeliveries.filter { it.status == "searching" }
            Result.success(filtered)
        }
    }

    // Helper for legacy getAvailableRideRequests
    suspend fun getAvailableRideRequests(
        driverLat: Double? = null,
        driverLng: Double? = null,
        radiusKm: Double = 5.0
    ): Result<List<RideRequest>> = withContext(Dispatchers.IO) {
        getAvailableDeliveries(driverLat, driverLng, radiusKm).map { deliveries ->
            deliveries.map { d ->
                RideRequest(
                    id = d.id,
                    passengerId = d.customerId,
                    pickupLat = d.pickupLat,
                    pickupLng = d.pickupLng,
                    pickupAddress = d.pickupAddress ?: "",
                    destinationLat = d.dropoffLat,
                    destinationLng = d.dropoffLng,
                    destinationAddress = d.dropoffAddress ?: "",
                    passengerProposedPrice = d.proposedPrice ?: 100,
                    finalPrice = d.finalPrice,
                    distanceKm = d.distanceKm,
                    status = d.status
                )
            }
        }
    }

    fun observeDriverOffers(deliveryId: String): Flow<List<DriverOffer>> = flow {
        while (true) {
            try {
                val dbOffers = supabase.postgrest.from("delivery_offers").select {
                    filter {
                        eq("delivery_id", deliveryId)
                        eq("status", "pending")
                    }
                }.decodeList<DeliveryOffer>()
                val legacyOffers = dbOffers.map { o ->
                    DriverOffer(
                        id = o.id,
                        rideRequestId = o.deliveryId,
                        driverId = o.driverId,
                        offeredPrice = o.price,
                        status = o.status,
                        driverLat = o.driverLat,
                        driverLng = o.driverLng,
                        etaMinutes = o.etaMinutes
                    )
                }
                emit(legacyOffers)
            } catch (e: Exception) {
                val sim = simulatedOffers.filter { it.deliveryId == deliveryId && it.status == "pending" }.map { o ->
                    DriverOffer(o.id, o.deliveryId, o.driverId, o.price, o.status, o.driverLat, o.driverLng, o.etaMinutes)
                }
                emit(sim)
            }
            delay(2000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun acceptDriverOffer(deliveryId: String, offer: DriverOffer): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("deliveries").update(
                buildJsonObject {
                    put("status", "accepted")
                    put("driver_id", offer.driverId)
                    put("final_price", offer.offeredPrice)
                }
            ) {
                filter { eq("id", deliveryId) }
            }
            supabase.postgrest.from("delivery_offers").update(mapOf("status" to "accepted")) {
                filter { eq("id", offer.id) }
            }
            supabase.postgrest.from("delivery_offers").update(mapOf("status" to "expired")) {
                filter {
                    eq("delivery_id", deliveryId)
                    neq("id", offer.id)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "acceptDriverOffer error", e)
        }
        updateLocalDeliveries(deliveryId, "accepted", offer.driverId, offer.offeredPrice)
        updateLocalOffers(deliveryId, offer.id)
        Result.success(true)
    }

    private fun updateLocalDeliveries(deliveryId: String, status: String, driverId: String?, price: Int?) {
        simulatedDeliveries.forEachIndexed { idx, d ->
            if (d.id == deliveryId) {
                simulatedDeliveries[idx] = d.copy(
                    status = status,
                    driverId = driverId ?: d.driverId,
                    finalPrice = price ?: d.finalPrice
                )
            }
        }
    }

    private fun updateLocalOffers(deliveryId: String, acceptedOfferId: String) {
        simulatedOffers.forEachIndexed { idx, o ->
            if (o.deliveryId == deliveryId) {
                if (o.id == acceptedOfferId) {
                    simulatedOffers[idx] = o.copy(status = "accepted")
                } else {
                    simulatedOffers[idx] = o.copy(status = "expired")
                }
            }
        }
    }

    private fun updateLocalOfferStatus(offerId: String, status: String) {
        simulatedOffers.forEachIndexed { idx, o ->
            if (o.id == offerId) {
                simulatedOffers[idx] = o.copy(status = status)
            }
        }
    }

    suspend fun rejectDriverOffer(offerId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("delivery_offers").update(mapOf("status" to "rejected")) {
                filter { eq("id", offerId) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "rejectDriverOffer error", e)
        }
        updateLocalOfferStatus(offerId, "rejected")
        Result.success(true)
    }

    suspend fun isOfferRejected(offerId: String): Boolean = withContext(Dispatchers.IO) {
        val simStatus = simulatedOffers.firstOrNull { it.id == offerId }?.status
        if (simStatus in listOf("rejected", "expired")) return@withContext true

        return@withContext try {
            val response = supabase.postgrest.from("delivery_offers").select {
                filter { eq("id", offerId) }
            }.decodeList<DeliveryOffer>()
            val first = response.firstOrNull()
            if (first != null) {
                first.status in listOf("rejected", "expired")
            } else {
                simStatus in listOf("rejected", "expired")
            }
        } catch (e: Exception) {
            simStatus in listOf("rejected", "expired")
        }
    }

    private fun nowIsoUtc(): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date())
    }

    suspend fun updateRideStatus(deliveryId: String, status: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (status == "completed") {
            return@withContext completeDelivery(deliveryId)
        }
        val now = nowIsoUtc()
        try {
            val payload = buildJsonObject {
                put("status", status)
                put("updated_at", now)
                when (status) {
                    "picked_up" -> put("picked_up_at", now)
                    "delivered" -> put("delivered_at", now)
                }
            }
            supabase.postgrest.from("deliveries").update(payload) {
                filter { eq("id", deliveryId) }
            }
            updateLocalDeliveries(deliveryId, status, null, null)
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "updateRideStatus error", e)
            updateLocalDeliveries(deliveryId, status, null, null)
            Result.success(true)
        }
    }

    suspend fun completeDelivery(deliveryId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        completeDeliveryMutex.withLock {
            val isAlreadyDone = completedDeliveryIds.contains(deliveryId) || 
                    com.example.core.config.SessionManager.isDeliveryCompleted(deliveryId)

            if (isAlreadyDone) {
                completedDeliveryIds.add(deliveryId)
                updateLocalDeliveries(deliveryId, "completed", null, null)
                return@withContext Result.success(true)
            }

            // Mark completed in local memory & persistent storage IMMEDIATELY
            completedDeliveryIds.add(deliveryId)
            com.example.core.config.SessionManager.markDeliveryCompleted(deliveryId)

            val now = nowIsoUtc()
            val delivery = try {
                supabase.postgrest.from("deliveries").select {
                    filter { eq("id", deliveryId) }
                }.decodeSingleOrNull<Delivery>()
            } catch (e: Exception) {
                Log.e(TAG, "completeDelivery fetch delivery error", e)
                null
            } ?: simulatedDeliveries.firstOrNull { it.id == deliveryId }

            if (delivery == null) {
                updateLocalDeliveries(deliveryId, "completed", null, null)
                return@withContext Result.success(true)
            }

            if (delivery.status == "completed") {
                updateLocalDeliveries(deliveryId, "completed", delivery.driverId, delivery.finalPrice ?: delivery.proposedPrice)
                return@withContext Result.success(true)
            }

            val finalPrice = delivery.finalPrice ?: delivery.proposedPrice ?: 0
            val commission = kotlin.math.round(finalPrice * 0.10).toInt()

            var transitionedToCompleted = false
            try {
                // Step 1: Transition to delivered first if needed so Postgres trigger doesn't raise exception
                if (delivery.status != "delivered") {
                    try {
                        supabase.postgrest.from("deliveries").update(
                            buildJsonObject {
                                put("status", "delivered")
                                put("delivered_at", delivery.deliveredAt ?: now)
                                put("updated_at", now)
                            }
                        ) {
                            filter { eq("id", deliveryId) }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "delivered update step warning: ${e.message}")
                    }
                }

                // Step 2: Now update status to completed
                val updatedRows = supabase.postgrest.from("deliveries").update(
                    buildJsonObject {
                        put("status", "completed")
                        put("final_price", finalPrice)
                        put("delivered_at", delivery.deliveredAt ?: now)
                        put("completed_at", now)
                        put("updated_at", now)
                    }
                ) {
                    select()
                    filter {
                        eq("id", deliveryId)
                    }
                }.decodeList<Delivery>()
                transitionedToCompleted = updatedRows.isNotEmpty()
            } catch (e: Exception) {
                Log.e(TAG, "completeDelivery update delivery error", e)
                val localBefore = simulatedDeliveries.firstOrNull { it.id == deliveryId }
                transitionedToCompleted = localBefore != null && localBefore.status != "completed"
            }

            updateLocalDeliveries(deliveryId, "completed", delivery.driverId, finalPrice)

            if (!transitionedToCompleted) {
                return@withContext Result.success(true)
            }

            val driverId = delivery.driverId
            if (!driverId.isNullOrBlank()) {
                try {
                    val driver = supabase.postgrest.from("drivers").select {
                        filter { eq("id", driverId) }
                    }.decodeSingleOrNull<Driver>() ?: simulatedDriver?.takeIf { it.id == driverId }

                    if (driver != null) {
                        val newTotalEarnings = (driver.totalEarnings ?: 0) + finalPrice
                        val newCommissionDue = (driver.commissionDue ?: 0) + commission
                        val newTotalDeliveries = (driver.totalDeliveries ?: 0) + 1

                        supabase.postgrest.from("drivers").update(
                            buildJsonObject {
                                put("total_earnings", newTotalEarnings)
                                put("commission_due", newCommissionDue)
                                put("total_deliveries", newTotalDeliveries)
                                put("updated_at", now)
                            }
                        ) {
                            filter { eq("id", driverId) }
                        }

                        val updatedDriver = driver.copy(
                            totalEarnings = newTotalEarnings,
                            commissionDue = newCommissionDue,
                            totalDeliveries = newTotalDeliveries,
                            updatedAt = now
                        )
                        dao.insertDriver(updatedDriver)
                        if (simulatedDriver?.id == driverId) {
                            simulatedDriver = updatedDriver
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "completeDelivery update driver earnings/commission error", e)
                }
            }

            if (delivery.customerId.isNotBlank()) {
                try {
                    val customer = supabase.postgrest.from("customers").select {
                        filter { eq("id", delivery.customerId) }
                    }.decodeSingleOrNull<Customer>() ?: simulatedCustomer?.takeIf { it.id == delivery.customerId }

                    if (customer != null) {
                        val newCustomerDeliveries = (customer.totalDeliveries ?: 0) + 1
                        supabase.postgrest.from("customers").update(
                            buildJsonObject {
                                put("total_deliveries", newCustomerDeliveries)
                                put("updated_at", now)
                            }
                        ) {
                            filter { eq("id", delivery.customerId) }
                        }
                        val updatedCustomer = customer.copy(
                            totalDeliveries = newCustomerDeliveries,
                            updatedAt = now
                        )
                        dao.insertCustomer(updatedCustomer)
                        if (simulatedCustomer?.id == delivery.customerId) {
                            simulatedCustomer = updatedCustomer
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "completeDelivery update customer deliveries error", e)
                }
            }

            Result.success(true)
        }
    }

    fun observeRideRequest(deliveryId: String): Flow<RideRequest?> = flow {
        while (true) {
            try {
                val dbDelivery = supabase.postgrest.from("deliveries").select {
                    filter { eq("id", deliveryId) }
                }.decodeSingleOrNull<Delivery>()

                if (dbDelivery != null) {
                    val req = RideRequest(
                        id = dbDelivery.id,
                        passengerId = dbDelivery.customerId,
                        pickupLat = dbDelivery.pickupLat,
                        pickupLng = dbDelivery.pickupLng,
                        pickupAddress = dbDelivery.pickupAddress ?: "",
                        destinationLat = dbDelivery.dropoffLat,
                        destinationLng = dbDelivery.dropoffLng,
                        destinationAddress = dbDelivery.dropoffAddress ?: "",
                        passengerProposedPrice = dbDelivery.proposedPrice ?: 100,
                        finalPrice = dbDelivery.finalPrice,
                        distanceKm = dbDelivery.distanceKm,
                        status = dbDelivery.status,
                        acceptedDriverId = dbDelivery.driverId
                    )
                    emit(req)
                } else {
                    val local = simulatedDeliveries.firstOrNull { it.id == deliveryId }
                    if (local != null) {
                        emit(RideRequest(
                            id = local.id,
                            passengerId = local.customerId,
                            pickupLat = local.pickupLat,
                            pickupLng = local.pickupLng,
                            pickupAddress = local.pickupAddress ?: "",
                            destinationLat = local.dropoffLat,
                            destinationLng = local.dropoffLng,
                            destinationAddress = local.dropoffAddress ?: "",
                            passengerProposedPrice = local.proposedPrice ?: 100,
                            finalPrice = local.finalPrice,
                            distanceKm = local.distanceKm,
                            status = local.status,
                            acceptedDriverId = local.driverId
                        ))
                    } else emit(null)
                }
            } catch (e: Exception) {
                val local = simulatedDeliveries.firstOrNull { it.id == deliveryId }
                if (local != null) {
                    emit(RideRequest(
                        id = local.id,
                        passengerId = local.customerId,
                        pickupLat = local.pickupLat,
                        pickupLng = local.pickupLng,
                        pickupAddress = local.pickupAddress ?: "",
                        destinationLat = local.dropoffLat,
                        destinationLng = local.dropoffLng,
                        destinationAddress = local.dropoffAddress ?: "",
                        passengerProposedPrice = local.proposedPrice ?: 100,
                        finalPrice = local.finalPrice,
                        distanceKm = local.distanceKm,
                        status = local.status,
                        acceptedDriverId = local.driverId
                    ))
                } else emit(null)
            }
            delay(2000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getUserById(userId: String): Result<User?> = withContext(Dispatchers.IO) {
        try {
            val d = supabase.postgrest.from("drivers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Driver>()
            if (d != null) return@withContext Result.success(driverToUser(d))

            val c = supabase.postgrest.from("customers").select { filter { eq("id", userId) } }.decodeSingleOrNull<Customer>()
            if (c != null) return@withContext Result.success(customerToUser(c))

            Result.success(null)
        } catch (e: Exception) {
            Log.e(TAG, "getUserById error", e)
            Result.success(null)
        }
    }

    fun getUserFlow(userId: String): Flow<User?> = flow {
        while (true) {
            val u = getUserById(userId).getOrNull()
            emit(u)
            delay(5000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getRideRequestById(deliveryId: String): RideRequest? = withContext(Dispatchers.IO) {
        return@withContext try {
            val d = supabase.postgrest.from("deliveries").select {
                filter { eq("id", deliveryId) }
            }.decodeSingleOrNull<Delivery>()
            if (d != null) {
                RideRequest(
                    id = d.id,
                    passengerId = d.customerId,
                    pickupLat = d.pickupLat,
                    pickupLng = d.pickupLng,
                    pickupAddress = d.pickupAddress ?: "",
                    destinationLat = d.dropoffLat,
                    destinationLng = d.dropoffLng,
                    destinationAddress = d.dropoffAddress ?: "",
                    passengerProposedPrice = d.proposedPrice ?: 100,
                    finalPrice = d.finalPrice,
                    distanceKm = d.distanceKm,
                    status = d.status,
                    acceptedDriverId = d.driverId
                )
            } else null
        } catch (e: Exception) {
            val local = simulatedDeliveries.firstOrNull { it.id == deliveryId }
            if (local != null) {
                RideRequest(
                    id = local.id,
                    passengerId = local.customerId,
                    pickupLat = local.pickupLat,
                    pickupLng = local.pickupLng,
                    pickupAddress = local.pickupAddress ?: "",
                    destinationLat = local.dropoffLat,
                    destinationLng = local.dropoffLng,
                    destinationAddress = local.dropoffAddress ?: "",
                    passengerProposedPrice = local.proposedPrice ?: 100,
                    finalPrice = local.finalPrice,
                    distanceKm = local.distanceKm,
                    status = local.status,
                    acceptedDriverId = local.driverId
                )
            } else null
        }
    }

    suspend fun getActiveRideRequestForPassenger(customerId: String): RideRequest? = withContext(Dispatchers.IO) {
        try {
            val completedSet = com.example.core.config.SessionManager.getCompletedDeliveryIds()
            val response = supabase.postgrest.from("deliveries").select {
                filter { eq("customer_id", customerId) }
            }.decodeList<Delivery>()
            val active = response.firstOrNull {
                it.status in listOf("searching", "accepted", "driver_arrived", "picked_up", "delivered") &&
                        it.id !in completedSet &&
                        it.id !in completedDeliveryIds
            }
            if (active != null) {
                RideRequest(
                    id = active.id,
                    passengerId = active.customerId,
                    pickupLat = active.pickupLat,
                    pickupLng = active.pickupLng,
                    pickupAddress = active.pickupAddress ?: "",
                    destinationLat = active.dropoffLat,
                    destinationLng = active.dropoffLng,
                    destinationAddress = active.dropoffAddress ?: "",
                    passengerProposedPrice = active.proposedPrice ?: 100,
                    finalPrice = active.finalPrice,
                    distanceKm = active.distanceKm,
                    status = active.status,
                    acceptedDriverId = active.driverId
                )
            } else null
        } catch (e: Exception) {
            val completedSet = com.example.core.config.SessionManager.getCompletedDeliveryIds()
            val local = simulatedDeliveries.firstOrNull {
                it.customerId == customerId &&
                        it.status in listOf("searching", "accepted", "driver_arrived", "picked_up", "delivered") &&
                        it.id !in completedSet &&
                        it.id !in completedDeliveryIds
            }
            if (local != null) {
                RideRequest(
                    id = local.id,
                    passengerId = local.customerId,
                    pickupLat = local.pickupLat,
                    pickupLng = local.pickupLng,
                    pickupAddress = local.pickupAddress ?: "",
                    destinationLat = local.dropoffLat,
                    destinationLng = local.dropoffLng,
                    destinationAddress = local.dropoffAddress ?: "",
                    passengerProposedPrice = local.proposedPrice ?: 100,
                    finalPrice = local.finalPrice,
                    distanceKm = local.distanceKm,
                    status = local.status,
                    acceptedDriverId = local.driverId
                )
            } else null
        }
    }

    suspend fun getActiveRideRequestForDriver(driverId: String): RideRequest? = withContext(Dispatchers.IO) {
        try {
            val completedSet = com.example.core.config.SessionManager.getCompletedDeliveryIds()
            val response = supabase.postgrest.from("deliveries").select {
                filter { eq("driver_id", driverId) }
            }.decodeList<Delivery>()
            val active = response.firstOrNull {
                it.status in listOf("accepted", "driver_arrived", "picked_up", "delivered") &&
                        it.id !in completedSet &&
                        it.id !in completedDeliveryIds
            }
            if (active != null) {
                RideRequest(
                    id = active.id,
                    passengerId = active.customerId,
                    pickupLat = active.pickupLat,
                    pickupLng = active.pickupLng,
                    pickupAddress = active.pickupAddress ?: "",
                    destinationLat = active.dropoffLat,
                    destinationLng = active.dropoffLng,
                    destinationAddress = active.dropoffAddress ?: "",
                    passengerProposedPrice = active.proposedPrice ?: 100,
                    finalPrice = active.finalPrice,
                    distanceKm = active.distanceKm,
                    status = active.status,
                    acceptedDriverId = active.driverId
                )
            } else {
                val local = simulatedDeliveries.firstOrNull {
                    it.driverId == driverId &&
                            it.status in listOf("accepted", "driver_arrived", "picked_up", "delivered") &&
                            it.id !in completedSet &&
                            it.id !in completedDeliveryIds
                }
                if (local != null) {
                    RideRequest(
                        id = local.id,
                        passengerId = local.customerId,
                        pickupLat = local.pickupLat,
                        pickupLng = local.pickupLng,
                        pickupAddress = local.pickupAddress ?: "",
                        destinationLat = local.dropoffLat,
                        destinationLng = local.dropoffLng,
                        destinationAddress = local.dropoffAddress ?: "",
                        passengerProposedPrice = local.proposedPrice ?: 100,
                        finalPrice = local.finalPrice,
                        distanceKm = local.distanceKm,
                        status = local.status,
                        acceptedDriverId = local.driverId
                    )
                } else null
            }
        } catch (e: Exception) {
            val completedSet = com.example.core.config.SessionManager.getCompletedDeliveryIds()
            val local = simulatedDeliveries.firstOrNull {
                it.driverId == driverId &&
                        it.status in listOf("accepted", "driver_arrived", "picked_up", "delivered") &&
                        it.id !in completedSet &&
                        it.id !in completedDeliveryIds
            }
            if (local != null) {
                RideRequest(
                    id = local.id,
                    passengerId = local.customerId,
                    pickupLat = local.pickupLat,
                    pickupLng = local.pickupLng,
                    pickupAddress = local.pickupAddress ?: "",
                    destinationLat = local.dropoffLat,
                    destinationLng = local.dropoffLng,
                    destinationAddress = local.dropoffAddress ?: "",
                    passengerProposedPrice = local.proposedPrice ?: 100,
                    finalPrice = local.finalPrice,
                    distanceKm = local.distanceKm,
                    status = local.status,
                    acceptedDriverId = local.driverId
                )
            } else null
        }
    }

    suspend fun getAcceptedOfferForRide(deliveryId: String): DriverOffer? = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("delivery_offers").select {
                filter {
                    eq("delivery_id", deliveryId)
                    eq("status", "accepted")
                }
            }.decodeList<DeliveryOffer>()
            val active = response.firstOrNull()
            if (active != null) {
                DriverOffer(
                    id = active.id,
                    rideRequestId = active.deliveryId,
                    driverId = active.driverId,
                    offeredPrice = active.price,
                    status = active.status,
                    driverLat = active.driverLat,
                    driverLng = active.driverLng,
                    etaMinutes = active.etaMinutes
                )
            } else {
                val local = simulatedOffers.firstOrNull { it.deliveryId == deliveryId && it.status == "accepted" }
                if (local != null) {
                    DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
                } else null
            }
        } catch (e: Exception) {
            val local = simulatedOffers.firstOrNull { it.deliveryId == deliveryId && it.status == "accepted" }
            if (local != null) {
                DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
            } else null
        }
    }

    suspend fun getPendingOfferForDriver(driverId: String): DriverOffer? = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("delivery_offers").select {
                filter {
                    eq("driver_id", driverId)
                    eq("status", "pending")
                }
            }.decodeList<DeliveryOffer>()
            val active = response.firstOrNull()
            if (active != null) {
                DriverOffer(
                    id = active.id,
                    rideRequestId = active.deliveryId,
                    driverId = active.driverId,
                    offeredPrice = active.price,
                    status = active.status,
                    driverLat = active.driverLat,
                    driverLng = active.driverLng,
                    etaMinutes = active.etaMinutes
                )
            } else {
                val local = simulatedOffers.firstOrNull { it.driverId == driverId && it.status == "pending" }
                if (local != null) {
                    DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
                } else null
            }
        } catch (e: Exception) {
            val local = simulatedOffers.firstOrNull { it.driverId == driverId && it.status == "pending" }
            if (local != null) {
                DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
            } else null
        }
    }

    suspend fun getLatestOfferForDriver(driverId: String): DriverOffer? = withContext(Dispatchers.IO) {
        try {
            val response = supabase.postgrest.from("delivery_offers").select {
                filter { eq("driver_id", driverId) }
                order("created_at", order = Order.DESCENDING)
                limit(1)
            }.decodeList<DeliveryOffer>()
            val active = response.firstOrNull()
            if (active != null) {
                DriverOffer(
                    id = active.id,
                    rideRequestId = active.deliveryId,
                    driverId = active.driverId,
                    offeredPrice = active.price,
                    status = active.status,
                    driverLat = active.driverLat,
                    driverLng = active.driverLng,
                    etaMinutes = active.etaMinutes
                )
            } else {
                val local = simulatedOffers.lastOrNull { it.driverId == driverId }
                if (local != null) {
                    DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
                } else null
            }
        } catch (e: Exception) {
            val local = simulatedOffers.lastOrNull { it.driverId == driverId }
            if (local != null) {
                DriverOffer(local.id, local.deliveryId, local.driverId, local.price, local.status, local.driverLat, local.driverLng, local.etaMinutes)
            } else null
        }
    }

    // ── EARNINGS & COMMISSIONS ────────────────────────────────────────────────
    suspend fun getDriverWeeklyStats(driverId: String): Result<DriverWeeklyStats> = withContext(Dispatchers.IO) {
        try {
            val dbDeliveries = supabase.postgrest.from("deliveries").select {
                filter {
                    eq("driver_id", driverId)
                    eq("status", "completed")
                }
            }.decodeList<Delivery>()

            val allCompleted = if (dbDeliveries.isNotEmpty()) dbDeliveries else {
                simulatedDeliveries.filter { it.driverId == driverId && it.status == "completed" }
            }

            val totalEarned = allCompleted.sumOf { it.finalPrice ?: it.proposedPrice ?: 0 }
            val totalCount = allCompleted.size
            val estimatedMins = allCompleted.sumOf { it.estimatedMinutes ?: 20 }
            val activeHrs = kotlin.math.round((estimatedMins / 60.0) * 10.0) / 10.0

            val daysMap = mutableMapOf(
                java.util.Calendar.MONDAY to 0,
                java.util.Calendar.TUESDAY to 0,
                java.util.Calendar.WEDNESDAY to 0,
                java.util.Calendar.THURSDAY to 0,
                java.util.Calendar.FRIDAY to 0,
                java.util.Calendar.SATURDAY to 0,
                java.util.Calendar.SUNDAY to 0
            )

            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val cal = java.util.Calendar.getInstance()

            allCompleted.forEach { d ->
                val dateStr = d.completedAt ?: d.deliveredAt ?: d.createdAt
                if (!dateStr.isNullOrBlank()) {
                    try {
                        val date = if (dateStr.length >= 10) sdf.parse(dateStr.substring(0, 10)) else null
                        if (date != null) {
                            cal.time = date
                            val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
                            val price = d.finalPrice ?: d.proposedPrice ?: 0
                            daysMap[dow] = (daysMap[dow] ?: 0) + price
                        }
                    } catch (_: Exception) {}
                }
            }

            val dailyEarningsList = listOf(
                "إثنين" to (daysMap[java.util.Calendar.MONDAY] ?: 0),
                "ثلاثاء" to (daysMap[java.util.Calendar.TUESDAY] ?: 0),
                "أربعاء" to (daysMap[java.util.Calendar.WEDNESDAY] ?: 0),
                "خميس" to (daysMap[java.util.Calendar.THURSDAY] ?: 0),
                "جمعة" to (daysMap[java.util.Calendar.FRIDAY] ?: 0),
                "سبت" to (daysMap[java.util.Calendar.SATURDAY] ?: 0),
                "أحد" to (daysMap[java.util.Calendar.SUNDAY] ?: 0)
            )

            Result.success(
                DriverWeeklyStats(
                    totalEarnings = totalEarned,
                    totalDeliveries = totalCount,
                    activeHours = activeHrs,
                    dailyEarnings = dailyEarningsList
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "getDriverWeeklyStats error", e)
            Result.success(DriverWeeklyStats())
        }
    }

    suspend fun getDriverCommission(driverId: String): Result<Int> = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = supabase.postgrest.from("drivers").select(
                columns = Columns.list("commission_due")
            ) {
                filter { eq("id", driverId) }
            }.decodeSingleOrNull<Map<String, Int>>()
            Result.success(response?.get("commission_due") ?: 0)
        } catch (e: Exception) {
            Log.e(TAG, "getDriverCommission error", e)
            Result.success(simulatedDriver?.commissionDue ?: 0)
        }
    }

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

    fun getRideHistoryFlow(userId: String): Flow<List<RideRequest>> = flow {
        while (true) {
            try {
                val completedSet = com.example.core.config.SessionManager.getCompletedDeliveryIds()
                val cDeliveries = supabase.postgrest.from("deliveries").select {
                    filter { eq("customer_id", userId) }
                }.decodeList<Delivery>()
                val dDeliveries = supabase.postgrest.from("deliveries").select {
                    filter { eq("driver_id", userId) }
                }.decodeList<Delivery>()
                val combined = (cDeliveries + dDeliveries).distinctBy { it.id }.map { d ->
                    val finalStatus = if (d.id in completedSet || completedDeliveryIds.contains(d.id)) "completed" else d.status
                    RideRequest(
                        id = d.id,
                        passengerId = d.customerId,
                        pickupLat = d.pickupLat,
                        pickupLng = d.pickupLng,
                        pickupAddress = d.pickupAddress ?: "",
                        destinationLat = d.dropoffLat,
                        destinationLng = d.dropoffLng,
                        destinationAddress = d.dropoffAddress ?: "",
                        passengerProposedPrice = d.proposedPrice ?: 100,
                        finalPrice = d.finalPrice,
                        distanceKm = d.distanceKm,
                        status = finalStatus,
                        acceptedDriverId = d.driverId
                    )
                }
                emit(combined)
            } catch (e: Exception) {
                emit(emptyList())
            }
            delay(5000)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun updatePin(userId: String, pin: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("customers").update(mapOf("pin_code" to pin)) { filter { eq("id", userId) } }
            Result.success(true)
        } catch (e: Exception) {
            Result.success(true)
        }
    }

    suspend fun updateBiometric(userId: String, enabled: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            supabase.postgrest.from("customers").update(mapOf("is_biometric_enabled" to enabled)) { filter { eq("id", userId) } }
            Result.success(true)
        } catch (e: Exception) {
            Result.success(true)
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

@Serializable
private data class TelegramSession(
    @SerialName("token") val token: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("telegram_id") val telegramId: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null
)


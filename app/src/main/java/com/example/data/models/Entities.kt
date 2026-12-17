package com.example.data.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class DriverWeeklyStats(
    val totalEarnings: Int = 0,
    val totalDeliveries: Int = 0,
    val activeHours: Double = 0.0,
    val dailyEarnings: List<Pair<String, Int>> = listOf(
        "إثنين" to 0, "ثلاثاء" to 0, "أربعاء" to 0, "خميس" to 0,
        "جمعة" to 0, "سبت" to 0, "أحد" to 0
    )
)

@Entity(tableName = "customers")
@Serializable
data class Customer(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String,
    @SerialName("phone") @ColumnInfo(name = "phone") val phone: String,
    @SerialName("full_name") @ColumnInfo(name = "full_name") val fullName: String? = null,
    @SerialName("photo_url") @ColumnInfo(name = "photo_url") val photoUrl: String? = null,
    @SerialName("rating") @ColumnInfo(name = "rating") val rating: Double? = 5.0,
    @SerialName("total_deliveries") @ColumnInfo(name = "total_deliveries") val totalDeliveries: Int? = 0,
    @SerialName("language") @ColumnInfo(name = "language") val language: String? = "ar",
    @SerialName("is_active") @ColumnInfo(name = "is_active") val isActive: Boolean? = true,
    @SerialName("device_id") @ColumnInfo(name = "device_id") val deviceId: String? = null,
    @SerialName("google_email") @ColumnInfo(name = "google_email") val googleEmail: String? = null,
    @SerialName("google_avatar_url") @ColumnInfo(name = "google_avatar_url") val googleAvatarUrl: String? = null,
    @SerialName("is_google_linked") @ColumnInfo(name = "is_google_linked") val isGoogleLinked: Boolean? = false,
    @SerialName("is_biometric_enabled") @ColumnInfo(name = "is_biometric_enabled") val isBiometricEnabled: Boolean? = false,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null,
    @SerialName("updated_at") @ColumnInfo(name = "updated_at") val updatedAt: String? = null
)

@Entity(tableName = "drivers")
@Serializable
data class Driver(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String,
    @SerialName("phone") @ColumnInfo(name = "phone") val phone: String,
    @SerialName("full_name") @ColumnInfo(name = "full_name") val fullName: String? = null,
    @SerialName("photo_url") @ColumnInfo(name = "photo_url") val photoUrl: String? = null,
    @SerialName("rating") @ColumnInfo(name = "rating") val rating: Double? = 5.0,
    @SerialName("total_deliveries") @ColumnInfo(name = "total_deliveries") val totalDeliveries: Int? = 0,
    @SerialName("language") @ColumnInfo(name = "language") val language: String? = "ar",
    @SerialName("is_active") @ColumnInfo(name = "is_active") val isActive: Boolean? = true,
    @SerialName("device_id") @ColumnInfo(name = "device_id") val deviceId: String? = null,
    @SerialName("google_email") @ColumnInfo(name = "google_email") val googleEmail: String? = null,
    @SerialName("google_avatar_url") @ColumnInfo(name = "google_avatar_url") val googleAvatarUrl: String? = null,
    @SerialName("is_google_linked") @ColumnInfo(name = "is_google_linked") val isGoogleLinked: Boolean? = false,
    @SerialName("is_biometric_enabled") @ColumnInfo(name = "is_biometric_enabled") val isBiometricEnabled: Boolean? = false,
    @SerialName("vehicle_type") @ColumnInfo(name = "vehicle_type") val vehicleType: String? = "motorcycle",
    @SerialName("vehicle_brand") @ColumnInfo(name = "vehicle_brand") val vehicleBrand: String? = null,
    @SerialName("vehicle_model") @ColumnInfo(name = "vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_year") @ColumnInfo(name = "vehicle_year") val vehicleYear: Int? = null,
    @SerialName("vehicle_color") @ColumnInfo(name = "vehicle_color") val vehicleColor: String? = null,
    @SerialName("license_plate") @ColumnInfo(name = "license_plate") val licensePlate: String? = null,
    @SerialName("vehicle_photo_url") @ColumnInfo(name = "vehicle_photo_url") val vehiclePhotoUrl: String? = null,
    @SerialName("license_photo_url") @ColumnInfo(name = "license_photo_url") val licensePhotoUrl: String? = null,
    @SerialName("verification_status") @ColumnInfo(name = "verification_status") val verificationStatus: String? = "pending",
    @SerialName("rejection_reason") @ColumnInfo(name = "rejection_reason") val rejectionReason: String? = null,
    @SerialName("is_online") @ColumnInfo(name = "is_online") val isOnline: Boolean? = false,
    @SerialName("lat") @ColumnInfo(name = "lat") val lat: Double? = null,
    @SerialName("lng") @ColumnInfo(name = "lng") val lng: Double? = null,
    @SerialName("last_location_at") @ColumnInfo(name = "last_location_at") val lastLocationAt: String? = null,
    @SerialName("total_earnings") @ColumnInfo(name = "total_earnings") val totalEarnings: Int? = 0,
    @SerialName("commission_due") @ColumnInfo(name = "commission_due") val commissionDue: Int? = 0,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null,
    @SerialName("updated_at") @ColumnInfo(name = "updated_at") val updatedAt: String? = null
)

@Entity(tableName = "deliveries")
@Serializable
data class Delivery(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String = "",
    @SerialName("customer_id") @ColumnInfo(name = "customer_id") val customerId: String,
    @SerialName("driver_id") @ColumnInfo(name = "driver_id") val driverId: String? = null,
    @SerialName("direction") @ColumnInfo(name = "direction") val direction: String = "send", // 'send' or 'receive'
    @SerialName("pickup_lat") @ColumnInfo(name = "pickup_lat") val pickupLat: Double,
    @SerialName("pickup_lng") @ColumnInfo(name = "pickup_lng") val pickupLng: Double,
    @SerialName("pickup_address") @ColumnInfo(name = "pickup_address") val pickupAddress: String? = null,
    @SerialName("pickup_note") @ColumnInfo(name = "pickup_note") val pickupNote: String? = null,
    @SerialName("dropoff_lat") @ColumnInfo(name = "dropoff_lat") val dropoffLat: Double,
    @SerialName("dropoff_lng") @ColumnInfo(name = "dropoff_lng") val dropoffLng: Double,
    @SerialName("dropoff_address") @ColumnInfo(name = "dropoff_address") val dropoffAddress: String? = null,
    @SerialName("dropoff_note") @ColumnInfo(name = "dropoff_note") val dropoffNote: String? = null,
    @SerialName("proposed_price") @ColumnInfo(name = "proposed_price") val proposedPrice: Int? = 0,
    @SerialName("final_price") @ColumnInfo(name = "final_price") val finalPrice: Int? = null,
    @SerialName("payment_method") @ColumnInfo(name = "payment_method") val paymentMethod: String = "cash",
    @SerialName("distance_km") @ColumnInfo(name = "distance_km") val distanceKm: Double? = null,
    @SerialName("estimated_minutes") @ColumnInfo(name = "estimated_minutes") val estimatedMinutes: Int? = null,
    @SerialName("status") @ColumnInfo(name = "status") val status: String = "searching",
    @SerialName("cancelled_by") @ColumnInfo(name = "cancelled_by") val cancelledBy: String? = null,
    @SerialName("cancel_reason") @ColumnInfo(name = "cancel_reason") val cancelReason: String? = null,
    @SerialName("expires_at") @ColumnInfo(name = "expires_at") val expiresAt: String? = null,
    @SerialName("accepted_at") @ColumnInfo(name = "accepted_at") val acceptedAt: String? = null,
    @SerialName("picked_up_at") @ColumnInfo(name = "picked_up_at") val pickedUpAt: String? = null,
    @SerialName("delivered_at") @ColumnInfo(name = "delivered_at") val deliveredAt: String? = null,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null,
    @SerialName("updated_at") @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
    @SerialName("completed_at") @ColumnInfo(name = "completed_at") val completedAt: String? = null
)

@Entity(tableName = "delivery_offers")
@Serializable
data class DeliveryOffer(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String = "",
    @SerialName("delivery_id") @ColumnInfo(name = "delivery_id") val deliveryId: String,
    @SerialName("driver_id") @ColumnInfo(name = "driver_id") val driverId: String,
    @SerialName("price") @ColumnInfo(name = "price") val price: Int,
    @SerialName("eta_minutes") @ColumnInfo(name = "eta_minutes") val etaMinutes: Int? = null,
    @SerialName("driver_lat") @ColumnInfo(name = "driver_lat") val driverLat: Double? = null,
    @SerialName("driver_lng") @ColumnInfo(name = "driver_lng") val driverLng: Double? = null,
    @SerialName("status") @ColumnInfo(name = "status") val status: String = "pending",
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null
)

@Entity(tableName = "delivery_packages")
@Serializable
data class DeliveryPackage(
    @PrimaryKey
    @SerialName("delivery_id") @ColumnInfo(name = "delivery_id") val deliveryId: String,
    @SerialName("package_type") @ColumnInfo(name = "package_type") val packageType: String = "other", // documents, food, small, medium, large, other
    @SerialName("description") @ColumnInfo(name = "description") val description: String? = null,
    @SerialName("weight_kg") @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    @SerialName("photo_url") @ColumnInfo(name = "photo_url") val photoUrl: String? = null,
    @SerialName("pickup_contact_name") @ColumnInfo(name = "pickup_contact_name") val pickupContactName: String? = null,
    @SerialName("pickup_contact_phone") @ColumnInfo(name = "pickup_contact_phone") val pickupContactPhone: String? = null,
    @SerialName("dropoff_contact_name") @ColumnInfo(name = "dropoff_contact_name") val dropoffContactName: String? = null,
    @SerialName("dropoff_contact_phone") @ColumnInfo(name = "dropoff_contact_phone") val dropoffContactPhone: String? = null,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null
)

@Entity(tableName = "ratings")
@Serializable
data class Rating(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String = "",
    @SerialName("delivery_id") @ColumnInfo(name = "delivery_id") val deliveryId: String,
    @SerialName("customer_id") @ColumnInfo(name = "customer_id") val customerId: String,
    @SerialName("driver_id") @ColumnInfo(name = "driver_id") val driverId: String,
    @SerialName("rated_by") @ColumnInfo(name = "rated_by") val ratedBy: String, // 'customer' or 'driver'
    @SerialName("rating") @ColumnInfo(name = "rating") val rating: Int,
    @SerialName("comment") @ColumnInfo(name = "comment") val comment: String? = null,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null
)

@Entity(tableName = "commission_payments")
@Serializable
data class CommissionPayment(
    @PrimaryKey
    @SerialName("id") @ColumnInfo(name = "id") val id: String = "",
    @SerialName("driver_id") @ColumnInfo(name = "driver_id") val driverId: String,
    @SerialName("amount") @ColumnInfo(name = "amount") val amount: Int,
    @SerialName("receipt_url") @ColumnInfo(name = "receipt_url") val receiptUrl: String,
    @SerialName("status") @ColumnInfo(name = "status") val status: String = "pending",
    @SerialName("reviewed_at") @ColumnInfo(name = "reviewed_at") val reviewedAt: String? = null,
    @SerialName("created_at") @ColumnInfo(name = "created_at") val createdAt: String? = null
)

@Serializable
data class AppUpdate(
    @SerialName("id") val id: Int? = null,
    @SerialName("app") val app: String = "customer",
    @SerialName("version_code") val versionCode: Int,
    @SerialName("version_name") val versionName: String,
    @SerialName("update_url") val updateUrl: String,
    @SerialName("is_mandatory") val isMandatory: Boolean? = false,
    @SerialName("release_notes") val releaseNotes: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

// Legacy aliases for backwards compatibility in existing codebase views
@Serializable
data class User(
    val id: String,
    val phone: String,
    val fullName: String? = null,
    val profilePhotoUrl: String? = null,
    val userType: String = "passenger",
    val rating: Double? = 5.0,
    val totalRides: Int? = 0,
    val isActive: Boolean? = true,
    val isVerified: Boolean? = false,
    val preferredLanguage: String? = "ar",
    val createdAt: String? = null,
    val deviceId: String? = null,
    val totalEarnings: Int? = 0,
    val commissionDue: Int? = 0,
    val pinCode: String? = null,
    val googleEmail: String? = null,
    val googleAvatarUrl: String? = null,
    val isGoogleLinked: Boolean? = false,
    val isBiometricEnabled: Boolean? = false
)

@Serializable
data class DriverProfile(
    val id: String = "",
    val userId: String,
    val carBrand: String,
    val carModel: String,
    val carYear: Int,
    val carColor: String,
    val licensePlate: String,
    val carPhotoUrl: String? = null,
    val licensePhotoUrl: String? = null,
    val isOnline: Boolean = false,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val lastLocationUpdate: String? = null,
    val verificationStatus: String? = "pending",
    val rejectionReason: String? = null
)

@Serializable
data class RideRequest(
    val id: String = "",
    val passengerId: String,
    val pickupLat: Double,
    val pickupLng: Double,
    val pickupAddress: String,
    val destinationLat: Double,
    val destinationLng: Double,
    val destinationAddress: String,
    val passengerProposedPrice: Int,
    val finalPrice: Int? = null,
    val distanceKm: Double? = null,
    val estimatedMinutes: Int? = null,
    val status: String = "searching",
    val acceptedDriverId: String? = null,
    val cancelledBy: String? = null,
    val cancelReason: String? = null,
    val expiresAt: String? = null,
    val createdAt: String? = null
)

@Serializable
data class DriverOffer(
    val id: String = "",
    val rideRequestId: String,
    val driverId: String,
    val offeredPrice: Int,
    val status: String = "pending",
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val etaMinutes: Int? = null,
    val createdAt: String? = null
)

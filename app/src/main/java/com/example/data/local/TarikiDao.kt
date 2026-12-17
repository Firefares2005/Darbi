package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.models.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TarikiDao {
    // Customer
    @Query("SELECT * FROM customers WHERE id = :id")
    fun getCustomer(id: String): Flow<Customer?>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getCustomerSync(id: String): Customer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: Customer)

    // Driver
    @Query("SELECT * FROM drivers WHERE id = :id")
    fun getDriver(id: String): Flow<Driver?>

    @Query("SELECT * FROM drivers WHERE id = :id")
    suspend fun getDriverSync(id: String): Driver?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDriver(driver: Driver)

    // Delivery
    @Query("SELECT * FROM deliveries WHERE customer_id = :userId OR driver_id = :userId ORDER BY created_at DESC")
    fun getDeliveryHistory(userId: String): Flow<List<Delivery>>

    @Query("SELECT * FROM deliveries WHERE id = :deliveryId")
    fun getDelivery(deliveryId: String): Flow<Delivery?>

    @Query("SELECT * FROM deliveries WHERE id = :deliveryId")
    suspend fun getDeliverySync(deliveryId: String): Delivery?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDelivery(delivery: Delivery)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeliveries(deliveries: List<Delivery>)

    // Delivery Offer
    @Query("SELECT * FROM delivery_offers WHERE delivery_id = :deliveryId")
    fun getOffersForDelivery(deliveryId: String): Flow<List<DeliveryOffer>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeliveryOffer(offer: DeliveryOffer)

    // Delivery Package
    @Query("SELECT * FROM delivery_packages WHERE delivery_id = :deliveryId")
    suspend fun getPackageForDelivery(deliveryId: String): DeliveryPackage?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeliveryPackage(pkg: DeliveryPackage)

    // Commission Payment
    @Query("SELECT * FROM commission_payments WHERE driver_id = :driverId ORDER BY created_at DESC")
    fun getCommissionPayments(driverId: String): Flow<List<CommissionPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommissionPayment(payment: CommissionPayment)

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Query("DELETE FROM drivers")
    suspend fun clearDrivers()
}

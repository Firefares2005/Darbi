package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.models.DriverProfile
import com.example.data.models.RideRequest
import com.example.data.models.User
import kotlinx.coroutines.flow.Flow

@Dao
interface TarikiDao {
    // User
    @Query("SELECT * FROM users WHERE id = :userId")
    fun getUser(userId: String): Flow<User?>

    @Query("SELECT * FROM users WHERE id = :userId")
    suspend fun getUserSync(userId: String): User?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    // Ride History
    @Query("SELECT * FROM ride_requests WHERE passengerId = :userId OR acceptedDriverId = :userId ORDER BY createdAt DESC")
    fun getRideHistory(userId: String): Flow<List<RideRequest>>

    @Query("SELECT * FROM ride_requests WHERE id = :rideId")
    fun getRide(rideId: String): Flow<RideRequest?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRide(ride: RideRequest)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRides(rides: List<RideRequest>)

    // Driver Profile
    @Query("SELECT * FROM driver_profiles WHERE userId = :userId")
    fun getDriverProfile(userId: String): Flow<DriverProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDriverProfile(profile: DriverProfile)

    @Query("DELETE FROM users")
    suspend fun clearAll()
}

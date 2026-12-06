package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM career_profile WHERE id = 1")
    fun observeProfile(): Flow<CareerProfileEntity?>

    @Query("SELECT * FROM career_profile WHERE id = 1")
    suspend fun getProfileOnce(): CareerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CareerProfileEntity)

    @Query("SELECT * FROM trucks ORDER BY id ASC")
    fun observeTrucks(): Flow<List<TruckEntity>>

    @Query("SELECT * FROM trucks ORDER BY id ASC")
    suspend fun getTrucksOnce(): List<TruckEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTruck(truck: TruckEntity): Long

    @Update
    suspend fun updateTruck(truck: TruckEntity)

    @Query("SELECT * FROM garages ORDER BY regionName ASC, cityName ASC")
    fun observeGarages(): Flow<List<GarageEntity>>

    @Query("SELECT * FROM garages")
    suspend fun getGaragesOnce(): List<GarageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGarages(garages: List<GarageEntity>)

    @Update
    suspend fun updateGarage(garage: GarageEntity)

    @Query("SELECT * FROM hired_drivers ORDER BY id DESC")
    fun observeHiredDrivers(): Flow<List<HiredDriverEntity>>

    @Query("SELECT * FROM hired_drivers")
    suspend fun getHiredDriversOnce(): List<HiredDriverEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHiredDriver(driver: HiredDriverEntity)

    @Query("SELECT * FROM fines ORDER BY paid ASC, timestampMs DESC")
    fun observeFines(): Flow<List<FineTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFine(fine: FineTicketEntity)

    @Query("UPDATE fines SET paid = 1 WHERE id = :fineId")
    suspend fun markFinePaid(fineId: Int)

    @Query("SELECT * FROM freight_history ORDER BY completedAtMs DESC LIMIT 30")
    fun observeFreightHistory(): Flow<List<FreightRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFreightHistory(record: FreightRecordEntity)
}

package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TNotFDao {
    @Query("SELECT * FROM global_config WHERE id = 1")
    fun observeGlobalConfig(): Flow<GlobalConfigEntity?>

    @Query("SELECT * FROM global_config WHERE id = 1")
    suspend fun getGlobalConfigOnce(): GlobalConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalConfig(config: GlobalConfigEntity)

    @Query("SELECT * FROM app_edge_config ORDER BY appLabel ASC")
    fun observeAllAppConfigs(): Flow<List<AppEdgeConfigEntity>>

    @Query("SELECT * FROM app_edge_config WHERE packageName = :packageName")
    suspend fun getAppConfig(packageName: String): AppEdgeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppConfig(config: AppEdgeConfigEntity)

    @Query("DELETE FROM app_edge_config WHERE packageName = :packageName")
    suspend fun deleteAppConfig(packageName: String)

    @Query("DELETE FROM app_edge_config")
    suspend fun clearAllAppConfigs()

    @Query("SELECT * FROM alert_events ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecentAlerts(): Flow<List<AlertEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlertEvent(event: AlertEventEntity)

    @Query("DELETE FROM alert_events")
    suspend fun clearAlertEvents()

    @Query("SELECT * FROM service_health WHERE id = 1")
    fun observeServiceHealth(): Flow<ServiceHealthEntity?>

    @Query("SELECT * FROM service_health WHERE id = 1")
    suspend fun getServiceHealthOnce(): ServiceHealthEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServiceHealth(health: ServiceHealthEntity)
}

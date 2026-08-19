package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NetPulseDao {

    // --- Main Telemetry History ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: NetPulseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<NetPulseEntity>)

    @Query("SELECT * FROM netpulse_history ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentRecords(limit: Int = 100): Flow<List<NetPulseEntity>>

    @Query("SELECT * FROM netpulse_history WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun getRecordsSince(sinceTimestamp: Long): Flow<List<NetPulseEntity>>

    @Query("SELECT * FROM netpulse_history WHERE timestamp BETWEEN :startTime AND :endTime ORDER BY timestamp ASC")
    fun getRecordsInRange(startTime: Long, endTime: Long): Flow<List<NetPulseEntity>>

    @Query("SELECT * FROM netpulse_history WHERE timestamp >= :sinceTimestamp AND connectionType = :type ORDER BY timestamp ASC")
    fun getRecordsByType(type: String, sinceTimestamp: Long): Flow<List<NetPulseEntity>>

    @Query("""
        SELECT 
            AVG(pingMs) as avgPing,
            MIN(pingMs) as minPing,
            MAX(pingMs) as maxPing,
            AVG(downloadMbps) as avgDownload,
            MAX(downloadMbps) as maxDownload,
            AVG(uploadMbps) as avgUpload,
            MAX(uploadMbps) as maxUpload,
            AVG(jitterMs) as avgJitter,
            COUNT(*) as sampleCount
        FROM netpulse_history
        WHERE timestamp >= :sinceTimestamp AND pingMs > 0
    """)
    fun getStatsSince(sinceTimestamp: Long): Flow<NetPulseStats?>

    @Query("""
        SELECT 
            AVG(pingMs) as avgPing,
            MIN(pingMs) as minPing,
            MAX(pingMs) as maxPing,
            AVG(downloadMbps) as avgDownload,
            MAX(downloadMbps) as maxDownload,
            AVG(uploadMbps) as avgUpload,
            MAX(uploadMbps) as maxUpload,
            AVG(jitterMs) as avgJitter,
            COUNT(*) as sampleCount
        FROM netpulse_history
        WHERE timestamp >= :sinceTimestamp AND connectionType = :type AND pingMs > 0
    """)
    fun getStatsByType(type: String, sinceTimestamp: Long): Flow<NetPulseStats?>

    @Query("DELETE FROM netpulse_history WHERE timestamp < :cutoffTimestamp")
    suspend fun deleteOlderThan(cutoffTimestamp: Long): Int

    @Query("DELETE FROM netpulse_history")
    suspend fun clearAll(): Int

    @Query("SELECT COUNT(*) FROM netpulse_history")
    fun getTotalCount(): Flow<Int>

    // --- Disconnection Events ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDisconnectionEvent(event: DisconnectionEventEntity): Long

    @Update
    suspend fun updateDisconnectionEvent(event: DisconnectionEventEntity)

    @Query("SELECT * FROM disconnection_events WHERE reconnectedAt IS NULL ORDER BY disconnectedAt DESC LIMIT 1")
    suspend fun getActiveDisconnection(): DisconnectionEventEntity?

    @Query("SELECT * FROM disconnection_events ORDER BY disconnectedAt DESC LIMIT :limit")
    fun getRecentDisconnections(limit: Int = 50): Flow<List<DisconnectionEventEntity>>

    @Query("SELECT * FROM disconnection_events WHERE disconnectedAt >= :sinceTimestamp ORDER BY disconnectedAt DESC")
    fun getDisconnectionsSince(sinceTimestamp: Long): Flow<List<DisconnectionEventEntity>>

    @Query("DELETE FROM disconnection_events")
    suspend fun clearAllDisconnections(): Int

    // --- Alert Rules ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlertRule(rule: AlertRuleEntity): Long

    @Update
    suspend fun updateAlertRule(rule: AlertRuleEntity)

    @Delete
    suspend fun deleteAlertRule(rule: AlertRuleEntity)

    @Query("SELECT * FROM alert_rules ORDER BY createdAt ASC")
    fun getAllAlertRules(): Flow<List<AlertRuleEntity>>

    @Query("SELECT * FROM alert_rules WHERE isEnabled = 1")
    suspend fun getEnabledAlertRules(): List<AlertRuleEntity>

    // --- Room Wi-Fi Heatmap Survey ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoomMeasurement(measurement: RoomMeasurementEntity): Long

    @Query("SELECT * FROM room_measurements ORDER BY timestamp DESC")
    fun getAllRoomMeasurements(): Flow<List<RoomMeasurementEntity>>

    @Query("DELETE FROM room_measurements WHERE id = :id")
    suspend fun deleteRoomMeasurement(id: Long)

    @Query("DELETE FROM room_measurements")
    suspend fun clearAllRoomMeasurements()

    // --- Custom Ping Targets ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomPingTarget(target: CustomPingTargetEntity): Long

    @Update
    suspend fun updateCustomPingTarget(target: CustomPingTargetEntity)

    @Delete
    suspend fun deleteCustomPingTarget(target: CustomPingTargetEntity)

    @Query("SELECT * FROM custom_ping_targets ORDER BY isDefault DESC, name ASC")
    fun getAllCustomPingTargets(): Flow<List<CustomPingTargetEntity>>

    @Query("SELECT * FROM custom_ping_targets WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultPingTarget(): CustomPingTargetEntity?

    @Query("UPDATE custom_ping_targets SET isDefault = 0")
    suspend fun clearDefaultPingTargets()

    @Query("UPDATE custom_ping_targets SET isDefault = 1 WHERE id = :id")
    suspend fun setDefaultPingTarget(id: Long)
}

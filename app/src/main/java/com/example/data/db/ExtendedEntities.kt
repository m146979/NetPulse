package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "disconnection_events")
data class DisconnectionEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val disconnectedAt: Long,
    val reconnectedAt: Long? = null,
    val durationSeconds: Long = 0,
    val previousNetworkType: String,
    val networkName: String,
    val reason: String = "Link Loss"
)

@Entity(tableName = "alert_rules")
data class AlertRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val ruleType: String, // "LATENCY_THRESHOLD", "PACKET_LOSS", "DISCONNECT", "DATA_CAP"
    val thresholdValue: Double,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "room_measurements")
data class RoomMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val roomName: String,
    val rssiDbm: Int,
    val signalLevel: Int, // 0-4
    val frequencyMhz: Int,
    val speedMbps: Double,
    val pingMs: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_ping_targets")
data class CustomPingTargetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val host: String,
    val category: String, // "GAMING", "DNS", "CLOUD", "CUSTOM"
    val isDefault: Boolean = false,
    val lastPingMs: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

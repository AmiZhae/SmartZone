
package com.smartzone.data.model

import com.google.gson.annotations.SerializedName

data class DashboardResponse(

    @SerializedName("total_events")
    val totalEvents: Int,

    @SerializedName("zone_entries")
    val zoneEntries: Int,

    @SerializedName("zone_exits")
    val zoneExits: Int,

    @SerializedName("total_all_time")
    val totalAllTime: Int,

    @SerializedName("latest_event_id")
    val latestEventId: String?
)

data class CameraStatusResponse(

    val camera: String,

    val status: String,

    @SerializedName("monitoring_active")
    val monitoringActive: Boolean,

    @SerializedName("last_seen")
    val lastSeen: String?,

    @SerializedName("zone_state")
    val zoneState: String? = null,

    @SerializedName("zone_updated_at")
    val zoneUpdatedAt: String? = null
)

data class CameraSnapshotResponse(

    @SerializedName("camera_id")
    val cameraId: String,

    @SerializedName("camera_name")
    val cameraName: String,

    @SerializedName("captured_at")
    val capturedAt: String,

    @SerializedName("image_url")
    val imageUrl: String
)

data class SecurityEventResponse(

    val id: Int,

    @SerializedName("event_id")
    val eventId: String,

    @SerializedName("event_type")
    val eventType: String,

    val timestamp: String,

    val camera: String,

    val zone: String,

    @SerializedName("object_class")
    val objectClass: String,

    val confidence: Double,

    @SerializedName("image_url")
    val imageUrl: String?,

    @SerializedName("created_at")
    val createdAt: String?
)

data class MonitoringData(
    val dashboard: DashboardResponse,
    val camera: CameraStatusResponse,
    val snapshot: CameraSnapshotResponse?,
    val events: List<SecurityEventResponse>
)

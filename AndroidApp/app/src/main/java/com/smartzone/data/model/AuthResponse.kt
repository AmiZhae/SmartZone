package com.smartzone.data.model

import com.google.gson.annotations.SerializedName

data class AuthResponse(
    val authenticated: Boolean,
    val message: String,
    val username: String,
    val role: String,
    val permissions: AuthPermissions
)

data class AuthPermissions(
    @SerializedName("read_events")
    val readEvents: Boolean,

    @SerializedName("read_camera")
    val readCamera: Boolean,

    @SerializedName("read_dashboard")
    val readDashboard: Boolean,

    @SerializedName("upload_events")
    val uploadEvents: Boolean,

    @SerializedName("upload_snapshots")
    val uploadSnapshots: Boolean
)

from django.contrib import admin

from .models import (
    SecurityEvent,
    CameraStatus,
    CameraSnapshot,
)


@admin.register(SecurityEvent)
class SecurityEventAdmin(admin.ModelAdmin):
    list_display = [
        "event_id",
        "event_type",
        "camera",
        "zone",
        "timestamp",
    ]
    list_filter = [
        "event_type",
        "camera",
        "zone",
    ]
    search_fields = [
        "event_id",
        "camera",
        "zone",
    ]
    readonly_fields = ["created_at"]


@admin.register(CameraStatus)
class CameraStatusAdmin(admin.ModelAdmin):
    list_display = [
        "camera_id",
        "camera_name",
        "monitoring_active",
        "last_seen",
    ]


@admin.register(CameraSnapshot)
class CameraSnapshotAdmin(admin.ModelAdmin):
    list_display = [
        "camera",
        "captured_at",
        "updated_at",
    ]

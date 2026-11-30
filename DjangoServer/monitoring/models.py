
from django.db import models


class SecurityEvent(models.Model):

    EVENT_TYPES = [
        ("ZONE_ENTRY", "Zone Entry"),
        ("ZONE_EXIT", "Zone Exit"),
    ]

    event_id = models.CharField(
        max_length=100,
        unique=True
    )

    event_type = models.CharField(
        max_length=20,
        choices=EVENT_TYPES
    )

    timestamp = models.DateTimeField()

    camera = models.CharField(
        max_length=100,
        default="Laptop Webcam"
    )

    zone = models.CharField(
        max_length=100,
        default="Zone A"
    )

    object_class = models.CharField(
        max_length=50,
        default="person"
    )

    confidence = models.FloatField(
        null=True,
        blank=True
    )

    image = models.ImageField(
        upload_to="security_events/%Y/%m/%d/"
    )

    created_at = models.DateTimeField(
        auto_now_add=True
    )

    class Meta:
        ordering = ["-timestamp"]

    def __str__(self):
        return f"{self.event_type} - {self.camera}"


# ============================================================
# CAMERA STATUS AND ZONE OCCUPANCY
# ============================================================

class CameraStatus(models.Model):

    ZONE_STATES = [
        ("UNKNOWN", "Unknown"),
        ("CLEAR", "Clear"),
        ("OCCUPIED", "Occupied"),
    ]

    camera_id = models.CharField(
        max_length=100,
        unique=True
    )

    camera_name = models.CharField(
        max_length=100
    )

    monitoring_active = models.BooleanField(
        default=False
    )

    last_seen = models.DateTimeField(
        null=True,
        blank=True
    )

    zone_state = models.CharField(
        max_length=20,
        choices=ZONE_STATES,
        default="UNKNOWN"
    )

    zone_updated_at = models.DateTimeField(
        null=True,
        blank=True
    )

    def __str__(self):
        return self.camera_name


# ============================================================
# CAMERA SNAPSHOT
# ============================================================

class CameraSnapshot(models.Model):

    camera = models.OneToOneField(
        CameraStatus,
        on_delete=models.CASCADE,
        related_name="snapshot"
    )

    image = models.ImageField(
        upload_to="camera_snapshots/"
    )

    captured_at = models.DateTimeField()

    updated_at = models.DateTimeField(
        auto_now=True
    )

    def __str__(self):
        return f"Snapshot - {self.camera.camera_name}"

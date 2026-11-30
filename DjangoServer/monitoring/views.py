
import logging

from uuid import uuid4

from django.http import FileResponse, Http404
from django.db import transaction
from django.urls import reverse
from django.utils import timezone

from rest_framework import (
    generics,
    serializers,
    status,
)

from rest_framework.decorators import (
    api_view,
    permission_classes,
)

from rest_framework.response import Response

from .models import (
    SecurityEvent,
    CameraStatus,
    CameraSnapshot,
)

from .serializers import SecurityEventSerializer

from .permissions import (
    SmartZonePermission,
    AndroidLoginPermission,
)


logger = logging.getLogger(__name__)


# ============================================================
# CONFIGURATION
# ============================================================

CAMERA_OFFLINE_SECONDS = 30
ZONE_STATE_STALE_SECONDS = 20
MAX_FUTURE_CLOCK_SKEW_SECONDS = 5

VALID_ZONE_STATES = {
    "UNKNOWN",
    "CLEAR",
    "OCCUPIED",
}


# ============================================================
# ZONE STATE UTILITIES
# ============================================================

def is_camera_online(camera, now=None):

    if camera is None:
        return False

    if camera.last_seen is None:
        return False

    if not camera.monitoring_active:
        return False

    if now is None:
        now = timezone.now()

    seconds_since_heartbeat = (
        now - camera.last_seen
    ).total_seconds()

    return (
        0 <= seconds_since_heartbeat
        <= CAMERA_OFFLINE_SECONDS
    )


def get_effective_zone_state(camera, now=None):

    if now is None:
        now = timezone.now()

    if not is_camera_online(camera, now):
        return "UNKNOWN"

    if camera.zone_state not in VALID_ZONE_STATES:
        return "UNKNOWN"

    if camera.zone_state == "UNKNOWN":
        return "UNKNOWN"

    if camera.zone_updated_at is None:
        return "UNKNOWN"

    observation_age = (
        now - camera.zone_updated_at
    ).total_seconds()

    if observation_age < -MAX_FUTURE_CLOCK_SKEW_SECONDS:
        return "UNKNOWN"

    if observation_age >= ZONE_STATE_STALE_SECONDS:
        return "UNKNOWN"

    return camera.zone_state


# ============================================================
# SECURITY KEY AUTHENTICATION
# ============================================================

@api_view(["POST"])
@permission_classes([AndroidLoginPermission])
def verify_security_key(request):

    response = Response({
        "authenticated": True,
        "message": "Authentication successful.",
        "username": request.user.get_username(),
        "role": "VIEWER",
        "permissions": {
            "read_events": True,
            "read_camera": True,
            "read_dashboard": True,
            "upload_events": False,
            "upload_snapshots": False,
        }
    })

    response["Cache-Control"] = "no-store"

    return response


# ============================================================
# SECURITY EVENTS
# ============================================================

class SecurityEventListCreateView(
    generics.ListCreateAPIView
):

    queryset = SecurityEvent.objects.all()

    serializer_class = SecurityEventSerializer

    permission_classes = [SmartZonePermission]

    def create(self, request, *args, **kwargs):

        event_id = request.data.get("event_id")

        if event_id and SecurityEvent.objects.filter(
            event_id=event_id
        ).exists():

            return Response(
                {
                    "message": "Event already exists.",
                    "event_id": event_id
                },
                status=status.HTTP_200_OK
            )

        return super().create(
            request,
            *args,
            **kwargs
        )


class SecurityEventDetailView(
    generics.RetrieveAPIView
):

    queryset = SecurityEvent.objects.all()

    serializer_class = SecurityEventSerializer

    permission_classes = [SmartZonePermission]


@api_view(["GET"])
def latest_event(request):

    event = SecurityEvent.objects.first()

    if event is None:

        return Response(
            {"message": "No events available."},
            status=status.HTTP_404_NOT_FOUND
        )

    serializer = SecurityEventSerializer(
        event,
        context={"request": request}
    )

    return Response(serializer.data)


# ============================================================
# PROTECTED EVENT IMAGE
# ============================================================

@api_view(["GET"])
def event_image(request, pk):

    event = SecurityEvent.objects.filter(
        pk=pk
    ).first()

    if event is None or not event.image:
        raise Http404("Evidence image not found.")

    try:

        image_file = event.image.open("rb")

    except (FileNotFoundError, OSError):

        raise Http404(
            "Evidence image file is missing."
        )

    response = FileResponse(image_file)

    response["Cache-Control"] = "private, no-store"

    response["X-Content-Type-Options"] = "nosniff"

    return response


# ============================================================
# DASHBOARD
# ============================================================

@api_view(["GET"])
def dashboard(request):

    today = timezone.localdate()

    events_today = SecurityEvent.objects.filter(
        timestamp__date=today
    )

    latest = SecurityEvent.objects.first()

    return Response({

        "total_events": events_today.count(),

        "zone_entries": events_today.filter(
            event_type="ZONE_ENTRY"
        ).count(),

        "zone_exits": events_today.filter(
            event_type="ZONE_EXIT"
        ).count(),

        "total_all_time":
            SecurityEvent.objects.count(),

        "latest_event_id": (
            latest.event_id if latest else None
        )
    })


# ============================================================
# CAMERA HEARTBEAT VALIDATION
# ============================================================

class CameraHeartbeatSerializer(
    serializers.Serializer
):

    camera_id = serializers.CharField(
        max_length=100,
        default="webcam_01"
    )

    camera_name = serializers.CharField(
        max_length=100,
        default="Laptop Webcam"
    )

    monitoring_active = serializers.BooleanField(
        default=True
    )

    zone_state = serializers.ChoiceField(
        choices=[
            "UNKNOWN",
            "CLEAR",
            "OCCUPIED",
        ],
        default="UNKNOWN"
    )

    zone_updated_at = serializers.DateTimeField(
        required=False,
        allow_null=True,
        default=None
    )

    def validate_monitoring_active(self, value):

        raw_value = self.initial_data.get(
            "monitoring_active",
            True
        )

        if not isinstance(raw_value, bool):

            raise serializers.ValidationError(
                "monitoring_active must be boolean."
            )

        return value

    def validate(self, attrs):

        active = attrs["monitoring_active"]

        zone_state = attrs["zone_state"]

        zone_updated_at = attrs.get(
            "zone_updated_at"
        )

        # Stopped monitoring must always be UNKNOWN.
        if not active:

            attrs["zone_state"] = "UNKNOWN"

            attrs["zone_updated_at"] = None

            return attrs

        # A confirmed state requires an observation time.
        if (
            zone_state in ("CLEAR", "OCCUPIED")
            and zone_updated_at is None
        ):

            raise serializers.ValidationError({
                "zone_updated_at":
                    "An observation timestamp is required "
                    "for CLEAR or OCCUPIED."
            })

        # Reject timestamps too far in the future.
        if zone_updated_at is not None:

            observation_age = (
                timezone.now() - zone_updated_at
            ).total_seconds()

            if (
                observation_age
                < -MAX_FUTURE_CLOCK_SKEW_SECONDS
            ):

                raise serializers.ValidationError({
                    "zone_updated_at":
                        "Observation timestamp is in the future."
                })

        return attrs


# ============================================================
# CAMERA HEARTBEAT
# ============================================================

@api_view(["POST"])
@permission_classes([SmartZonePermission])
def camera_heartbeat(request):

    serializer = CameraHeartbeatSerializer(
        data=request.data
    )

    serializer.is_valid(
        raise_exception=True
    )

    data = serializer.validated_data

    now = timezone.now()

    zone_state = data["zone_state"]

    zone_updated_at = data.get(
        "zone_updated_at"
    )

    # Do not store an outdated observation
    # as a currently confirmed zone state.
    if zone_updated_at is not None:

        observation_age = (
            now - zone_updated_at
        ).total_seconds()

        if observation_age >= ZONE_STATE_STALE_SECONDS:

            zone_state = "UNKNOWN"

    camera, created = (
        CameraStatus.objects.update_or_create(
            camera_id=data["camera_id"],
            defaults={
                "camera_name": data["camera_name"],

                "monitoring_active":
                    data["monitoring_active"],

                "last_seen": now,

                "zone_state": zone_state,

                "zone_updated_at": zone_updated_at,
            }
        )
    )

    response = Response({

        "message": "Heartbeat received",

        "camera_id": camera.camera_id,

        "monitoring_active":
            camera.monitoring_active,

        "zone_state":
            get_effective_zone_state(camera),

        "zone_updated_at": (
            camera.zone_updated_at.isoformat()
            if camera.zone_updated_at
            else None
        )
    })

    response["Cache-Control"] = "no-store"

    return response


# ============================================================
# CAMERA STATUS
# ============================================================

@api_view(["GET"])
@permission_classes([SmartZonePermission])
def camera_status(request):

    camera = CameraStatus.objects.filter(
        camera_id="webcam_01"
    ).first()

    if camera is None or camera.last_seen is None:

        response = Response({

            "camera": "Laptop Webcam",

            "status": "OFFLINE",

            "monitoring_active": False,

            "last_seen": None,

            "zone_state": "UNKNOWN",

            "zone_updated_at": None
        })

        response["Cache-Control"] = "no-store"

        return response

    now = timezone.now()

    online = is_camera_online(
        camera,
        now
    )

    effective_zone_state = get_effective_zone_state(
        camera,
        now
    )

    response = Response({

        "camera": camera.camera_name,

        "status": (
            "ONLINE" if online else "OFFLINE"
        ),

        "monitoring_active": online,

        "last_seen":
            camera.last_seen.isoformat(),

        "zone_state": effective_zone_state,

        "zone_updated_at": (
            camera.zone_updated_at.isoformat()
            if camera.zone_updated_at
            else None
        )
    })

    response["Cache-Control"] = "no-store"

    return response


# ============================================================
# CAMERA SNAPSHOT UPLOAD
# ============================================================

@api_view(["POST"])
def camera_snapshot_upload(request):

    camera_id = request.data.get(
        "camera_id",
        "webcam_01"
    )

    camera_name = request.data.get(
        "camera_name",
        "Laptop Webcam"
    )

    image = request.FILES.get("image")

    if image is None:

        return Response(
            {"error": "Snapshot image is required."},
            status=status.HTTP_400_BAD_REQUEST
        )

    # Limit snapshot size to 5 MB.
    if image.size > 5 * 1024 * 1024:

        return Response(
            {"error": "Snapshot exceeds 5 MB."},
            status=status.HTTP_400_BAD_REQUEST
        )

    # Validate the uploaded image.
    image_validator = serializers.ImageField()

    image = image_validator.run_validation(image)

    if getattr(image.image, "format", None) != "JPEG":

        return Response(
            {"error": "Snapshot must be a JPEG image."},
            status=status.HTTP_400_BAD_REQUEST
        )

    image.seek(0)

    camera, created = CameraStatus.objects.get_or_create(
        camera_id=camera_id,
        defaults={
            "camera_name": camera_name,
            "monitoring_active": False
        }
    )

    old_image_name = None

    # Save new image before removing old image.
    with transaction.atomic():

        snapshot, created = (
            CameraSnapshot.objects.select_for_update()
            .get_or_create(
                camera=camera,
                defaults={
                    "captured_at": timezone.now()
                }
            )
        )

        if snapshot.image:
            old_image_name = snapshot.image.name

        storage = snapshot.image.storage

        filename = f"snapshot_{uuid4().hex}.jpg"

        snapshot.image.save(
            filename,
            image,
            save=False
        )

        snapshot.captured_at = timezone.now()

        snapshot.save()

        new_image_name = snapshot.image.name

    # Delete previous image after database update.
    if (
        old_image_name
        and old_image_name != new_image_name
    ):

        try:

            storage.delete(old_image_name)

        except OSError:

            logger.warning(
                "Unable to remove old snapshot.",
                exc_info=True
            )

    return Response({

        "message": "Snapshot uploaded successfully.",

        "camera_id": camera.camera_id,

        "captured_at":
            snapshot.captured_at.isoformat()
    })


# ============================================================
# LATEST CAMERA SNAPSHOT
# ============================================================

@api_view(["GET"])
def camera_snapshot_latest(request):

    camera_id = request.query_params.get(
        "camera_id",
        "webcam_01"
    )

    snapshot = CameraSnapshot.objects.filter(
        camera__camera_id=camera_id
    ).first()

    if snapshot is None or not snapshot.image:

        return Response(
            {"message": "No snapshot available."},
            status=status.HTTP_404_NOT_FOUND
        )

    image_path = reverse(
        "camera-snapshot-image"
    )

    response = Response({

        "camera_id":
            snapshot.camera.camera_id,

        "camera_name":
            snapshot.camera.camera_name,

        "captured_at":
            snapshot.captured_at.isoformat(),

        "image_url": request.build_absolute_uri(
            image_path
            + "?"
            + request.query_params.urlencode()
        )
    })

    response["Cache-Control"] = "no-store"

    return response


# ============================================================
# PROTECTED CAMERA SNAPSHOT IMAGE
# ============================================================

@api_view(["GET"])
def camera_snapshot_image(request):

    camera_id = request.query_params.get(
        "camera_id",
        "webcam_01"
    )

    snapshot = CameraSnapshot.objects.filter(
        camera__camera_id=camera_id
    ).first()

    if snapshot is None or not snapshot.image:

        raise Http404(
            "Camera snapshot not found."
        )

    try:

        image_file = snapshot.image.open("rb")

    except (FileNotFoundError, OSError):

        raise Http404(
            "Snapshot image file is missing."
        )

    response = FileResponse(
        image_file,
        content_type="image/jpeg"
    )

    response["Cache-Control"] = "private, no-store"

    response["X-Content-Type-Options"] = "nosniff"

    return response

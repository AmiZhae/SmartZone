
from django.urls import path

from .views import (
    verify_security_key,
    SecurityEventListCreateView,
    SecurityEventDetailView,
    latest_event,
    event_image,
    dashboard,
    camera_status,
    camera_heartbeat,
    camera_snapshot_upload,
    camera_snapshot_latest,
    camera_snapshot_image,
)

from .history_views import event_history


urlpatterns = [

    # Authentication
    path(
        "auth/verify/",
        verify_security_key,
        name="auth-verify"
    ),

    # Security events
    path(
        "events/",
        SecurityEventListCreateView.as_view(),
        name="event-list-create"
    ),

    path(
        "events/latest/",
        latest_event,
        name="latest-event"
    ),

    path(
        "events/<int:pk>/",
        SecurityEventDetailView.as_view(),
        name="event-detail"
    ),

    path(
        "events/<int:pk>/image/",
        event_image,
        name="event-image"
    ),

    path(
        "events/history/",
        event_history,
        name="event-history"
    ),

    # Dashboard
    path(
        "dashboard/",
        dashboard,
        name="dashboard"
    ),

    # Camera status
    path(
        "cameras/status/",
        camera_status,
        name="camera-status"
    ),

    path(
        "cameras/heartbeat/",
        camera_heartbeat,
        name="camera-heartbeat"
    ),

    # Camera snapshot
    path(
        "cameras/snapshot/upload/",
        camera_snapshot_upload,
        name="camera-snapshot-upload"
    ),

    path(
        "cameras/snapshot/latest/",
        camera_snapshot_latest,
        name="camera-snapshot-latest"
    ),

    path(
        "cameras/snapshot/image/",
        camera_snapshot_image,
        name="camera-snapshot-image"
    ),
]

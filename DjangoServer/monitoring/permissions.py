
from rest_framework.permissions import BasePermission, SAFE_METHODS


EDGE_GROUP = "SmartZone Edge"
VIEWER_GROUP = "SmartZone Viewer"


def is_edge_user(user):
    return (
        user.is_authenticated
        and (
            user.is_superuser
            or user.groups.filter(name=EDGE_GROUP).exists()
        )
    )


def is_viewer_user(user):
    return (
        user.is_authenticated
        and user.groups.filter(name=VIEWER_GROUP).exists()
    )


class SmartZonePermission(BasePermission):

    message = "You do not have permission to perform this action."

    def has_permission(self, request, view):

        if not request.user.is_authenticated:
            return False

        if is_edge_user(request.user):
            return True

        if is_viewer_user(request.user):
            return request.method in SAFE_METHODS

        return False


class AndroidLoginPermission(BasePermission):

    message = "This security key is not authorized for Android access."

    def has_permission(self, request, view):

        return is_viewer_user(request.user)

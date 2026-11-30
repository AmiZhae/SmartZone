
from datetime import datetime, time, timedelta

from django.db.models import Count, Q
from django.utils import timezone
from django.utils.dateparse import parse_date

from rest_framework.decorators import (
    api_view,
    permission_classes
)

from rest_framework.exceptions import ValidationError

from .models import SecurityEvent
from .serializers import SecurityEventSerializer
from .permissions import SmartZonePermission
from .pagination import SecurityEventPagination


# =========================================
# DATE VALIDATION
# =========================================

def validate_date(value, field_name):

    if not value:
        return None

    try:

        parsed = parse_date(value)

    except (ValueError, TypeError):

        parsed = None

    if parsed is None:

        raise ValidationError({
            field_name: "Use YYYY-MM-DD format."
        })

    return parsed


# =========================================
# PAGINATED EVENT HISTORY
# =========================================

@api_view(["GET"])
@permission_classes([SmartZonePermission])
def event_history(request):

    queryset = SecurityEvent.objects.all()


    # =====================================
    # READ QUERY PARAMETERS
    # =====================================

    event_type = request.query_params.get(
        "event_type",
        "ALL"
    ).strip().upper()

    sort_order = request.query_params.get(
        "sort",
        "newest"
    ).strip().lower()

    start_date = validate_date(
        request.query_params.get("start_date"),
        "start_date"
    )

    end_date = validate_date(
        request.query_params.get("end_date"),
        "end_date"
    )


    # =====================================
    # VALIDATE EVENT TYPE
    # =====================================

    valid_event_types = {
        "ALL",
        "ZONE_ENTRY",
        "ZONE_EXIT"
    }

    if event_type not in valid_event_types:

        raise ValidationError({
            "event_type": (
                "Use ALL, ZONE_ENTRY or ZONE_EXIT."
            )
        })


    # =====================================
    # VALIDATE SORT ORDER
    # =====================================

    if sort_order not in {"newest", "oldest"}:

        raise ValidationError({
            "sort": "Use newest or oldest."
        })


    # =====================================
    # VALIDATE DATE RANGE
    # =====================================

    if (
        start_date is not None
        and end_date is not None
        and start_date > end_date
    ):

        raise ValidationError({
            "date_range": (
                "Start date cannot be after end date."
            )
        })


    # =====================================
    # FILTER BY EVENT TYPE
    # =====================================

    if event_type != "ALL":

        queryset = queryset.filter(
            event_type=event_type
        )


    # =====================================
    # FILTER BY DATE
    # =====================================

    current_timezone = timezone.get_current_timezone()

    if start_date is not None:

        start_datetime = timezone.make_aware(

            datetime.combine(
                start_date,
                time.min
            ),

            current_timezone
        )

        queryset = queryset.filter(
            timestamp__gte=start_datetime
        )

    if end_date is not None:

        try:

            next_date = end_date + timedelta(days=1)

        except OverflowError:

            raise ValidationError({
                "end_date": "End date is too large."
            })

        end_datetime = timezone.make_aware(

            datetime.combine(
                next_date,
                time.min
            ),

            current_timezone
        )

        queryset = queryset.filter(
            timestamp__lt=end_datetime
        )


    # =====================================
    # CALCULATE FILTERED STATISTICS
    # =====================================

    statistics = queryset.aggregate(

        total_events=Count("id"),

        zone_entries=Count(
            "id",
            filter=Q(event_type="ZONE_ENTRY")
        ),

        zone_exits=Count(
            "id",
            filter=Q(event_type="ZONE_EXIT")
        )
    )


    # =====================================
    # SORT EVENTS
    # =====================================

    if sort_order == "oldest":

        queryset = queryset.order_by(
            "timestamp",
            "id"
        )

    else:

        queryset = queryset.order_by(
            "-timestamp",
            "-id"
        )


    # =====================================
    # PAGINATE RESULTS
    # =====================================

    paginator = SecurityEventPagination()

    page = paginator.paginate_queryset(
        queryset,
        request
    )


    # =====================================
    # SERIALIZE CURRENT PAGE
    # =====================================

    serializer = SecurityEventSerializer(

        page,

        many=True,

        context={
            "request": request
        }
    )


    # =====================================
    # BUILD RESPONSE
    # =====================================

    response = paginator.get_paginated_response(
        serializer.data
    )

    response.data["statistics"] = statistics

    response.data["filters"] = {

        "event_type": event_type,

        "sort": sort_order,

        "start_date": (
            start_date.isoformat()
            if start_date
            else None
        ),

        "end_date": (
            end_date.isoformat()
            if end_date
            else None
        ),

        "timezone": str(current_timezone)
    }

    response["Cache-Control"] = (
        "no-store, private"
    )

    return response

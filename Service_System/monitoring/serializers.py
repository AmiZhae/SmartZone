
from django.urls import reverse
from rest_framework import serializers

from .models import SecurityEvent


class SecurityEventSerializer(serializers.ModelSerializer):

    image = serializers.ImageField(write_only=True)
    image_url = serializers.SerializerMethodField()

    class Meta:
        model = SecurityEvent

        fields = [
            "id",
            "event_id",
            "event_type",
            "timestamp",
            "camera",
            "zone",
            "object_class",
            "confidence",
            "image",
            "image_url",
            "created_at",
        ]

        read_only_fields = [
            "id",
            "image_url",
            "created_at",
        ]

    def get_image_url(self, obj):

        if not obj.image:
            return None

        image_path = reverse(
            "event-image",
            kwargs={"pk": obj.pk}
        )

        request = self.context.get("request")

        if request:
            return request.build_absolute_uri(image_path)

        return image_path

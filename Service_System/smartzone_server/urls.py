from django.contrib import admin
from django.urls import path, include
from django.views.generic import TemplateView


urlpatterns = [

    # SmartZone Landing Page
    path(
        "",
        TemplateView.as_view(template_name="home.html"),
        name="home"
    ),

    # Django Administration
    path(
        "admin/",
        admin.site.urls
    ),

    # SmartZone REST API
    path(
        "api/",
        include("monitoring.urls")
    ),

]
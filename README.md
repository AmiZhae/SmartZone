# SmartZone AI

### Intelligent Event-Based Restricted Zone Monitoring System

![Python](https://img.shields.io/badge/Python-3.12-blue)
![YOLOv5](https://img.shields.io/badge/AI-YOLOv5-green)
![Django](https://img.shields.io/badge/Backend-Django-darkgreen)
![Kotlin](https://img.shields.io/badge/Android-Kotlin-purple)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-blue)
![Status](https://img.shields.io/badge/Status-In%20Development-orange)

SmartZone AI is an intelligent security monitoring system that combines
real-time person detection, virtual restricted zone monitoring,
event-based evidence collection, a Django REST API, and a native
Android application.

The system detects when a person enters or exits a user-defined
restricted zone and records meaningful security events instead of
continuously generating detection records for every camera frame.

This project was developed as a university final-term project.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Problem Statement](#problem-statement)
- [Project Objectives](#project-objectives)
- [System Architecture](#system-architecture)
- [Key Features](#key-features)
- [Technology Stack](#technology-stack)
- [Repository Structure](#repository-structure)
- [System Requirements](#system-requirements)
- [Installation and Setup](#installation-and-setup)
- [Environment Variables](#environment-variables)
- [REST API Endpoints](#rest-api-endpoints)
- [Authentication and Security](#authentication-and-security)
- [Event Detection Algorithm](#event-detection-algorithm)
- [Android Application](#android-application)
- [Cloud Deployment](#cloud-deployment)
- [Experimental Evaluation](#experimental-evaluation)
- [Testing and Verification](#testing-and-verification)
- [Current Limitations](#current-limitations)
- [Development Progress](#development-progress)
- [External Components and Licensing](#external-components-and-licensing)
- [Author](#author)

---

## Project Overview

SmartZone AI consists of three interconnected systems:

1. Edge System
2. Service System
3. Client System

The Edge System performs person detection using YOLOv5 and monitors
a configurable virtual restricted zone through a webcam.

The Service System receives security events, camera heartbeats,
and monitoring snapshots through authenticated REST APIs.

The Client System provides a native Android interface for remotely
monitoring camera status, restricted zone occupancy, security events,
and captured evidence.

The project focuses on a single-camera, single-zone monitoring
environment.

---

## Problem Statement

Conventional camera monitoring systems often require continuous
human observation to identify security incidents.

Basic object detection systems can detect the presence of a person,
but person detection alone does not necessarily indicate that a
restricted area has been entered.

Detection instability, temporary occlusion, and movement near a
restricted zone boundary can also produce unnecessary or repeated
detection events.

SmartZone AI addresses these problems by combining person detection
with virtual zone monitoring and temporal event stabilization.

Instead of treating every detected person as a security incident,
the system generates meaningful events when restricted zone
occupancy changes.

The effectiveness of this approach will be evaluated experimentally
against a basic object detection and change detection system.

---

## Project Objectives

- Detect people in real time using YOLOv5.
- Allow users to configure a virtual restricted zone.
- Identify restricted zone entry and exit events.
- Reduce unnecessary event generation caused by unstable detection.
- Capture photographic evidence of security events.
- Transfer monitoring data through authenticated REST APIs.
- Store and retrieve security event records.
- Provide remote monitoring through a native Android application.
- Monitor camera connectivity and restricted zone occupancy.
- Deploy the Service System to a cloud hosting environment.
- Evaluate system performance through controlled experiments.

---

## System Architecture

```mermaid
flowchart TD
    A[Webcam] --> B[YOLOv5 Person Detection]
    B --> C[Virtual Restricted Zone]
    C --> D[Zone State and Event Stabilization]
    D --> E[Security Event Generation]
    D --> F[Camera Heartbeat]
    B --> G[Annotated Camera Snapshot]

    E --> H[Django REST API]
    F --> H
    G --> H

    H --> I[(SQLite Database)]
    H --> J[Protected Image Storage]

    K[Android Application] <-->|Authenticated REST API| H

    K --> L[Dashboard]
    K --> M[Camera Monitoring]
    K --> N[Event History]
    K --> O[Event Details]
    K --> P[Settings]
```

### Edge System

The Edge System runs locally on a computer connected to a webcam.

Responsibilities:

- Capture camera frames.
- Perform YOLOv5 person detection.
- Determine whether a detected person is inside the restricted zone.
- Stabilize restricted zone entry and exit decisions.
- Capture security event evidence.
- Maintain local event records.
- Upload security events.
- Send periodic camera heartbeats.
- Upload annotated camera snapshots.

### Service System

The Service System is implemented using Django and Django REST
Framework.

Responsibilities:

- Authenticate API requests.
- Receive security event uploads.
- Store security event metadata.
- Store captured evidence images.
- Maintain camera connectivity information.
- Maintain restricted zone occupancy information.
- Provide dashboard statistics.
- Provide filtered and paginated event history.
- Serve protected evidence images.
- Provide the latest camera monitoring snapshot.

### Client System

The Client System is a native Android application developed using
Kotlin and Jetpack Compose.

Responsibilities:

- Authenticate users using a security key.
- Display monitoring statistics.
- Display camera connectivity and zone occupancy.
- Display periodically refreshed camera snapshots.
- Retrieve and filter security event history.
- Display detailed security event information.
- Provide a full-screen evidence viewer.
- Manage application settings and connection diagnostics.

---

## Key Features

### 1. Real-Time Person Detection

SmartZone AI uses a pretrained YOLOv5s model to detect people
from webcam frames.

The monitoring system focuses on the person class from the
COCO object detection dataset.

### 2. Virtual Restricted Zone

Users can define a rectangular restricted zone directly within
the camera monitoring window.

The center point of a detected person's bounding box is used
to determine whether that person is inside the restricted zone.

The zone configuration is stored locally and can be reused
when the monitoring system is restarted.

### 3. Restricted Zone Entry and Exit Detection

The system generates two primary security event types:

| Event Type | Description                                       |
| ---------- | ------------------------------------------------- |
| ZONE_ENTRY | A confirmed transition into the restricted zone   |
| ZONE_EXIT  | A confirmed transition out of the restricted zone |

Events represent changes in zone occupancy rather than
individual person identities.

### 4. Temporal Event Stabilization

The system applies temporal confirmation to reduce unnecessary
events caused by unstable detections.

Current default configuration:

| Parameter                      | Default Value        |
| ------------------------------ | -------------------- |
| Entry confirmation             | 5 consecutive frames |
| Exit confirmation              | 2 seconds            |
| Detection confidence threshold | 0.45                 |

Entry confirmation requires consistent detection inside
the restricted zone.

Exit confirmation requires the restricted zone to remain
unoccupied for a specified duration.

These values are initial implementation parameters.
Their effectiveness will be evaluated through experiments.

### 5. Security Event Evidence

Each generated security event can contain:

- Unique event identifier.
- Event type.
- Event timestamp.
- Camera identifier.
- Restricted zone identifier.
- Detected object class.
- Detection confidence.
- Captured evidence image.

Event records are maintained locally and uploaded to the
Service System.

### 6. Reliable Event Upload

Security event uploads are handled separately from the main
camera detection process.

The system maintains local event records and retries
unsuccessful uploads.

Unique event identifiers help prevent duplicate event records
during repeated upload attempts.

### 7. Camera Connectivity Monitoring

The Edge System periodically sends heartbeat requests
to the Service System.

| Parameter                | Default Value |
| ------------------------ | ------------- |
| Heartbeat interval       | 10 seconds    |
| Camera offline threshold | 30 seconds    |

The Android application displays whether the camera is
online or offline.

### 8. Restricted Zone Occupancy Monitoring

The restricted zone supports three occupancy states:

| State    | Description                                       |
| -------- | ------------------------------------------------- |
| CLEAR    | No confirmed person inside the restricted zone    |
| OCCUPIED | A person is confirmed inside the restricted zone  |
| UNKNOWN  | Occupancy cannot currently be determined reliably |

Stale or unavailable monitoring information is treated
as UNKNOWN rather than incorrectly reporting a safe zone.

### 9. Remote Camera Monitoring

The Edge System periodically uploads annotated JPEG snapshots.

The Android application retrieves the latest available snapshot
through authenticated REST APIs.

The default snapshot upload interval is approximately 5 seconds.

This feature provides near-real-time snapshot monitoring.
It is not continuous video streaming.

### 10. Security Event History

The Android application supports:

- Paginated event retrieval.
- Entry and exit event filtering.
- Date range filtering.
- Newest and oldest sorting.
- Event statistics.
- Evidence thumbnails.
- Detailed event inspection.

### 11. Full-Screen Evidence Viewer

Users can inspect stored security evidence through an
authenticated full-screen image viewer.

Supported features include:

- Original stored evidence resolution.
- Pinch-to-zoom.
- Image panning.
- Zoom controls.
- Reset zoom.
- Retry failed image requests.

### 12. Application Settings

The Android application provides:

- Account and session information.
- Permission information.
- Connection diagnostics.
- Configurable monitoring refresh intervals.
- Evidence thumbnail cache management.
- Secure logout.

---

## Technology Stack

### Edge System

| Technology | Purpose                               |
| ---------- | ------------------------------------- |
| Python     | Main application programming language |
| YOLOv5     | Person detection                      |
| PyTorch    | Deep learning inference               |
| OpenCV     | Camera capture and image processing   |
| NumPy      | Numerical and image operations        |
| Requests   | HTTP communication                    |
| JSON       | Local configuration and event records |
| Threading  | Background uploads and monitoring     |

### Service System

| Technology            | Purpose                         |
| --------------------- | ------------------------------- |
| Python                | Backend programming language    |
| Django                | Web application framework       |
| Django REST Framework | REST API implementation         |
| SQLite                | Database management             |
| Pillow                | Image processing and validation |
| Token Authentication  | API authentication              |
| PythonAnywhere        | Planned cloud hosting           |

### Client System

| Technology        | Purpose                      |
| ----------------- | ---------------------------- |
| Kotlin            | Native Android development   |
| Jetpack Compose   | Declarative user interface   |
| Android ViewModel | UI state management          |
| Kotlin Coroutines | Asynchronous operations      |
| StateFlow         | Reactive state management    |
| Retrofit          | REST API communication       |
| OkHttp            | HTTP networking              |
| Gson              | JSON serialization           |
| SharedPreferences | Local monitoring preferences |
| LruCache          | Evidence thumbnail caching   |

---

## Repository Structure

```text
SmartZone/
│
├── EdgeSystem/
│   ├── main.py
│   ├── config.json
│   ├── event_uploader.py
│   ├── snapshot_uploader.py
│   ├── zone_state.py
│   └── yolov5/
│
├── DjangoServer/
│   ├── manage.py
│   ├── requirements.txt
│   ├── smartzone_server/
│   │   ├── settings.py
│   │   ├── urls.py
│   │   ├── asgi.py
│   │   └── wsgi.py
│   └── monitoring/
│       ├── migrations/
│       ├── admin.py
│       ├── models.py
│       ├── serializers.py
│       ├── permissions.py
│       ├── pagination.py
│       ├── history_views.py
│       ├── urls.py
│       ├── views.py
│       └── tests.py
│
├── AndroidApp/
│   ├── app/
│   │   └── src/
│   │       └── main/
│   │           ├── java/com/smartzone/
│   │           │   ├── data/
│   │           │   ├── ui/
│   │           │   ├── viewmodel/
│   │           │   └── MainActivity.kt
│   │           ├── res/
│   │           └── AndroidManifest.xml
│   ├── gradle/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradlew
│   └── gradlew.bat
│
├── .gitignore
└── README.md
```

Local virtual environments, databases, private evidence images,
model weights, credentials, and generated build files are
excluded from version control.

---

## System Requirements

### Edge System

- Python 3.12.
- Computer with a compatible webcam.
- PyTorch-compatible CPU or GPU.
- Internet or local network connection.
- Sufficient storage for captured evidence.
- YOLOv5s pretrained model weights.

### Service System

- Python environment compatible with the pinned dependencies.
- Django and Django REST Framework.
- SQLite database.
- Writable evidence storage.
- Network access.

### Client System

- Android Studio.
- Compatible Android SDK and JDK.
- Android smartphone or emulator.
- Network access to the Django Service System.

The exact Android build requirements are defined in the
Gradle configuration files.

---

## Installation and Setup

The following instructions use Windows PowerShell.

### 1. Obtain the Project

Clone the SmartZone AI repository once its GitHub URL
has been published.

```powershell
git clone https://github.com/AmiZhae/SmartZone-AI.git
cd SmartZone-AI
```

The repository URL is planned and will be verified after
the initial GitHub publication.

### 2. Django Service System Setup

Navigate to the Django directory:

```powershell
cd DjangoServer
```

Create a virtual environment:

```powershell
py -3.12 -m venv .venv
```

Activate the environment:

```powershell
.\.venv\Scripts\Activate.ps1
```

Install dependencies:

```powershell
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
```

Configure local environment variables:

```powershell
$env:SMARTZONE_SECRET_KEY = (
    python -c "from django.core.management.utils import get_random_secret_key; print(get_random_secret_key())"
)

$env:SMARTZONE_DEBUG = "True"

$env:SMARTZONE_ALLOWED_HOSTS = "localhost,127.0.0.1,10.0.2.2"
```

For a physical Android device, add the computer's local
IPv4 address to SMARTZONE_ALLOWED_HOSTS.

Use a persistent, securely stored secret key for an
existing deployment instead of generating a new key
every time the server starts.

Apply database migrations:

```powershell
python manage.py migrate
```

Create an administrator account:

```powershell
python manage.py createsuperuser
```

Verify the Django configuration:

```powershell
python manage.py check
```

### 3. Configure API Accounts

SmartZone AI separates Edge System upload permissions
from Android viewer permissions.

Open the Django shell:

```powershell
python manage.py shell
```

Create the required permission groups:

```python
from django.contrib.auth.models import Group

edge_group, _ = Group.objects.get_or_create(
    name="SmartZone Edge"
)

viewer_group, _ = Group.objects.get_or_create(
    name="SmartZone Viewer"
)
```

Create dedicated accounts:

```python
from django.contrib.auth import get_user_model
from rest_framework.authtoken.models import Token
from getpass import getpass

User = get_user_model()

edge_user, _ = User.objects.get_or_create(
    username="smartzone_edge"
)

edge_user.set_password(
    getpass("Edge account password: ")
)

edge_user.save()
edge_user.groups.add(edge_group)

viewer_user, _ = User.objects.get_or_create(
    username="smartzone_android"
)

viewer_user.set_password(
    getpass("Viewer account password: ")
)

viewer_user.save()
viewer_user.groups.add(viewer_group)
```

Generate authentication tokens:

```python
edge_token, _ = Token.objects.get_or_create(
    user=edge_user
)

viewer_token, _ = Token.objects.get_or_create(
    user=viewer_user
)

print("Edge token:", edge_token.key)
print("Viewer token:", viewer_token.key)
```

Store these tokens securely.

The Edge token is used by the Edge System.
The Viewer token is used by the Android application.

Never commit actual authentication tokens to GitHub.

Exit the Django shell:

```python
exit()
```

These account creation instructions are intended for a new
database. Existing deployments should preserve their
accounts unless credential changes are necessary.

### 4. Start the Django Server

```powershell
python manage.py runserver 0.0.0.0:8000
```

Local server URL:

```text
http://127.0.0.1:8000/
```

Django administration interface:

```text
http://127.0.0.1:8000/admin/
```

### 5. Edge System Setup

Open another PowerShell terminal.

Navigate to the Edge System directory:

```powershell
cd EdgeSystem
```

Create a virtual environment:

```powershell
py -3.12 -m venv .venv
```

Activate the environment:

```powershell
.\.venv\Scripts\Activate.ps1
```

Upgrade pip:

```powershell
python -m pip install --upgrade pip
```

Install PyTorch and TorchVision using the installation
instructions appropriate for the computer's CPU or GPU:

https://pytorch.org/get-started/locally/

Install YOLOv5 dependencies:

```powershell
python -m pip install -r yolov5/requirements.txt
```

Install additional Edge System dependencies:

```powershell
python -m pip install opencv-python numpy requests
```

A fully pinned Edge System dependency specification
will be added after environment verification.

### 6. Download YOLOv5 Model Weights

The YOLOv5s model weights are not included in the
SmartZone Git repository.

Obtain compatible pretrained YOLOv5s weights from
the official Ultralytics YOLOv5 releases:

https://github.com/ultralytics/yolov5/releases

Place the model file at:

```text
EdgeSystem/yolov5/yolov5s.pt
```

### 7. Configure the Edge System

Set the Django API URL:

```powershell
$env:SMARTZONE_API_URL = "http://127.0.0.1:8000/api/events/"
```

Set the Edge authentication token:

```powershell
$env:SMARTZONE_API_TOKEN = Read-Host "Enter Edge API token"
```

Start the monitoring system:

```powershell
python main.py
```

### 8. Configure the Restricted Zone

Use the camera monitoring window to define the
restricted zone.

| Control    | Function                   |
| ---------- | -------------------------- |
| Mouse drag | Draw a restricted zone     |
| S          | Save the restricted zone   |
| R          | Restore the saved zone     |
| Q          | Stop the monitoring system |

The zone configuration is stored in config.json.

### 9. Android Client Setup

Open Android Studio.

Select the AndroidApp directory as the project.

Allow Android Studio to synchronize Gradle dependencies.

Alternatively, build the debug APK using PowerShell:

```powershell
cd AndroidApp

.\gradlew :app:assembleDebug
```

The generated APK is normally located at:

```text
AndroidApp/app/build/outputs/apk/debug/app-debug.apk
```

Install the application on an Android device.

### 10. Connect the Android Application

Enter the Django server URL and Viewer security key
on the login screen.

For an Android emulator:

```text
http://10.0.2.2:8000/
```

For a physical Android device:

```text
http://YOUR_COMPUTER_IPV4:8000/
```

The physical Android device and the computer must be
connected to a network that allows communication
between them.

Local HTTP connections are intended for development
using the debug application configuration.

Production connections should use HTTPS.

---

## Environment Variables

### Django Service System

| Variable                       | Purpose                                     |
| ------------------------------ | ------------------------------------------- |
| SMARTZONE_SECRET_KEY           | Django application secret key               |
| SMARTZONE_DEBUG                | Enable or disable development mode          |
| SMARTZONE_ALLOWED_HOSTS        | Comma-separated allowed hostnames           |
| SMARTZONE_CSRF_TRUSTED_ORIGINS | Trusted CSRF origins                        |
| SMARTZONE_HSTS_SECONDS         | HTTP Strict Transport Security duration     |
| SMARTZONE_TRUST_PROXY          | Enable trusted reverse proxy HTTPS handling |

Example local development configuration:

```powershell
$env:SMARTZONE_DEBUG = "True"
$env:SMARTZONE_ALLOWED_HOSTS = "localhost,127.0.0.1"
$env:SMARTZONE_HSTS_SECONDS = "0"
```

Production proxy settings must only be enabled after
verifying the hosting provider's trusted proxy behavior.

### Edge System

| Variable            | Purpose                          |
| ------------------- | -------------------------------- |
| SMARTZONE_API_URL   | Security event upload endpoint   |
| SMARTZONE_API_TOKEN | Edge System authentication token |

Actual environment variable secrets must never be
included in the repository.

---

## REST API Endpoints

### Authentication

| Method | Endpoint          | Description                          |
| ------ | ----------------- | ------------------------------------ |
| POST   | /api/auth/verify/ | Verify Android Viewer authentication |

### Security Events

| Method | Endpoint                | Description                       |
| ------ | ----------------------- | --------------------------------- |
| POST   | /api/events/            | Upload a security event           |
| GET    | /api/events/            | Retrieve security event records   |
| GET    | /api/events/latest/     | Retrieve latest event information |
| GET    | /api/events/history/    | Retrieve paginated event history  |
| GET    | /api/events/{id}/       | Retrieve event details            |
| GET    | /api/events/{id}/image/ | Retrieve protected evidence image |

### Dashboard

| Method | Endpoint        | Description                   |
| ------ | --------------- | ----------------------------- |
| GET    | /api/dashboard/ | Retrieve dashboard statistics |

### Camera Monitoring

| Method | Endpoint                      | Description                               |
| ------ | ----------------------------- | ----------------------------------------- |
| POST   | /api/cameras/heartbeat/       | Update camera connectivity and zone state |
| GET    | /api/cameras/status/          | Retrieve camera status                    |
| POST   | /api/cameras/snapshot/upload/ | Upload latest camera snapshot             |
| GET    | /api/cameras/snapshot/latest/ | Retrieve snapshot metadata                |
| GET    | /api/cameras/snapshot/image/  | Retrieve protected snapshot image         |

### Event History Query Parameters

| Parameter  | Description                     |
| ---------- | ------------------------------- |
| page       | Requested page number           |
| page_size  | Number of records per page      |
| event_type | ALL, ZONE_ENTRY, or ZONE_EXIT   |
| sort       | newest or oldest                |
| start_date | Start date in YYYY-MM-DD format |
| end_date   | End date in YYYY-MM-DD format   |

Example request:

```text
/api/events/history/?page=1&page_size=20&event_type=ZONE_ENTRY&sort=newest
```

---

## Authentication and Security

SmartZone AI uses Django REST Framework Token Authentication.

Authenticated requests include an authorization header:

```http
Authorization: Token YOUR_SECURITY_KEY
```

### Permission Separation

| Permission                  | Edge Account                          | Viewer Account |
| --------------------------- | ------------------------------------- | -------------- |
| Upload security events      | Allowed                               | Restricted     |
| Upload camera snapshots     | Allowed                               | Restricted     |
| Send camera heartbeats      | Allowed                               | Restricted     |
| Read security events        | Allowed                               | Allowed        |
| Read dashboard statistics   | Allowed                               | Allowed        |
| Read camera information     | Allowed                               | Allowed        |
| Retrieve protected evidence | Allowed                               | Allowed        |
| Android Viewer login        | Restricted for dedicated Edge account | Allowed        |

### Security Measures

- Token-based API authentication.
- Separate Edge and Viewer permission groups.
- Protected security evidence endpoints.
- Protected camera snapshot endpoints.
- Environment-based server secret configuration.
- Duplicate event protection using unique event identifiers.
- Snapshot image validation.
- Same-origin validation for Android image requests.
- Restricted production host configuration.
- Production HTTPS configuration.
- Exclusion of private data and credentials from Git.

Security event evidence is retrieved through authenticated
API endpoints rather than unrestricted public media URLs.

Production security behavior must be verified after cloud
deployment.

---

## Event Detection Algorithm

The Edge System processes camera frames continuously.

```mermaid
flowchart TD
    A[Capture Camera Frame] --> B[YOLOv5 Person Detection]
    B --> C[Check Bounding Box Center]
    C --> D{Person Inside Restricted Zone?}

    D -->|Yes| E[Update Entry Confirmation]
    E --> F{Entry Confirmed?}
    F -->|Yes| G[Transition to Occupied if Previously Unoccupied]
    F -->|No| H[Continue Monitoring]

    D -->|No| I[Update Exit Confirmation]
    I --> J{Exit Duration Confirmed?}
    J -->|Yes| K[Transition to Clear if Previously Occupied]
    J -->|No| H

    G --> L[Generate ZONE_ENTRY Event on Transition]
    K --> M[Generate ZONE_EXIT Event on Transition]

    L --> N[Capture Evidence and Queue Upload]
    M --> N

    N --> H
    H --> A
```

### Entry Confirmation

A person must be consistently detected inside the
restricted zone for the configured number of frames
before a new entry event is generated.

### Exit Confirmation

After the restricted zone becomes occupied, the
absence of a person must persist for the configured
exit duration before an exit event is generated.

### Event-Based Monitoring

The system records zone occupancy transitions instead
of continuously generating identical security events
while the restricted zone remains occupied.

The current implementation uses frame-based entry
confirmation and time-based exit confirmation.

A separate event cooldown mechanism is not currently
documented as an implemented feature.

---

## Android Application

The Android application uses a dark monitoring interface
with four primary navigation destinations.

### Dashboard

- Camera connectivity status.
- Security event statistics.
- Latest camera preview.
- Recent security events.
- Manual refresh.
- Automatic monitoring refresh.

### Camera Monitoring

- Latest annotated camera snapshot.
- Camera online or offline status.
- Restricted zone occupancy state.
- Snapshot freshness information.
- Full-screen camera preview.
- Zoom and pan controls.

### Event History

- Security event statistics.
- Entry and exit filters.
- Date range filters.
- Sorting controls.
- Paginated event retrieval.
- Evidence thumbnails.

### Event Details

- Event type and timestamp.
- Camera and zone information.
- Object detection information.
- Unique event identifier.
- Captured evidence.
- Full-screen evidence inspection.

### Settings

- Account information.
- Authentication status.
- Permission information.
- Connection diagnostics.
- Dashboard refresh interval.
- Camera refresh interval.
- Evidence thumbnail cache management.
- Logout.

### Default Monitoring Configuration

| Parameter                    | Default Value |
| ---------------------------- | ------------- |
| Dashboard refresh interval   | 10 seconds    |
| Camera refresh interval      | 5 seconds     |
| Evidence thumbnail cache     | 16 MiB        |
| Thumbnail maximum dimensions | 640 x 480     |

Monitoring refresh intervals can be changed through
the application settings.

---

## Cloud Deployment

The Django Service System is planned for deployment
using PythonAnywhere.

### Planned Deployment Architecture

```mermaid
flowchart LR
    A[Local Edge System] -->|HTTPS REST API| B[PythonAnywhere]
    B --> C[Django REST Framework]
    C --> D[(SQLite Database)]
    C --> E[Protected Evidence Storage]
    F[Android Application] <-->|HTTPS REST API| C
```

The Edge System remains on the local computer.

YOLOv5 inference is performed locally rather than on
the PythonAnywhere server.

The cloud Service System will receive security events,
camera heartbeats, and camera snapshots.

The Android application will retrieve monitoring
information from the deployed cloud server.

### Deployment Status

| Component                            | Status      |
| ------------------------------------ | ----------- |
| Local Edge System                    | Completed   |
| Local Django Service System          | Completed   |
| Local Android Client System          | Completed   |
| Production configuration preparation | Completed   |
| GitHub repository setup              | In progress |
| PythonAnywhere deployment            | Pending     |
| Cloud Edge integration               | Pending     |
| Cloud Android integration            | Pending     |
| Cloud performance testing            | Pending     |

### Cloud Service URL

To be added after successful PythonAnywhere deployment.

---

## Experimental Evaluation

The experimental evaluation will compare SmartZone AI
with a basic YOLOv5 object detection and change
detection approach.

The evaluation will investigate whether virtual zone
monitoring and temporal confirmation improve the
relevance and stability of generated security events.

### Planned Test Scenarios

| Scenario                       | Evaluation Purpose                |
| ------------------------------ | --------------------------------- |
| Continuous person presence     | Measure repeated event generation |
| Person outside restricted zone | Verify zone-specific monitoring   |
| Normal restricted zone entry   | Verify entry detection            |
| Normal restricted zone exit    | Verify exit detection             |
| Movement near zone boundary    | Evaluate event stability          |
| Temporary detection loss       | Evaluate temporal confirmation    |
| Repeated entry and exit        | Verify event transition behavior  |
| Network interruption           | Evaluate upload retry behavior    |
| Camera disconnection           | Verify camera offline detection   |

### Planned Evaluation Metrics

- Number of generated security events.
- Number of unnecessary or duplicate events.
- Number of missed entry and exit events.
- False event generation.
- Entry detection latency.
- Exit detection latency.
- Event upload success rate.
- API response time.
- Camera snapshot freshness.
- System stability.

Baseline and proposed systems will be evaluated using
comparable test conditions where possible.

Differences between person appearance events and
restricted zone occupancy events will be considered
when interpreting the results.

### Experimental Results

Controlled experimental evaluation is pending.

No numerical performance improvement is claimed
until the experimental results have been collected
and analyzed.

---

## Testing and Verification

Local functional testing has been completed during
the development of the three systems.

### Edge System Testing

- Webcam initialization.
- Person detection.
- Restricted zone configuration.
- Entry and exit event generation.
- Evidence capture.
- Security event uploads.
- Camera heartbeat uploads.
- Camera snapshot uploads.

### Service System Testing

- Django system configuration.
- Database migrations.
- Token authentication.
- API permission enforcement.
- Security event storage.
- Duplicate event handling.
- Camera status retrieval.
- Protected image retrieval.
- Event history filtering and pagination.

### Android Client Testing

- Security key authentication.
- Session restoration.
- Dashboard monitoring.
- Camera snapshot monitoring.
- Restricted zone occupancy display.
- Event history retrieval.
- Event details.
- Evidence zoom and pan.
- Connection diagnostics.
- Refresh interval configuration.
- Evidence cache management.
- Logout.

### Deployment Preparation

The following local deployment preparation checks
have been completed:

- Python dependency compatibility check.
- Django system check.
- Database migration consistency check.
- Production configuration check.
- Static file collection.
- Local integration regression testing.

The production configuration check has no reported
errors. Two advisory HSTS warnings remain because
subdomain enforcement and browser preloading are
intentionally disabled.

Cloud-specific security and performance verification
remain pending.

---

## Current Limitations

- The current implementation supports one camera
  and one restricted zone.
- The system monitors occupancy rather than
  individual person identities.
- Person detection accuracy depends on camera
  conditions and YOLOv5 inference performance.
- Bounding box center-based zone detection may
  not perfectly represent physical boundaries.
- Frame-based entry confirmation depends on
  the effective processing frame rate.
- Camera monitoring uses periodic JPEG snapshots
  instead of continuous video streaming.
- Remote monitoring requires network connectivity.
- SQLite may limit scalability under high
  concurrent write workloads.
- Local evidence storage requires sufficient
  disk capacity.
- The current thumbnail cache is limited to
  the Android application session.
- Cloud hosting capacity and production performance
  have not yet been evaluated.
- Experimental performance improvements have
  not yet been established.

---

## Development Progress

| Phase   | Description                                      | Status      |
| ------- | ------------------------------------------------ | ----------- |
| Phase 1 | Edge System Development                          | Completed   |
| Phase 2 | Django Service System Development                | Completed   |
| Phase 3 | Android Client System Development                | Completed   |
| Phase 4 | Cloud Deployment and Integration                 | In Progress |
| Phase 5 | Experimental Evaluation and Performance Analysis | Pending     |
| Phase 6 | Final Documentation and Submission               | Pending     |

---

## External Components and Licensing

### YOLOv5

SmartZone AI integrates YOLOv5 as an external
object detection component.

- Developer: Ultralytics
- Repository: https://github.com/ultralytics/yolov5
- Upstream commit: cb2f17fd
- License: GNU Affero General Public License v3.0
- Integration: Vendored upstream source code

The original YOLOv5 license, copyright notices,
documentation, and attribution are retained in
the EdgeSystem/yolov5 directory.

No local modifications to the upstream YOLOv5
source were reported at the time of repository
preparation.

The original YOLOv5 Git history has been preserved
in a separate local backup.

### SmartZone AI Licensing

YOLOv5 is distributed under AGPL-3.0 in the
included upstream source version.

Applicable licensing obligations must be satisfied
when distributing or providing network access to
covered software.

The licensing scope of the integrated SmartZone
components must be reviewed before public distribution.

This README does not grant an additional license
or replace the original third-party license terms.

### Other External Technologies

SmartZone AI also uses external libraries and
frameworks including:

- PyTorch
- OpenCV
- Django
- Django REST Framework
- Kotlin
- Jetpack Compose
- Retrofit
- OkHttp
- Gson

These components remain subject to their respective
licenses.

---

## Author

**GitHub:** [AmiZhae](https://github.com/AmiZhae)

**Project:** SmartZone AI

**Project Type:** University Final-Term Project

**Development Year:** 2026

---

## Acknowledgements

- Ultralytics for the YOLOv5 object detection framework.
- PyTorch and OpenCV development communities.
- Django and Django REST Framework communities.
- Android and Jetpack Compose development communities.
- Course instructors for project guidance and feedback.

AI-assisted development tools were used during project
planning, implementation assistance, debugging,
interface development, and documentation.

AI-assisted outputs are subject to developer review,
functional testing, and verification.

Detailed AI usage disclosure will be included in the
final project documentation.

---

SmartZone AI — Intelligent Security Through Event-Based Monitoring.

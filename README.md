# SmartZone

### Intelligent Event-Based Restricted Zone Monitoring System

![Python](https://img.shields.io/badge/Python-3.12-blue)
![YOLOv5](https://img.shields.io/badge/AI-YOLOv5-green)
![Django](https://img.shields.io/badge/Backend-Django-darkgreen)
![Kotlin](https://img.shields.io/badge/Android-Kotlin-purple)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-blue)
![PythonAnywhere](https://img.shields.io/badge/Cloud-PythonAnywhere-blue)
![License](https://img.shields.io/badge/License-AGPL--3.0-blue)

SmartZone is an intelligent security monitoring system that combines real-time person detection, virtual restricted zone monitoring, event-based evidence collection, a cloud-based Django REST API, and a native Android application.

The system detects when a person enters or exits a user-defined restricted zone and records security events with photographic evidence. Users can remotely monitor camera status, zone occupancy, and security event history through the Android application.

This project was developed as a university final-term project.

**Cloud Service:** https://amizhae.pythonanywhere.com/

**GitHub Repository:** https://github.com/AmiZhae/SmartZone

---

## Table of Contents

- [Project Overview](#project-overview)
- [Key Features](#key-features)
- [System Architecture](#system-architecture)
- [Technology Stack](#technology-stack)
- [Repository Structure](#repository-structure)
- [System Requirements](#system-requirements)
- [Installation and Setup](#installation-and-setup)
- [Environment Variables](#environment-variables)
- [Event Detection Algorithm](#event-detection-algorithm)
- [Android Application](#android-application)
- [REST API Endpoints](#rest-api-endpoints)
- [Authentication and Security](#authentication-and-security)
- [Cloud Deployment](#cloud-deployment)
- [System Limitations](#system-limitations)
- [License](#license)
- [Author](#author)
- [Acknowledgements](#acknowledgements)

---

## Project Overview

SmartZone consists of three integrated systems:

| System         | Description                                                                                       |
| -------------- | ------------------------------------------------------------------------------------------------- |
| Edge System    | Performs person detection, restricted zone monitoring, event generation, and evidence collection. |
| Service System | Receives, stores, and provides monitoring data through authenticated REST APIs.                   |
| Client System  | Provides remote monitoring and security event management through a native Android application.    |

Unlike basic person detection systems, SmartZone focuses on whether a detected person is inside a designated restricted zone.

Security events are generated when the occupancy of the restricted zone changes rather than continuously recording every detected camera frame.

The system supports a single-camera, single-zone monitoring environment.

---

## Key Features

### 1. Real-Time Person Detection

- Pretrained YOLOv5s object detection model.
- Person detection using the COCO dataset.
- Webcam-based monitoring.
- Bounding box and confidence visualization.

### 2. Virtual Restricted Zone

- User-defined rectangular restricted zone.
- Mouse-based zone configuration.
- Bounding box center-based occupancy detection.
- Persistent local zone configuration.
- Visual restricted zone overlay.

### 3. Entry and Exit Event Detection

SmartZone generates two types of security events:

| Event Type | Description                                        |
| ---------- | -------------------------------------------------- |
| ZONE_ENTRY | A confirmed transition into the restricted zone.   |
| ZONE_EXIT  | A confirmed transition out of the restricted zone. |

Events represent changes in zone occupancy rather than individual person identities.

### 4. Temporal Event Stabilization

Temporal confirmation is used to reduce unnecessary events caused by unstable detections.

| Parameter                      | Default Value        |
| ------------------------------ | -------------------- |
| Detection confidence threshold | 0.45                 |
| Entry confirmation             | 5 consecutive frames |
| Exit confirmation              | 2 seconds            |

Entry events require consistent detection inside the restricted zone.

Exit events require the zone to remain unoccupied for the configured duration.

### 5. Security Event Evidence

Each security event contains information such as:

- Unique event identifier.
- Event type.
- Event timestamp.
- Camera identifier.
- Restricted zone identifier.
- Detected object class.
- Detection confidence, where applicable.
- Captured evidence image.

Events are stored locally and uploaded to the Django Service System.

### 6. Reliable Event Upload

- Background event uploading.
- Local event records.
- Automatic retry of unsuccessful uploads.
- Unique event identifiers to prevent duplicate database records.

### 7. Camera Connectivity Monitoring

The Edge System periodically sends heartbeat requests to the Service System.

| Parameter                | Default Value |
| ------------------------ | ------------- |
| Heartbeat interval       | 10 seconds    |
| Camera offline threshold | 30 seconds    |

The Android application displays whether the monitoring camera is online or offline.

### 8. Restricted Zone Occupancy Monitoring

| State    | Description                                                 |
| -------- | ----------------------------------------------------------- |
| CLEAR    | No person is currently detected inside the restricted zone. |
| OCCUPIED | A person is confirmed inside the restricted zone.           |
| UNKNOWN  | Current zone occupancy cannot be determined reliably.       |

Unavailable or stale monitoring information is represented as UNKNOWN.

The default zone-state freshness threshold is 20 seconds.

### 9. Remote Camera Monitoring

- Periodically uploaded annotated JPEG snapshots.
- Approximately 5-second snapshot upload interval.
- Authenticated snapshot retrieval.
- Camera connectivity information.
- Restricted zone occupancy display.
- Full-screen image preview with zoom and pan.

The server retains the latest monitoring snapshot instead of continuously accumulating historical snapshots.

Camera monitoring uses periodically refreshed images rather than continuous video streaming.

### 10. Security Event History

- Paginated event retrieval.
- Entry and exit event filtering.
- Date range filtering.
- Newest and oldest sorting.
- Evidence thumbnails.
- Detailed security event inspection.
- Full-screen evidence viewer.

### 11. Application Settings

- Account and session information.
- Permission information.
- Connection diagnostics.
- Configurable refresh intervals.
- Evidence thumbnail cache management.
- Logout and session cleanup.

---

## System Architecture

```mermaid
flowchart TD
    subgraph Edge["Edge System - Local Computer"]
        A[Webcam] --> B[YOLOv5 Person Detection]
        B --> C[Virtual Restricted Zone]
        C --> D[Temporal Event Stabilization]
        D --> E[Security Event Generation]
        D --> F[Camera Heartbeat]
        D --> G[Annotated Camera Snapshot]
    end

    subgraph Service["Service System - PythonAnywhere"]
        H[Django REST API]
        H --> I[(SQLite Database)]
        H --> J[Protected Image Storage]
    end

    subgraph Client["Client System - Android"]
        K[Native Android Application]
        K --> L[Dashboard]
        K --> M[Camera Monitoring]
        K --> N[Event History]
        K --> O[Event Details]
        K --> P[Settings]
    end

    E -->|HTTPS POST| H
    F -->|HTTPS POST| H
    G -->|HTTPS POST| H
    K <-->|Authenticated HTTPS REST API| H
```

### Edge System

The Edge System runs locally on a computer connected to a webcam.

It performs:

- Camera frame capture.
- YOLOv5 person detection.
- Restricted zone occupancy detection.
- Entry and exit event generation.
- Evidence image collection.
- Background event uploads.
- Camera heartbeat and snapshot uploads.

### Service System

The Service System is developed using Django and Django REST Framework and deployed on PythonAnywhere.

It performs:

- API authentication and permission enforcement.
- Security event storage.
- Evidence image storage.
- Camera connectivity management.
- Restricted zone occupancy management.
- Dashboard statistics.
- Event history filtering and pagination.
- Protected image retrieval.

### Client System

The Client System is a native Android application developed using Kotlin and Jetpack Compose.

It provides:

- Security key authentication.
- Remote security monitoring.
- Camera and zone status information.
- Security event history.
- Evidence image inspection.
- Application settings.

### Communication Protocols

| Connection         | Local Development    | Cloud Deployment     |
| ------------------ | -------------------- | -------------------- |
| Edge to Service    | HTTP, port 8000      | HTTPS, port 443      |
| Android to Service | HTTP, port 8000      | HTTPS, port 443      |
| Data exchange      | REST API             | REST API             |
| Authentication     | Token Authentication | Token Authentication |
| Metadata format    | JSON                 | JSON                 |
| Image upload       | Multipart form data  | Multipart form data  |
| Image retrieval    | JPEG                 | JPEG                 |

---

## Technology Stack

### Edge System

| Technology  | Purpose                               |
| ----------- | ------------------------------------- |
| Python 3.12 | Main programming language             |
| YOLOv5      | Person detection                      |
| PyTorch     | Deep learning inference               |
| OpenCV      | Camera capture and image processing   |
| NumPy       | Numerical and image operations        |
| Requests    | REST API communication                |
| JSON        | Local configuration and event records |
| Threading   | Background upload operations          |

### Service System

| Technology            | Purpose                         |
| --------------------- | ------------------------------- |
| Python                | Backend programming language    |
| Django                | Web application framework       |
| Django REST Framework | REST API implementation         |
| SQLite                | Database management             |
| Pillow                | Image processing and validation |
| Token Authentication  | API authentication              |
| PythonAnywhere        | Cloud hosting                   |

### Client System

| Technology        | Purpose                       |
| ----------------- | ----------------------------- |
| Kotlin            | Native Android development    |
| Jetpack Compose   | User interface development    |
| Android ViewModel | UI state management           |
| Kotlin Coroutines | Asynchronous operations       |
| StateFlow         | Reactive state management     |
| Retrofit          | REST API communication        |
| OkHttp            | HTTP networking               |
| Gson              | JSON serialization            |
| SharedPreferences | Local application preferences |
| LruCache          | Evidence thumbnail caching    |

---

## Repository Structure

The following structure shows the main project directories and selected source files.

```text
SmartZone/
│
├── Edge_System/
│   ├── main.py
│   ├── config.json
│   ├── event_uploader.py
│   ├── snapshot_uploader.py
│   ├── zone_state.py
│   └── yolov5/
│       ├── models/
│       ├── utils/
│       ├── detect.py
│       ├── requirements.txt
│       └── LICENSE
│
├── Service_System/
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
│       ├── urls.py
│       ├── views.py
│       └── tests.py
│
├── Client_System/
│   ├── app/
│   │   └── src/
│   │       ├── debug/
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
├── LICENSE
└── README.md
```

Virtual environments, private databases, model weights, credentials, captured evidence, and generated build files are excluded from version control.

---

## System Requirements

### Edge System

- Python 3.12.
- Computer with a compatible webcam.
- PyTorch-compatible CPU or GPU.
- YOLOv5s pretrained model weights.
- Internet connection.
- Sufficient storage for captured evidence.

### Service System

- Python environment.
- Django and Django REST Framework.
- SQLite database.
- Writable evidence storage.
- Network access.

### Client System

- Android Studio.
- Compatible Android SDK and JDK.
- Android smartphone or emulator.
- Internet connection.

Android build requirements are defined in the project's Gradle configuration files.

---

## Installation and Setup

The following instructions use Windows PowerShell.

### 1. Clone the Repository

```powershell
git clone https://github.com/AmiZhae/SmartZone.git
cd SmartZone
```

Repository access requires authorization if the repository is private.

### 2. Configure the Edge System

Navigate to the Edge System directory:

```powershell
cd Edge_System
```

Create a Python virtual environment:

```powershell
py -3.12 -m venv .venv
```

Activate the virtual environment:

```powershell
.\.venv\Scripts\Activate.ps1
```

Upgrade pip:

```powershell
python -m pip install --upgrade pip
```

Install PyTorch and TorchVision according to the computer's CPU or GPU configuration:

https://pytorch.org/get-started/locally/

Install the required dependencies:

```powershell
python -m pip install -r yolov5/requirements.txt
python -m pip install opencv-python numpy requests
```

### 3. Download YOLOv5 Model Weights

The pretrained YOLOv5s model weights are not included in the repository.

Obtain compatible model weights from:

https://github.com/ultralytics/yolov5/releases

Place the model file in:

```text
Edge_System/yolov5/yolov5s.pt
```

Verify that the file exists:

```powershell
Test-Path .\yolov5\yolov5s.pt
```

### 4. Connect the Edge System to the Cloud

Configure the cloud event upload endpoint:

```powershell
$env:SMARTZONE_API_URL = "https://amizhae.pythonanywhere.com/api/events/"
```

Enter the authorized Edge API token:

```powershell
$secret = Read-Host "Enter Edge API token" -AsSecureString

$env:SMARTZONE_API_TOKEN = [System.Net.NetworkCredential]::new("", $secret).Password

$secret.Dispose()
Remove-Variable secret
```

Start SmartZone:

```powershell
python main.py
```

### 5. Configure the Restricted Zone

Use the camera monitoring window to draw and save the restricted zone.

| Control    | Function                   |
| ---------- | -------------------------- |
| Mouse drag | Draw a restricted zone     |
| S          | Save the restricted zone   |
| R          | Restore the saved zone     |
| Q          | Stop the monitoring system |

The zone configuration is stored in `config.json`.

### 6. Configure the Android Application

Open the `Client_System` directory using Android Studio.

Allow Android Studio to synchronize the Gradle dependencies.

Alternatively, build the debug APK using PowerShell from the Client_System directory:

```powershell
.\gradlew :app:assembleDebug
```

The generated APK is located at:

```text
Client_System/app/build/outputs/apk/debug/app-debug.apk
```

Install the APK on an Android device.

### 7. Connect the Android Application

Open SmartZone and use the following server URL:

```text
https://amizhae.pythonanywhere.com/
```

Enter an authorized Viewer security key.

After successful authentication, the application provides access to:

- Dashboard.
- Camera monitoring.
- Security event history.
- Event details and evidence.
- Application settings.

The Edge System must be running to provide updated camera monitoring information.

---

## Local Django Development

The deployed PythonAnywhere service can be used directly without running Django locally.

For local development, navigate to the Service_System directory:

```powershell
cd Service_System
```

Create and activate a virtual environment:

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
```

Install dependencies:

```powershell
python -m pip install -r requirements.txt
```

Configure the local environment:

```powershell
$env:SMARTZONE_SECRET_KEY = (
    python -c "from django.core.management.utils import get_random_secret_key; print(get_random_secret_key())"
)

$env:SMARTZONE_DEBUG = "True"
$env:SMARTZONE_ALLOWED_HOSTS = "localhost,127.0.0.1,10.0.2.2"
$env:SMARTZONE_HSTS_SECONDS = "0"
$env:SMARTZONE_TRUST_PROXY = "False"
```

For an existing installation, reuse the securely stored Django secret key.

Apply database migrations:

```powershell
python manage.py migrate
```

Create an administrator account:

```powershell
python manage.py createsuperuser
```

### Configure Local API Accounts

Open the Django shell:

```powershell
python manage.py shell
```

Create the permission groups and dedicated API accounts:

```python
from django.contrib.auth import get_user_model
from django.contrib.auth.models import Group
from rest_framework.authtoken.models import Token

User = get_user_model()

edge_group, _ = Group.objects.get_or_create(
    name="SmartZone Edge"
)

viewer_group, _ = Group.objects.get_or_create(
    name="SmartZone Viewer"
)

edge_user = User.objects.create_user(
    username="smartzone_edge",
    password=None
)

edge_user.groups.add(edge_group)

viewer_user = User.objects.create_user(
    username="smartzone_android",
    password=None
)

viewer_user.groups.add(viewer_group)

edge_token, _ = Token.objects.get_or_create(
    user=edge_user
)

viewer_token, _ = Token.objects.get_or_create(
    user=viewer_user
)

print("Edge token:", edge_token.key)
print("Viewer token:", viewer_token.key)
```

These account creation commands are intended for a fresh database. Reuse existing accounts and tokens when applicable.

Store the generated tokens securely and do not expose them in screenshots or source code.

Exit the Django shell:

```python
exit()
```

Start the local Django server:

```powershell
python manage.py runserver 0.0.0.0:8000
```

Local administration interface:

```text
http://127.0.0.1:8000/admin/
```

Local Edge API endpoint:

```text
http://127.0.0.1:8000/api/events/
```

Android emulator server URL:

```text
http://10.0.2.2:8000/
```

For a physical Android device, use the computer's local IPv4 address and include that address in `SMARTZONE_ALLOWED_HOSTS`.

Local HTTP connections are intended for debug development only.

---

## Environment Variables

### Django Service System

| Variable                       | Purpose                                   |
| ------------------------------ | ----------------------------------------- |
| SMARTZONE_SECRET_KEY           | Django application secret key             |
| SMARTZONE_DEBUG                | Development mode configuration            |
| SMARTZONE_ALLOWED_HOSTS        | Allowed server hostnames                  |
| SMARTZONE_CSRF_TRUSTED_ORIGINS | Trusted CSRF origins                      |
| SMARTZONE_HSTS_SECONDS         | HTTP Strict Transport Security duration   |
| SMARTZONE_TRUST_PROXY          | Trusted reverse proxy HTTPS configuration |

### Edge System

| Variable            | Purpose                          |
| ------------------- | -------------------------------- |
| SMARTZONE_API_URL   | Security event upload endpoint   |
| SMARTZONE_API_TOKEN | Edge System authentication token |

Production event upload endpoint:

```text
https://amizhae.pythonanywhere.com/api/events/
```

Actual secret keys, authentication tokens, and passwords must not be included in the repository.

PowerShell environment variables are scoped to the current process and its child processes.

---

## Event Detection Algorithm

SmartZone uses the center point of a detected person's bounding box to determine whether the person is inside the restricted zone.

```mermaid
flowchart TD
    A[Capture Camera Frame] --> B[YOLOv5 Person Detection]
    B --> C[Check Bounding Box Center]
    C --> D{Person Inside Restricted Zone?}

    D -->|Yes| E[Confirm Entry for 5 Frames]
    E --> F{New Confirmed Entry?}

    F -->|Yes| G[Generate ZONE_ENTRY]
    F -->|No| H[Continue Monitoring]

    D -->|No| I[Confirm Absence for 2 Seconds]
    I --> J{New Confirmed Exit?}

    J -->|Yes| K[Generate ZONE_EXIT]
    J -->|No| H

    G --> L[Capture Evidence]
    K --> L

    L --> M[Save Local Event]
    M --> N[Queue Event Upload]
    N --> H
    H --> A
```

### Entry Confirmation

A person must be consistently detected inside the restricted zone for five consecutive frames before a new entry event is generated.

### Exit Confirmation

After the zone becomes occupied, the absence of a person must persist for two seconds before an exit event is generated.

### Event-Based Monitoring

While the restricted zone remains occupied, the system does not continuously generate identical entry events.

A new security event is generated when a confirmed occupancy transition occurs.

---

## Android Application

The SmartZone Android application provides a dark-themed monitoring interface with four primary navigation destinations.

### Dashboard

- Camera connectivity status.
- Today's security events.
- Zone entry statistics.
- Zone exit statistics.
- Total security events.
- Latest camera preview.
- Recent security events.
- Automatic and manual refresh.

### Camera Monitoring

- Latest annotated camera snapshot.
- Camera online or offline status.
- Restricted zone occupancy state.
- Snapshot freshness information.
- Full-screen image preview.
- Zoom and pan controls.

### Event History

- Security event list.
- Entry and exit event filters.
- Date range filtering.
- Sorting controls.
- Paginated event retrieval.
- Evidence thumbnails.

### Event Details

- Event type and timestamp.
- Camera and zone information.
- Object detection information.
- Unique event identifier.
- Captured evidence image.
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

### Default Application Configuration

| Parameter                    | Default Value |
| ---------------------------- | ------------- |
| Dashboard refresh interval   | 10 seconds    |
| Camera refresh interval      | 5 seconds     |
| Evidence thumbnail cache     | 16 MiB        |
| Thumbnail maximum dimensions | 640 × 480     |

Refresh intervals can be configured through the application settings.

Clearing the local evidence cache does not delete security event records or images stored on the server.

---

## REST API Endpoints

### Base URL

```text
https://amizhae.pythonanywhere.com/
```

### Authentication

| Method | Endpoint            | Description                  |
| ------ | ------------------- | ---------------------------- |
| POST   | `/api/auth/verify/` | Verify Viewer authentication |

### Security Events

| Method | Endpoint                  | Description                       |
| ------ | ------------------------- | --------------------------------- |
| POST   | `/api/events/`            | Upload a security event           |
| GET    | `/api/events/`            | Retrieve security events          |
| GET    | `/api/events/latest/`     | Retrieve latest event             |
| GET    | `/api/events/history/`    | Retrieve paginated event history  |
| GET    | `/api/events/{id}/`       | Retrieve event details            |
| GET    | `/api/events/{id}/image/` | Retrieve protected evidence image |

The `id` parameter represents the database identifier of the requested event.

### Dashboard

| Method | Endpoint          | Description                   |
| ------ | ----------------- | ----------------------------- |
| GET    | `/api/dashboard/` | Retrieve dashboard statistics |

### Camera Monitoring

| Method | Endpoint                        | Description                               |
| ------ | ------------------------------- | ----------------------------------------- |
| POST   | `/api/cameras/heartbeat/`       | Update camera connectivity and zone state |
| GET    | `/api/cameras/status/`          | Retrieve camera status                    |
| POST   | `/api/cameras/snapshot/upload/` | Upload latest camera snapshot             |
| GET    | `/api/cameras/snapshot/latest/` | Retrieve snapshot metadata                |
| GET    | `/api/cameras/snapshot/image/`  | Retrieve protected snapshot image         |

### Event History Query Parameters

| Parameter  | Description                     |
| ---------- | ------------------------------- |
| page       | Requested page number           |
| page_size  | Number of records per page      |
| event_type | ALL, ZONE_ENTRY, or ZONE_EXIT   |
| sort       | newest or oldest                |
| start_date | Start date in YYYY-MM-DD format |
| end_date   | End date in YYYY-MM-DD format   |

Example:

```text
/api/events/history/?page=1&page_size=20&event_type=ZONE_ENTRY&sort=newest
```

### Authentication Header

Authenticated API requests require the following header:

```http
Authorization: Token YOUR_SECURITY_KEY
```

### Common HTTP Response Codes

| Status Code | Description                        |
| ----------- | ---------------------------------- |
| 200         | Successful request                 |
| 201         | Resource successfully created      |
| 400         | Invalid request data               |
| 401         | Authentication required or invalid |
| 403         | Permission denied                  |
| 404         | Resource not found                 |
| 405         | HTTP method not allowed            |

---

## Authentication and Security

SmartZone uses Django REST Framework Token Authentication with separate Edge and Viewer permission groups.

### Permission Separation

| Permission                  | Edge Account | Viewer Account |
| --------------------------- | ------------ | -------------- |
| Upload security events      | Allowed      | Restricted     |
| Upload camera snapshots     | Allowed      | Restricted     |
| Send camera heartbeats      | Allowed      | Restricted     |
| Read security events        | Allowed      | Allowed        |
| Read dashboard statistics   | Allowed      | Allowed        |
| Read camera information     | Allowed      | Allowed        |
| Retrieve protected evidence | Allowed      | Allowed        |
| Android Viewer login        | Restricted   | Allowed        |

Administrative accounts are managed separately.

### Security Measures

- Token-based API authentication.
- Separate Edge and Viewer permission groups.
- HTTPS communication for cloud connections.
- Protected security evidence endpoints.
- Protected camera snapshot endpoints.
- Environment-based secret configuration.
- Duplicate event protection using unique event identifiers.
- Snapshot image validation.
- Same-origin validation for Android image requests.
- Restricted production host configuration.
- Restricted Android backup and cleartext traffic policies.
- Exclusion of credentials and private monitoring data from Git.

Security event evidence and camera snapshots are retrieved through authenticated API endpoints rather than unrestricted public media URLs.

SmartZone should only be operated in authorized monitoring environments.

---

## Cloud Deployment

The Django Service System is deployed on PythonAnywhere.

### Service Information

| Information      | Details               |
| ---------------- | --------------------- |
| Hosting platform | PythonAnywhere        |
| Backend          | Django REST Framework |
| Database         | SQLite                |
| Communication    | HTTPS                 |
| Port             | 443                   |
| Authentication   | Token Authentication  |

### Cloud Architecture

```mermaid
flowchart LR
    A[Local Edge System] -->|HTTPS POST| B[PythonAnywhere Django Server]
    B --> C[(SQLite Database)]
    B --> D[Protected Image Storage]
    E[Android Application] <-->|Authenticated HTTPS API| B
```

YOLOv5 inference is performed locally on the Edge System rather than on the cloud server.

The cloud server receives security events, camera heartbeats, and camera snapshots from the Edge System.

The Android application retrieves monitoring information through authenticated REST APIs.

### Service URLs

**Cloud Service**

https://amizhae.pythonanywhere.com/

**Django Administration**

https://amizhae.pythonanywhere.com/admin/

**GitHub Repository**

https://github.com/AmiZhae/SmartZone

The administration interface and protected API endpoints require authorized credentials.

---

## System Limitations

- Supports one camera and one restricted zone.
- Focuses on person detection rather than all COCO object classes.
- Monitors zone occupancy rather than individual person identities.
- Detection accuracy depends on camera conditions and YOLOv5 inference performance.
- Bounding box center-based detection may not perfectly represent physical boundaries.
- Frame-based entry confirmation depends on the effective processing frame rate.
- Remote camera monitoring uses periodic JPEG snapshots instead of continuous video streaming.
- Remote monitoring requires network connectivity.
- Local evidence storage requires sufficient disk capacity.

---

## License

### SmartZone

Copyright (C) 2026 AmiZhae

The original SmartZone source code is licensed under the GNU Affero General Public License, version 3 only.

SPDX-License-Identifier: AGPL-3.0-only

See the [LICENSE](LICENSE) file for the complete license terms.

Official license reference:

https://www.gnu.org/licenses/agpl-3.0.html

### YOLOv5

SmartZone integrates YOLOv5 as an external object detection component.

| Information     | Details                                |
| --------------- | -------------------------------------- |
| Developer       | Ultralytics                            |
| Project         | YOLOv5                                 |
| Repository      | https://github.com/ultralytics/yolov5  |
| Upstream commit | cb2f17fd                               |
| License         | GNU Affero General Public License v3.0 |
| Integration     | Vendored upstream source code          |
| Location        | Edge_System/yolov5/                     |

The original YOLOv5 source code and applicable copyright and license notices are retained in the repository.

See the [YOLOv5 License](Edge_System/yolov5/LICENSE) for more information.

SmartZone does not claim ownership of the original YOLOv5 source code.

### Third-Party Components

Third-party libraries, frameworks, and assets remain subject to their respective copyright and license terms.

Pretrained YOLOv5 model weights are not included in this repository. Users must obtain compatible model weights from an authorized source and comply with the applicable licensing terms.

### Source Code Availability

The SmartZone source code is maintained at:

https://github.com/AmiZhae/SmartZone

Contact the maintainer through GitHub for corresponding source code access in accordance with the applicable AGPL-3.0 license requirements.

Private operational data, authentication credentials, databases, and captured security evidence are excluded from the source code repository.

---

## Author

| Information      | Details                               |
| ---------------- | ------------------------------------- |
| Developer        | AmiZhae                               |
| GitHub           | [AmiZhae](https://github.com/AmiZhae) |
| Project          | SmartZone                             |
| Project Type     | Mobile/Web Service Project Final      |
| Development Year | 2026                                  |
| License          | AGPL-3.0-only                         |

---

## Acknowledgements

- Ultralytics for the YOLOv5 object detection framework.
- PyTorch and OpenCV development communities.
- Django and Django REST Framework communities.
- Android and Jetpack Compose development communities.
- PythonAnywhere for cloud hosting.
- Course instructors for project guidance and feedback.
- Open-source contributors whose work supports this project.

---

**SmartZone — Intelligent Security Through Event-Based Monitoring.**

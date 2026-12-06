
import json
import os
import threading
import time

from datetime import datetime
from pathlib import Path

import requests

from zone_state import (
    zone_state_manager,
    ZONE_UNKNOWN,
)


# ============================================================
# CONFIGURATION
# ============================================================

BASE_DIR = Path(__file__).resolve().parent

EVENT_FILE = BASE_DIR / "evidence" / "events.json"

API_URL = os.getenv(
    "SMARTZONE_API_URL",
    "http://127.0.0.1:8000/api/events/"
).rstrip("/") + "/"

API_TOKEN = os.getenv(
    "SMARTZONE_API_TOKEN",
    ""
)

HEARTBEAT_URL = API_URL.replace(
    "/events/",
    "/cameras/heartbeat/"
)

UPLOAD_INTERVAL = 10
HEARTBEAT_INTERVAL = 10

CAMERA_ID = "webcam_01"
CAMERA_NAME = "Laptop Webcam"

event_file_lock = threading.RLock()


# ============================================================
# LOCAL EVENT STORAGE
# ============================================================

def read_events():
    if not EVENT_FILE.exists():
        return []

    try:
        with open(
            EVENT_FILE,
            "r",
            encoding="utf-8"
        ) as f:
            events = json.load(f)

        return (
            events
            if isinstance(events, list)
            else []
        )

    except (
        OSError,
        json.JSONDecodeError
    ) as error:
        print("[UPLOAD] Cannot read events:", error)

        return []


def write_events(events):
    EVENT_FILE.parent.mkdir(
        parents=True,
        exist_ok=True
    )

    temporary_file = EVENT_FILE.with_suffix(".tmp")

    with open(
        temporary_file,
        "w",
        encoding="utf-8"
    ) as f:
        json.dump(events, f, indent=4)

    os.replace(
        temporary_file,
        EVENT_FILE
    )


# ============================================================
# SECURITY EVENT UPLOAD
# ============================================================

def upload_event(event):
    if not API_TOKEN:
        print("[UPLOAD] Missing SMARTZONE_API_TOKEN.")
        return False

    image_path = BASE_DIR / event["image"]

    if not image_path.is_file():
        print("[UPLOAD] Missing image:", image_path)
        return False

    timestamp = datetime.fromisoformat(
        event["timestamp"]
    )

    if timestamp.tzinfo is None:
        timestamp = timestamp.astimezone()

    payload = {
        "event_id": event["event_id"],
        "event_type": event["event_type"],
        "timestamp": timestamp.isoformat(),
        "camera": event.get(
            "camera",
            CAMERA_NAME
        ),
        "zone": event.get(
            "zone",
            "Zone A"
        ),
        "object_class": event.get(
            "object_class",
            "person"
        ),
        "confidence": event.get("confidence"),
    }

    try:
        with open(image_path, "rb") as image_file:
            response = requests.post(
                API_URL,
                headers={
                    "Authorization": f"Token {API_TOKEN}"
                },
                data=payload,
                files={
                    "image": (
                        image_path.name,
                        image_file,
                        "image/jpeg"
                    )
                },
                timeout=15
            )

        if response.status_code in (200, 201):
            print(
                f"[UPLOAD] Success: "
                f"{event['event_type']} "
                f"{event['event_id']}"
            )

            return True

        print(
            "[UPLOAD] Server error:",
            response.status_code,
            response.text[:300]
        )

    except (
        requests.RequestException,
        OSError
    ) as error:
        print("[UPLOAD] Failed:", error)

    return False


def upload_pending_events():
    with event_file_lock:
        pending = [
            event.copy()
            for event in read_events()
            if not event.get("uploaded", False)
        ]

    for event in pending:
        if upload_event(event):
            with event_file_lock:
                events = read_events()

                for saved in events:
                    if (
                        saved.get("event_id")
                        == event["event_id"]
                    ):
                        saved["uploaded"] = True
                        break

                write_events(events)


# ============================================================
# CAMERA HEARTBEAT AND ZONE STATE
# ============================================================

def send_heartbeat(active=True):
    if not API_TOKEN:
        print("[HEARTBEAT] Missing SMARTZONE_API_TOKEN.")
        return False

    # Read a thread-safe copy of the current zone state.
    zone_data = zone_state_manager.get_state()

    zone_state = (
        zone_data["zone_state"]
        if active
        else ZONE_UNKNOWN
    )

    zone_updated_at = (
        zone_data["zone_updated_at"]
        if active
        else None
    )

    payload = {
        "camera_id": CAMERA_ID,
        "camera_name": CAMERA_NAME,
        "monitoring_active": active,
        "zone_state": zone_state,
        "zone_updated_at": zone_updated_at,
    }

    try:
        response = requests.post(
            HEARTBEAT_URL,
            headers={
                "Authorization": f"Token {API_TOKEN}"
            },
            json=payload,
            timeout=5
        )

        if response.ok:
            monitoring_status = (
                "ACTIVE"
                if active
                else "INACTIVE"
            )

            print(
                f"[HEARTBEAT] Request successful | "
                f"Monitoring: {monitoring_status} | "
                f"Sent zone: {zone_state}"
            )

            return True

        print(
            "[HEARTBEAT] Failed:",
            response.status_code,
            response.text[:300]
        )

    except requests.RequestException as error:
        print(
            "[HEARTBEAT] Connection error:",
            error
        )

    return False


# ============================================================
# BACKGROUND SYNCHRONIZATION WORKER
# ============================================================

class EdgeSyncWorker:

    def __init__(self):
        self.stop_event = threading.Event()
        self.wake_event = threading.Event()

        self.thread = None

    def start(self):
        if self.thread and self.thread.is_alive():
            return

        self.stop_event.clear()
        self.wake_event.clear()

        self.thread = threading.Thread(
            target=self.run,
            daemon=True
        )

        self.thread.start()

    def notify_new_event(self):
        self.wake_event.set()

    def run(self):
        last_upload = float("-inf")
        last_heartbeat = float("-inf")

        while not self.stop_event.is_set():
            now = time.monotonic()

            # Send heartbeat before processing queued
            # evidence uploads when heartbeat is due.
            if (
                now - last_heartbeat
                >= HEARTBEAT_INTERVAL
            ):
                send_heartbeat(active=True)

                last_heartbeat = time.monotonic()

            if self.stop_event.is_set():
                break

            now = time.monotonic()

            if (
                now - last_upload
                >= UPLOAD_INTERVAL
            ):
                upload_pending_events()

                last_upload = time.monotonic()

            if self.stop_event.is_set():
                break

            self.wake_event.wait(timeout=1)

            if self.wake_event.is_set():
                self.wake_event.clear()

                if not self.stop_event.is_set():
                    upload_pending_events()

                    last_upload = time.monotonic()

    def stop(self):
        self.stop_event.set()
        self.wake_event.set()

        if self.thread:
            self.thread.join(timeout=20)

        # A stopped monitoring system must not
        # report its previous occupancy as current.
        zone_state_manager.reset()

        send_heartbeat(active=False)


# ============================================================
# MANUAL PENDING EVENT UPLOAD
# ============================================================

if __name__ == "__main__":
    upload_pending_events()

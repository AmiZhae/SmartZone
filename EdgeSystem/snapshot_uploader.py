
import os
import queue
import threading

import cv2
import requests


API_EVENTS_URL = os.getenv(
    "SMARTZONE_API_URL",
    "http://127.0.0.1:8000/api/events/"
).rstrip("/") + "/"

API_BASE_URL = API_EVENTS_URL.rsplit(
    "/events/", 1
)[0]

SNAPSHOT_URL = (
    API_BASE_URL + "/cameras/snapshot/upload/"
)

CAMERA_ID = "webcam_01"
CAMERA_NAME = "Laptop Webcam"

SNAPSHOT_INTERVAL = 5.0
JPEG_QUALITY = 75


class SnapshotUploader:
    def __init__(self):
        self.stop_event = threading.Event()
        self.frames = queue.Queue(maxsize=1)
        self.thread = None

    def start(self):
        if self.thread and self.thread.is_alive():
            return

        self.stop_event.clear()

        self.thread = threading.Thread(
            target=self._run,
            daemon=True
        )
        self.thread.start()

    def submit(self, frame):
        if self.stop_event.is_set():
            return

        success, encoded = cv2.imencode(
            ".jpg",
            frame,
            [
                cv2.IMWRITE_JPEG_QUALITY,
                JPEG_QUALITY
            ]
        )

        if not success:
            print("[SNAPSHOT] JPEG encoding failed.")
            return

        image_bytes = encoded.tobytes()

        try:
            self.frames.put_nowait(image_bytes)
        except queue.Full:
            try:
                self.frames.get_nowait()
            except queue.Empty:
                pass

            try:
                self.frames.put_nowait(image_bytes)
            except queue.Full:
                pass

    def _run(self):
        while not self.stop_event.is_set():
            try:
                image_bytes = self.frames.get(
                    timeout=0.5
                )
            except queue.Empty:
                continue

            token = os.getenv(
                "SMARTZONE_API_TOKEN", ""
            )

            if not token:
                print(
                    "[SNAPSHOT] Missing SMARTZONE_API_TOKEN."
                )
                continue

            try:
                response = requests.post(
                    SNAPSHOT_URL,
                    headers={
                        "Authorization": f"Token {token}"
                    },
                    data={
                        "camera_id": CAMERA_ID,
                        "camera_name": CAMERA_NAME,
                    },
                    files={
                        "image": (
                            "latest_snapshot.jpg",
                            image_bytes,
                            "image/jpeg"
                        )
                    },
                    timeout=8
                )

                if response.ok:
                    print("[SNAPSHOT] Uploaded successfully.")
                else:
                    print(
                        "[SNAPSHOT] Upload failed:",
                        response.status_code,
                        response.text[:200]
                    )

            except requests.RequestException as error:
                print("[SNAPSHOT] Connection error:", error)

    def stop(self):
        self.stop_event.set()

        if self.thread:
            self.thread.join(timeout=10)

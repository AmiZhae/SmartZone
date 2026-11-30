
import cv2
import json
import os
import time
import uuid
import torch

from datetime import datetime
from pathlib import Path

from event_uploader import EdgeSyncWorker, event_file_lock

from snapshot_uploader import (
    SnapshotUploader,
    SNAPSHOT_INTERVAL,
)

from zone_state import (
    zone_state_manager,
    ZONE_UNKNOWN,
    ZONE_CLEAR,
    ZONE_OCCUPIED,
)


# ============================================================
# SMARTZONE AI - EDGE MONITORING SYSTEM
# ============================================================

BASE_DIR = Path(__file__).resolve().parent

YOLO_DIR = BASE_DIR / "yolov5"
MODEL_PATH = YOLO_DIR / "yolov5s.pt"

CONFIG_FILE = BASE_DIR / "config.json"

EVIDENCE_DIR = BASE_DIR / "evidence"
IMAGE_DIR = EVIDENCE_DIR / "images"
EVENT_FILE = EVIDENCE_DIR / "events.json"

IMAGE_DIR.mkdir(parents=True, exist_ok=True)

CAMERA_INDEX = 0
CAMERA_NAME = "Laptop Webcam"
ZONE_NAME = "Zone A"

CONFIDENCE_THRESHOLD = 0.45
ENTRY_CONFIRM_FRAMES = 5
EXIT_CONFIRM_SECONDS = 2.0

WINDOW_NAME = "SmartZone AI - Security Monitoring"

DEFAULT_ZONE = [0.30, 0.20, 0.75, 0.85]

sync_worker = EdgeSyncWorker()
snapshot_uploader = SnapshotUploader()


# ============================================================
# ZONE CONFIGURATION
# ============================================================

def load_zone():
    if CONFIG_FILE.exists():
        try:
            with open(CONFIG_FILE, "r", encoding="utf-8") as file:
                config = json.load(file)

            zone = config.get("zone", DEFAULT_ZONE)

            if (
                isinstance(zone, list)
                and len(zone) == 4
                and all(
                    isinstance(value, (int, float))
                    for value in zone
                )
                and 0 <= zone[0] < zone[2] <= 1
                and 0 <= zone[1] < zone[3] <= 1
            ):
                print("[CONFIG] Saved zone loaded.")
                return zone

        except (OSError, ValueError, TypeError) as error:
            print("[CONFIG] Failed to load zone:", error)

    print("[CONFIG] Using default zone.")
    return DEFAULT_ZONE.copy()


def save_zone(zone):
    config = {}

    if CONFIG_FILE.exists():
        try:
            with open(CONFIG_FILE, "r", encoding="utf-8") as file:
                existing = json.load(file)

            if isinstance(existing, dict):
                config = existing

        except (OSError, json.JSONDecodeError):
            pass

    config["zone"] = [
        round(value, 6)
        for value in zone
    ]

    temporary_file = CONFIG_FILE.with_suffix(".tmp")

    with open(temporary_file, "w", encoding="utf-8") as file:
        json.dump(config, file, indent=4)

    os.replace(temporary_file, CONFIG_FILE)

    print("[CONFIG] Zone saved successfully.")


# ============================================================
# ZONE DRAWING
# ============================================================

class ZoneEditor:

    def __init__(self, zone):
        self.saved_zone = zone.copy()
        self.current_zone = zone.copy()

        self.drawing = False
        self.start_point = None
        self.end_point = None

        self.frame_width = 640
        self.frame_height = 480

        self.editing = False

    def set_frame_size(self, width, height):
        self.frame_width = width
        self.frame_height = height

    def get_pixel_zone(self):
        x1, y1, x2, y2 = self.current_zone

        return (
            int(x1 * self.frame_width),
            int(y1 * self.frame_height),
            int(x2 * self.frame_width),
            int(y2 * self.frame_height)
        )

    def mouse_callback(self, event, x, y, flags, param):
        x = max(0, min(x, self.frame_width - 1))
        y = max(0, min(y, self.frame_height - 1))

        if event == cv2.EVENT_LBUTTONDOWN:
            self.drawing = True
            self.editing = True

            self.start_point = (x, y)
            self.end_point = (x, y)

            # Occupancy is unknown while editing.
            zone_state_manager.reset()

        elif event == cv2.EVENT_MOUSEMOVE and self.drawing:
            self.end_point = (x, y)

        elif event == cv2.EVENT_LBUTTONUP and self.drawing:
            self.drawing = False
            self.end_point = (x, y)

            x1 = min(self.start_point[0], x)
            y1 = min(self.start_point[1], y)

            x2 = max(self.start_point[0], x)
            y2 = max(self.start_point[1], y)

            if x2 - x1 < 20 or y2 - y1 < 20:
                print("[ZONE] Zone is too small.")

                self.editing = (
                    self.current_zone != self.saved_zone
                )

                return

            self.current_zone = [
                x1 / self.frame_width,
                y1 / self.frame_height,
                x2 / self.frame_width,
                y2 / self.frame_height,
            ]

            print("[ZONE] New zone drawn. Press S to save.")

    def save(self):
        if self.drawing:
            return False

        save_zone(self.current_zone)

        self.saved_zone = self.current_zone.copy()
        self.editing = False

        zone_state_manager.reset()

        print("[ZONE] New zone activated.")

        return True

    def reset(self):
        self.current_zone = self.saved_zone.copy()

        self.drawing = False
        self.editing = False
        self.start_point = None
        self.end_point = None

        zone_state_manager.reset()

        print("[ZONE] Restored saved zone.")

    def draw(self, frame):
        x1, y1, x2, y2 = self.get_pixel_zone()

        overlay = frame.copy()

        cv2.rectangle(
            overlay,
            (x1, y1),
            (x2, y2),
            (255, 180, 0),
            -1
        )

        cv2.addWeighted(
            overlay,
            0.12,
            frame,
            0.88,
            0,
            frame
        )

        cv2.rectangle(
            frame,
            (x1, y1),
            (x2, y2),
            (255, 180, 0),
            2
        )

        cv2.putText(
            frame,
            "RESTRICTED ZONE",
            (x1 + 5, max(y1 - 10, 20)),
            cv2.FONT_HERSHEY_SIMPLEX,
            0.55,
            (255, 180, 0),
            2
        )

        if (
            self.drawing
            and self.start_point
            and self.end_point
        ):
            cv2.rectangle(
                frame,
                self.start_point,
                self.end_point,
                (0, 255, 255),
                2
            )

        if self.editing:
            cv2.putText(
                frame,
                "ZONE EDIT MODE - Press S to save / R to reset",
                (10, self.frame_height - 20),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.48,
                (0, 255, 255),
                2
            )


# ============================================================
# EVIDENCE EVENT SAVING
# ============================================================

def save_event(event_type, frame, confidence=None):
    now = datetime.now().astimezone()

    timestamp = now.isoformat()

    event_id = (
        now.strftime("%Y%m%d_%H%M%S_%f")
        + "_"
        + uuid.uuid4().hex[:8]
    )

    filename = f"{event_type}_{event_id}.jpg"
    image_path = IMAGE_DIR / filename

    image_saved = cv2.imwrite(
        str(image_path),
        frame
    )

    if not image_saved:
        print("[EVENT] Failed to save evidence image.")
        return

    event = {
        "event_id": event_id,
        "event_type": event_type,
        "timestamp": timestamp,
        "camera": CAMERA_NAME,
        "zone": ZONE_NAME,
        "object_class": "person",
        "confidence": (
            float(confidence)
            if confidence is not None
            else None
        ),
        "image": str(
            image_path.relative_to(BASE_DIR)
        ).replace("\\", "/"),
        "uploaded": False
    }

    with event_file_lock:
        events = []

        if EVENT_FILE.exists():
            try:
                with open(
                    EVENT_FILE,
                    "r",
                    encoding="utf-8"
                ) as file:
                    events = json.load(file)

                if not isinstance(events, list):
                    events = []

            except (
                OSError,
                json.JSONDecodeError
            ) as error:
                print(
                    "[EVENT] Cannot read event history:",
                    error
                )
                return

        events.append(event)

        temporary_file = EVENT_FILE.with_suffix(".tmp")

        with open(
            temporary_file,
            "w",
            encoding="utf-8"
        ) as file:
            json.dump(events, file, indent=4)

        os.replace(temporary_file, EVENT_FILE)

    print(f"[EVENT] {event_type} | {timestamp}")

    sync_worker.notify_new_event()


# ============================================================
# PERSON DETECTION
# ============================================================

def load_model():
    if not YOLO_DIR.exists():
        raise FileNotFoundError(
            f"YOLOv5 directory not found: {YOLO_DIR}"
        )

    if not MODEL_PATH.exists():
        raise FileNotFoundError(
            f"YOLOv5 weights not found: {MODEL_PATH}"
        )

    print("[SmartZone AI] Loading YOLOv5...")

    model = torch.hub.load(
        str(YOLO_DIR),
        "custom",
        path=str(MODEL_PATH),
        source="local"
    )

    model.conf = CONFIDENCE_THRESHOLD
    model.classes = [0]

    print("[SmartZone AI] YOLOv5 loaded.")

    return model


def detect_people(model, frame):
    rgb_frame = cv2.cvtColor(
        frame,
        cv2.COLOR_BGR2RGB
    )

    results = model(rgb_frame)

    detections = []

    for detection in results.xyxy[0].cpu().numpy():
        x1, y1, x2, y2, confidence, class_id = detection

        if int(class_id) != 0:
            continue

        if confidence < CONFIDENCE_THRESHOLD:
            continue

        detections.append({
            "bbox": (
                int(x1),
                int(y1),
                int(x2),
                int(y2)
            ),
            "confidence": float(confidence)
        })

    return detections


def point_inside_zone(point, zone):
    x, y = point
    x1, y1, x2, y2 = zone

    return x1 <= x <= x2 and y1 <= y <= y2


# ============================================================
# ZONE STATE RESOLUTION
# ============================================================

def resolve_zone_state(
    zone_editor,
    inside_zone,
    person_in_zone
):
    # Never report a clear zone during editing.
    if zone_editor.editing or zone_editor.drawing:
        return ZONE_UNKNOWN

    # Preserve confirmed occupancy while waiting
    # for the existing exit confirmation.
    if inside_zone:
        return ZONE_OCCUPIED

    # A person is detected, but entry confirmation
    # has not yet reached the required frame count.
    if person_in_zone:
        return ZONE_UNKNOWN

    return ZONE_CLEAR


def get_zone_display(state):
    if state == ZONE_OCCUPIED:
        return (
            "INTRUSION DETECTED",
            (0, 0, 255)
        )

    if state == ZONE_CLEAR:
        return (
            "ZONE CLEAR",
            (0, 255, 0)
        )

    return (
        "ZONE STATUS UNKNOWN",
        (0, 255, 255)
    )


# ============================================================
# MAIN MONITORING LOOP
# ============================================================

def main():
    zone_state_manager.reset()

    zone_editor = ZoneEditor(load_zone())

    model = load_model()

    cap = cv2.VideoCapture(CAMERA_INDEX)

    if not cap.isOpened():
        print("[ERROR] Unable to open webcam.")
        cap.release()
        return

    cv2.namedWindow(WINDOW_NAME)

    cv2.setMouseCallback(
        WINDOW_NAME,
        zone_editor.mouse_callback
    )

    inside_zone = False
    entry_frames = 0
    exit_start_time = None
    last_confidence = None

    last_snapshot_time = 0.0

    print()
    print("================================")
    print(" SMARTZONE AI MONITORING STARTED")
    print("================================")
    print("Mouse Drag : Draw restricted zone")
    print("S          : Save new zone")
    print("R          : Reset zone")
    print("Q          : Quit")
    print("================================")
    print()

    try:
        sync_worker.start()
        snapshot_uploader.start()

        while True:
            success, frame = cap.read()

            if not success:
                print("[ERROR] Cannot read webcam frame.")

                zone_state_manager.reset()

                break

            height, width = frame.shape[:2]

            zone_editor.set_frame_size(width, height)

            detections = detect_people(model, frame)

            zone_pixels = zone_editor.get_pixel_zone()

            person_in_zone = False
            highest_confidence = None

            # Pending event for the current frame.
            pending_event = None
            pending_confidence = None

            for detection in detections:
                x1, y1, x2, y2 = detection["bbox"]

                confidence = detection["confidence"]

                # Bounding-box center detection.
                center_x = (x1 + x2) // 2
                center_y = (y1 + y2) // 2

                is_inside = point_inside_zone(
                    (center_x, center_y),
                    zone_pixels
                )

                if is_inside:
                    person_in_zone = True

                    if (
                        highest_confidence is None
                        or confidence > highest_confidence
                    ):
                        highest_confidence = confidence

                box_color = (
                    (0, 0, 255)
                    if is_inside
                    else (0, 255, 0)
                )

                cv2.rectangle(
                    frame,
                    (x1, y1),
                    (x2, y2),
                    box_color,
                    2
                )

                cv2.circle(
                    frame,
                    (center_x, center_y),
                    5,
                    box_color,
                    -1
                )

                cv2.putText(
                    frame,
                    f"Person {confidence:.2f}",
                    (x1, max(y1 - 10, 20)),
                    cv2.FONT_HERSHEY_SIMPLEX,
                    0.55,
                    box_color,
                    2
                )

            zone_editor.draw(frame)

            # ================================================
            # EXISTING ENTRY AND EXIT CONFIRMATION
            # ================================================

            if zone_editor.editing:
                entry_frames = 0
                exit_start_time = None

            else:
                if person_in_zone:
                    entry_frames += 1
                    exit_start_time = None

                    if highest_confidence is not None:
                        last_confidence = highest_confidence

                    if (
                        not inside_zone
                        and entry_frames >= ENTRY_CONFIRM_FRAMES
                    ):
                        inside_zone = True

                        pending_event = "ZONE_ENTRY"
                        pending_confidence = last_confidence

                else:
                    entry_frames = 0

                    if inside_zone:
                        if exit_start_time is None:
                            exit_start_time = time.monotonic()

                        elapsed = (
                            time.monotonic()
                            - exit_start_time
                        )

                        if elapsed >= EXIT_CONFIRM_SECONDS:
                            inside_zone = False
                            exit_start_time = None

                            pending_event = "ZONE_EXIT"
                            pending_confidence = last_confidence

                            last_confidence = None

            # ================================================
            # UPDATE SHARED ZONE STATE
            # ================================================

            current_zone_state = resolve_zone_state(
                zone_editor=zone_editor,
                inside_zone=inside_zone,
                person_in_zone=person_in_zone
            )

            zone_state_manager.update(
                current_zone_state
            )

            status_text, status_color = get_zone_display(
                current_zone_state
            )

            # ================================================
            # DRAW MONITORING STATUS
            # ================================================

            cv2.rectangle(
                frame,
                (0, 0),
                (width, 45),
                (25, 25, 25),
                -1
            )

            cv2.putText(
                frame,
                status_text,
                (15, 32),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.8,
                status_color,
                2
            )

            # Save evidence after drawing the correct
            # zone status on the frame.
            if pending_event is not None:
                save_event(
                    pending_event,
                    frame,
                    pending_confidence
                )

            # ================================================
            # CAMERA SNAPSHOT
            # ================================================

            now = time.monotonic()

            if now - last_snapshot_time >= SNAPSHOT_INTERVAL:
                snapshot_uploader.submit(frame)

                last_snapshot_time = now

            cv2.imshow(WINDOW_NAME, frame)

            key = cv2.waitKey(1) & 0xFF

            # ================================================
            # KEYBOARD CONTROLS
            # ================================================

            if key == ord("q"):
                break

            elif key == ord("s"):
                if zone_editor.save():
                    inside_zone = False
                    entry_frames = 0
                    exit_start_time = None
                    last_confidence = None

                    zone_state_manager.reset()

            elif key == ord("r"):
                zone_editor.reset()

                inside_zone = False
                entry_frames = 0
                exit_start_time = None
                last_confidence = None

                zone_state_manager.reset()

    except KeyboardInterrupt:
        print("\n[SmartZone AI] Interrupted by user.")

    finally:
        # Mark the occupancy unknown before shutting down.
        zone_state_manager.reset()

        cap.release()
        cv2.destroyAllWindows()

        snapshot_uploader.stop()
        sync_worker.stop()

        print("[SmartZone AI] Monitoring stopped.")


if __name__ == "__main__":
    main()

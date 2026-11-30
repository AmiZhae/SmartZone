
import threading
import time

from datetime import datetime, timezone


# ============================================================
# SMARTZONE AI - ZONE STATE MANAGER
# ============================================================

ZONE_UNKNOWN = "UNKNOWN"
ZONE_CLEAR = "CLEAR"
ZONE_OCCUPIED = "OCCUPIED"

VALID_ZONE_STATES = {
    ZONE_UNKNOWN,
    ZONE_CLEAR,
    ZONE_OCCUPIED,
}

ZONE_STATE_STALE_SECONDS = 20.0


class ZoneStateManager:

    def __init__(self):

        self._lock = threading.RLock()

        self._state = ZONE_UNKNOWN
        self._updated_at = None
        self._last_observation = None

    def update(self, state):

        if state not in VALID_ZONE_STATES:
            raise ValueError(
                f"Invalid zone state: {state}"
            )

        with self._lock:

            previous_state = self._state

            self._state = state

            self._updated_at = datetime.now(
                timezone.utc
            ).isoformat()

            self._last_observation = time.monotonic()

            changed = previous_state != state

            if changed:
                print(
                    f"[ZONE STATE] "
                    f"{previous_state} -> {state}"
                )

            return changed

    def reset(self):

        return self.update(ZONE_UNKNOWN)

    def get_state(self):

        with self._lock:

            stale = (
                self._last_observation is None
                or time.monotonic()
                - self._last_observation
                >= ZONE_STATE_STALE_SECONDS
            )

            if stale:
                return {
                    "zone_state": ZONE_UNKNOWN,
                    "zone_updated_at": self._updated_at,
                }

            return {
                "zone_state": self._state,
                "zone_updated_at": self._updated_at,
            }


# Shared instance used by the monitoring
# loop and background synchronization worker.

zone_state_manager = ZoneStateManager()

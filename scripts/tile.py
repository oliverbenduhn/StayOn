"""Wait for the requested Quick Settings tile before sending a single tap."""
import time


def bound(dump, component):
    target = False
    for line in dump.splitlines():
        fields = line.split()
        if line.lstrip().startswith("* ServiceRecord{"):
            target = len(fields) >= 4 and fields[3].rstrip("}") == component
        elif target and "received=true" in fields and "hasBound=true" in fields:
            return True
    return False


def wait_for_tile(shell, component):
    # A newly registered tile can briefly bind before System UI starts listening.
    previous = False
    for _ in range(30):
        current = bound(shell("dumpsys", "activity", "services", component), component)
        if previous and current:
            return
        previous = current
        time.sleep(0.5)
    raise SystemExit(f"Quick Settings did not bind {component}")

"""Sample local health endpoints, emitting one JSON record per observation."""
import argparse
import json
import time
from datetime import datetime, timezone

from rehearse import monitor


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--samples", type=int, default=1)
    args = parser.parse_args()
    if not 1 <= args.samples <= 360:
        parser.error("Expected 1 to 360 samples")
    alerted = False
    for i in range(args.samples):
        if i:
            time.sleep(10)
        sample = monitor(8080)
        sample["at"] = datetime.now(timezone.utc).isoformat()
        print(json.dumps(sample), flush=True)
        alerted |= sample["alert"]
    raise SystemExit(1 if alerted else 0)

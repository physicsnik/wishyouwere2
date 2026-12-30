#!/usr/bin/env python3
import json
import os
import sys

ASSETS = "app/src/main/assets"


def main():
    errors = []
    map_path = os.path.join(ASSETS, "world_map.webp")
    if not os.path.exists(map_path):
        errors.append("Missing world_map.webp")

    for name in ("postcards.json", "postcards_wikimedia.json"):
        path = os.path.join(ASSETS, name)
        with open(path, "r", encoding="utf-8") as f:
            data = json.load(f)
        seen = set()
        for c in data["cards"]:
            cid = c["id"]
            if cid in seen:
                errors.append(f"Duplicate id {cid} in {name}")
            seen.add(cid)
            if not (-90 <= c["lat"] <= 90 and -180 <= c["lon"] <= 180):
                errors.append(f"Invalid lat/lon on {cid}")
            if name == "postcards.json":
                for k in ("assetPath", "thumbPath"):
                    p = os.path.join(ASSETS, c[k])
                    if not os.path.exists(p):
                        errors.append(f"Missing cartoon asset: {p}")
            else:
                if not c.get("wikimediaQuery", {}).get("searchQuery"):
                    errors.append(f"Missing wikimediaQuery.searchQuery on {cid}")

    with open(os.path.join(ASSETS, "daily_schedule.json"), "r", encoding="utf-8") as f:
        sched = json.load(f)
    with open(os.path.join(ASSETS, "postcards.json"), "r", encoding="utf-8") as f:
        valid_ids = {c["id"] for c in json.load(f)["cards"]}
    for issue in sched["issues"]:
        for cid in issue["cardIds"]:
            if cid not in valid_ids:
                errors.append(f"Issue #{issue['issueNumber']} references unknown id {cid}")

    if errors:
        print("VALIDATION FAILED:")
        for e in errors:
            print(" -", e)
        sys.exit(1)
    print("Catalog & asset validation passed cleanly.")


if __name__ == "__main__":
    main()

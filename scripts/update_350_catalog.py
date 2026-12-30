#!/usr/bin/env python3
"""Verifies assets for all 350 cards in postcards.json and updates daily_schedule.json to 70 issues.
"""

import datetime
import json
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import poster_engine

ASSETS_DIR = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets")
POSTCARDS_JSON = os.path.join(ASSETS_DIR, "postcards.json")
SCHEDULE_JSON = os.path.join(ASSETS_DIR, "daily_schedule.json")
CARDS_DIR = os.path.join(ASSETS_DIR, "cards")
THUMBS_DIR = os.path.join(ASSETS_DIR, "thumbs")

def main():
    print("Loading postcards.json...")
    with open(POSTCARDS_JSON, "r", encoding="utf-8") as f:
        data = json.load(f)

    cards = data["cards"]
    print(f"Total postcards in catalog: {len(cards)}")

    # Check image assets
    rendered_count = 0
    for card in cards:
        cid = card["id"]
        card_out = os.path.join(CARDS_DIR, f"{cid}.webp")
        thumb_out = os.path.join(THUMBS_DIR, f"{cid}.webp")

        if not os.path.exists(card_out) or not os.path.exists(thumb_out):
            print(f"Rendering missing asset for {cid} ({card.get('city')}, {card.get('country')})...")
            # Map attributes to poster engine fallback
            scene = card.get("scene", "historic_square")
            palette_key = card.get("palette_key", "mediterranean")
            mood = card.get("mood", "day")
            poster_engine.render_poster(
                card_id=cid,
                scene=scene,
                palette_key=palette_key,
                mood=mood,
                card_out=card_out,
                thumb_out=thumb_out,
            )
            rendered_count += 1

    print(f"Asset check finished. Rendered {rendered_count} missing assets.")

    # Re-generate daily_schedule.json for 70 issues (350 cards, 5 per issue)
    cards_per_issue = 5
    num_issues = len(cards) // cards_per_issue  # 350 // 5 = 70 issues

    schedule_data = {
        "epochDate": "2026-12-25",
        "cardsPerIssue": cards_per_issue,
        "issues": []
    }

    epoch = datetime.date(2026, 12, 25)

    titles = [
        "Postcards from Four Horizons", "Salt, Stone & Twilight", "The Golden Latitude",
        "Voices of Coastal Winds", "Shadows on Granite Peaks", "Islands in the Sky",
        "Whispers of Old Citadel Walls", "Where Sun Meets Coral Reefs", "Echoes of Ancient Spires",
        "Beyond the Silent Fjords", "Sunlight Over Emerald Valleys", "Traces of Desert Empires",
        "Breezes of Tropical Palms", "Moonlight on High Steppes"
    ]

    for i in range(num_issues):
        issue_date = epoch + datetime.timedelta(days=i)
        issue_cards = cards[i * cards_per_issue:(i + 1) * cards_per_issue]

        t_idx = i % len(titles)
        vol = (i // len(titles)) + 1
        title = f"{titles[t_idx]} - Vol. {vol}"

        schedule_data["issues"].append({
            "issueNumber": i + 1,
            "date": issue_date.isoformat(),
            "title": title,
            "cardIds": [c["id"] for c in issue_cards]
        })

    with open(SCHEDULE_JSON, "w", encoding="utf-8") as f:
        json.dump(schedule_data, f, indent=2, ensure_ascii=False)
    print(f"Saved daily_schedule.json with {len(schedule_data['issues'])} issues (covering {len(cards)} postcards).")

if __name__ == "__main__":
    main()

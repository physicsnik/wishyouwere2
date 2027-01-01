#!/usr/bin/env python3
"""Expands WishYouWere catalogs from 350 to 500 cards (Cartoon + Wikimedia + Daily Schedule).

- Appends 150 curated destinations across 6 continents to postcards.json (350 -> 500).
- Renders 800x1000 WebP vintage travel-poster artwork and 280x350 WebP thumbnails
  for all new cards using ImageMagick MVG vector rendering (no text spoilers).
- Expands postcards_wikimedia.json from 100 to 500 destinations with tailored search queries.
- Expands daily_schedule.json from 70 to 100 unique daily issues (500 cards, 5/issue).
"""

import concurrent.futures
import datetime
import hashlib
import json
import math
import os
import random
import subprocess
import sys
import tempfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
POSTCARDS_JSON = os.path.join(ASSETS, "postcards.json")
WIKIMEDIA_JSON = os.path.join(ASSETS, "postcards_wikimedia.json")
SCHEDULE_JSON = os.path.join(ASSETS, "daily_schedule.json")
CARDS_DIR = os.path.join(ASSETS, "cards")
THUMBS_DIR = os.path.join(ASSETS, "thumbs")

# 18 curated vintage gouache/poster palettes:
# (sky_top, sky_mid, sky_bot, sun, far_layer, mid_layer, near_layer, accent, water_top, water_bot)
PALETTES = {
    "mediterranean": ("#1B5678", "#5FA8C4", "#F6E7C1", "#FFF3CC", "#6795A8", "#31697A", "#1C3F4C", "#D96B43", "#2A6D86", "#173D4F"),
    "alpine_sun": ("#214E82", "#6FA3CF", "#F7E5C4", "#FFF5D6", "#8DA8BF", "#4A7269", "#213E38", "#E07D42", "#457B96", "#25495C"),
    "autumn_gold": ("#334E6E", "#99A9BD", "#F5C694", "#FFE8B8", "#8A6D72", "#B54D35", "#441E1C", "#E89B41", "#4C6A82", "#283949"),
    "cobalt_aegean": ("#133D87", "#3A81CC", "#D6ECFA", "#FFF9E2", "#7AA4CE", "#245F96", "#133252", "#F7F3EA", "#236299", "#13385B"),
    "copper_canyon": ("#42273D", "#B25140", "#F6C488", "#FFE0A3", "#A4533E", "#753326", "#381815", "#F0B65E", "#6B454B", "#392128"),
    "coral_sunset": ("#2F2D59", "#C75F67", "#FBC88E", "#FFE7B5", "#7B4A69", "#4D2E4C", "#25182B", "#F2A65A", "#684266", "#2D1D3B"),
    "emerald_mist": ("#1D4A38", "#4B9974", "#DCF0E0", "#FFF8DE", "#5C857A", "#2E6D53", "#163529", "#E5B45B", "#377B68", "#1A473A"),
    "golden_city": ("#1F3154", "#88606E", "#F6C47B", "#FFE4A6", "#725261", "#44344E", "#1F1A2B", "#E69E45", "#4A4865", "#24243B"),
    "lavender_dawn": ("#3E365C", "#9A84D6", "#F7D4C5", "#FFF0D0", "#8270A3", "#544778", "#2B2440", "#F2B066", "#66598E", "#332C4E"),
    "nordic_aurora": ("#0B182E", "#163652", "#2D6C70", "#9EF5CF", "#234E5E", "#14303F", "#0A1B26", "#66F0B8", "#173C4B", "#0B1E29"),
    "nordic_slate": ("#2B3B4F", "#5D7690", "#D0DCE5", "#FBE4B4", "#6B8296", "#3E5266", "#1F2B38", "#D98A4A", "#46637A", "#223445"),
    "pastel_lisbon": ("#4A80B4", "#98C1DC", "#FBE5CA", "#FFF3D4", "#D8A69E", "#C46D5E", "#3A4960", "#F0BE4C", "#4E82A8", "#2B4F6B"),
    "rose_petra": ("#402437", "#A85668", "#F6C5A8", "#FFE2B8", "#B56A63", "#7F3B3A", "#3D1C1E", "#E6A868", "#7D4C52", "#402229"),
    "sahara_amber": ("#613622", "#CC8146", "#F9E0A8", "#FFF0C2", "#BD7C3D", "#915024", "#4D2612", "#F2C56D", "#A86E3B", "#5E391B"),
    "sakura_spring": ("#4D6D94", "#AEC1D4", "#F8DCDF", "#FFF5EC", "#CA9FA9", "#805D6E", "#352938", "#F29BB2", "#6A86A6", "#364A63"),
    "sunset_bay": ("#262D57", "#B4505E", "#F9B66B", "#FFE49E", "#674361", "#3A2F4D", "#1C1C36", "#F0A352", "#523F63", "#26203B"),
    "tropical_jade": ("#0E5E68", "#30A6A2", "#DCF3DF", "#FFF5CE", "#3E8B80", "#1E625D", "#0E3637", "#F2B857", "#218C8A", "#0E484B"),
    "winter_snow": ("#2B4466", "#7294B8", "#E9F1F8", "#FFF3D6", "#A7BED4", "#62809E", "#263B54", "#D97548", "#5A7D9E", "#2A425C"),
}

DEFAULT_EXCLUDE = ["map", "logo", "flag", "coat of arms", "diagram", "sign", "chart", "locator"]

# 150 curated new destinations:
# (id, city, region, country, iso2, lat, lon, continent, difficulty, dateLabel, themes, hint, fact, wikiQuery, scene, palette)
NEW_CARDS = [
    # ==================== EUROPE (35) ====================
    ("es-madrid-01", "Madrid", "Community of Madrid", "Spain", "ES", 40.4168, -3.7038, "Europe", 1, "05 Mar",
     ["palace", "plaza", "heritage"],
     "Balconied sandstone facades ring a grand central plaza near lush royal gardens and gilded domes.",
     "At roughly 650 meters above sea level, Madrid is Europe's highest major capital city.",
     "Royal Palace of Madrid Plaza Mayor architecture", "historic_square", "golden_city"),
    ("de-berlin-01", "Berlin", "Berlin", "Germany", "DE", 52.5200, 13.4050, "Europe", 1, "06 Mar",
     ["monument", "skyline", "heritage"],
     "A neoclassical sandstone colonnade gate and a soaring sphere-topped television tower anchor broad leafy avenues.",
     "The Brandenburg Gate was completed in 1791 and stands as a symbol of European unity.",
     "Brandenburg Gate Berlin sunset landmark", "skyline_tower", "sunset_bay"),
    ("de-munich-01", "Munich", "Bavaria", "Germany", "DE", 48.1351, 11.5820, "Europe", 1, "07 Mar",
     ["spires", "square", "alps"],
     "Twin onion-capped brick church towers and a neo-Gothic carillon hall rise above cobblestone beer-garden squares.",
     "The Frauenkirche's 99-meter twin towers have defined Bavaria's capital skyline since 1494.",
     "Marienplatz Munich Frauenkirche Bavaria", "historic_square", "autumn_gold"),
    ("de-hamburg-01", "Hamburg", "Hamburg", "Germany", "DE", 53.5511, 9.9937, "Europe", 2, "08 Mar",
     ["harbor", "canals", "brick"],
     "Red-brick gabled warehouses stand directly in tidal canals beside a wave-roofed glass concert hall.",
     "Hamburg's Speicherstadt is the world's largest historic timber-pile warehouse district.",
     "Speicherstadt Elbphilharmonie Hamburg canal", "canal_town", "nordic_slate"),
    ("be-brussels-01", "Brussels", "Brussels-Capital", "Belgium", "BE", 50.8503, 4.3517, "Europe", 1, "09 Mar",
     ["gilded", "square", "heritage"],
     "Gilded Baroque guildhalls and a lacy Gothic town hall spire enclose a cobblestone square famous for flower carpets.",
     "Brussels' Grand-Place dates from the 15th to 17th centuries and is listed as a UNESCO World Heritage site.",
     "Grand Place Brussels guildhalls evening", "historic_square", "golden_city"),
    ("be-ghent-01", "Ghent", "East Flanders", "Belgium", "BE", 51.0543, 3.7174, "Europe", 2, "10 Mar",
     ["canals", "medieval", "towers"],
     "Three aligned medieval stone towers reflect in a quiet Flemish river flanked by stepped-gable merchant houses.",
     "Graslei and Korenlei formed medieval Ghent's thriving grain port along the River Lys.",
     "Graslei Ghent Belgium canal medieval", "canal_town", "pastel_lisbon"),
    ("ch-zurich-01", "Zurich", "Zurich", "Switzerland", "CH", 47.3769, 8.5417, "Europe", 1, "11 Mar",
     ["lake", "spires", "alps"],
     "Twin Romanesque cathedral towers look down on a clear glacial river emptying from an alpine lake.",
     "Grossmünster's twin towers overlook Lake Zurich and the distant snow-dusted Glarus Alps.",
     "Zurich Limmat Grossmunster lake Alps", "alpine_lake", "alpine_sun"),
    ("ch-geneva-01", "Geneva", "Geneva", "Switzerland", "CH", 46.2044, 6.1432, "Europe", 1, "12 Mar",
     ["fountain", "lake", "alps"],
     "A 140-meter plume of white lake water shoots skyward from a crescent bay framed by French-speaking quays and peaks.",
     "Geneva's Jet d'Eau pumps 500 liters of water per second at 200 kilometers per hour.",
     "Jet d'Eau Lake Geneva Alps Switzerland", "alpine_lake", "alpine_sun"),
    ("fr-lyon-01", "Lyon", "Auvergne-Rhône-Alpes", "France", "FR", 45.7640, 4.8357, "Europe", 2, "13 Mar",
     ["river", "hilltop", "heritage"],
     "A white hilltop basilica watches over ochre Renaissance rooftops where two broad rivers converge.",
     "Old Lyon hides centuries-old covered passageways called traboules once used by silk weavers.",
     "Basilica of Notre-Dame de Fourviere Lyon Saone", "river_bridges", "pastel_lisbon"),
    ("fr-marseille-01", "Marseille", "Provence", "France", "FR", 43.2965, 5.3698, "Europe", 2, "14 Mar",
     ["harbor", "coastal", "mediterranean"],
     "Forests of sailboat masts fill a sun-washed Old Port guarded by a hilltop gilded basilica and white limestone calanques.",
     "Founded by Greek sailors around 600 BC, Marseille is France's oldest city.",
     "Vieux Port Marseille Notre-Dame de la Garde", "harbor_bay", "mediterranean"),
    ("fr-strasbourg-01", "Strasbourg", "Grand Est", "France", "FR", 48.5734, 7.7521, "Europe", 2, "15 Mar",
     ["canals", "timber", "cathedral"],
     "Half-timbered flower-decked cottages overhang stone canal locks beneath a soaring pink-sandstone cathedral spire.",
     "Strasbourg Cathedral was the tallest building in the world from 1647 to 1874.",
     "Petite France Strasbourg half timbered canal", "canal_town", "autumn_gold"),
    ("fr-avignon-01", "Avignon", "Provence", "France", "FR", 43.9493, 4.8055, "Europe", 2, "16 Mar",
     ["palace", "bridge", "medieval"],
     "A monumental Gothic stone fortress palace towers beside a famous half-built medieval stone bridge over the Rhône.",
     "The Palais des Papes served as the seat of the Western papacy for much of the 14th century.",
     "Pont d'Avignon Palais des Papes Rhone", "river_bridges", "vintage_sepia" if False else "rose_petra"),
    ("fr-carcassonne-01", "Carcassonne", "Occitanie", "France", "FR", 43.2130, 2.3491, "Europe", 2, "17 Mar",
     ["castle", "medieval", "fortress"],
     "Fifty-two slate-coned rampart towers encircle a hilltop medieval citadel above Languedoc vineyards.",
     "La Cité de Carcassonne preserves double concentric curtain walls spanning three kilometers.",
     "Cite de Carcassonne medieval fortress France", "hilltop_castle", "autumn_gold"),
    ("it-naples-01", "Naples", "Campania", "Italy", "IT", 40.8518, 14.2681, "Europe", 1, "18 Mar",
     ["volcano", "bay", "coastal"],
     "A broad terracotta waterfront curves around a glittering blue bay watched by an unmistakable volcanic cone.",
     "Mount Vesuvius rises just nine kilometers east of Naples across the Gulf of Naples.",
     "Bay of Naples Mount Vesuvius Castel dell'Ovo", "volcano_bay", "mediterranean"),
    ("it-palermo-01", "Palermo", "Sicily", "Italy", "IT", 38.1157, 13.3615, "Europe", 2, "19 Mar",
     ["domes", "heritage", "mediterranean"],
     "Crimson Arab-Norman church domes and baroque marble fountains glow under warm Mediterranean sun beside limestone cliffs.",
     "Palermo's architecture uniquely blends Byzantine mosaics, Islamic domes, and Norman stonework.",
     "Palermo Cathedral San Giovanni degli Eremiti Sicily", "domed_citadel", "rose_petra"),
    ("it-bologna-01", "Bologna", "Emilia-Romagna", "Italy", "IT", 44.4949, 11.3426, "Europe", 2, "20 Mar",
     ["towers", "porticoes", "brick"],
     "Two leaning medieval brick towers rise over miles of terracotta arcades and warm ochre rooftops.",
     "Founded in 1088, the University of Bologna is the oldest continuously operating university in the world.",
     "Two Towers Bologna Asinelli porticoes Italy", "historic_square", "copper_canyon"),
    ("it-siena-01", "Siena", "Tuscany", "Italy", "IT", 43.3188, 11.3308, "Europe", 2, "21 Mar",
     ["square", "medieval", "hilltop"],
     "A shell-shaped red-brick piazza slopes toward a slender Gothic bell tower ringed by rolling cypress hills.",
     "Piazza del Campo's nine radiating brick segments represent Siena's medieval Council of Nine.",
     "Piazza del Campo Siena Torre del Mangia Tuscany", "historic_square", "copper_canyon"),
    ("it-capri-01", "Capri", "Campania", "Italy", "IT", 40.5532, 14.2222, "Europe", 1, "22 Mar",
     ["island", "cliffs", "coastal"],
     "Three towering limestone sea stacks pierce cobalt Tyrrhenian waters below terraced lemon groves and cliff villas.",
     "Capri's Faraglioni rock arches rise over 100 meters straight out of the Mediterranean Sea.",
     "Faraglioni Capri island Italy coast", "coastal_cliffs", "cobalt_aegean"),
    ("it-lake-como-01", "Bellagio", "Lombardy", "Italy", "IT", 45.9866, 9.2618, "Europe", 1, "23 Mar",
     ["lake", "alps", "villas"],
     "Pastel lakeside villas and cypress-lined stairways occupy a wooded promontory where a Y-shaped alpine lake forks.",
     "Bellagio sits at the exact meeting point of Lake Como's three glacial branches beneath the Alps.",
     "Bellagio Lake Como Italy Alps waterfront", "alpine_lake", "alpine_sun"),
    ("gr-thessaloniki-01", "Thessaloniki", "Central Macedonia", "Greece", "GR", 40.6401, 22.9444, "Europe", 2, "24 Mar",
     ["tower", "waterfront", "mediterranean"],
     "A cylindrical 15th-century stone fortress tower guards a lively palm-edged Aegean promenade at sunset.",
     "The White Tower of Thessaloniki stands on the Thermaic Gulf promenade as the city's historic emblem.",
     "White Tower of Thessaloniki waterfront Greece", "harbor_bay", "sunset_bay"),
    ("gr-chania-01", "Chania", "Crete", "Greece", "GR", 35.5138, 24.0180, "Europe", 2, "25 Mar",
     ["lighthouse", "harbor", "mediterranean"],
     "A honey-colored Venetian lighthouse marks the stone breakwater of an old harbor backed by the White Mountains.",
     "Chania's Venetian Harbor blends 14th-century shipyards, Ottoman mosques, and Cretan tavernas.",
     "Chania Venetian Harbor Lighthouse Crete Greece", "harbor_bay", "mediterranean"),
    ("gr-mykonos-01", "Mykonos", "Cyclades", "Greece", "GR", 37.4467, 25.3289, "Europe", 1, "26 Mar",
     ["windmills", "island", "coastal"],
     "A row of whitewashed thatched windmills turns above bright turquoise surf and blue-shuttered island lanes.",
     "Built by Venetians in the 16th century, Mykonos' Kato Mili windmills once milled island wheat using Meltemi winds.",
     "Mykonos windmills Little Venice Cyclades Greece", "coastal_cliffs", "cobalt_aegean"),
    ("gr-corfu-01", "Corfu", "Ionian Islands", "Greece", "GR", 39.6243, 19.9217, "Europe", 2, "27 Mar",
     ["island", "fortress", "coastal"],
     "Emerald cypress slopes and Venetian pastel arcades overlook a tiny white monastery islet in the Ionian Sea.",
     "Corfu Old Town is flanked by two massive Venetian fortresses built to guard the Adriatic entrance.",
     "Corfu Old Town Vlacherna Monastery Greece", "coastal_cliffs", "mediterranean"),
    ("hr-split-01", "Split", "Dalmatia", "Croatia", "HR", 43.5081, 16.4402, "Europe", 1, "28 Mar",
     ["palace", "harbor", "mediterranean"],
     "Ancient Roman stone columns and a gleaming bell tower rise directly inside a palm-lined Adriatic port.",
     "Split's old town grew inside Emperor Diocletian's sprawling 4th-century seaside retirement palace.",
     "Diocletian Palace Split Riva Croatia", "harbor_bay", "mediterranean"),
    ("hr-plitvice-01", "Plitvice Lakes", "Lika-Senj", "Croatia", "HR", 44.8654, 15.5820, "Europe", 1, "29 Mar",
     ["waterfall", "lake", "forest"],
     "Wooden footbridges wind across sixteen terraced turquoise karst lakes linked by foaming travertine waterfalls.",
     "Naturally deposited limestone barriers continually reshape Plitvice's cascading emerald lakes.",
     "Plitvice Lakes waterfalls Croatia boardwalk", "waterfall_jungle", "emerald_mist"),
    ("pl-warsaw-01", "Warsaw", "Masovia", "Poland", "PL", 52.2297, 21.0122, "Europe", 1, "30 Mar",
     ["square", "heritage", "castle"],
     "Brightly painted Renaissance townhouses and a royal red-brick castle encircle a rebuilt market square.",
     "Warsaw's historic Old Town was meticulously reconstructed brick by brick after World War II.",
     "Warsaw Old Town Market Place Royal Castle", "historic_square", "pastel_lisbon"),
    ("pl-gdansk-01", "Gdańsk", "Pomerania", "Poland", "PL", 54.3520, 18.6466, "Europe", 2, "31 Mar",
     ["harbor", "medieval", "canals"],
     "A towering medieval wooden port crane leans over a Baltic river lined with narrow pastel Hanseatic gables.",
     "The 15th-century Żuraw crane in Gdańsk was once the largest working port crane in medieval Europe.",
     "Gdansk Motlawa Crane Old Town Poland", "canal_town", "nordic_slate"),
    ("no-oslo-01", "Oslo", "Oslo", "Norway", "NO", 59.9139, 10.7522, "Europe", 1, "01 Apr",
     ["fjord", "modern", "harbor"],
     "A gleaming white angular marble opera house slopes straight into a calm Nordic fjord like a grounded glacier.",
     "Visitors can walk freely across the slanted Carrara-marble roof of the Oslo Opera House.",
     "Oslo Opera House fjord Norway architecture", "fjord_aurora", "nordic_slate"),
    ("no-alesund-01", "Ålesund", "Møre og Romsdal", "Norway", "NO", 62.4722, 6.1495, "Europe", 2, "02 Apr",
     ["fjord", "coastal", "mountains"],
     "Turreted Art Nouveau pastel buildings curve around an island harbor beneath serrated snow-streaked fjord peaks.",
     "After a 1904 fire, Ålesund was completely rebuilt in unified Art Nouveau style across seven islands.",
     "Alesund Aksla viewpoint Norway Art Nouveau", "fjord_aurora", "nordic_slate"),
    ("ie-galway-01", "Galway", "Connacht", "Ireland", "IE", 53.2707, -9.0568, "Europe", 2, "03 Apr",
     ["harbor", "coastal", "colorful"],
     "A terrace of brightly painted riverside cottages faces wooden sailing hookers along a breezy Atlantic bay.",
     "Galway's Long Walk cottages have welcomed Atlantic ships beside the River Corrib for centuries.",
     "Long Walk Galway Bay colorful houses Ireland", "harbor_bay", "nordic_slate"),
    ("gb-york-01", "York", "North Yorkshire", "United Kingdom", "GB", 53.9591, -1.0815, "Europe", 2, "04 Apr",
     ["medieval", "cathedral", "heritage"],
     "Overhanging timber-framed medieval lanes lead toward one of Northern Europe's largest Gothic stone cathedrals.",
     "York's Shambles street still preserves 14th-century overhanging timber-framed shopfronts.",
     "York Minster The Shambles England medieval", "historic_square", "autumn_gold"),
    ("gb-st-ives-01", "St Ives", "Cornwall", "United Kingdom", "GB", 50.2121, -5.4804, "Europe", 3, "05 Apr",
     ["harbor", "beach", "coastal"],
     "Whitewashed fishermen's cottages cluster around a curved golden-sand tidal harbor on a rugged Celtic peninsula.",
     "St Ives' crisp Atlantic light has inspired generations of British coastal painters and sculptors.",
     "St Ives Harbour Cornwall England coast", "harbor_bay", "mediterranean"),
    ("es-toledo-01", "Toledo", "Castilla-La Mancha", "Spain", "ES", 39.8628, -4.0273, "Europe", 2, "06 Apr",
     ["fortress", "river", "medieval"],
     "A square four-towered stone alcázar crowns a golden hilltop town looped by a deep rocky river gorge.",
     "Known as the City of Three Cultures, medieval Toledo blended Christian, Islamic, and Jewish artistry.",
     "Toledo Spain Alcazar Tagus River panorama", "hilltop_castle", "copper_canyon"),
    ("es-cordoba-01", "Córdoba", "Andalusia", "Spain", "ES", 37.8882, -4.7794, "Europe", 2, "07 Apr",
     ["bridge", "heritage", "arches"],
     "A sixteen-arch Roman stone bridge crosses the Guadalquivir toward a vast monument famous for red-and-white striped arches.",
     "Córdoba's Mezquita-Catedral contains more than 850 jasper, marble, and granite columns.",
     "Roman Bridge Mosque Cathedral of Cordoba Spain", "river_bridges", "rose_petra"),
    ("es-bilbao-01", "Bilbao", "Basque Country", "Spain", "ES", 43.2630, -2.9350, "Europe", 2, "08 Apr",
     ["modern", "river", "architecture"],
     "Shimmering curved titanium ribbons reflect in a winding northern river framed by steep green hills.",
     "Frank Gehry's titanium-clad Guggenheim Museum transformed Bilbao's former industrial riverfront in 1997.",
     "Guggenheim Museum Bilbao Nervion river Spain", "skyline_tower", "nordic_slate"),

    # ==================== ASIA (35) ====================
    ("jp-tokyo-01", "Tokyo", "Kanto", "Japan", "JP", 35.6762, 139.6503, "Asia", 1, "09 Apr",
     ["skyline", "tower", "temple"],
     "A red-and-white lattice tower and neon glass skyscrapers rise behind crimson temple lanterns and distant snow cones.",
     "Tokyo is the world's most populous metropolitan area, uniting centuries-old shrines with futuristic skylines.",
     "Tokyo Tower Senso-ji skyline Mount Fuji", "skyline_tower", "coral_sunset"),
    ("jp-osaka-01", "Osaka", "Kansai", "Japan", "JP", 34.6937, 135.5023, "Asia", 1, "10 Apr",
     ["castle", "cherry_blossom", "heritage"],
     "A white-and-gold tiered feudal keep rises above massive granite moat walls framed by spring cherry blossoms.",
     "Osaka Castle was originally built by Toyotomi Hideyoshi in 1583 and anchors the city's historic core.",
     "Osaka Castle cherry blossoms Japan", "pagoda_mountain", "sakura_spring"),
    ("jp-hiroshima-01", "Hiroshima", "Chugoku", "Japan", "JP", 34.3853, 132.4553, "Asia", 1, "11 Apr",
     ["river", "monument", "peace"],
     "A preserved ribbed copper dome stands quietly beside willow-lined riverbanks and memorial peace gardens.",
     "Hiroshima's Peace Memorial Park sits on a river delta island dedicated to global peace.",
     "Hiroshima Peace Memorial Genbaku Dome river", "river_bridges", "sakura_spring"),
    ("jp-kamakura-01", "Kamakura", "Kanagawa", "Japan", "JP", 35.3192, 139.5467, "Asia", 2, "12 Apr",
     ["temple", "coastal", "statue"],
     "A towering verdigris bronze Buddha sits beneath open sky surrounded by forested coastal hills.",
     "Cast in 1252, the Great Buddha of Kōtoku-in weighs roughly 121 metric tons.",
     "Great Buddha of Kamakura Kotoku-in Japan", "pagoda_mountain", "emerald_mist"),
    ("jp-naha-01", "Naha", "Okinawa", "Japan", "JP", 26.2124, 127.6809, "Asia", 2, "13 Apr",
     ["island", "castle", "tropical"],
     "Vermilion Ryukyuan palace gates and coral-stone walls overlook subtropical palms and clear East China Sea reefs.",
     "Shuri Castle served for 450 years as the royal palace of the maritime Ryukyu Kingdom.",
     "Shuri Castle Naha Okinawa Japan", "tropical_lagoon", "tropical_jade"),
    ("cn-beijing-01", "Beijing", "Beijing", "China", "CN", 39.9042, 116.4074, "Asia", 1, "14 Apr",
     ["palace", "heritage", "wall"],
     "Glazed golden imperial roofs and a triple-tiered circular blue-tiled temple stand beneath northern mountain passes.",
     "The Forbidden City contains 980 surviving wooden palace buildings across 72 hectares.",
     "Forbidden City Temple of Heaven Beijing China", "pagoda_mountain", "autumn_gold"),
    ("cn-chengdu-01", "Chengdu", "Sichuan", "China", "CN", 30.5728, 104.0668, "Asia", 2, "15 Apr",
     ["bridge", "bamboo", "river"],
     "An ornate wooden covered bridge glows amber over a calm river near misty bamboo groves and teahouse alleys.",
     "Chengdu's Anshun Bridge spans the Jin River, recalling crossings praised by Marco Polo.",
     "Anshun Bridge Chengdu Sichuan China evening", "river_bridges", "golden_city"),
    ("cn-harbin-01", "Harbin", "Heilongjiang", "China", "CN", 45.8038, 126.5349, "Asia", 3, "16 Apr",
     ["snow", "winter", "domes"],
     "Green onion-domed red-brick cathedrals and luminous ice-sculpted palaces shimmer under subzero northern skies.",
     "Harbin's annual Ice and Snow Festival carves an entire illuminated city from frozen Songhua River blocks.",
     "Saint Sophia Cathedral Harbin winter snow China", "winter_village", "winter_snow"),
    ("cn-suzhou-01", "Suzhou", "Jiangsu", "China", "CN", 31.2989, 120.5853, "Asia", 2, "17 Apr",
     ["canals", "gardens", "bridge"],
     "Humpbacked stone footbridges arch over narrow willow-draped canals lined with whitewashed black-tiled homes.",
     "Suzhou's classical scholar gardens and canal network date back over 2,500 years.",
     "Pingjiang Road Suzhou classical canal China", "canal_town", "emerald_mist"),
    ("mo-macau-01", "Macau", "Macau SAR", "China", "MO", 22.1987, 113.5439, "Asia", 2, "18 Apr",
     ["heritage", "coastal", "facade"],
     "A dramatic carved granite Baroque church facade crowns sixty-eight stone steps above pastel Portuguese-Chinese lanes.",
     "The Ruins of St. Paul's date from 1640 and mark centuries of East-meets-West maritime exchange.",
     "Ruins of Saint Paul's Macau facade", "historic_square", "pastel_lisbon"),
    ("tw-taipei-01", "Taipei", "Northern Taiwan", "Taiwan", "TW", 25.0330, 121.5654, "Asia", 1, "19 Apr",
     ["skyline", "tower", "mountains"],
     "A bamboo-segmented emerald supertall tower rises from a lush basin ringed by misty subtropical peaks.",
     "Taipei 101's 660-ton suspended steel tuned mass damper stabilizes the skyscraper during typhoons.",
     "Taipei 101 skyline Elephant Mountain Taiwan", "skyline_tower", "sunset_bay"),
    ("tw-tainan-01", "Tainan", "Southern Taiwan", "Taiwan", "TW", 22.9997, 120.2270, "Asia", 3, "20 Apr",
     ["temple", "heritage", "lanterns"],
     "Curved swallowtail temple roofs and banyan-wrapped brick fort walls stand amid warm lantern-lit alleys.",
     "Founded in the 17th century, Tainan is Taiwan's oldest city and historic cultural capital.",
     "Chihkan Tower Anping Fort Tainan Taiwan", "pagoda_mountain", "coral_sunset"),
    ("vn-hanoi-01", "Hanoi", "Red River Delta", "Vietnam", "VN", 21.0285, 105.8542, "Asia", 1, "21 Apr",
     ["lake", "temple", "lanterns"],
     "A scarlet wooden footbridge leads to a pagoda islet in a misty urban lake ringed by French-colonial yellow facades.",
     "Hoàn Kiếm Lake's Turtle Tower sits at the heart of Hanoi's thousand-year-old Old Quarter.",
     "Hoan Kiem Lake Turtle Tower Hanoi Vietnam", "pagoda_mountain", "emerald_mist"),
    ("vn-ho-chi-minh-01", "Ho Chi Minh City", "Southern Vietnam", "Vietnam", "VN", 10.8231, 106.6297, "Asia", 1, "22 Apr",
     ["skyline", "river", "colonial"],
     "Twin red-brick cathedral spires and a lotus-bud glass tower rise beside a busy tropical river bend.",
     "Saigon Central Post Office, built in 1891, showcases vaulted iron arches in the city's lively downtown.",
     "Ho Chi Minh City skyline Saigon River Landmark 81", "skyline_tower", "coral_sunset"),
    ("vn-ninh-binh-01", "Ninh Bình", "Red River Delta", "Vietnam", "VN", 20.2506, 105.9745, "Asia", 2, "23 Apr",
     ["karst", "river", "rice"],
     "Wooden rowboats glide past golden rice paddies between steep jungle-clad limestone towers.",
     "Tràng An and Tam Cốc are famed as inland Ha Long Bay for their flooded karst valleys.",
     "Tam Coc Ninh Binh karst river Vietnam", "waterfall_jungle", "emerald_mist"),
    ("ph-manila-01", "Manila", "Metro Manila", "Philippines", "PH", 14.5995, 120.9842, "Asia", 1, "24 Apr",
     ["fortress", "bay", "colonial"],
     "Mossy Spanish stone citadel walls and baroque bell towers overlook a fiery tropical bay sunset.",
     "Intramuros, the 16th-century walled city, served as the historic heart of Manila for over 300 years.",
     "Intramuros Fort Santiago Manila Bay Philippines", "harbor_bay", "coral_sunset"),
    ("ph-cebu-01", "Cebu City", "Central Visayas", "Philippines", "PH", 10.3157, 123.8854, "Asia", 2, "25 Apr",
     ["island", "heritage", "tropical"],
     "A coral-stone coastal fortress and turquoise waterfall gorges frame a bustling archipelago hub.",
     "Founded in 1565, Cebu is the oldest city in the Philippines and gateway to the Visayas islands.",
     "Kawasan Falls Fort San Pedro Cebu Philippines", "tropical_lagoon", "tropical_jade"),
    ("ph-boracay-01", "Boracay", "Western Visayas", "Philippines", "PH", 11.9674, 121.9248, "Asia", 2, "26 Apr",
     ["beach", "island", "tropical"],
     "Outrigger sailboats silhouette against blazing amber skies over four kilometers of powdery white coral sand.",
     "Boracay's White Beach faces due west, creating vivid twilight reflections over shallow turquoise water.",
     "Boracay White Beach paraw sailboat sunset Philippines", "tropical_lagoon", "coral_sunset"),
    ("th-phuket-01", "Phuket", "Southern Thailand", "Thailand", "TH", 7.8804, 98.3923, "Asia", 1, "27 Apr",
     ["beach", "island", "tropical"],
     "Longtail boats rest in jade Andaman coves below a hilltop white marble Buddha and Sino-Portuguese shophouses.",
     "Phuket is Thailand's largest island, linked to the mainland across the sparkling Andaman Sea.",
     "Phuket Promthep Cape Andaman Sea Thailand", "tropical_lagoon", "tropical_jade"),
    ("th-ayutthaya-01", "Ayutthaya", "Central Thailand", "Thailand", "TH", 14.3532, 100.5689, "Asia", 2, "28 Apr",
     ["ruins", "temple", "ancient"],
     "Weathered brick prang towers and serene stone Buddha statues rise from an island kingdom ringed by three rivers.",
     "Founded in 1350, Ayutthaya flourished as Siam's cosmopolitan second capital for four centuries.",
     "Wat Chaiwatthanaram Ayutthaya ruins Thailand", "ancient_ruins", "rose_petra"),
    ("th-chiang-rai-01", "Chiang Rai", "Northern Thailand", "Thailand", "TH", 19.9105, 99.8406, "Asia", 2, "29 Apr",
     ["temple", "mountains", "white"],
     "An intricate mirrored pure-white temple gleams like frosted lace beside a reflecting pond in northern hills.",
     "Wat Rong Khun, designed by artist Chalermchai Kositpipat, blends traditional Thai motifs with glass mosaics.",
     "Wat Rong Khun White Temple Chiang Rai Thailand", "pagoda_mountain", "lavender_dawn"),
    ("kh-phnom-penh-01", "Phnom Penh", "Phnom Penh", "Cambodia", "KH", 11.5564, 104.9282, "Asia", 2, "30 Apr",
     ["palace", "river", "golden"],
     "Gilded tiered Khmer palace roofs and upturned naga eaves gleam where the Mekong and Tonlé Sap rivers meet.",
     "The Silver Pagoda inside the Royal Palace is floored with over 5,000 gleaming silver tiles.",
     "Royal Palace Phnom Penh Cambodia Mekong", "pagoda_mountain", "golden_city"),
    ("la-vientiane-01", "Vientiane", "Vientiane", "Laos", "LA", 17.9757, 102.6331, "Asia", 3, "01 May",
     ["stupa", "golden", "river"],
     "A gleaming gold-leaf lotus-bud stupa rises above quiet boulevards along a wide bend of the Mekong River.",
     "Pha That Luang is Laos' most sacred national monument, gilded completely in shimmering gold.",
     "Pha That Luang Vientiane Laos golden stupa", "domed_citadel", "sahara_amber"),
    ("mm-yangon-01", "Yangon", "Yangon Region", "Myanmar", "MM", 16.8409, 96.1735, "Asia", 2, "02 May",
     ["pagoda", "golden", "temple"],
     "A colossal 99-meter gilded bell stupa crowns a wooded hilltop, radiating warm gold over sunset lakes.",
     "Shwedagon Pagoda is covered in genuine gold plates and topped with thousands of precious stones.",
     "Shwedagon Pagoda Yangon Myanmar sunset", "pagoda_mountain", "golden_city"),
    ("mm-inle-lake-01", "Inle Lake", "Shan State", "Myanmar", "MM", 20.5863, 96.9102, "Asia", 3, "03 May",
     ["lake", "boats", "mountains"],
     "Fishermen balance on one leg to row wooden skiffs past floating tomato gardens and stilt monasteries.",
     "Inle Lake sits 880 meters high in the Shan Hills, famed for its leg-rowing Intha fishermen.",
     "Inle Lake fisherman Myanmar Shan Hills", "alpine_lake", "sunset_bay"),
    ("my-malacca-01", "Malacca", "Malacca", "Malaysia", "MY", 2.1896, 102.2501, "Asia", 2, "04 May",
     ["canals", "colonial", "heritage"],
     "Terracotta-red Dutch colonial clocktowers and Peranakan shophouses line a painted strait-side river.",
     "Historic Melaka was a 15th-century spice-trade sultanate linking the Indian Ocean and South China Sea.",
     "Dutch Square Stadthuys Malacca River Malaysia", "canal_town", "copper_canyon"),
    ("my-kota-kinabalu-01", "Kota Kinabalu", "Sabah", "Malaysia", "MY", 5.9804, 116.0735, "Asia", 2, "05 May",
     ["mountain", "island", "tropical"],
     "A jagged 4,095-meter granite summit towers inland above coral islands and a floating turquoise-domed mosque.",
     "Mount Kinabalu in Borneo is one of Southeast Asia's tallest and most biodiverse peaks.",
     "Mount Kinabalu Kota Kinabalu Mosque Sabah Borneo", "volcano_bay", "tropical_jade"),
    ("in-mumbai-01", "Mumbai", "Maharashtra", "India", "IN", 19.0760, 72.8777, "Asia", 1, "06 May",
     ["arch", "harbor", "skyline"],
     "A honey-basalt ceremonial waterfront arch and Victorian Gothic domes face Arabian Sea ferries and sweeping promenades.",
     "The Gateway of India overlooks Mumbai Harbor beside the historic domes of the Taj Mahal Palace.",
     "Gateway of India Mumbai Marine Drive Maharashtra", "harbor_bay", "sunset_bay"),
    ("in-new-delhi-01", "New Delhi", "Delhi", "India", "IN", 28.6139, 77.2090, "Asia", 1, "07 May",
     ["monument", "domes", "heritage"],
     "Red-sandstone Mughal garden tombs, a towering fluted brick minaret, and grand ceremonial avenues anchor northern plains.",
     "Humayun's Tomb (1570) introduced the Persian charbagh garden-tomb style to the Indian subcontinent.",
     "Humayun Tomb India Gate New Delhi", "domed_citadel", "rose_petra"),
    ("in-amritsar-01", "Amritsar", "Punjab", "India", "IN", 31.6340, 74.8723, "Asia", 2, "08 May",
     ["temple", "golden", "lake"],
     "A radiant gold-clad sanctuary floats at the center of a luminous square pool ringed by white marble colonnades.",
     "Sri Harmandir Sahib's community kitchen serves tens of thousands of free meals daily to all visitors.",
     "Golden Temple Harmandir Sahib Amritsar reflection", "domed_citadel", "golden_city"),
    ("in-goa-01", "Goa", "Goa", "India", "IN", 15.2993, 74.1240, "Asia", 2, "09 May",
     ["beach", "palms", "colonial"],
     "Palm-fringed Arabian Sea beaches and red-laterite coastal forts sit near whitewashed Baroque churches.",
     "Old Goa's Basilica of Bom Jesus, completed in 1605, is a landmark of Indo-Portuguese architecture.",
     "Palolem Beach Old Goa Basilica India", "tropical_lagoon", "tropical_jade"),
    ("in-hampi-01", "Hampi", "Karnataka", "India", "IN", 15.3350, 76.4600, "Asia", 3, "10 May",
     ["ruins", "temple", "boulders"],
     "Carved granite temple chariots and ancient colonnades rest amid surreal hills of giant stacked orange boulders.",
     "Hampi was the prosperous 14th-to-16th-century capital of the Vijayanagara Empire along the Tungabhadra River.",
     "Hampi Vittala Temple stone chariot Karnataka India", "ancient_ruins", "sahara_amber"),
    ("in-darjeeling-01", "Darjeeling", "West Bengal", "India", "IN", 27.0410, 88.2663, "Asia", 2, "11 May",
     ["mountain", "tea", "railway"],
     "Emerald terraced tea slopes climb steep Himalayan ridges facing the snow-crowned third-highest peak on Earth.",
     "The narrow-gauge Darjeeling Himalayan Railway has chugged up steep mountain loops since 1881.",
     "Darjeeling Kanchenjunga tea gardens India", "alpine_peaks", "emerald_mist"),
    ("lk-colombo-01", "Colombo", "Western Province", "Sri Lanka", "LK", 6.9271, 79.8612, "Asia", 2, "12 May",
     ["tower", "coastal", "temple"],
     "A crimson-and-white striped mosque and a pink lotus-bud skyline tower overlook a breezy Indian Ocean green.",
     "Galle Face Green has served as Colombo's seaside promenade and kite-flying esplanade since 1859.",
     "Colombo Lotus Tower Jami Ul-Alfar Mosque Sri Lanka", "skyline_tower", "coral_sunset"),
    ("lk-kandy-01", "Kandy", "Central Province", "Sri Lanka", "LK", 7.2906, 80.6337, "Asia", 2, "13 May",
     ["lake", "temple", "hills"],
     "A serene royal lake ringed by misty tropical hills reflects a whitewashed gilded temple complex.",
     "Kandy was the last royal capital of Sri Lanka's hill kingdom and houses the Temple of the Sacred Tooth Relic.",
     "Temple of the Tooth Kandy Lake Sri Lanka", "alpine_lake", "emerald_mist"),

    # ==================== NORTH AMERICA (25) ====================
    ("us-los-angeles-01", "Los Angeles", "California", "United States", "US", 34.0522, -118.2437, "North America", 1, "14 May",
     ["palms", "observatory", "coastal"],
     "Tall fan palms line golden avenues beneath a white hilltop observatory gazing out toward Pacific piers.",
     "Griffith Observatory opened in 1935 on the south slope of Mount Hollywood with sweeping basin views.",
     "Griffith Observatory Los Angeles skyline sunset", "skyline_tower", "coral_sunset"),
    ("us-las-vegas-01", "Las Vegas", "Nevada", "United States", "US", 36.1699, -115.1398, "North America", 1, "15 May",
     ["desert", "skyline", "neon"],
     "A glittering desert boulevard of fountains and towering spires blazes beneath stark Mojave mountain silhouettes.",
     "Las Vegas grew around natural desert artesian springs before becoming a neon oasis in the Mojave.",
     "Las Vegas Strip Bellagio fountains Nevada dusk", "skyline_tower", "sunset_bay"),
    ("us-san-diego-01", "San Diego", "California", "United States", "US", 32.7157, -117.1611, "North America", 1, "16 May",
     ["coastal", "bay", "palms"],
     "Red-roofed Spanish-Revival towers and sea-lion coves frame a sunny southern Pacific harbor.",
     "Balboa Park's ornate Spanish Colonial Revival pavilions were built for the 1915 Panama-California Exposition.",
     "Balboa Park Coronado San Diego California", "harbor_bay", "mediterranean"),
    ("us-portland-01", "Portland", "Oregon", "United States", "US", 45.5152, -122.6784, "North America", 2, "17 May",
     ["bridges", "volcano", "forest"],
     "Steel river bridges and evergreen rose gardens point straight toward a gleaming solitary Cascade volcano.",
     "Portland's Willamette River is spanned by twelve bridges, earning it the nickname Bridgetown.",
     "Portland Oregon skyline Mount Hood river bridge", "volcano_bay", "alpine_sun"),
    ("us-austin-01", "Austin", "Texas", "United States", "US", 30.2672, -97.7431, "North America", 2, "18 May",
     ["river", "skyline", "bridge"],
     "A pink-granite domed capitol and glass skyline reflect in a tree-lined river crossed by a famous dusk bat bridge.",
     "Each summer evening, up to 1.5 million bats emerge from beneath Austin's Congress Avenue Bridge.",
     "Austin Texas skyline Lady Bird Lake Congress Bridge", "skyline_tower", "copper_canyon"),
    ("us-santa-fe-01", "Santa Fe", "New Mexico", "United States", "US", 35.6870, -105.9378, "North America", 2, "19 May",
     ["adobe", "desert", "mountains"],
     "Rounded earth-toned adobe walls and wooden vigas glow warm ochre under high-desert skies at 2,194 meters.",
     "Founded in 1610, Santa Fe is the oldest and highest state capital in the United States.",
     "Santa Fe Plaza adobe architecture New Mexico", "desert_dunes", "copper_canyon"),
    ("us-charleston-01", "Charleston", "South Carolina", "United States", "US", 32.7765, -79.9311, "North America", 2, "20 May",
     ["pastel", "coastal", "heritage"],
     "A row of pastel historic townhouses and palmetto-shaded piazzas faces a calm Atlantic harbor.",
     "Charleston's Rainbow Row features thirteen colorful 18th-century Georgian row houses along East Bay Street.",
     "Rainbow Row Charleston South Carolina historic", "historic_square", "pastel_lisbon"),
    ("us-philadelphia-01", "Philadelphia", "Pennsylvania", "United States", "US", 39.9526, -75.1652, "North America", 1, "21 May",
     ["heritage", "skyline", "monument"],
     "A red-brick Georgian steeple and a grand stone museum staircase stand along broad tree-lined parkways.",
     "Independence Hall hosted both the signing of the Declaration of Independence and the U.S. Constitution.",
     "Philadelphia City Hall Independence Hall Pennsylvania", "historic_square", "autumn_gold"),
    ("us-denver-01", "Denver", "Colorado", "United States", "US", 39.7392, -104.9903, "North America", 2, "22 May",
     ["mountains", "skyline", "red_rocks"],
     "A gold-domed capitol and red-sandstone amphitheater sit where sweeping plains meet the snow-capped Rocky Mountains.",
     "Denver's official elevation is exactly one mile—5,280 feet—above sea level.",
     "Denver skyline Rocky Mountains Red Rocks Colorado", "alpine_peaks", "alpine_sun"),
    ("us-key-west-01", "Key West", "Florida", "United States", "US", 24.5551, -81.7800, "North America", 2, "23 May",
     ["island", "lighthouse", "tropical"],
     "Conch-style pastel cottages, a white lighthouse, and a striped concrete buoy mark a coral island at the road's end.",
     "Connected by the 181-kilometer Overseas Highway, Key West is the southernmost city in the contiguous U.S.",
     "Key West Southernmost Point Lighthouse Florida", "tropical_lagoon", "tropical_jade"),
    ("us-bryce-canyon-01", "Bryce Canyon", "Utah", "United States", "US", 37.5930, -112.1871, "North America", 1, "24 May",
     ["canyon", "desert", "hoodoos"],
     "Thousands of fiery orange-and-ivory limestone spires pack natural horseshoe amphitheaters along a pine rim.",
     "Bryce Canyon holds the largest concentration of frost-carved hoodoo rock pillars on Earth.",
     "Bryce Canyon National Park hoodoos sunrise Utah", "canyon_mesas", "copper_canyon"),
    ("us-zion-01", "Zion Canyon", "Utah", "United States", "US", 37.2982, -113.0263, "North America", 1, "25 May",
     ["canyon", "river", "cliffs"],
     "Sheer 600-meter crimson Navajo sandstone walls tower over cottonwood groves and a winding emerald canyon river.",
     "The Virgin River has carved Zion's dramatic vertical sandstone cliffs over millions of years.",
     "Zion National Park Watchman Canyon Utah", "canyon_mesas", "copper_canyon"),
    ("us-maui-01", "Maui", "Hawaii", "United States", "US", 20.7984, -156.3319, "North America", 1, "26 May",
     ["volcano", "island", "tropical"],
     "A volcanic crater above a sea of clouds rises over rainforest waterfalls and crescent golden Pacific bays.",
     "Haleakalā's summit reaches 3,055 meters, earning its Hawaiian name meaning House of the Sun.",
     "Haleakala Road to Hana Maui Hawaii", "volcano_bay", "tropical_jade"),
    ("us-kauai-01", "Kauai", "Hawaii", "United States", "US", 22.0964, -159.5261, "North America", 2, "27 May",
     ["cliffs", "island", "tropical"],
     "Razor-sharp fluted emerald sea cliffs plunge 1,200 meters straight into crashing Pacific surf.",
     "Known as the Garden Isle, Kauai's Nā Pali Coast is sculpted by some of the heaviest rainfall on Earth.",
     "Na Pali Coast Kauai Hawaii emerald cliffs", "coastal_cliffs", "emerald_mist"),
    ("ca-montreal-01", "Montreal", "Quebec", "Canada", "CA", 45.5017, -73.5673, "North America", 1, "28 May",
     ["heritage", "river", "hill"],
     "Cobblestone French-quarter lanes, twin Gothic basilica towers, and a domed hillside oratory rise on a St. Lawrence island.",
     "Mount Royal's wooded summit gives Montreal its name and frames views across the St. Lawrence River.",
     "Old Montreal Notre-Dame Basilica Mount Royal Canada", "historic_square", "autumn_gold"),
    ("ca-ottawa-01", "Ottawa", "Ontario", "Canada", "CA", 45.4215, -75.6972, "North America", 2, "29 May",
     ["parliament", "canal", "winter"],
     "Copper-roofed Neo-Gothic parliament towers stand above terraced stone canal locks that freeze into a winter skateway.",
     "The Rideau Canal becomes the world's largest naturally frozen skating rink each winter.",
     "Parliament Hill Rideau Canal Ottawa Canada", "hilltop_castle", "winter_snow"),
    ("ca-victoria-01", "Victoria", "British Columbia", "Canada", "CA", 48.4284, -123.3656, "North America", 2, "30 May",
     ["harbor", "gardens", "coastal"],
     "An ivy-draped chateau hotel and illuminated dome parliament reflect in a floatplane-dotted Pacific inner harbor.",
     "Located on southern Vancouver Island, Victoria is celebrated for year-round blooming gardens and coastal views.",
     "Victoria Inner Harbour Empress Hotel British Columbia", "harbor_bay", "lavender_dawn"),
    ("ca-jasper-01", "Jasper", "Alberta", "Canada", "CA", 52.8737, -118.0814, "North America", 2, "31 May",
     ["lake", "glacier", "mountains"],
     "A tiny evergreen-crowned islet floats in turquoise glacial water encircled by jagged snow-striped Rocky peaks.",
     "Spirit Island on Maligne Lake lies inside Jasper National Park, one of the world's largest dark-sky preserves.",
     "Spirit Island Maligne Lake Jasper Alberta Canada", "alpine_lake", "alpine_sun"),
    ("mx-guadalajara-01", "Guadalajara", "Jalisco", "Mexico", "MX", 20.6597, -103.3496, "North America", 2, "01 Jun",
     ["cathedral", "plaza", "colonial"],
     "Twin bright-yellow tiled Neo-Gothic spires overlook four connected colonial plazas and agave-covered highlands.",
     "Guadalajara is the cultural birthplace of mariachi music and Jalisco's traditional charrería.",
     "Guadalajara Cathedral Jalisco Mexico plaza", "historic_square", "golden_city"),
    ("mx-merida-01", "Mérida", "Yucatán", "Mexico", "MX", 20.9674, -89.5926, "North America", 2, "02 Jun",
     ["colonial", "plaza", "cenote"],
     "Limestone colonial mansions and shaded laurel plazas sit above a peninsula dotted with sapphire limestone cenotes.",
     "Built atop the ancient Maya city of T'hó, Mérida's pale limestone walls earned it the nickname the White City.",
     "Paseo de Montejo Merida Cathedral Yucatan Mexico", "historic_square", "pastel_lisbon"),
    ("mx-puerto-vallarta-01", "Puerto Vallarta", "Jalisco", "Mexico", "MX", 20.6534, -105.2253, "North America", 2, "03 Jun",
     ["bay", "coastal", "tropical"],
     "A wrought-iron crowned brick church bell tower rises above cobblestone hills curving around a lush Pacific bay.",
     "Bahía de Banderas is one of the deepest natural bays in Mexico and a winter sanctuary for humpback whales.",
     "Puerto Vallarta Malecon Our Lady of Guadalupe Mexico", "harbor_bay", "coral_sunset"),
    ("mx-san-cristobal-01", "San Cristóbal de las Casas", "Chiapas", "Mexico", "MX", 16.7370, -92.6376, "North America", 3, "04 Jun",
     ["colonial", "mountains", "colorful"],
     "Bright amber-and-crimson stucco churches and red-tiled roofs nestle inside a cool pine-ringed highland valley.",
     "Sitting 2,200 meters high in Chiapas, the town preserves cobblestone streets and vibrant Highland Maya textiles.",
     "San Cristobal de las Casas Cathedral Chiapas Mexico", "historic_square", "copper_canyon"),
    ("cr-monteverde-01", "Monteverde", "Puntarenas", "Costa Rica", "CR", 10.3009, -84.8152, "North America", 2, "05 Jun",
     ["jungle", "bridges", "mist"],
     "Suspension walkways thread high through moss-draped cloud-forest canopies veiled in cool mountain mist.",
     "Monteverde's cloud forest hosts over 2.5% of the world's biodiversity, including the resplendent quetzal.",
     "Monteverde Cloud Forest hanging bridge Costa Rica", "waterfall_jungle", "emerald_mist"),
    ("ni-granada-01", "Granada", "Granada", "Nicaragua", "NI", 11.9344, -85.9560, "North America", 3, "06 Jun",
     ["colonial", "volcano", "lake"],
     "A sunlit yellow neoclassical cathedral and tiled courtyards face a vast freshwater lake shadowed by a lush volcano.",
     "Founded in 1524 on Lake Nicaragua's shore, Granada is one of the oldest colonial cities in the Americas.",
     "Granada Cathedral Mombacho Volcano Nicaragua", "volcano_bay", "golden_city"),
    ("do-santo-domingo-01", "Santo Domingo", "Distrito Nacional", "Dominican Republic", "DO", 18.4861, -69.9312, "North America", 2, "07 Jun",
     ["colonial", "fortress", "coastal"],
     "Golden coral-limestone arcades and a 16th-century cathedral face turquoise Caribbean swells.",
     "Santo Domingo's Zona Colonial is the oldest continuously inhabited European-founded settlement in the Americas.",
     "Zona Colonial Alcazar de Colon Santo Domingo", "historic_square", "mediterranean"),

    # ==================== SOUTH AMERICA (20) ====================
    ("br-sao-paulo-01", "São Paulo", "São Paulo", "Brazil", "BR", -23.5505, -46.6333, "South America", 1, "08 Jun",
     ["skyline", "bridge", "modern"],
     "A striking X-shaped cable-stayed river bridge and an endless horizon of high-rises pulse across southern plateaus.",
     "São Paulo is the largest city in the Southern Hemisphere, famed for modernist art and architecture.",
     "Octavio Frias de Oliveira Bridge Sao Paulo Brazil", "skyline_tower", "golden_city"),
    ("br-florianopolis-01", "Florianópolis", "Santa Catarina", "Brazil", "BR", -27.5954, -48.5480, "South America", 2, "09 Jun",
     ["island", "beach", "bridge"],
     "A graceful steel suspension bridge links the mainland to an Atlantic island ringed by forty-two forested beaches.",
     "Santa Catarina Island combines rolling sand dunes, emerald surf coves, and Azorean fishing villages.",
     "Hercilio Luz Bridge Florianopolis Santa Catarina Brazil", "harbor_bay", "tropical_jade"),
    ("br-manaus-01", "Manaus", "Amazonas", "Brazil", "BR", -3.1190, -60.0217, "South America", 2, "10 Jun",
     ["jungle", "opera", "river"],
     "A mosaic-domed pink Renaissance opera house stands deep in the rainforest where black and sandy rivers run side by side.",
     "Just outside Manaus, the dark Rio Negro and pale Solimões flow parallel for kilometers without mixing.",
     "Amazon Theatre Teatro Amazonas Manaus Brazil", "domed_citadel", "emerald_mist"),
    ("br-olinda-01", "Olinda", "Pernambuco", "Brazil", "BR", -8.0089, -34.8553, "South America", 3, "11 Jun",
     ["colorful", "coastal", "colonial"],
     "Steep cobblestone lanes of vivid pastel cottages and white Baroque churches descend through palms to Atlantic beaches.",
     "Olinda's hillside historic center preserves 16th-century monasteries and lively frevo carnival traditions.",
     "Olinda Historic Centre Pernambuco Brazil colorful", "coastal_cliffs", "pastel_lisbon"),
    ("co-bogota-01", "Bogotá", "Cundinamarca", "Colombia", "CO", 4.7110, -74.0721, "South America", 1, "12 Jun",
     ["mountains", "colonial", "highland"],
     "Red-brick neighborhoods and colonial squares nestle at 2,640 meters beneath a white shrine perched on a green Andean peak.",
     "Mount Monserrate rises 3,152 meters above sea level directly overlooking Bogotá's historic La Candelaria.",
     "Monserrate La Candelaria Bogota Colombia", "alpine_peaks", "autumn_gold"),
    ("co-santa-marta-01", "Santa Marta", "Magdalena", "Colombia", "CO", 11.2408, -74.1990, "South America", 2, "13 Jun",
     ["beach", "jungle", "coastal"],
     "Giant coastal granite boulders frame palm-fringed Caribbean coves beneath the world's highest coastal mountain range.",
     "Tayrona's coastline lies just kilometers from the 5,700-meter snow peaks of the Sierra Nevada de Santa Marta.",
     "Tayrona National Park Santa Marta Colombia beach", "tropical_lagoon", "tropical_jade"),
    ("co-villa-de-leyva-01", "Villa de Leyva", "Boyacá", "Colombia", "CO", 5.6361, -73.5271, "South America", 3, "14 Jun",
     ["plaza", "colonial", "mountains"],
     "An enormous cobblestone square of whitewashed terracotta-roofed houses sits cradled by arid Andean ridges.",
     "Plaza Mayor covers 14,000 square meters, making it one of the largest cobblestone squares in South America.",
     "Plaza Mayor Villa de Leyva Boyaca Colombia", "historic_square", "copper_canyon"),
    ("cl-santiago-01", "Santiago", "Metropolitan Region", "Chile", "CL", -33.4489, -70.6693, "South America", 1, "15 Jun",
     ["skyline", "mountains", "andes"],
     "A gleaming glass supertall tower and neoclassical plazas stand against a colossal snow-blanketed Andean wall.",
     "Gran Torre Costanera rises 300 meters with the 5,000-meter Andes forming an unmistakable eastern backdrop.",
     "Santiago Chile skyline Andes Mountains", "alpine_peaks", "sunset_bay"),
    ("cl-vina-del-mar-01", "Viña del Mar", "Valparaíso", "Chile", "CL", -33.0153, -71.5500, "South America", 2, "16 Jun",
     ["coastal", "beach", "gardens"],
     "A hillside clock made entirely of blooming flowers greets Pacific boulevards, seaside castles, and surf-swept cliffs.",
     "Known as the Garden City, Viña del Mar sits along central Chile's coast beside historic Valparaíso.",
     "Vina del Mar Wulff Castle Pacific coast Chile", "coastal_cliffs", "mediterranean"),
    ("cl-pucon-01", "Pucón", "Araucanía", "Chile", "CL", -39.2822, -71.9543, "South America", 2, "17 Jun",
     ["volcano", "lake", "snow"],
     "A symmetrical snow-covered stratovolcano emits wisps of steam above black-sand lake shores and monkey-puzzle forests.",
     "Villarrica is one of South America's most active volcanoes, reflecting cleanly in its namesake glacial lake.",
     "Villarrica Volcano Pucon Lake Chile", "volcano_bay", "alpine_sun"),
    ("uy-montevideo-01", "Montevideo", "Montevideo", "Uruguay", "UY", -34.9011, -56.1645, "South America", 2, "18 Jun",
     ["promenade", "palace", "coastal"],
     "An eclectic domed Art Deco landmark towers over a sunlit riverside plaza and a 22-kilometer coastal promenade.",
     "Completed in 1928, Palacio Salvo was briefly South America's tallest building.",
     "Palacio Salvo Plaza Independencia Montevideo Uruguay", "historic_square", "pastel_lisbon"),
    ("uy-punta-del-este-01", "Punta del Este", "Maldonado", "Uruguay", "UY", -34.9667, -54.9500, "South America", 2, "19 Jun",
     ["beach", "sculpture", "coastal"],
     "Five giant concrete fingers rise directly out of golden Atlantic surf along a breezy peninsula of whitewashed villas.",
     "Artist Mario Irarrázabal sculpted La Mano in 1982 as a warning to swimmers about Atlantic currents.",
     "La Mano Punta del Este Brava Beach Uruguay", "coastal_cliffs", "mediterranean"),
    ("py-asuncion-01", "Asunción", "Capital District", "Paraguay", "PY", -25.2637, -57.5759, "South America", 3, "20 Jun",
     ["palace", "river", "colonial"],
     "A white neoclassical presidential palace with a central watchtower looks across a wide subtropical river bay.",
     "Founded in 1537, Asunción is one of South America's oldest cities, nicknamed the Mother of Cities.",
     "Palacio de Lopez Asuncion Bay Paraguay", "historic_square", "golden_city"),
    ("bo-sucre-01", "Sucre", "Chuquisaca", "Bolivia", "BO", -19.0196, -65.2619, "South America", 3, "21 Jun",
     ["white", "colonial", "highland"],
     "Gleaming whitewashed colonial bell towers and terracotta rooftop terraces glow under crisp high-Andean sunshine.",
     "Sucre is Bolivia's constitutional capital and preserves remarkably intact 16th-century architecture.",
     "Sucre Bolivia white city San Felipe Neri", "historic_square", "rose_petra"),
    ("bo-potosi-01", "Potosí", "Potosí", "Bolivia", "BO", -19.5836, -65.7531, "South America", 3, "22 Jun",
     ["mountain", "colonial", "highland"],
     "Baroque sandstone church portals stand at 4,090 meters in the shadow of a towering reddish conical silver peak.",
     "Standing over four kilometers above sea level, Potosí is one of the highest cities in the world.",
     "Cerro Rico Potosi Bolivia colonial church", "alpine_peaks", "copper_canyon"),
    ("pe-ollantaytambo-01", "Ollantaytambo", "Cusco", "Peru", "PE", -13.2586, -72.2631, "South America", 2, "23 Jun",
     ["ruins", "terraces", "andes"],
     "Massive pink-granite Inca terraces climb steep emerald mountain flanks above cobblestone water channels.",
     "Ollantaytambo is a living Inca town whose original stone street grid has been inhabited continuously since the 15th century.",
     "Ollantaytambo Inca fortress terraces Sacred Valley Peru", "ancient_ruins", "emerald_mist"),
    ("pe-paracas-01", "Paracas", "Ica", "Peru", "PE", -13.8350, -76.2500, "South America", 2, "24 Jun",
     ["desert", "cliffs", "coastal"],
     "Rust-red desert cliffs plunge directly into cobalt Pacific breakers teeming with sea lions and seabirds.",
     "The Paracas Peninsula marks where the hyper-arid coastal desert meets the nutrient-rich Humboldt Current.",
     "Paracas National Reserve Red Beach Peru cliffs", "coastal_cliffs", "copper_canyon"),
    ("ec-cuenca-01", "Cuenca", "Azuay", "Ecuador", "EC", -2.9001, -79.0059, "South America", 2, "25 Jun",
     ["domes", "colonial", "river"],
     "Three gleaming sky-blue tiled cathedral domes rise above flower markets and a stone-bridged Andean river.",
     "Cuenca's New Cathedral domes are clad in glossy Czechoslovakian cobalt-blue ceramic tiles.",
     "New Cathedral Cuenca blue domes Ecuador", "domed_citadel", "cobalt_aegean"),
    ("ec-otavalo-01", "Otavalo", "Imbabura", "Ecuador", "EC", 0.2346, -78.2625, "South America", 3, "26 Jun",
     ["volcano", "lake", "market"],
     "Colorful woven Andean tapestries fill highland squares beneath a twin-peaked volcano and crater lagoons.",
     "Otavalo hosts one of South America's most renowned traditional indigenous textile markets.",
     "Otavalo Imbabura Volcano Laguna Cuicocha Ecuador", "volcano_bay", "lavender_dawn"),
    ("ar-cordoba-01", "Córdoba", "Córdoba", "Argentina", "AR", -31.4201, -64.1888, "South America", 2, "27 Jun",
     ["heritage", "colonial", "sierras"],
     "Ornate ochre Jesuit cloisters and a domed colonial cathedral anchor a lively plaza framed by rolling central sierras.",
     "Córdoba's Jesuit Block dates to the early 1600s and houses Argentina's oldest university.",
     "Cordoba Cathedral Jesuit Block Argentina", "historic_square", "golden_city"),

    # ==================== AFRICA (20) ====================
    ("tn-tunis-01", "Tunis", "Tunis Governorate", "Tunisia", "TN", 36.8065, 10.1815, "Africa", 2, "28 Jun",
     ["medina", "domes", "heritage"],
     "Carved wooden doors, vaulted souks, and a square stone minaret rise inside a labyrinthine North African medina.",
     "The Medina of Tunis preserves over 700 historic palaces, mosques, and madrasas dating back to the 7th century.",
     "Medina of Tunis Zitouna Mosque Tunisia", "domed_citadel", "sahara_amber"),
    ("ma-casablanca-01", "Casablanca", "Casablanca-Settat", "Morocco", "MA", 33.5731, -7.5898, "Africa", 1, "29 Jun",
     ["mosque", "coastal", "atlantic"],
     "A colossal 210-meter carved stone minaret rises directly over crashing Atlantic waves on a marble promontory.",
     "Hassan II Mosque features a retractable roof and one of the tallest minarets in the world.",
     "Hassan II Mosque Casablanca Atlantic Morocco", "domed_citadel", "mediterranean"),
    ("ma-tangier-01", "Tangier", "Tanger-Tétouan", "Morocco", "MA", 35.7595, -5.8340, "Africa", 2, "30 Jun",
     ["coastal", "kasbah", "strait"],
     "Whitewashed hillside kasbah walls overlook the narrow azure strait where the Atlantic meets the Mediterranean.",
     "Just 14 kilometers across the Strait of Gibraltar from Europe, Tangier has linked two continents for millennia.",
     "Tangier Kasbah Strait of Gibraltar Morocco", "coastal_cliffs", "cobalt_aegean"),
    ("ma-rabat-01", "Rabat", "Rabat-Salé-Kénitra", "Morocco", "MA", 34.0209, -6.8416, "Africa", 2, "01 Jul",
     ["fortress", "coastal", "blue"],
     "A red-sandstone cliff fortress encloses blue-and-white Andalusian alleys above an Atlantic river mouth.",
     "The Kasbah of the Udayas and the unfinished 12th-century Hassan Tower define Morocco's coastal capital.",
     "Kasbah of the Udayas Hassan Tower Rabat Morocco", "hilltop_castle", "pastel_lisbon"),
    ("eg-alexandria-01", "Alexandria", "Alexandria", "Egypt", "EG", 31.2001, 29.9187, "Africa", 1, "02 Jul",
     ["fortress", "coastal", "mediterranean"],
     "A honey-limestone seaside citadel guards a sweeping Mediterranean corniche where an ancient lighthouse once blazed.",
     "Citadel of Qaitbay was built in 1477 using fallen limestone blocks from the ancient Lighthouse of Alexandria.",
     "Citadel of Qaitbay Alexandria Corniche Egypt", "harbor_bay", "mediterranean"),
    ("eg-sharm-el-sheikh-01", "Sharm El Sheikh", "South Sinai", "Egypt", "EG", 27.9158, 34.3300, "Africa", 2, "03 Jul",
     ["reef", "desert", "coastal"],
     "Kaleidoscopic coral reefs border electric-turquoise Red Sea bays backed by jagged russet desert mountains.",
     "Ras Mohammed at Sinai's southern tip protects dramatic coral walls where two Red Sea gulfs converge.",
     "Sharm El Sheikh Ras Mohammed Red Sea Sinai Egypt", "tropical_lagoon", "tropical_jade"),
    ("ke-nairobi-01", "Nairobi", "Nairobi County", "Kenya", "KE", -1.2921, 36.8219, "Africa", 1, "04 Jul",
     ["savanna", "skyline", "wildlife"],
     "Giraffes and acacia trees silhouette against a rising East African glass skyline right beyond the park fence.",
     "Nairobi is the only capital city in the world bordered directly by a wild lion and rhino national park.",
     "Nairobi National Park giraffe skyline Kenya", "savanna_plains", "sahara_amber"),
    ("ke-mombasa-01", "Mombasa", "Mombasa County", "Kenya", "KE", -4.0435, 39.6682, "Africa", 2, "05 Jul",
     ["fortress", "coastal", "swahili"],
     "Weathered 16th-century coral-stone fortress bastions and giant crossed ivory-arch tusks welcome Indian Ocean dhows.",
     "Fort Jesus was built on Mombasa Island in 1593 and overlooks centuries-old Swahili Old Town lanes.",
     "Fort Jesus Mombasa Old Town Kenya coast", "harbor_bay", "tropical_jade"),
    ("ke-maasai-mara-01", "Maasai Mara", "Narok County", "Kenya", "KE", -1.4061, 35.0168, "Africa", 1, "06 Jul",
     ["savanna", "wildlife", "plains"],
     "Endless golden grasslands dotted with flat-topped umbrella acacias stretch beneath towering East African thunderheads.",
     "Each year, over a million wildebeest and zebras cross the Mara River during the Great Migration.",
     "Maasai Mara savanna acacia sunset Kenya", "savanna_plains", "sahara_amber"),
    ("ug-kampala-01", "Kampala", "Central Region", "Uganda", "UG", 0.3476, 32.5825, "Africa", 3, "07 Jul",
     ["hills", "domes", "lake"],
     "Red-earth hills topped with grand hilltop cathedrals and a gleaming white minaret look toward Africa's largest lake.",
     "Built across verdant hills beside Lake Victoria, Kampala sits almost directly on the Equator.",
     "Gaddafi National Mosque Kampala hills Uganda", "domed_citadel", "emerald_mist"),
    ("et-addis-ababa-01", "Addis Ababa", "Addis Ababa", "Ethiopia", "ET", 9.0192, 38.7525, "Africa", 2, "08 Jul",
     ["highland", "heritage", "mountains"],
     "Eucalyptus-scented hills rise behind octagonal Orthodox cathedrals and highland plazas at 2,355 meters elevation.",
     "Addis Ababa is Africa's highest capital and diplomatic seat of the African Union.",
     "Holy Trinity Cathedral Addis Ababa Entoto Ethiopia", "domed_citadel", "autumn_gold"),
    ("et-harar-01", "Harar", "Harari Region", "Ethiopia", "ET", 9.3126, 42.1227, "Africa", 3, "09 Jul",
     ["walled", "colorful", "heritage"],
     "Ochre, cobalt, and whitewashed stone alleys wind inside a 16th-century walled highland town with five ancient gates.",
     "Harar Jugol contains 82 historic mosques and over 100 shrines packed within its fortified stone walls.",
     "Harar Jugol walled city colorful alleys Ethiopia", "historic_square", "rose_petra"),
    ("za-johannesburg-01", "Johannesburg", "Gauteng", "South Africa", "ZA", -26.2041, 28.0473, "Africa", 1, "10 Jul",
     ["skyline", "tower", "highveld"],
     "A sleek telecommunications spire and a luminous cable-stayed bridge overlook one of the world's largest urban forests.",
     "Founded during the 1886 Witwatersrand gold rush, Johannesburg sits on a sunny highveld plateau at 1,753 meters.",
     "Johannesburg skyline Nelson Mandela Bridge South Africa", "skyline_tower", "golden_city"),
    ("za-durban-01", "Durban", "KwaZulu-Natal", "South Africa", "ZA", -29.8587, 31.0218, "Africa", 2, "11 Jul",
     ["beach", "arch", "coastal"],
     "A sweeping white stadium sky-arch rises behind golden surf beaches and warm subtropical Indian Ocean promenades.",
     "Durban's Golden Mile beachfront enjoys warm Agulhas Current waters and year-round surfing.",
     "Durban Golden Mile Moses Mabhida Stadium South Africa", "harbor_bay", "mediterranean"),
    ("za-stellenbosch-01", "Stellenbosch", "Western Cape", "South Africa", "ZA", -33.9321, 18.8602, "Africa", 2, "12 Jul",
     ["vineyards", "mountains", "gables"],
     "Oak-shaded lanes of white Cape Dutch gabled farmsteads sit amid terraced vineyards and craggy purple peaks.",
     "Founded in 1679, Stellenbosch is the heart of the Cape Winelands beneath the Jonkershoek Mountains.",
     "Stellenbosch vineyards Cape Dutch mountains South Africa", "alpine_peaks", "emerald_mist"),
    ("za-kruger-01", "Kruger National Park", "Mpumalanga", "South Africa", "ZA", -23.9884, 31.5547, "Africa", 1, "13 Jul",
     ["savanna", "wildlife", "river"],
     "Ancient baobabs and fever-tree riverbanks shelter elephants and big cats across vast lowveld bushveld plains.",
     "Spanning nearly 20,000 square kilometers, Kruger is one of Africa's largest and oldest wildlife sanctuaries.",
     "Kruger National Park savanna elephants sunset South Africa", "savanna_plains", "sahara_amber"),
    ("na-windhoek-01", "Windhoek", "Khomas", "Namibia", "NA", -22.5609, 17.0658, "Africa", 3, "14 Jul",
     ["church", "highland", "desert"],
     "A honey-sandstone neo-Romanesque spire rises above a sun-drenched highland basin ringed by arid thorn-bush hills.",
     "Built from local quartz sandstone in 1910, Christuskirche stands at the historic center of Windhoek.",
     "Christuskirche Windhoek Namibia sandstone", "historic_square", "copper_canyon"),
    ("na-etosha-01", "Etosha Pan", "Oshikoto", "Namibia", "NA", -18.8556, 16.3293, "Africa", 2, "15 Jul",
     ["salt_pan", "savanna", "wildlife"],
     "A shimmering silver-white mineral salt pan stretches to the horizon as springbok and elephants gather at dusty waterholes.",
     "Covering 4,800 square kilometers, the Etosha salt pan is so bright it is easily visible from space.",
     "Etosha Pan Namibia wildlife salt flat", "desert_dunes", "sahara_amber"),
    ("sn-dakar-01", "Dakar", "Dakar Region", "Senegal", "SN", 14.7167, -17.4677, "Africa", 2, "16 Jul",
     ["monument", "coastal", "atlantic"],
     "A colossal bronze hillside statue and painted wooden pirogues overlook Africa's westernmost Atlantic peninsula.",
     "Standing 52 meters tall on twin volcanic hills, the African Renaissance Monument towers over Dakar.",
     "African Renaissance Monument Dakar coastline Senegal", "coastal_cliffs", "sunset_bay"),
    ("ng-lagos-01", "Lagos", "Lagos State", "Nigeria", "NG", 6.5244, 3.3792, "Africa", 1, "17 Jul",
     ["lagoon", "bridge", "skyline"],
     "A soaring white cable-stayed lagoon bridge and vibrant coastal islands buzz beside warm Gulf of Guinea breezes.",
     "Lagos spans a sprawling archipelago of lagoon islands and mainland districts along Nigeria's Atlantic coast.",
     "Lekki Ikoyi Link Bridge Lagos skyline Nigeria", "skyline_tower", "coral_sunset"),

    # ==================== OCEANIA (15) ====================
    ("au-brisbane-01", "Brisbane", "Queensland", "Australia", "AU", -27.4705, 153.0260, "Oceania", 1, "18 Jul",
     ["river", "bridge", "skyline"],
     "A sweeping steel cantilever bridge and jacaranda-lined parklands curve along a broad subtropical river.",
     "Completed in 1940, Brisbane's Story Bridge spans a dramatic bend of the Brisbane River.",
     "Story Bridge Brisbane River skyline Queensland", "river_bridges", "sunset_bay"),
    ("au-gold-coast-01", "Gold Coast", "Queensland", "Australia", "AU", -28.0167, 153.4000, "Oceania", 1, "19 Jul",
     ["beach", "skyline", "surf"],
     "Gleaming oceanfront skyscrapers rise right behind 57 kilometers of rolling golden Pacific surf beaches.",
     "Surfers Paradise anchors Queensland's coastline between turquoise Pacific breaks and lush hinterland rainforests.",
     "Surfers Paradise Gold Coast beach skyline Australia", "tropical_lagoon", "mediterranean"),
    ("au-adelaide-01", "Adelaide", "South Australia", "Australia", "AU", -34.9285, 138.6007, "Oceania", 2, "20 Jul",
     ["parklands", "river", "heritage"],
     "Sandstone spires and a curved footbridge over a gentle river sit encircled by emerald parklands and vineyard hills.",
     "Designed in 1837, Adelaide is uniquely ringed by a continuous figure-eight belt of public parklands.",
     "Adelaide River Torrens Oval South Australia", "river_bridges", "autumn_gold"),
    ("au-darwin-01", "Darwin", "Northern Territory", "Australia", "AU", -12.4634, 130.8456, "Oceania", 2, "21 Jul",
     ["tropical", "sunset", "coastal"],
     "Crimson monsoon-sky sunsets ignite broad tidal beaches and banyan-shaded cliffs along the Timor Sea.",
     "Mindil Beach is famed for dry-season twilight markets under vivid northern Australian sunsets.",
     "Mindil Beach sunset Darwin Northern Territory Australia", "tropical_lagoon", "coral_sunset"),
    ("au-kakadu-01", "Kakadu", "Northern Territory", "Australia", "AU", -12.6710, 132.4970, "Oceania", 2, "22 Jul",
     ["waterfall", "canyon", "wetlands"],
     "Red sandstone escarpments pour sheer waterfalls into emerald billabongs rich with lotus lilies and ancient rock art.",
     "Kakadu preserves Indigenous rock art galleries painted across sandstone shelters for over 20,000 years.",
     "Jim Jim Falls Ubirr Kakadu National Park Australia", "waterfall_jungle", "copper_canyon"),
    ("au-broome-01", "Broome", "Western Australia", "Australia", "AU", -17.9614, 122.2359, "Oceania", 3, "23 Jul",
     ["beach", "desert", "sunset"],
     "Camel silhouettes stroll along 22 kilometers of pearl-white sand where rust-red pindan cliffs meet turquoise tides.",
     "Broome's Cable Beach and Roebuck Bay showcase dramatic 10-meter tides and a storied pearling heritage.",
     "Cable Beach Broome camels sunset Western Australia", "desert_dunes", "coral_sunset"),
    ("au-margaret-river-01", "Margaret River", "Western Australia", "Australia", "AU", -33.9544, 115.0753, "Oceania", 3, "24 Jul",
     ["coastal", "forest", "lighthouse"],
     "Towering pale karri gum forests and rolling vineyards give way to limestone sea cliffs and a white twin-ocean cape.",
     "Cape Leeuwin Lighthouse stands at Australia's southwestern corner where the Indian and Southern Oceans meet.",
     "Cape Leeuwin Lighthouse Margaret River Western Australia", "coastal_cliffs", "emerald_mist"),
    ("au-kangaroo-island-01", "Kangaroo Island", "South Australia", "Australia", "AU", -35.7752, 137.2142, "Oceania", 2, "25 Jul",
     ["cliffs", "island", "coastal"],
     "Wind-sculpted orange-lichen granite boulders balance atop sheer Southern Ocean headlands above wild surf.",
     "Remarkable Rocks were sculpted over 500 million years by Southern Ocean wind, rain, and salt spray.",
     "Remarkable Rocks Kangaroo Island South Australia", "coastal_cliffs", "copper_canyon"),
    ("au-byron-bay-01", "Byron Bay", "New South Wales", "Australia", "AU", -28.6474, 153.6020, "Oceania", 2, "26 Jul",
     ["lighthouse", "beach", "coastal"],
     "A crisp white 1901 lighthouse perches on a grassy headland marking mainland Australia's easternmost sunrise.",
     "Cape Byron overlooks sweeping surf bays frequented by migrating humpback whales and bottlenose dolphins.",
     "Cape Byron Lighthouse Byron Bay New South Wales", "coastal_cliffs", "mediterranean"),
    ("nz-wellington-01", "Wellington", "Wellington", "New Zealand", "NZ", -41.2865, 174.7762, "Oceania", 1, "27 Jul",
     ["harbor", "cable_car", "hills"],
     "A bright red hillside cable car climbs steep green slopes above a wind-swept amphitheater harbor.",
     "Wellington is the world's southernmost national capital, sitting along the dramatic Cook Strait.",
     "Wellington Cable Car Harbour New Zealand", "harbor_bay", "nordic_slate"),
    ("nz-christchurch-01", "Christchurch", "Canterbury", "New Zealand", "NZ", -43.5321, 172.6362, "Oceania", 2, "28 Jul",
     ["river", "gardens", "alps"],
     "Willow-draped punting boats glide past heritage stone colleges and vibrant gardens with the Southern Alps on the horizon.",
     "Known as the Garden City, Christchurch sits on the Canterbury Plains beside the winding Avon River.",
     "Avon River Christchurch Botanic Gardens New Zealand", "canal_town", "emerald_mist"),
    ("nz-dunedin-01", "Dunedin", "Otago", "New Zealand", "NZ", -45.8788, 170.5028, "Oceania", 3, "29 Jul",
     ["heritage", "coastal", "peninsula"],
     "An ornate Flemish-Renaissance dark-basalt railway station anchors a Scottish-heritage harbor beside wild albatross headlands.",
     "Dunedin's 1906 railway station is nicknamed the Gingerbread House for its cream limestone trim.",
     "Dunedin Railway Station Otago Peninsula New Zealand", "historic_square", "nordic_slate"),
    ("nz-bay-of-islands-01", "Bay of Islands", "Northland", "New Zealand", "NZ", -35.2286, 174.0919, "Oceania", 2, "30 Jul",
     ["island", "bay", "coastal"],
     "More than 140 lush green islets and a famous wave-carved sea arch scatter across tranquil subtropical waters.",
     "The Hole in the Rock at Piercy Island was carved by Pacific swells through a towering basalt headland.",
     "Hole in the Rock Bay of Islands Northland New Zealand", "tropical_lagoon", "mediterranean"),
    ("nz-kaikoura-01", "Kaikōura", "Canterbury", "New Zealand", "NZ", -42.4008, 173.6814, "Oceania", 3, "31 Jul",
     ["mountains", "coastal", "snow"],
     "Snow-clad 2,600-meter seaward mountain peaks rise abruptly behind a rocky whale-rich Pacific peninsula.",
     "A deep submarine canyon right off Kaikōura brings nutrient-rich currents and giant sperm whales close to shore.",
     "Kaikoura Peninsula snow mountains New Zealand", "alpine_peaks", "alpine_sun"),
    ("pf-tahiti-01", "Papeete", "Tahiti", "French Polynesia", "PF", -17.5350, -149.5696, "Oceania", 1, "01 Aug",
     ["island", "volcano", "tropical"],
     "Emerald fluted volcanic spires pierce tropical clouds above black-sand surf beaches and reef-sheltered lagoons.",
     "Tahiti is the largest island of French Polynesia, crowned by 2,241-meter Mount Orohena.",
     "Tahiti Papeete lagoon volcanic peaks French Polynesia", "volcano_bay", "tropical_jade"),
]


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rgb_to_hex(rgb):
    return "#%02x%02x%02x" % tuple(max(0, min(255, int(round(c)))) for c in rgb)


def lerp_hex(c1, c2, t):
    a, b = hex_to_rgb(c1), hex_to_rgb(c2)
    return rgb_to_hex((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t))


def poly(pts):
    return "polygon " + " ".join(f"{x:.1f},{y:.1f}" for x, y in pts)


def ridge_points(rng, x0, x1, y_base, amp, steps=18, peak_bias=0.0):
    pts = [(x0, 1000)]
    for i in range(steps + 1):
        t = i / steps
        x = x0 + (x1 - x0) * t
        bell = math.sin(t * math.pi)
        n = math.sin(t * math.pi * rng.uniform(2.1, 4.5) + rng.uniform(0, 6.28)) * 0.55
        n += math.cos(t * math.pi * rng.uniform(5.0, 9.0) + rng.uniform(0, 6.28)) * 0.25
        y = y_base - amp * (0.45 + 0.55 * n) - peak_bias * (bell ** 1.4)
        pts.append((x, y))
    pts.append((x1, 1000))
    return pts


def build_mvg(card_id, scene, palette_key):
    """Generates rich layered vintage travel-poster MVG commands (800x1000, zero text)."""
    pal = PALETTES.get(palette_key, PALETTES["mediterranean"])
    sky_top, sky_mid, sky_bot, sun, far_c, mid_c, near_c, accent, water_top, water_bot = pal

    seed = int(hashlib.sha256(card_id.encode("utf-8")).hexdigest()[:12], 16)
    rng = random.Random(seed)

    W, H = 800, 1000
    horizon = rng.randint(520, 600)
    lines = ["viewbox 0 0 800 1000"]

    # 1. Smooth multi-band vintage sky gradient (40 horizontal bands)
    bands = 40
    for i in range(bands):
        t0 = i / bands
        t1 = (i + 1) / bands
        if t0 < 0.55:
            col = lerp_hex(sky_top, sky_mid, t0 / 0.55)
        else:
            col = lerp_hex(sky_mid, sky_bot, (t0 - 0.55) / 0.45)
        y0 = t0 * (horizon + 40)
        y1 = t1 * (horizon + 40) + 1.5
        lines.append(f"fill {col} rectangle 0,{y0:.1f} {W},{y1:.1f}")

    # 2. Sun / Moon + concentric warm halo
    sun_x = rng.randint(200, 600)
    sun_y = rng.randint(180, horizon - 140)
    sun_r = rng.randint(46, 74)
    for mult, alpha_t in ((3.2, 0.14), (2.2, 0.25), (1.45, 0.45)):
        halo = lerp_hex(sky_mid, sun, alpha_t)
        r = sun_r * mult
        lines.append(f"fill {halo} circle {sun_x},{sun_y} {sun_x + r:.1f},{sun_y}")
    lines.append(f"fill {sun} circle {sun_x},{sun_y} {sun_x + sun_r},{sun_y}")

    # Optional aurora ribbons for Nordic scenes
    if scene == "fjord_aurora" or palette_key == "nordic_aurora":
        for k in range(3):
            ay = 140 + k * 58
            pts = []
            for i in range(15):
                x = -20 + i * 62
                y = ay + math.sin(i * 0.65 + k) * 34
                pts.append((x, y))
            for i in range(14, -1, -1):
                x = -20 + i * 62
                y = ay + math.sin(i * 0.65 + k) * 34 + rng.randint(36, 62)
                pts.append((x, y))
            acol = lerp_hex(sky_top, accent, 0.45 + 0.15 * k)
            lines.append(f"fill {acol} {poly(pts)}")

    # 3. Soft vintage stylized clouds
    cloud_col = lerp_hex(sky_bot, "#FFFBF2", 0.52)
    cloud_shadow = lerp_hex(sky_mid, sky_bot, 0.45)
    for _ in range(rng.randint(3, 5)):
        cx = rng.randint(70, 730)
        cy = rng.randint(110, horizon - 160)
        cw = rng.randint(90, 175)
        ch = rng.randint(20, 34)
        lines.append(f"fill {cloud_shadow} ellipse {cx},{cy + 6} {cw},{ch} 0,360")
        lines.append(f"fill {cloud_col} ellipse {cx},{cy} {cw * 0.92:.1f},{ch * 0.85:.1f} 0,360")
        lines.append(f"fill {cloud_col} circle {cx - cw * 0.35:.1f},{cy - 8} {cx - cw * 0.35 + ch * 1.1:.1f},{cy - 8}")
        lines.append(f"fill {cloud_col} circle {cx + cw * 0.25:.1f},{cy - 6} {cx + cw * 0.25 + ch * 0.95:.1f},{cy - 6}")

    # 4. Distant hills / mountain range backdrop
    if scene in ("alpine_peaks", "alpine_lake", "volcano_bay", "fjord_aurora", "winter_village"):
        far_pts = ridge_points(rng, 0, W, horizon - 40, amp=130, steps=16, peak_bias=135)
        lines.append(f"fill {far_c} {poly(far_pts)}")
        # Snow ridges on peaks
        snow_c = lerp_hex(sun, "#FFFFFF", 0.65)
        for px, py in far_pts[3:-3:3]:
            if py < horizon - 110:
                sp = [(px, py), (px - 44, py + 62), (px - 12, py + 48), (px + 8, py + 66), (px + 42, py + 58)]
                lines.append(f"fill {snow_c} {poly(sp)}")
    else:
        far_pts = ridge_points(rng, 0, W, horizon - 10, amp=70, steps=14, peak_bias=35)
        lines.append(f"fill {far_c} {poly(far_pts)}")

    # 5. Scene-specific centerpiece + foreground
    has_water = scene in (
        "harbor_bay", "coastal_cliffs", "tropical_lagoon", "alpine_lake",
        "fjord_aurora", "canal_town", "river_bridges", "volcano_bay", "waterfall_jungle"
    )
    if has_water:
        water_y = horizon + 10
        wbands = 22
        for i in range(wbands):
            t0 = i / wbands
            t1 = (i + 1) / wbands
            wcol = lerp_hex(water_top, water_bot, t0)
            y0 = water_y + t0 * (H - water_y)
            y1 = water_y + t1 * (H - water_y) + 1.5
            lines.append(f"fill {wcol} rectangle 0,{y0:.1f} {W},{y1:.1f}")
        # Shimmering sun reflection bars on water
        for i in range(12):
            ry = water_y + 18 + i * 24
            rw = max(18, 95 - i * 5 + rng.randint(-12, 12))
            rx = sun_x + rng.randint(-20, 20)
            rcol = lerp_hex(water_top, sun, 0.55 - i * 0.03)
            lines.append(f"fill {rcol} roundrectangle {rx - rw},{ry} {rx + rw},{ry + 5} 3,3")

    if scene == "volcano_bay":
        # Classic symmetrical volcanic cone
        vx = rng.randint(320, 480)
        vy = horizon - 235
        vpts = [(vx - 260, horizon + 15), (vx - 38, vy), (vx + 38, vy + 4), (vx + 270, horizon + 15)]
        lines.append(f"fill {mid_c} {poly(vpts)}")
        snow = lerp_hex(sun, "#FFFDF8", 0.7)
        spts = [(vx - 38, vy), (vx + 38, vy + 4), (vx + 86, vy + 82), (vx + 20, vy + 64), (vx - 18, vy + 86), (vx - 78, vy + 74)]
        lines.append(f"fill {snow} {poly(spts)}")
        # Foreground shoreline
        lines.append(f"fill {near_c} {poly([(0, H), (0, 770), (260, 810), (540, 860), (800, 790), (800, H)])}")

    elif scene == "skyline_tower":
        # Midground skyline buildings + hero spire
        lines.append(f"fill {mid_c} rectangle 0,{horizon} {W},{H}")
        bx = 30
        while bx < W - 40:
            bw = rng.randint(46, 86)
            bh = rng.randint(130, 290)
            col = mid_c if rng.random() < 0.5 else lerp_hex(mid_c, near_c, 0.5)
            lines.append(f"fill {col} rectangle {bx},{horizon + 60 - bh} {bx + bw},{horizon + 120}")
            # Lit vintage windows
            for wy in range(horizon + 78 - bh, horizon + 45, 24):
                for wx in range(bx + 10, bx + bw - 14, 18):
                    if rng.random() < 0.55:
                        lines.append(f"fill {sun} rectangle {wx},{wy} {wx + 8},{wy + 12}")
            bx += bw + rng.randint(4, 16)
        # Hero landmark tower
        tx = rng.randint(330, 470)
        t_top = horizon - 320
        lines.append(f"fill {near_c} {poly([(tx - 42, horizon + 120), (tx - 16, t_top + 60), (tx + 16, t_top + 60), (tx + 42, horizon + 120)])}")
        lines.append(f"fill {accent} rectangle {tx - 5},{t_top - 40} {tx + 5},{t_top + 70}")
        lines.append(f"fill {accent} circle {tx},{t_top + 95} {tx + 28},{t_top + 95}")
        # Foreground promenade / boulevard
        lines.append(f"fill {near_c} rectangle 0,{horizon + 115} {W},{H}")
        lines.append(f"fill {lerp_hex(near_c, accent, 0.35)} {poly([(310, horizon + 115), (490, horizon + 115), (670, H), (130, H)])}")

    elif scene in ("historic_square", "canal_town"):
        # Clustered European/Colonial stepped gables, domes, and bell tower
        base_y = horizon + (30 if scene == "canal_town" else 130)
        if scene == "historic_square":
            lines.append(f"fill {lerp_hex(mid_c, near_c, 0.35)} rectangle 0,{base_y} {W},{H}")
            # Cobblestone converging square perspective
            sq = lerp_hex(sun, far_c, 0.52)
            lines.append(f"fill {sq} {poly([(230, base_y), (570, base_y), (780, H), (20, H)])}")
        # Row of gabled townhouses
        gx = 20
        while gx < W - 40:
            gw = rng.randint(76, 124)
            gh = rng.randint(150, 250)
            house_col = lerp_hex(mid_c, accent, rng.uniform(0.05, 0.65))
            roof_col = near_c
            top_y = base_y - gh
            lines.append(f"fill {house_col} rectangle {gx},{top_y} {gx + gw},{base_y + 6}")
            lines.append(f"fill {roof_col} {poly([(gx - 6, top_y), (gx + gw / 2, top_y - 54), (gx + gw + 6, top_y)])}")
            # Arched windows
            for wy in range(top_y + 24, base_y - 36, 46):
                for wx in range(gx + 16, gx + gw - 22, 30):
                    lines.append(f"fill {near_c} rectangle {wx},{wy} {wx + 16},{wy + 26}")
                    lines.append(f"fill {sun} rectangle {wx + 3},{wy + 3} {wx + 13},{wy + 22}")
            gx += gw + 4
        # Central cathedral spire / bell tower
        cx = 400
        lines.append(f"fill {near_c} rectangle {cx - 40},{base_y - 340} {cx + 40},{base_y + 4}")
        lines.append(f"fill {accent} {poly([(cx - 46, base_y - 340), (cx, base_y - 450), (cx + 46, base_y - 340)])}")
        lines.append(f"fill {sun} circle {cx},{base_y - 265} {cx + 18},{base_y - 265}")
        if scene == "canal_town":
            # Stone arched canal bridge in foreground
            lines.append(f"fill {near_c} {poly([(0, 770), (220, 745), (580, 745), (800, 770), (800, 845), (550, 825), (400, 795), (250, 825), (0, 845)])}")

    elif scene == "domed_citadel":
        # Grand dome + flanking minarets / arches
        base_y = horizon + 120
        lines.append(f"fill {mid_c} rectangle 0,{base_y - 20} {W},{H}")
        cx = 400
        # Main dome
        lines.append(f"fill {accent} circle {cx},{base_y - 210} {cx + 115},{base_y - 210}")
        lines.append(f"fill {accent} {poly([(cx - 12, base_y - 320), (cx, base_y - 370), (cx + 12, base_y - 320)])}")
        # Flanking smaller domes
        for dx in (-165, 165):
            lines.append(f"fill {lerp_hex(accent, sun, 0.25)} circle {cx + dx},{base_y - 160} {cx + dx + 56},{base_y - 160}")
        # Facade wall + grand central arch
        facade = lerp_hex(sun, mid_c, 0.32)
        lines.append(f"fill {facade} rectangle 145,{base_y - 200} 655,{base_y + 20}")
        lines.append(f"fill {near_c} rectangle {cx - 56},{base_y - 115} {cx + 56},{base_y + 20}")
        lines.append(f"fill {near_c} circle {cx},{base_y - 115} {cx + 56},{base_y - 115}")
        # Tall twin minarets
        for mx in (110, 690):
            lines.append(f"fill {near_c} rectangle {mx - 20},{base_y - 365} {mx + 20},{base_y + 25}")
            lines.append(f"fill {accent} {poly([(mx - 24, base_y - 365), (mx, base_y - 425), (mx + 24, base_y - 365)])}")
        # Reflecting pool courtyard
        lines.append(f"fill {water_top} {poly([(270, base_y + 20), (530, base_y + 20), (620, H), (180, H)])}")

    elif scene == "pagoda_mountain":
        # Multi-tiered East Asian pagoda silhouette + foreground foliage
        base_y = horizon + 125
        lines.append(f"fill {mid_c} {poly([(0, H), (0, horizon + 20), (300, horizon + 45), (560, horizon + 15), (800, horizon + 55), (800, H)])}")
        px = 410
        for tier in range(5):
            ty = base_y - 60 - tier * 68
            tw = 138 - tier * 17
            lines.append(f"fill {near_c} rectangle {px - tw * 0.65:.1f},{ty} {px + tw * 0.65:.1f},{ty + 52}")
            lines.append(f"fill {accent} {poly([(px - tw - 18, ty + 8), (px - tw * 0.72, ty - 22), (px + tw * 0.72, ty - 22), (px + tw + 18, ty + 8)])}")
        # Finial spire
        lines.append(f"fill {accent} rectangle {px - 5},{base_y - 470} {px + 5},{base_y - 375}")
        # Foreground framing branches/hill
        lines.append(f"fill {near_c} {poly([(0, H), (0, 810), (290, 860), (550, 830), (800, 875), (800, H)])}")

    elif scene in ("coastal_cliffs", "harbor_bay"):
        # Dramatic coastal headland + lighthouse or harbor boats
        cliff_left = [(0, H), (0, horizon - 110), (210, horizon - 85), (310, horizon + 55), (260, horizon + 190), (0, horizon + 260)]
        lines.append(f"fill {mid_c} {poly(cliff_left)}")
        lines.append(f"fill {near_c} {poly([(0, H), (0, horizon + 140), (190, horizon + 180), (120, H)])}")
        # Lighthouse on headland
        lx, ly = 165, horizon - 105
        lines.append(f"fill #FFF8EC {poly([(lx - 20, ly + 15), (lx - 13, ly - 115), (lx + 13, ly - 115), (lx + 20, ly + 15)])}")
        lines.append(f"fill {accent} rectangle {lx - 16},{ly - 72} {lx + 16},{ly - 44}")
        lines.append(f"fill {near_c} rectangle {lx - 18},{ly - 132} {lx + 18},{ly - 115}")
        lines.append(f"fill {sun} circle {lx},{ly - 124} {lx + 10},{ly - 124}")
        # Classic sailboats on bay
        for sx, sy, sc in ((490, horizon + 95, 1.0), (630, horizon + 150, 1.25), (370, horizon + 175, 0.85)):
            lines.append(f"fill {near_c} {poly([(sx - 34 * sc, sy), (sx + 34 * sc, sy), (sx + 22 * sc, sy + 14 * sc), (sx - 24 * sc, sy + 14 * sc)])}")
            lines.append(f"fill #FFF8EC {poly([(sx - 2, sy - 4), (sx - 2, sy - 68 * sc), (sx + 28 * sc, sy - 8 * sc)])}")
            lines.append(f"fill {lerp_hex(sun, accent, 0.35)} {poly([(sx - 6, sy - 4), (sx - 6, sy - 52 * sc), (sx - 28 * sc, sy - 8 * sc)])}")

    elif scene == "tropical_lagoon":
        # Coral islands + curved sandy beach + palm silhouettes
        lines.append(f"fill {mid_c} {poly([(120, horizon + 18), (220, horizon - 70), (350, horizon - 45), (430, horizon + 18)])}")
        lines.append(f"fill {far_c} {poly([(520, horizon + 15), (610, horizon - 42), (710, horizon + 15)])}")
        # Golden curved beach foreground
        sand = lerp_hex(sun, accent, 0.25)
        lines.append(f"fill {sand} {poly([(0, H), (0, 815), (310, 845), (610, 885), (800, 835), (800, H)])}")
        # Iconic leaning palm trees on left & right
        for px, lean in ((95, 95), (705, -85)):
            trunk = [(px - 12, H), (px + lean - 5, 510), (px + lean + 9, 510), (px + 12, H)]
            lines.append(f"fill {near_c} {poly(trunk)}")
            tx, ty = px + lean + 2, 515
            for ang in (-150, -110, -55, -15, 25, 145):
                rad = math.radians(ang)
                ex = tx + math.cos(rad) * 140
                ey = ty + math.sin(rad) * 85 + 22
                mx = tx + math.cos(rad) * 75
                my = ty + math.sin(rad) * 40 - 18
                lines.append(f"fill {near_c} {poly([(tx, ty), (mx, my), (ex, ey), (mx, my + 24)])}")

    elif scene == "river_bridges":
        # Multi-arch vintage stone/steel bridge across river
        by = horizon + 65
        lines.append(f"fill {mid_c} rectangle 0,{by - 28} {W},{by + 6}")
        for ax in range(70, W, 165):
            lines.append(f"fill {mid_c} rectangle {ax - 18},{by} {ax + 18},{by + 115}")
            lines.append(f"fill {water_top} circle {ax + 82},{by + 68} {ax + 148},{by + 68}")
        # Foreground quay wall
        lines.append(f"fill {near_c} {poly([(0, H), (0, 850), (800, 825), (800, H)])}")

    elif scene in ("desert_dunes", "canyon_mesas"):
        if scene == "canyon_mesas":
            # Monumental flat-topped canyon mesas
            m1 = [(0, H), (0, horizon - 110), (160, horizon - 110), (210, horizon - 10), (310, horizon - 10), (350, horizon - 165), (500, horizon - 165), (555, horizon + 5), (800, horizon + 5), (800, H)]
            lines.append(f"fill {mid_c} {poly(m1)}")
            m2 = [(0, H), (0, horizon + 60), (260, horizon + 95), (540, horizon + 55), (800, horizon + 120), (800, H)]
            lines.append(f"fill {near_c} {poly(m2)}")
        else:
            # Sweeping golden desert dunes with sharp shadow ridges
            d1 = [(0, H), (0, horizon - 10), (230, horizon - 65), (520, horizon + 20), (800, horizon - 45), (800, H)]
            lines.append(f"fill {accent} {poly(d1)}")
            d2 = [(0, H), (0, horizon + 75), (340, horizon + 15), (610, horizon + 120), (800, horizon + 70), (800, H)]
            lines.append(f"fill {mid_c} {poly(d2)}")
            d3 = [(0, H), (0, 770), (290, 725), (580, 835), (800, 790), (800, H)]
            lines.append(f"fill {near_c} {poly(d3)}")

    elif scene == "ancient_ruins":
        # Classical columns / stepped temple ruins
        base_y = horizon + 115
        lines.append(f"fill {mid_c} {poly([(0, H), (0, base_y - 35), (800, base_y - 10), (800, H)])}")
        # Stepped stone terrace
        lines.append(f"fill {lerp_hex(mid_c, sun, 0.35)} rectangle 110,{base_y - 25} 690,{base_y + 35}")
        lines.append(f"fill {lerp_hex(mid_c, sun, 0.25)} rectangle 150,{base_y - 60} 650,{base_y - 20}")
        # Weathered temple columns & lintel
        for cx in range(195, 620, 82):
            ch = rng.randint(180, 235)
            lines.append(f"fill {lerp_hex(sun, accent, 0.3)} rectangle {cx - 16},{base_y - 60 - ch} {cx + 16},{base_y - 58}")
        lines.append(f"fill {accent} rectangle 175,{base_y - 295} 475,{base_y - 260}")
        lines.append(f"fill {near_c} {poly([(0, H), (0, 815), (320, 855), (620, 810), (800, 845), (800, H)])}")

    elif scene == "hilltop_castle":
        # Dramatic medieval hilltop fortress
        hill = [(0, H), (0, horizon + 120), (190, horizon - 55), (610, horizon - 50), (800, horizon + 135), (800, H)]
        lines.append(f"fill {mid_c} {poly(hill)}")
        by = horizon - 45
        lines.append(f"fill {near_c} rectangle 235,{by - 95} 565,{by + 15}")
        for tx, th in ((255, 160), (355, 210), (465, 185), (545, 145)):
            lines.append(f"fill {near_c} rectangle {tx - 24},{by - th} {tx + 24},{by + 15}")
            lines.append(f"fill {accent} {poly([(tx - 30, by - th), (tx, by - th - 55), (tx + 30, by - th)])}")
        lines.append(f"fill {lerp_hex(near_c, mid_c, 0.35)} {poly([(0, H), (0, 825), (350, 775), (800, 855), (800, H)])}")

    elif scene == "waterfall_jungle":
        # Twin emerald jungle cliffs with luminous white waterfall cascade
        lines.append(f"fill {mid_c} {poly([(0, H), (0, horizon - 140), (315, horizon - 115), (350, horizon + 95), (0, horizon + 120)])}")
        lines.append(f"fill {mid_c} {poly([(800, H), (800, horizon - 130), (485, horizon - 105), (455, horizon + 95), (800, horizon + 120)])}")
        # Cascading white water ribbons
        mist = lerp_hex(sun, "#FFFFFF", 0.72)
        lines.append(f"fill {mist} rectangle 342,{horizon - 105} 458,{horizon + 120}")
        for rx in (360, 392, 424):
            lines.append(f"fill {water_top} rectangle {rx},{horizon - 95} {rx + 10},{horizon + 115}")
        # Foam mist cloud at waterfall base
        for fx in range(320, 490, 36):
            lines.append(f"fill {mist} circle {fx},{horizon + 120} {fx + 38},{horizon + 120}")
        lines.append(f"fill {near_c} {poly([(0, H), (0, 835), (270, 875), (560, 860), (800, 825), (800, H)])}")

    elif scene == "savanna_plains":
        # Endless golden plains + iconic umbrella acacia silhouette
        lines.append(f"fill {accent} {poly([(0, H), (0, horizon + 10), (800, horizon + 10), (800, H)])}")
        lines.append(f"fill {mid_c} {poly([(0, H), (0, horizon + 90), (260, horizon + 65), (580, horizon + 105), (800, horizon + 75), (800, H)])}")
        lines.append(f"fill {near_c} {poly([(0, H), (0, 810), (350, 780), (800, 825), (800, H)])}")
        # Iconic umbrella acacia tree
        ax = rng.randint(250, 560)
        lines.append(f"fill {near_c} {poly([(ax - 12, 820), (ax - 5, 595), (ax + 8, 595), (ax + 15, 820)])}")
        lines.append(f"fill {near_c} {poly([(ax, 635), (ax - 95, 565), (ax - 82, 558), (ax + 4, 615)])}")
        lines.append(f"fill {near_c} {poly([(ax, 625), (ax + 105, 560), (ax + 92, 552), (ax - 2, 608)])}")
        lines.append(f"fill {near_c} ellipse {ax},{552} 175,28 0,360")
        lines.append(f"fill {near_c} ellipse {ax - 75},{568} 95,18 0,360")
        lines.append(f"fill {near_c} ellipse {ax + 85},{566} 105,18 0,360")

    else:
        # alpine_peaks / alpine_lake / fjord_aurora / winter_village
        mid_pts = ridge_points(rng, 0, W, horizon + 45, amp=95, steps=16, peak_bias=60)
        lines.append(f"fill {mid_c} {poly(mid_pts)}")
        # Foreground pine silhouette banks
        lines.append(f"fill {near_c} {poly([(0, H), (0, 795), (270, 845), (560, 820), (800, 790), (800, H)])}")
        for px in range(45, 770, 78):
            if 260 < px < 540:
                continue
            py = rng.randint(760, 835)
            ph = rng.randint(90, 155)
            lines.append(f"fill {near_c} {poly([(px, py - ph), (px - 34, py + 20), (px + 34, py + 20)])}")
            lines.append(f"fill {near_c} {poly([(px, py - ph * 0.72), (px - 42, py + 40), (px + 42, py + 40)])}")
        if scene == "winter_village":
            # Cozy glowing alpine village church & chalets
            lines.append(f"fill {lerp_hex(near_c, '#FFF8EC', 0.85)} rectangle 355,755 445,835")
            lines.append(f"fill {accent} {poly([(345, 755), (400, 700), (455, 755)])}")
            lines.append(f"fill {sun} rectangle 388,782 412,814")

    # 6. Subtle vintage travel-poster inner cream frame border (clean, zero text)
    lines.append("stroke #F7EFE0 stroke-width 14 fill none rectangle 7,7 793,993")
    lines.append("stroke #C9B79A stroke-width 2 fill none rectangle 18,18 782,982")

    return "\n".join(lines) + "\n"


def render_one_card(task):
    card_id, scene, palette_key = task
    card_out = os.path.join(CARDS_DIR, f"{card_id}.webp")
    thumb_out = os.path.join(THUMBS_DIR, f"{card_id}.webp")

    mvg_bytes = build_mvg(card_id, scene, palette_key).encode("utf-8")
    subprocess.run(
        [
            "convert", "mvg:-",
            "-quality", "86",
            "-write", card_out,
            "-resize", "280x350!",
            "-quality", "82",
            thumb_out,
        ],
        input=mvg_bytes,
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.PIPE,
    )
    return card_id


def main():
    os.makedirs(CARDS_DIR, exist_ok=True)
    os.makedirs(THUMBS_DIR, exist_ok=True)

    with open(POSTCARDS_JSON, "r", encoding="utf-8") as f:
        cartoon_data = json.load(f)
    with open(WIKIMEDIA_JSON, "r", encoding="utf-8") as f:
        wiki_data = json.load(f)

    existing_cartoon_ids = {c["id"] for c in cartoon_data["cards"]}
    existing_wiki_ids = {c["id"] for c in wiki_data["cards"]}

    assert len(NEW_CARDS) == 150, f"Expected 150 new cards, got {len(NEW_CARDS)}"

    render_tasks = []
    added_cartoon = 0
    new_wiki_queries = {}

    for row in NEW_CARDS:
        (
            cid, city, region, country, iso2, lat, lon, continent,
            difficulty, date_label, themes, hint, fact, wiki_q, scene, palette
        ) = row
        new_wiki_queries[cid] = wiki_q

        if cid not in existing_cartoon_ids:
            cartoon_data["cards"].append({
                "id": cid,
                "city": city,
                "region": region,
                "country": country,
                "iso2": iso2,
                "lat": lat,
                "lon": lon,
                "continent": continent,
                "difficulty": difficulty,
                "year": 2026,
                "dateLabel": date_label,
                "themes": themes,
                "hint": hint,
                "fact": fact,
                "mode": "cartoon",
                "assetPath": f"cards/{cid}.webp",
                "thumbPath": f"thumbs/{cid}.webp",
                "attribution": "Original vintage vector illustration · WishYouWere",
                "license": "Bundled Asset",
            })
            existing_cartoon_ids.add(cid)
            added_cartoon += 1

        card_out = os.path.join(CARDS_DIR, f"{cid}.webp")
        thumb_out = os.path.join(THUMBS_DIR, f"{cid}.webp")
        if not os.path.exists(card_out) or not os.path.exists(thumb_out):
            render_tasks.append((cid, scene, palette))

    print(f"Rendering {len(render_tasks)} vintage postcard WebP pairs via ImageMagick...")
    if render_tasks:
        workers = min(8, os.cpu_count() or 4)
        with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as ex:
            done = list(ex.map(render_one_card, render_tasks))
        print(f"Rendered {len(done)} cards + thumbs.")

    # Save 500-card postcards.json
    with open(POSTCARDS_JSON, "w", encoding="utf-8") as f:
        json.dump(cartoon_data, f, indent=2, ensure_ascii=False)
    print(f"Saved postcards.json: {len(cartoon_data['cards'])} cards (+{added_cartoon}).")

    # Expand postcards_wikimedia.json so ALL 500 cards are available in Real Photos mode
    added_wiki = 0
    for c in cartoon_data["cards"]:
        cid = c["id"]
        if cid in existing_wiki_ids:
            continue
        custom_q = new_wiki_queries.get(cid)
        if not custom_q:
            theme_hint = c["themes"][0].replace("_", " ") if c.get("themes") else "architecture"
            custom_q = f"{c['city']} {c['country']} {theme_hint}"
        wiki_data["cards"].append({
            "id": cid,
            "city": c["city"],
            "region": c["region"],
            "country": c["country"],
            "iso2": c["iso2"],
            "lat": c["lat"],
            "lon": c["lon"],
            "continent": c["continent"],
            "difficulty": c["difficulty"],
            "year": c["year"],
            "dateLabel": c["dateLabel"],
            "themes": c["themes"],
            "hint": c["hint"],
            "fact": c["fact"],
            "mode": "wikimedia",
            "bundledAssetPath": f"cards_real/{cid}.webp",
            "bundledThumbPath": f"thumbs_real/{cid}.webp",
            "wikimediaQuery": {
                "searchQuery": custom_q,
                "geoRadiusMeters": 2500,
                "excludeKeywords": DEFAULT_EXCLUDE,
            },
            "attribution": "Fetched live from Wikimedia Commons",
            "license": "Per-file Creative Commons / Public Domain",
        })
        existing_wiki_ids.add(cid)
        added_wiki += 1

    with open(WIKIMEDIA_JSON, "w", encoding="utf-8") as f:
        json.dump(wiki_data, f, indent=2, ensure_ascii=False)
    print(f"Saved postcards_wikimedia.json: {len(wiki_data['cards'])} cards (+{added_wiki}).")

    # Expand daily_schedule.json to 100 issues (500 cards, 5/issue)
    cards = cartoon_data["cards"]
    cards_per_issue = 5
    num_issues = len(cards) // cards_per_issue
    epoch = datetime.date(2026, 12, 25)
    titles = [
        "Postcards from Four Horizons", "Salt, Stone & Twilight", "The Golden Latitude",
        "Voices of Coastal Winds", "Shadows on Granite Peaks", "Islands in the Sky",
        "Whispers of Old Citadel Walls", "Where Sun Meets Coral Reefs", "Echoes of Ancient Spires",
        "Beyond the Silent Fjords", "Sunlight Over Emerald Valleys", "Traces of Desert Empires",
        "Breezes of Tropical Palms", "Moonlight on High Steppes",
    ]
    schedule_data = {
        "epochDate": epoch.isoformat(),
        "cardsPerIssue": cards_per_issue,
        "issues": [],
    }
    for i in range(num_issues):
        issue_date = epoch + datetime.timedelta(days=i)
        issue_cards = cards[i * cards_per_issue:(i + 1) * cards_per_issue]
        title = f"{titles[i % len(titles)]} - Vol. {(i // len(titles)) + 1}"
        schedule_data["issues"].append({
            "issueNumber": i + 1,
            "date": issue_date.isoformat(),
            "title": title,
            "cardIds": [c["id"] for c in issue_cards],
        })
    with open(SCHEDULE_JSON, "w", encoding="utf-8") as f:
        json.dump(schedule_data, f, indent=2, ensure_ascii=False)
    print(f"Saved daily_schedule.json: {len(schedule_data['issues'])} issues.")


if __name__ == "__main__":
    main()

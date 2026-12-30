#!/usr/bin/env python3
"""Expands WishYouWere cartoon catalog from 250 to 300 cards in 5 batches of 10 cards.

Generates 800x1000 WebP card assets and 280x350 WebP thumbnails using poster_engine,
updates postcards.json, and expands daily_schedule.json to 60 issues (300 cards).
"""

import json
import os
import sys

# Add scripts directory to path to import poster_engine
sys.path.insert(0, os.path.dirname(__file__))
import poster_engine

ASSETS_DIR = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets")
POSTCARDS_JSON = os.path.join(ASSETS_DIR, "postcards.json")
SCHEDULE_JSON = os.path.join(ASSETS_DIR, "daily_schedule.json")
CARDS_DIR = os.path.join(ASSETS_DIR, "cards")
THUMBS_DIR = os.path.join(ASSETS_DIR, "thumbs")

NEW_BATCHES = [
    # Batch 1: Europe (10 cards)
    [
        {
            "id": "fi-rovaniemi-01", "city": "Rovaniemi", "region": "Lapland", "country": "Finland", "iso2": "FI",
            "lat": 66.5039, "lon": 25.7294, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "20 Jun",
            "themes": ["snow", "aurora", "pine"],
            "hint": "Snow-heavy pine forests and wooden log cabins shimmer under dancing green northern lights.",
            "fact": "Official hometown of Santa Claus located right on the Arctic Circle in Finnish Lapland.",
            "scene": "fjords_aurora", "palette_key": "nordic_aurora", "mood": "night"
        },
        {
            "id": "pt-funchal-01", "city": "Funchal", "region": "Madeira", "country": "Portugal", "iso2": "PT",
            "lat": 32.6669, "lon": -16.9241, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "21 Jun",
            "themes": ["gardens", "cliffs", "atlantic"],
            "hint": "Terraced botanical gardens and red tile roofs cascade down volcanic cliffs into deep Atlantic waters.",
            "fact": "Famous for levada irrigation channels, Madeira wine, and steep wicker toboggan street rides.",
            "scene": "coastal_cliffs", "palette_key": "pastel_lisbon", "mood": "day"
        },
        {
            "id": "es-ibiza-01", "city": "Ibiza", "region": "Balearic Islands", "country": "Spain", "iso2": "ES",
            "lat": 38.9067, "lon": 1.4206, "continent": "Europe", "difficulty": 1, "year": 2026, "dateLabel": "22 Jun",
            "themes": ["citadel", "cove", "mediterranean"],
            "hint": "Whitewashed hilltop fortress walls overlook pine-fringed Mediterranean coves and turquoise bays.",
            "fact": "Dalt Vila, the fortified old town, preserves 16th-century Renaissance stone walls overlooking the harbor.",
            "scene": "historic_square", "palette_key": "cobalt_aegean", "mood": "sunset"
        },
        {
            "id": "it-verona-01", "city": "Verona", "region": "Veneto", "country": "Italy", "iso2": "IT",
            "lat": 45.4384, "lon": 10.9916, "continent": "Europe", "difficulty": 1, "year": 2026, "dateLabel": "23 Jun",
            "themes": ["arena", "bridge", "river"],
            "hint": "A grand pink-marble Roman amphitheater stands near a red-brick arched bridge over the winding Adige.",
            "fact": "Home to a remarkably preserved 1st-century AD Roman Arena that still hosts open-air opera festivals.",
            "scene": "historic_square", "palette_key": "vintage_sepia", "mood": "golden"
        },
        {
            "id": "fr-bordeaux-01", "city": "Bordeaux", "region": "Nouvelle-Aquitaine", "country": "France", "iso2": "FR",
            "lat": 44.8378, "lon": -0.5792, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "24 Jun",
            "themes": ["mirror", "architecture", "river"],
            "hint": "Neoclassical limestone facades reflect in a thin sheet of water along a grand riverfront plaza.",
            "fact": "Features the Miroir d'Eau, the world's largest reflecting pool covering 3,450 square meters.",
            "scene": "historic_square", "palette_key": "golden_city", "mood": "sunset"
        },
        {
            "id": "de-dresden-01", "city": "Dresden", "region": "Saxony", "country": "Germany", "iso2": "DE",
            "lat": 51.0504, "lon": 13.7373, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "25 Jun",
            "themes": ["baroque", "dome", "river"],
            "hint": "A grand sandstone bell-shaped church dome dominates a historic baroque skyline along the Elbe.",
            "fact": "Reconstructed stone by stone after WWII, the Frauenkirche features a massive 96-meter sandstone dome.",
            "scene": "historic_square", "palette_key": "sunset_bay", "mood": "sunset"
        },
        {
            "id": "gr-rhodes-01", "city": "Rhodes", "region": "Dodecanese", "country": "Greece", "iso2": "GR",
            "lat": 36.4349, "lon": 28.2176, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "26 Jun",
            "themes": ["fortress", "harbor", "windmills"],
            "hint": "Medieval stone battlements and fortified harbor towers stand above azure Aegean sea waters.",
            "fact": "Site of the ancient Colossus of Rhodes, one of the Seven Wonders of the Ancient World.",
            "scene": "harbor_wharf", "palette_key": "mediterranean", "mood": "day"
        },
        {
            "id": "gb-oxford-01", "city": "Oxford", "region": "Oxfordshire", "country": "United Kingdom", "iso2": "GB",
            "lat": 51.7520, "lon": -1.2577, "continent": "Europe", "difficulty": 1, "year": 2026, "dateLabel": "27 Jun",
            "themes": ["spires", "library", "college"],
            "hint": "A circular domed neoclassical library stands among golden limestone college quadrangle spires.",
            "fact": "The Radcliffe Camera was built in 1737-1749 to house the Radcliffe Science Library.",
            "scene": "historic_square", "palette_key": "autumn_momiji", "mood": "golden"
        },
        {
            "id": "no-bergen-01", "city": "Bergen", "region": "Vestland", "country": "Norway", "iso2": "NO",
            "lat": 60.3913, "lon": 5.3221, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "28 Jun",
            "themes": ["wharf", "wooden", "fjords"],
            "hint": "Colorful wooden Hanseatic gable buildings line a bustling historic harbor backed by Seven Mountains.",
            "fact": "Bryggen wooden wharf dates back to the 14th-century Hanseatic League trading empire.",
            "scene": "harbor_wharf", "palette_key": "nordic_slate", "mood": "day"
        },
        {
            "id": "ch-stmoritz-01", "city": "St. Moritz", "region": "Graubünden", "country": "Switzerland", "iso2": "CH",
            "lat": 46.4983, "lon": 9.8392, "continent": "Europe", "difficulty": 2, "year": 2026, "dateLabel": "29 Jun",
            "themes": ["alpine", "lake", "snow"],
            "hint": "A mirror-like alpine lake cradled by snow-crested mountain peaks under crisp high-altitude sun.",
            "fact": "Hosted the Winter Olympics twice (1928 and 1948) and boasts over 300 sunny days per year.",
            "scene": "alpine", "palette_key": "winter_snow", "mood": "day"
        }
    ],

    # Batch 2: Asia (10 cards)
    [
        {
            "id": "jp-nara-01", "city": "Nara", "region": "Kansai", "country": "Japan", "iso2": "JP",
            "lat": 34.6851, "lon": 135.8048, "continent": "Asia", "difficulty": 1, "year": 2026, "dateLabel": "30 Jun",
            "themes": ["temple", "blossoms", "deer"],
            "hint": "A colossal wooden temple hall nestled among ancient cryptomeria pines and pink cherry blossom groves.",
            "fact": "Todai-ji's Daibutsuden is one of the world's largest wooden buildings, housing a 15-meter bronze Buddha.",
            "scene": "pagoda_mountain", "palette_key": "sakura_spring", "mood": "day"
        },
        {
            "id": "cn-xi-an-01", "city": "Xi'an", "region": "Shaanxi", "country": "China", "iso2": "CN",
            "lat": 34.3416, "lon": 108.9398, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "01 Jul",
            "themes": ["wall", "pagoda", "lanterns"],
            "hint": "Massive rectangular stone fortification walls with traditional corner watchtowers lit by red lanterns.",
            "fact": "Eastern terminus of the Silk Road and home to the ancient Terracotta Army of Emperor Qin Shi Huang.",
            "scene": "historic_square", "palette_key": "terracotta_dusk", "mood": "sunset"
        },
        {
            "id": "in-kochi-01", "city": "Kochi", "region": "Kerala", "country": "India", "iso2": "IN",
            "lat": 9.9312, "lon": 76.2673, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "02 Jul",
            "themes": ["nets", "palms", "coastal"],
            "hint": "Cantilevered wooden Chinese fishing nets extend over calm Arabian Sea waters framed by coconut palms.",
            "fact": "Introduced by Chinese traders from the court of Kublai Khan in the 14th century.",
            "scene": "coastal_cliffs", "palette_key": "sunset_bay", "mood": "sunset"
        },
        {
            "id": "th-sukhothai-01", "city": "Sukhothai", "region": "Lower North", "country": "Thailand", "iso2": "TH",
            "lat": 17.0211, "lon": 99.7036, "continent": "Asia", "difficulty": 3, "year": 2026, "dateLabel": "03 Jul",
            "themes": ["ruins", "buddha", "lotus"],
            "hint": "A serene seated stone Buddha statue stands among lotus-filled moats and brick stupa ruins.",
            "fact": "Capital of the first independent Thai Kingdom in the 13th century, meaning 'Dawn of Happiness'.",
            "scene": "pagoda_mountain", "palette_key": "golden_city", "mood": "golden"
        },
        {
            "id": "vn-da-nang-01", "city": "Da Nang", "region": "Central Coast", "country": "Vietnam", "iso2": "VN",
            "lat": 16.0544, "lon": 108.2022, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "04 Jul",
            "themes": ["bridge", "hands", "mountains"],
            "hint": "A shimmering pedestrian bridge held aloft by two massive weathered stone hands above forested mist peaks.",
            "fact": "The Golden Bridge at Ba Na Hills sits 1,400 meters above sea level surrounded by cloud forests.",
            "scene": "canyon_gorge", "palette_key": "emerald_mist", "mood": "mist"
        },
        {
            "id": "my-langkawi-01", "city": "Langkawi", "region": "Kedah", "country": "Malaysia", "iso2": "MY",
            "lat": 6.3500, "lon": 99.8000, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "05 Jul",
            "themes": ["karsts", "lagoon", "bridge"],
            "hint": "Curved suspension cable bridge spans rainforest peaks above turquoise Andaman Sea limestone islands.",
            "fact": "An archipelago of 99 tropical islands recognized as Southeast Asia's first UNESCO Global Geopark.",
            "scene": "tropical_lagoon", "palette_key": "tropical_jade", "mood": "day"
        },
        {
            "id": "id-komodo-01", "city": "Komodo Island", "region": "East Nusa Tenggara", "country": "Indonesia", "iso2": "ID",
            "lat": -8.5833, "lon": 119.4833, "continent": "Asia", "difficulty": 3, "year": 2026, "dateLabel": "06 Jul", "themes": ["dragon", "savanna", "beach"],
            "hint": "Pink sand beach cradled by arid savanna hills overlooking turquoise coral island bays.",
            "fact": "Protected sanctuary for the Komodo dragon, the world's largest living species of lizard.",
            "scene": "coastal_cliffs", "palette_key": "coral_sunset", "mood": "day"
        },
        {
            "id": "tr-pamukkale-01", "city": "Pamukkale", "region": "Denizli", "country": "Turkey", "iso2": "TR",
            "lat": 37.9204, "lon": 29.1200, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "07 Jul",
            "themes": ["travertine", "pools", "white"],
            "hint": "Snow-white travertine terraces cascading down a hillside filled with aquamarine thermal spring water.",
            "fact": "Name translates to 'Cotton Castle' in Turkish, formed by calcium carbonate deposits over millennia.",
            "scene": "canyon_gorge", "palette_key": "arctic_blue", "mood": "day"
        },
        {
            "id": "tw-sun-moon-lake-01", "city": "Sun Moon Lake", "region": "Nantou", "country": "Taiwan", "iso2": "TW",
            "lat": 23.8540, "lon": 120.9160, "continent": "Asia", "difficulty": 2, "year": 2026, "dateLabel": "08 Jul",
            "themes": ["lake", "pagoda", "mist"],
            "hint": "A Chinese pagoda perched on a hill overlooks an emerald mountain lake wrapped in morning mist.",
            "fact": "Taiwan's largest lake, named because its eastern side resembles the sun and western side a crescent moon.",
            "scene": "pagoda_mountain", "palette_key": "teal_fjord", "mood": "mist"
        },
        {
            "id": "kr-busan-01", "city": "Busan", "region": "Yeongnam", "country": "South Korea", "iso2": "KR",
            "lat": 35.1796, "lon": 129.0756, "continent": "Asia", "difficulty": 1, "year": 2026, "dateLabel": "09 Jul",
            "themes": ["terraced", "colorful", "coastal"],
            "hint": "A vibrant terraced hillside village of pastel painted houses stepped down toward a bustling port bay.",
            "fact": "Gamcheon Culture Village was built by refugees in the 1950s and transformed into an arts district.",
            "scene": "coastal_cliffs", "palette_key": "pastel_lisbon", "mood": "day"
        }
    ],

    # Batch 3: Americas (10 cards)
    [
        {
            "id": "us-yosemite-01", "city": "Yosemite", "region": "California", "country": "United States", "iso2": "US",
            "lat": 37.8651, "lon": -119.5383, "continent": "North America", "difficulty": 1, "year": 2026, "dateLabel": "10 Jul",
            "themes": ["granite", "waterfall", "pine"],
            "hint": "Sheer granite monolith dome rises above alpine pine meadows and plunging white waterfalls.",
            "fact": "Half Dome towers 1,444 meters above the valley floor in California's Sierra Nevada mountains.",
            "scene": "canyon_gorge", "palette_key": "alpine_sun", "mood": "day"
        },
        {
            "id": "ca-whistler-01", "city": "Whistler", "region": "British Columbia", "country": "Canada", "iso2": "CA",
            "lat": 50.1163, "lon": -122.9574, "continent": "North America", "difficulty": 2, "year": 2026, "dateLabel": "11 Jul",
            "themes": ["snow", "gondola", "peaks"],
            "hint": "Snowy evergreen mountain resort slopes connected by high alpine gondola cables across deep valleys.",
            "fact": "Features the Peak 2 Peak Gondola, holding world records for longest unsupported cable span.",
            "scene": "alpine", "palette_key": "winter_snow", "mood": "day"
        },
        {
            "id": "mx-cabo-san-lucas-01", "city": "Cabo San Lucas", "region": "Baja California Sur", "country": "Mexico", "iso2": "MX",
            "lat": 22.8905, "lon": -109.9167, "continent": "North America", "difficulty": 2, "year": 2026, "dateLabel": "12 Jul",
            "themes": ["arch", "granite", "pacific"],
            "hint": "A dramatic natural sea arch carved from golden granite cliffs where desert meets crashing Pacific waves.",
            "fact": "El Arco stands at Land's End, the southernmost tip of the Baja California Peninsula.",
            "scene": "coastal_cliffs", "palette_key": "copper_canyon", "mood": "sunset"
        },
        {
            "id": "pe-huacachina-01", "city": "Huacachina", "region": "Ica", "country": "Peru", "iso2": "PE",
            "lat": -14.0875, "lon": -75.7626, "continent": "South America", "difficulty": 2, "year": 2026, "dateLabel": "13 Jul",
            "themes": ["oasis", "dunes", "palms"],
            "hint": "A tiny blue desert lake encircled by palm trees nestled within colossal golden sand dunes.",
            "fact": "Built around a natural desert lagoon in southwestern Peru, known as the 'Oasis of America'.",
            "scene": "desert_oasis", "palette_key": "sahara_amber", "mood": "golden"
        },
        {
            "id": "br-lencois-maranhenses-01", "city": "Lençóis Maranhenses", "region": "Maranhão", "country": "Brazil", "iso2": "BR",
            "lat": -2.4858, "lon": -43.1284, "continent": "South America", "difficulty": 3, "year": 2026, "dateLabel": "14 Jul",
            "themes": ["dunes", "lagoons", "white"],
            "hint": "Endless rolling white sand dunes interspersed with crystal turquoise rainwater lagoons.",
            "fact": "Rainy season water gets trapped between sand dunes by impermeable rock layers below.",
            "scene": "desert_dunes", "palette_key": "arctic_blue", "mood": "day"
        },
        {
            "id": "cl-chiloe-01", "city": "Chiloé Island", "region": "Los Lagos", "country": "Chile", "iso2": "CL",
            "lat": -42.6000, "lon": -73.9333, "continent": "South America", "difficulty": 3, "year": 2026, "dateLabel": "15 Jul",
            "themes": ["stilt", "churches", "coastal"],
            "hint": "Brightly painted wooden stilt houses reflect in coastal waters near shingled wooden churches.",
            "fact": "Famous for 16 UNESCO-listed wooden churches built entirely without metal nails in the 18th-19th centuries.",
            "scene": "harbor_wharf", "palette_key": "pastel_lisbon", "mood": "day"
        },
        {
            "id": "ar-salta-01", "city": "Salta", "region": "Northwest", "country": "Argentina", "iso2": "AR",
            "lat": -24.7859, "lon": -65.4117, "continent": "South America", "difficulty": 2, "year": 2026, "dateLabel": "16 Jul",
            "themes": ["canyon", "cacti", "red rock"],
            "hint": "Towering red sandstone canyon walls dotted with giant cardón cacti under clear Andean skies.",
            "fact": "Quebrada de las Conchas features dramatic multi-colored rock formations shaped by wind and water.",
            "scene": "monument_valley", "palette_key": "copper_canyon", "mood": "golden"
        },
        {
            "id": "co-salento-01", "city": "Salento", "region": "Quindío", "country": "Colombia", "iso2": "CO",
            "lat": 4.6375, "lon": -75.5703, "continent": "South America", "difficulty": 2, "year": 2026, "dateLabel": "17 Jul",
            "themes": ["palms", "valley", "mist"],
            "hint": "Slender Quindío wax palms towering up to 60 meters above emerald cloud forest valleys.",
            "fact": "The Cocora Valley is home to Colombia's national tree, the world's tallest palm species.",
            "scene": "emerald_mist", "palette_key": "emerald_mist", "mood": "mist"
        },
        {
            "id": "us-savannah-river-01", "city": "Savannah", "region": "Georgia", "country": "United States", "iso2": "US",
            "lat": 32.0809, "lon": -81.0912, "continent": "North America", "difficulty": 1, "year": 2026, "dateLabel": "18 Jul",
            "themes": ["moss", "oaks", "river"],
            "hint": "Draped Spanish moss flows from giant live oak trees over historic cobblestone riverfront streets.",
            "fact": "Savannah was laid out in 1733 with a grid of 24 historic public squares lined with historic homes.",
            "scene": "historic_square", "palette_key": "emerald_mist", "mood": "golden"
        },
        {
            "id": "jm-negril-01", "city": "Negril", "region": "Westmoreland", "country": "Jamaica", "iso2": "JM",
            "lat": 18.2683, "lon": -78.3475, "continent": "North America", "difficulty": 2, "year": 2026, "dateLabel": "19 Jul",
            "themes": ["beach", "cliffs", "caribbean"],
            "hint": "A 7-mile crescent of white coral sand and dramatic cliffside bars overlooking Caribbean sunsets.",
            "fact": "Rick's Cafe on Negril's West End cliffs has been a world-famous cliff diving spot since 1974.",
            "scene": "coastal_cliffs", "palette_key": "sunset_bay", "mood": "sunset"
        }
    ],

    # Batch 4: Africa (10 cards)
    [
        {
            "id": "eg-dahab-01", "city": "Dahab", "region": "South Sinai", "country": "Egypt", "iso2": "EG",
            "lat": 28.5097, "lon": 34.5136, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "20 Jul",
            "themes": ["red sea", "reef", "mountains"],
            "hint": "Deep sapphire Red Sea coral lagoon backed by stark pink granite Sinai desert mountains.",
            "fact": "Famous for the Blue Hole, a submarine sinkhole 100+ meters deep right off the coastline.",
            "scene": "tropical_lagoon", "palette_key": "cobalt_aegean", "mood": "day"
        },
        {
            "id": "ma-ouarzazate-01", "city": "Ouarzazate", "region": "Draa-Tafilalet", "country": "Morocco", "iso2": "MA",
            "lat": 30.9189, "lon": -6.8934, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "21 Jul",
            "themes": ["kasbah", "clay", "desert"],
            "hint": "An earthen clay ksar fortress with geometric tower patterns along a dry desert riverbed.",
            "fact": "Aït Benhaddou is a pre-Saharan habitat of clay buildings featured in Gladiator and Game of Thrones.",
            "scene": "desert_oasis", "palette_key": "rose_petra", "mood": "golden"
        },
        {
            "id": "tz-serengeti-01", "city": "Serengeti", "region": "Mara", "country": "Tanzania", "iso2": "TZ",
            "lat": -2.3333, "lon": 34.8333, "continent": "Africa", "difficulty": 1, "year": 2026, "dateLabel": "22 Jul",
            "themes": ["savanna", "acacia", "wildlife"],
            "hint": "Flat-topped umbrella acacia trees dotting golden savanna plains under a dramatic African sunset.",
            "fact": "Hosts the Great Migration, where 1.5 million wildebeest and zebras move annually in search of rain.",
            "scene": "desert_oasis", "palette_key": "sahara_amber", "mood": "sunset"
        },
        {
            "id": "za-garden-route-01", "city": "Garden Route", "region": "Western Cape", "country": "South Africa", "iso2": "ZA",
            "lat": -34.0351, "lon": 23.0470, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "23 Jul",
            "themes": ["forest", "bridge", "cliffs"],
            "hint": "Suspension footbridges spanning deep river gorges where dense coastal forest meets roaring ocean surf.",
            "fact": "Tsitsikamma National Park protects a coastal reserve of ancient yellowwood trees and marine life.",
            "scene": "coastal_cliffs", "palette_key": "emerald_mist", "mood": "day"
        },
        {
            "id": "na-skeleton-coast-01", "city": "Skeleton Coast", "region": "Kunene", "country": "Namibia", "iso2": "NA",
            "lat": -21.1333, "lon": 13.6833, "continent": "Africa", "difficulty": 3, "year": 2026, "dateLabel": "24 Jul",
            "themes": ["shipwreck", "dunes", "ocean"],
            "hint": "Towering desert dunes plunging straight into cold Atlantic ocean waves near rusting shipwrecks.",
            "fact": "Named by bushmen as 'The Land God Made in Anger' due to harsh desert conditions meeting heavy ocean fog.",
            "scene": "desert_dunes", "palette_key": "copper_canyon", "mood": "mist"
        },
        {
            "id": "et-simien-01", "city": "Simien Mountains", "region": "Amhara", "country": "Ethiopia", "iso2": "ET",
            "lat": 13.2500, "lon": 38.3333, "continent": "Africa", "difficulty": 3, "year": 2026, "dateLabel": "25 Jul",
            "themes": ["basalt", "plateau", "highlands"],
            "hint": "Jagged basalt mountain pinnacles and precipitous escarpment gorges carpeted in afro-alpine flora.",
            "fact": "Known as the 'Chessboard of the Gods' due to erosion creating dramatic cliff precipices up to 1,500m deep.",
            "scene": "canyon_gorge", "palette_key": "autumn_momiji", "mood": "golden"
        },
        {
            "id": "sn-goree-01", "city": "Gorée Island", "region": "Dakar", "country": "Senegal", "iso2": "SN",
            "lat": 14.6167, "lon": -17.3997, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "26 Jul",
            "themes": ["colonial", "pastel", "bougainvillea"],
            "hint": "Pastel red and mustard colonial balconies draped in carmine bougainvillea above tranquil car-free lanes.",
            "fact": "A UNESCO World Heritage island off Dakar preserving the historic House of Slaves memorial.",
            "scene": "historic_square", "palette_key": "terracotta_dusk", "mood": "day"
        },
        {
            "id": "mg-anosy-01", "city": "Antananarivo", "region": "Analamanga", "country": "Madagascar", "iso2": "MG",
            "lat": -18.9133, "lon": 47.5267, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "27 Jul",
            "themes": ["jacaranda", "lake", "palace"],
            "hint": "Violet jacaranda trees surround a central lake reflecting hilltop royal palace stone towers.",
            "fact": "Lake Anosy was created in the 18th century and is lined with purple jacaranda blossoms in October.",
            "scene": "historic_square", "palette_key": "lavender_dawn", "mood": "dawn"
        },
        {
            "id": "ke-diani-01", "city": "Diani Beach", "region": "Kwale", "country": "Kenya", "iso2": "KE",
            "lat": -4.2797, "lon": 39.5947, "continent": "Africa", "difficulty": 2, "year": 2026, "dateLabel": "28 Jul",
            "themes": ["dhow", "beach", "palms"],
            "hint": "Traditional wooden dhow sailboats with white triangular sails gliding on Indian Ocean coral shallows.",
            "fact": "Consistently voted Africa's leading beach destination with lush coastal rainforests behind soft coral sands.",
            "scene": "tropical_lagoon", "palette_key": "tropical_jade", "mood": "day"
        },
        {
            "id": "zw-kariba-01", "city": "Lake Kariba", "region": "Mashonaland West", "country": "Zimbabwe", "iso2": "ZW",
            "lat": -16.8667, "lon": 28.3333, "continent": "Africa", "difficulty": 3, "year": 2026, "dateLabel": "29 Jul",
            "themes": ["sunken", "trees", "sunset"],
            "hint": "Silhouetted dead leadwood tree trunks rising from vast waters against flaming fiery orange sunsets.",
            "fact": "World's largest man-made lake by volume, created by damming the Zambezi River in 1958.",
            "scene": "sunset_bay", "palette_key": "sahara_amber", "mood": "sunset"
        }
    ],

    # Batch 5: Oceania & Islands (10 cards)
    [
        {
            "id": "au-great-ocean-road-01", "city": "Twelve Apostles", "region": "Victoria", "country": "Australia", "iso2": "AU",
            "lat": -38.6621, "lon": 143.1051, "continent": "Oceania", "difficulty": 1, "year": 2026, "dateLabel": "30 Jul",
            "themes": ["stacks", "limestone", "ocean"],
            "hint": "Dramatic limestone sea stacks rising up to 45 meters high from crashing Southern Ocean surf.",
            "fact": "Carved out of limestone cliffs over 10-20 million years by Southern Ocean wind and wave erosion.",
            "scene": "coastal_cliffs", "palette_key": "golden_city", "mood": "sunset"
        },
        {
            "id": "nz-tongariro-01", "city": "Tongariro", "region": "Manawatū-Whanganui", "country": "New Zealand", "iso2": "NZ",
            "lat": -39.2908, "lon": 175.5622, "continent": "Oceania", "difficulty": 2, "year": 2026, "dateLabel": "31 Jul",
            "themes": ["volcano", "emerald", "lakes"],
            "hint": "Vibrant emerald green crater lakes amid active volcanic cones and steam vents.",
            "fact": "New Zealand's oldest national park and a UNESCO Dual World Heritage site for natural and cultural values.",
            "scene": "volcano_bay", "palette_key": "teal_fjord", "mood": "day"
        },
        {
            "id": "fj-yasawa-01", "city": "Yasawa Islands", "region": "Western Division", "country": "Fiji", "iso2": "FJ",
            "lat": -16.9167, "lon": 177.3833, "continent": "Oceania", "difficulty": 2, "year": 2026, "dateLabel": "01 Aug",
            "themes": ["lagoon", "palms", "caves"],
            "hint": "A chain of 20 volcanic islands with sheer green summits bordering crystal lagoons and hidden limestone caves.",
            "fact": "Famous for the Sawa-i-Lau limestone caves, sacred swimming chambers steeped in Fijian mythology.",
            "scene": "tropical_lagoon", "palette_key": "mediterranean", "mood": "day"
        },
        {
            "id": "pf-raiatea-01", "city": "Raiatea", "region": "Society Islands", "country": "French Polynesia", "iso2": "PF",
            "lat": -16.8250, "lon": -151.4417, "continent": "Oceania", "difficulty": 3, "year": 2026, "dateLabel": "02 Aug",
            "themes": ["temple", "sacred", "lagoon"],
            "hint": "Sacred basalt stone marae temple platforms by calm lagoon waters at the foot of Mount Temehani.",
            "fact": "Taputapuatea on Raiatea was the spiritual heart of ancient Polynesian voyagers across the Pacific.",
            "scene": "tropical_lagoon", "palette_key": "coral_sunset", "mood": "golden"
        },
        {
            "id": "pw-rock-islands-01", "city": "Rock Islands", "region": "Koror", "country": "Palau", "iso2": "PW",
            "lat": 7.1439, "lon": 134.3683, "continent": "Oceania", "difficulty": 2, "year": 2026, "dateLabel": "03 Aug",
            "themes": ["mushroom", "limestone", "lagoon"],
            "hint": "Mushroom-shaped emerald limestone islets undercut by tide lines in electric-blue lagoon waters.",
            "fact": "Home to Jellyfish Lake, an isolated marine lake where stingless golden jellyfish migrate daily.",
            "scene": "tropical_lagoon", "palette_key": "tropical_jade", "mood": "day"
        },
        {
            "id": "nc-isle-of-pines-01", "city": "Isle of Pines", "region": "Southern Province", "country": "New Caledonia", "iso2": "NC",
            "lat": -22.6167, "lon": 167.4833, "continent": "Oceania", "difficulty": 2, "year": 2026, "dateLabel": "04 Aug",
            "themes": ["pines", "coral", "lagoon"],
            "hint": "Tall slender native Cook pine trees fringing turquoise coral lagoons and white sand bays.",
            "fact": "Named 'Isle of Pines' by Captain James Cook in 1774 due to tall Araucaria columnaris trees.",
            "scene": "tropical_lagoon", "palette_key": "teal_fjord", "mood": "day"
        },
        {
            "id": "to-vava-u-01", "city": "Vava'u", "region": "Island Group", "country": "Tonga", "iso2": "TO",
            "lat": -18.6500, "lon": -173.9833, "continent": "Oceania", "difficulty": 3, "year": 2026, "dateLabel": "05 Aug",
            "themes": ["whales", "fjord", "coral"],
            "hint": "Fjord-like sheltered coral waterways where humpback whales nurse calves in warm tropical bays.",
            "fact": "One of the few places on earth where travelers can legally swim in the wild with humpback whales.",
            "scene": "sunset_bay", "palette_key": "cobalt_aegean", "mood": "day"
        },
        {
            "id": "ws-lalomanu-01", "city": "Lalomanu", "region": "Upolu", "country": "Samoa", "iso2": "WS",
            "lat": -14.0450, "lon": -171.4390, "continent": "Oceania", "difficulty": 2, "year": 2026, "dateLabel": "06 Aug",
            "themes": ["fale", "beach", "palms"],
            "hint": "Open thatched-roof beach fale huts lining pristine white coral sands under coconut palms.",
            "fact": "Lalomanu offers views of uninhabited Namua island and marine protected reef sanctuaries.",
            "scene": "tropical_lagoon", "palette_key": "coral_sunset", "mood": "sunset"
        },
        {
            "id": "sb-gizo-01", "city": "Gizo", "region": "Western Province", "country": "Solomon Islands", "iso2": "SB",
            "lat": -8.1030, "lon": 156.8419, "continent": "Oceania", "difficulty": 3, "year": 2026, "dateLabel": "07 Aug",
            "themes": ["reef", "dhow", "wrecks"],
            "hint": "Lush tropical islets surrounded by world-class coral reefs and shallow WWII shipwreck lagoons.",
            "fact": "Includes Kennedy Island, where JFK swam to safety after his PT-109 boat was sunk in 1943.",
            "scene": "tropical_lagoon", "palette_key": "tropical_jade", "mood": "day"
        },
        {
            "id": "fm-nan-madol-01", "city": "Nan Madol", "region": "Pohnpei", "country": "Micronesia", "iso2": "FM",
            "lat": 6.8447, "lon": 158.3353, "continent": "Oceania", "difficulty": 3, "year": 2026, "dateLabel": "08 Aug",
            "themes": ["basalt", "ruins", "canals"],
            "hint": "Ancient basalt stone city built on 92 artificial islets linked by tidal coral canals.",
            "fact": "Known as the 'Venice of the Pacific', constructed with massive hexagonal basalt logs up to 50 tons.",
            "scene": "historic_square", "palette_key": "emerald_mist", "mood": "mist"
        }
    ]
]


def main():
    print("Loading postcards.json...")
    with open(POSTCARDS_JSON, "r", encoding="utf-8") as f:
        data = json.load(f)

    existing_ids = {c["id"] for c in data["cards"]}
    print(f"Current catalog size: {len(existing_ids)} cards.")

    os.makedirs(CARDS_DIR, exist_ok=True)
    os.makedirs(THUMBS_DIR, exist_ok=True)

    added_count = 0
    batch_idx = 1

    for batch in NEW_BATCHES:
        print(f"\n--- Processing Batch {batch_idx} (10 cards) ---")
        for raw in batch:
            cid = raw["id"]
            if cid in existing_ids:
                print(f"Skipping existing card {cid}")
                continue

            card_entry = {
                "id": cid,
                "city": raw["city"],
                "region": raw["region"],
                "country": raw["country"],
                "iso2": raw["iso2"],
                "lat": raw["lat"],
                "lon": raw["lon"],
                "continent": raw["continent"],
                "difficulty": raw["difficulty"],
                "year": raw["year"],
                "dateLabel": raw["dateLabel"],
                "themes": raw["themes"],
                "hint": raw["hint"],
                "fact": raw["fact"],
                "mode": "cartoon",
                "assetPath": f"cards/{cid}.webp",
                "thumbPath": f"thumbs/{cid}.webp",
                "attribution": "Original vintage vector illustration · WishYouWere",
                "license": "Bundled Asset",
            }

            card_out = os.path.join(CARDS_DIR, f"{cid}.webp")
            thumb_out = os.path.join(THUMBS_DIR, f"{cid}.webp")

            print(f"Rendering {cid} ({raw['city']}, {raw['country']})...")
            poster_engine.render_poster(
                card_id=cid,
                scene=raw["scene"],
                palette_key=raw["palette_key"],
                mood=raw["mood"],
                card_out=card_out,
                thumb_out=thumb_out,
            )

            data["cards"].append(card_entry)
            existing_ids.add(cid)
            added_count += 1

        batch_idx += 1

    print(f"\nSuccessfully added {added_count} new cards. Total cards now: {len(data['cards'])}")

    # Save updated postcards.json
    with open(POSTCARDS_JSON, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
    print("Saved postcards.json")

    # Update daily_schedule.json to 60 issues (300 cards, 5 cards per issue)
    print("\nUpdating daily_schedule.json to 60 issues...")
    all_cards = data["cards"]
    cards_per_issue = 5
    num_issues = len(all_cards) // cards_per_issue  # 300 // 5 = 60 issues

    schedule_data = {
        "epochDate": "2026-12-25",
        "cardsPerIssue": cards_per_issue,
        "issues": []
    }

    import datetime
    epoch = datetime.date(2026, 12, 25)

    for i in range(num_issues):
        issue_date = epoch + datetime.timedelta(days=i)
        issue_cards = all_cards[i * cards_per_issue:(i + 1) * cards_per_issue]

        # Unique thematic title per issue
        titles = [
            "Postcards from Four Horizons", "Salt, Stone & Twilight", "The Golden Latitude",
            "Voices of Coastal Winds", "Shadows on Granite Peaks", "Islands in the Sky",
            "Whispers of Old Citadel Walls", "Where Sun Meets Coral Reefs", "Echoes of Ancient Spires",
            "Beyond the Silent Fjords"
        ]
        title = f"{titles[i % len(titles)]} - Vol. {i // len(titles) + 1}"

        schedule_data["issues"].append({
            "issueNumber": i + 1,
            "date": issue_date.isoformat(),
            "title": title,
            "cardIds": [c["id"] for c in issue_cards]
        })

    with open(SCHEDULE_JSON, "w", encoding="utf-8") as f:
        json.dump(schedule_data, f, indent=2, ensure_ascii=False)
    print(f"Saved daily_schedule.json with {len(schedule_data['issues'])} issues.")

if __name__ == "__main__":
    main()

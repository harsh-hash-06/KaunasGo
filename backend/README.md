# KaunasGo Centralised Backend (Oracle Always Free VM + OTP2 + Cache Proxy)

This directory contains the free-service-first Docker stack designed to run OpenTripPlanner 2 (OTP2), a FastAPI demand-gated GTFS-RT / Eismo Info cache proxy, and Caddy automatic HTTPS on an **Oracle Cloud Infrastructure Always Free Ampere A1** VM (2 OCPU / 12 GB RAM, `ubuntu-24.04-aarch64`).

## 1. Request Budget Design (<= 3,000 upstream requests / day)
- Upstream feeds (`visimarsrutai.lt` GTFS-RT, `eismoinfo.lt` road weather & restrictions JSON, `api.meteo.lt` fallback) are **never** polled by individual mobile clients when `BACKEND_BASE_URL` is configured.
- The FastAPI proxy maintains an `asyncio.Lock` single-flight cache with `ETag` / `Last-Modified` conditional GETs:
  - `vehicle_positions.json`: 60s TTL (~1,080 active daytime polls)
  - `trip_updates_stoptimeupdates.json`: 120s TTL (~540 polls)
  - `eismoinfo.lt` road weather & restrictions JSON: 300s TTL (~360 polls combined)
  - `api.meteo.lt` fallback JSON: 900s TTL (~72 polls)
  - Total active budget: **~2,052 – 2,500 upstream polls/day** regardless of how many Android clients connect.
- At 80% (`2,400`) and 95% (`2,850`) daily capacity, TTLs automatically double/quadruple; at 100% (`3,000`), cached data is served with `stale: true`.

## 2. Build the OTP2 Graph Locally (Workstation Step)
Building `graph.obj` for Lithuania (`lithuania-latest.osm.pbf` + `KaunoM.zip`) takes ~8 GB RAM temporarily. Build it once on your workstation, then upload `graph.obj` to `./otp2/data/`:

```bash
mkdir -p otp2/data
curl -L -o otp2/data/kaunas-gtfs.zip https://www.visimarsrutai.lt/gtfs/KaunoM.zip
curl -L -o otp2/data/lithuania-latest.osm.pbf https://download.geofabrik.de/europe/lithuania-latest.osm.pbf
cp otp2/router-config.json otp2/data/router-config.json

docker run --rm -e JAVA_TOOL_OPTIONS="-Xmx8g" \
  -v "$PWD/otp2/data:/var/opentripplanner" \
  opentripplanner/opentripplanner:2.7.0_2025-02-12T15-16 \
  --build --save /var/opentripplanner
```

## 3. Deploy on Oracle Always Free Ampere A1 VM
```bash
export DOMAIN_OR_IP=transit.yourdomain.lt
docker compose up -d --build
```

## 4. Connect the Android App
Set `BACKEND_BASE_URL=https://transit.yourdomain.lt/` in AI Studio **Secrets** (or `.env`) and rebuild. When `BACKEND_BASE_URL` is empty (default for AI Studio emulator preview), KaunasGo runs with an Auth-gated, 60s single-flight TTL-cached direct client and the embedded `KaunoM.zip` transit/walking planner.

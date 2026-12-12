# RedGrid — Real-Time Blood Donor Network & Management System

Pure Java desktop app (Swing + Core Java). One account can both post blood
requests and — if it is a Donor — receive emergency alerts. Data is stored in
human-readable `./data/*.txt` files and can sync through a tiny built-in HTTP
server, with Server-Sent Events pushing updates to every connected client.

## Run

JDK 17+ required.

```bash
./run.sh          # compile to out/ and start
# or:
javac -d out $(find src -name '*.java')
java -cp out redgrid.Main
```

Persistence target:

- default: remote RedGrid server (HTTP + SSE), with a local `./data` copy
- `-Dredgrid.server=local` or `REDGRID_SERVER=local` → local files only
- `-Dredgrid.server=http://host:port` → point at another server

Run the storage server (optional):

```bash
java -Dredgrid.port=5000 -Dredgrid.data.dir=data -cp out redgrid.server.RedGridServer
```

## First login

| ID     | Password |
|--------|----------|
| A-0001 | `admin`  |

Register Donor / Recipient accounts from the login window. New accounts have no
district until they set it in **Profile → Edit Profile**.

## Matching rules

A donor is alerted for a request only when all of these hold:

1. the donor has **Available as Donor** enabled,
2. ABO/Rh is medically compatible,
3. the 90-day rest period has elapsed,
4. donor and request are in the **same district**.

Distance/radius matching was intentionally removed for this project: location is
district-level for now. Upazila / union / ward granularity can be added later
without changing the model.

## Contact exchange

- On **Accept**, the donor immediately sees the patient's name, phone number and
  hospital address.
- The recipient's dashboard lists every accepted donor with name, phone and
  address (`DONORS COMING TO HELP — CONTACT`).
- The donor's dashboard lists the patients they accepted (`PATIENTS YOU
  ACCEPTED — CONTACT`).
- Both dashboards refresh live (2s polling + SSE), so an acceptance appears
  without pressing anything.

## Overview metrics

- **Donor:** `DONOR PROFILE`, `ACTIVE ALERTS IN YOUR DISTRICT`, `MY BLOOD REQUESTS`.
- **Recipient:** `RECIPIENT PROFILE`, `DONORS COMING TO HELP` (distinct accepted
  donors), `MY BLOOD REQUESTS` (total, with an "N open" subtitle).

## Architecture

```
redgrid/
  model/        User (abstract) ← Donor / Recipient / Admin,
                BloodGroup (ABO/Rh compatibility), BloodRequest, DonationRecord,
                EligibilityValidator (90-day rule), location/*
  service/      Store (registry + auth + persistence), MatchingEngine
                (ABO/Rh + district + 90-day), AlertDispatcher (daemon),
                LocationDataManager (data/geo)
  persistence/  FilePersistenceManager (text files + HTTP/SSE sync with .dirty
                recovery)
  server/       RedGridServer (/health, /data, /events)
  ui/           Theme, TabStrip, ThemeKits, LoginFrame, Dashboard,
                AddressSelectorPanel, AdminConsole
```

## Demo flow (two instances)

1. Instance 1 → register **Donor** (same district as the hospital, group O-),
   then Profile → set district and enable **Available as Donor**.
2. Instance 2 → register **Recipient** (same district, group A+).
3. Recipient → **Blood Request** → fill group, bags, district/upazila/hospital →
   **Broadcast Request**. Compatible, eligible donors in that district are alerted.
4. Donor → the alert appears in **Overview** → **Accept**. The donor gets the
   patient's contact; the recipient sees the donor's contact live. The donation is
   logged and the donor enters the 90-day rest period.
5. Admin console → audit users, monitor requests, view the donation log.

## Data and sync notes

- Files live in `./data/*.txt` (users, requests, records); `./data/geo/*.json`
  provides the district / upazila / union / postcode lists.
- If a remote write fails, a `*.dirty` marker keeps the local copy authoritative
  and pushes it on the next start.
- Passwords are stored in plain text — acceptable for this lab project, not for
  production.
- There are no OS notifications: alerts are in-app, so the donor window must be
  open to see a request.

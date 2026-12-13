# RedGrid — Complete Project Source

Single-file snapshot of the RedGrid project: the folder/file structure, the format of the geo datasets with examples, and the exact contents of every project file.

> The four large `data/geo/*.json` datasets are **not** dumped in full (thousands of rows). Their structure, fields and sample records are documented in the **Geo Data Format** section instead.

## 1. Folder / File Structure

```text
RedGrid/
├── .gitignore
├── README.md
├── RedGrid.iml
├── run.bat
├── run.sh
├── .commandcode/
│   └── taste/
│       └── taste.md
├── .idea/
│   ├── .gitignore
│   ├── misc.xml
│   ├── modules.xml
│   ├── vcs.xml
│   └── workspace.xml
├── data/
│   ├── geo/
│   │   ├── districts.json
│   │   ├── postcodes.json
│   │   ├── unions.json
│   │   └── upazilas.json
│   ├── records.txt
│   ├── records.txt.dirty
│   ├── requests.txt
│   ├── requests.txt.dirty
│   ├── users.txt
│   └── users.txt.dirty
├── skills/
│   └── system/
│       └── run-workflow/
│           └── SKILL.md
└── src/
    └── redgrid/
        ├── Main.java
        ├── model/
        │   ├── Admin.java
        │   ├── BloodGroup.java
        │   ├── BloodRequest.java
        │   ├── DonationRecord.java
        │   ├── Donor.java
        │   ├── EligibilityValidator.java
        │   ├── GeoPoint.java
        │   ├── LocationCatalog.java
        │   ├── Recipient.java
        │   ├── User.java
        │   └── location/
        │       ├── Address.java
        │       ├── District.java
        │       ├── Postcode.java
        │       ├── Union.java
        │       └── Upazila.java
        ├── persistence/
        │   └── FilePersistenceManager.java
        ├── server/
        │   └── RedGridServer.java
        ├── service/
        │   ├── AlertDispatcher.java
        │   ├── LocationDataManager.java
        │   ├── MatchingEngine.java
        │   └── Store.java
        └── ui/
            ├── AddressSelectorPanel.java
            ├── AdminConsole.java
            ├── Dashboard.java
            ├── LoginFrame.java
            ├── TabStrip.java
            ├── Theme.java
            └── ThemeKits.java
```

## 2. Geo Data Format

The app's location picker is driven by four JSON files under `data/geo/`. They share the same shape: a JSON array whose first element is a header object, followed by **one record object per line**. `LocationDataManager` reads the files line by line, ignores the header, and only processes lines beginning with `{"id":`. The full datasets are intentionally omitted here; examples below show the exact record format.

| File | Records | Purpose |
|------|---------|---------|
| `districts.json` | 64 | 64 districts + coordinates |
| `upazilas.json` | 495 | upazilas/thanas, linked by `district_id` |
| `unions.json` | 4540 | unions/wards, linked by `upazilla_id` |
| `postcodes.json` | 1349 | post offices/postcodes, linked by `district_id` / `upazila_id` |

### Hierarchy

```text
District (districts.json)
  └── Upazila / Thana (upazilas.json, district_id → District.id)
        └── Union / Ward (unions.json, upazilla_id → Upazila.id)
Postcode (postcodes.json, district_id / upazila_id → District / Upazila)

```

The district list is sorted by name; upazilas by name within a district; unions by name within an upazila. Coordinates (`lat`, `lon`) exist on every record, but the current model only uses the district centre — matching is district-level for now.

### `data/geo/districts.json`

Fields: `id`, `division_id`, `name`, `bn_name`, `lat`, `lon`, `url`, `bbs_code`.

Example record:

````json
{"id":"1","division_id":"1","name":"Cumilla","bn_name":"কুমিল্লা","lat":"23.4682747","lon":"91.1788135","url":"www.comilla.gov.bd","bbs_code":"BD2019"},
````

_Full dataset omitted — 64 records._

### `data/geo/upazilas.json`

Fields: `id`, `district_id`, `name`, `bn_name`, `url`, `bbs_code`, `lat`, `lon`. `district_id` points at a district `id`.

Example record:

````json
{"id":"1","district_id":"1","name":"Debidwar","bn_name":"দেবিদ্বার","url":"debidwar.comilla.gov.bd","bbs_code":"BD20190040","lat":"23.579748","lon":"90.998086"},
````

_Full dataset omitted — 495 records._

### `data/geo/unions.json`

Fields: `id`, `upazilla_id`, `name`, `bn_name`, `url`, `bbs_code`, `lat`, `lon`. `upazilla_id` points at an upazila `id` (note the double-z spelling).

Example record:

````json
{"id":"1","upazilla_id":"1","name":"Subil","bn_name":"সুবিল","url":"subilup.comilla.gov.bd","bbs_code":"BD20194095","lat":"23.619451","lon":"91.01103"},
````

_Full dataset omitted — 4540 records._

### `data/geo/postcodes.json`

Fields: `id`, `division_id`, `district_id`, `upazila_id` (nullable), `city_corporation_id`, `thana`, `post_office`, `postcode`, `lat`, `lon`, `link_method`. Metro records can have `upazila_id: null`.

Example record:

````json
{"id":"1","division_id":"6","district_id":"47","upazila_id":null,"city_corporation_id":"4","thana":"Palton","post_office":"Dhaka GPO","postcode":"1000","lat":"23.729","lon":"90.4112","link_method":"metro_thana"},
````

_Full dataset omitted — 1349 records._

## 3. Full Source Code

Every file below is reproduced verbatim. Files are grouped by folder.

## Folder: `Project root`

### `.gitignore`

_Lines: 15 · Bytes: 158_

````text
# Build & bytecode
out/
*.class

# IDE files
.idea/
*.iml
.DS_Store

# Tiles cache
data/tiles/

# Transient sync markers / temp files
data/*.dirty
data/*.tmp
````

### `README.md`

_Lines: 108 · Bytes: 4183_

````markdown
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
````

### `RedGrid.iml`

_Lines: 11 · Bytes: 423_

````xml
<?xml version="1.0" encoding="UTF-8"?>
<module type="JAVA_MODULE" version="4">
  <component name="NewModuleRootManager" inherit-compiler-output="true">
    <exclude-output />
    <content url="file://$MODULE_DIR$">
      <sourceFolder url="file://$MODULE_DIR$/src" isTestSource="false" />
    </content>
    <orderEntry type="inheritedJdk" />
    <orderEntry type="sourceFolder" forTests="false" />
  </component>
</module>
````

### `run.bat`

_Lines: 26 · Bytes: 486_

````bat
@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>&1
if errorlevel 1 (
    echo JDK not found. Install JDK 17+ and add its bin folder to PATH.
    pause
    exit /b 1
)

if not exist out mkdir out

(for /r "src" %%f in (*.java) do @echo "%%f") > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
    echo.
    echo Build failed.
    pause
    exit /b 1
)
del sources.txt >nul 2>&1

java -Dfile.encoding=UTF-8 -cp out redgrid.Main
if errorlevel 1 pause
endlocal
````

### `run.sh`

_Lines: 7 · Bytes: 215_

````bash
#!/bin/zsh
# Build & run RedGrid from the project root.
cd "$(dirname "$0")"
rm -rf out
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name '*.java') || exit 1
java -Dfile.encoding=UTF-8 -cp out redgrid.Main
````

## Folder: `.commandcode/taste/`

### `.commandcode/taste/taste.md`

_Lines: 13 · Bytes: 3362_

````markdown
- Prefers responses in Bangla written in Bangla (Bengali) script, not romanized/transliterated Bangla. Confidence: 0.9
- For unfamiliar code concepts or syntax, prefers clear, beginner-friendly explanations that unpack what each part means rather than relying on technical terminology alone. Confidence: 0.75
- When learning an unfamiliar codebase, prefers a serial, dependency-aware reading order that says which file to read next. Confidence: 0.8
- Wants multi-part work delivered incrementally: one fix per commit, each committed and pushed to GitHub immediately without asking first, rather than one batch commit at the end or awaiting confirmation. Confidence: 0.85
- Expects desktop UI layouts to stay usable at any window size: content must reflow/shrink instead of getting clipped when the window is made smaller (min sizes + scrollable panels), and labels/buttons must not truncate. Confidence: 0.7
- Prefers compact UI chrome, but achieved by restructuring rather than shrinking: when a layout wastes vertical space, merge the stacked rows (e.g. header + tab bar) into one horizontal, website-style navbar — "evabe na" when the assistant merely shrank fonts/buttons instead of merging rows. Confidence: 0.75
- Dislikes redundant on-screen text in chrome: branding/titles already shown in the UI shouldn't be repeated elsewhere (window title bars, or a page/role title sitting beside the app brand in the navbar) — he points at the text in a screenshot and asks for it to be removed. Confidence: 0.7
- Wants a visually clean, cohesive UI: default/platform-native widget styling that clashes with the app's own theme reads as "hijibiji" (messy) to him, so controls should be custom-styled to match the app's flat look rather than left with OS defaults. Confidence: 0.65
- Prefers genuinely flat, borderless form controls: visible outlines/hairline frames around inputs and dropdowns are unwanted — the control should read as plain text plus an affordance (e.g. chevron) blended into the card surface. Confidence: 0.6
- Judges a project by whether real users can actually use it over the network, not whether it runs on his own machine: "locally চললে কোনো লাভ নাই", so he wants it live on his VPS (small user base, ~10–12 people is fine) and is willing to have the VPS/Linux set up to get there. Confidence: 0.75
- Expects UI labels and numbers to reflect the actual user state and real stored data, not hardcoded/generic placeholders: he will point at a screenshot where everyone is labeled "DONOR PROFILE" ("sobai donor na") or a stat is a fixed 0, and wants those computed live per role and re-verified against real records. Confidence: 0.65
- For project documentation/snapshots, wants one single self-contained Markdown file: folder/file tree first, then the verbatim (copy-pasted) code of every file grouped by folder — "file thakbe ekta single file o miss hbe na" — while huge datasets (e.g. bulk geo JSON) should be explained by format + example records instead of dumped in full. Confidence: 0.6
- Matches engineering rigor to project scale: for a basic university lab project, don't push production-grade security hardening (password hashing, deserialization safety) — fix the actual business logic bugs instead, and fix all of them rather than stopping to ask which one to start with. Confidence: 0.85
````

## Folder: `.idea/`

### `.idea/.gitignore`

_Lines: 10 · Bytes: 228_

````text
# Default ignored files
/shelf/
/workspace.xml
# Editor-based HTTP Client requests
/httpRequests/
# Ignored default folder with query files
/queries/
# Datasource local storage ignored files
/dataSources/
/dataSources.local.xml
````

### `.idea/misc.xml`

_Lines: 6 · Bytes: 233_

````xml
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="ProjectRootManager" version="2" project-jdk-name="27" project-jdk-type="JavaSDK">
    <output url="file://$PROJECT_DIR$/out" />
  </component>
</project>
````

### `.idea/modules.xml`

_Lines: 8 · Bytes: 254_

````xml
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="ProjectModuleManager">
    <modules>
      <module fileurl="file://$PROJECT_DIR$/RedGrid.iml" filepath="$PROJECT_DIR$/RedGrid.iml" />
    </modules>
  </component>
</project>
````

### `.idea/vcs.xml`

_Lines: 6 · Bytes: 180_

````xml
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="VcsDirectoryMappings">
    <mapping directory="$PROJECT_DIR$" vcs="Git" />
  </component>
</project>
````

### `.idea/workspace.xml`

_Lines: 134 · Bytes: 6604_

````xml
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="AutoImportSettings">
    <option name="autoReloadType" value="SELECTIVE" />
  </component>
  <component name="ChangeListManager">
    <list default="true" id="509511d4-944c-4bf2-bf04-53be55a4232d" name="Changes" comment="">
      <change beforePath="$PROJECT_DIR$/data/records.dat" beforeDir="false" afterPath="$PROJECT_DIR$/data/records.dat" afterDir="false" />
      <change beforePath="$PROJECT_DIR$/data/requests.dat" beforeDir="false" afterPath="$PROJECT_DIR$/data/requests.dat" afterDir="false" />
      <change beforePath="$PROJECT_DIR$/data/users.dat" beforeDir="false" afterPath="$PROJECT_DIR$/data/users.dat" afterDir="false" />
    </list>
    <option name="SHOW_DIALOG" value="false" />
    <option name="HIGHLIGHT_CONFLICTS" value="true" />
    <option name="HIGHLIGHT_NON_ACTIVE_CHANGELIST" value="false" />
    <option name="LAST_RESOLUTION" value="IGNORE" />
  </component>
  <component name="Git.Settings">
    <option name="RECENT_GIT_ROOT_PATH" value="$PROJECT_DIR$" />
  </component>
  <component name="McpProjectServerCommands">
    <commands />
    <urls />
  </component>
  <component name="NextEditCompletionFeaturesState">
    <decayedCancelled>
      <entry key="MS100" value="1.0007248650293499" />
      <entry key="MS500" value="1.247599456225274" />
      <entry key="S2" value="2.4490655332965274" />
      <entry key="S5" value="3.5900767935383353" />
      <entry key="S10" value="4.204796404141115" />
      <entry key="S30" value="4.717283636192384" />
      <entry key="S60" value="5.649630350210115" />
      <entry key="M2" value="14.759765794692697" />
      <entry key="M5" value="52.93268237591561" />
      <entry key="M10" value="89.6499983195586" />
      <entry key="M15" value="108.08164044617148" />
      <entry key="M30" value="131.08985837074692" />
      <entry key="H1" value="144.70881465298123" />
      <entry key="H2" value="152.13148006978216" />
      <entry key="H4" value="156.00815879272605" />
      <entry key="D1" value="159.32653323113627" />
      <entry key="W1" value="159.90358846983824" />
    </decayedCancelled>
    <decayedSelected>
      <entry key="MS100" value="0.0" />
      <entry key="MS500" value="0.0" />
      <entry key="S2" value="1.0298408255238141E-137" />
      <entry key="S5" value="1.7771283498478762E-55" />
      <entry key="S10" value="5.328182395853969E-28" />
      <entry key="S30" value="1.2469305262568895E-9" />
      <entry key="S60" value="4.972979787882293E-5" />
      <entry key="M2" value="0.009962426444677304" />
      <entry key="M5" value="0.23980258794465992" />
      <entry key="M10" value="0.692506028727541" />
      <entry key="M15" value="0.9861771932543981" />
      <entry key="M30" value="1.4043987479996045" />
      <entry key="H1" value="1.675944776590609" />
      <entry key="H2" value="1.8308160977004424" />
      <entry key="H4" value="1.9135390399737107" />
      <entry key="D1" value="1.9853231792842052" />
      <entry key="W1" value="1.9978966865580812" />
    </decayedSelected>
    <decayedShown>
      <entry key="MS100" value="0.9800735825302391" />
      <entry key="MS500" value="1.2384506715535815" />
      <entry key="S2" value="2.441744629440319" />
      <entry key="S5" value="3.5853545282203383" />
      <entry key="S10" value="4.20195381053681" />
      <entry key="S30" value="4.716203189135007" />
      <entry key="S60" value="5.6490769052581795" />
      <entry key="M2" value="14.768828973710809" />
      <entry key="M5" value="53.16852359044454" />
      <entry key="M10" value="90.33720377451249" />
      <entry key="M15" value="109.06287029919335" />
      <entry key="M30" value="132.49078367927206" />
      <entry key="H1" value="146.3826995472794" />
      <entry key="H2" value="153.9611742568687" />
      <entry key="H4" value="157.92111233893425" />
      <entry key="D1" value="161.3117552812523" />
      <entry key="W1" value="161.9014706206479" />
    </decayedShown>
  </component>
  <component name="ProjectColorInfo">{
  &quot;associatedIndex&quot;: 1,
  &quot;fromUser&quot;: false
}</component>
  <component name="ProjectId" id="3M4Lfi7gM7KuIAUl7uhnMh2CRn2" />
  <component name="ProjectViewState">
    <option name="hideEmptyMiddlePackages" value="true" />
    <option name="showLibraryContents" value="true" />
  </component>
  <component name="PropertiesComponent">{
  &quot;keyToString&quot;: {
    &quot;ModuleVcsDetector.initialDetectionPerformed&quot;: &quot;true&quot;,
    &quot;RunOnceActivity.MCP Project settings loaded&quot;: &quot;true&quot;,
    &quot;RunOnceActivity.ShowReadmeOnStart&quot;: &quot;true&quot;,
    &quot;RunOnceActivity.git.unshallow&quot;: &quot;true&quot;,
    &quot;RunOnceActivity.typescript.service.memoryLimit.init&quot;: &quot;true&quot;,
    &quot;codeWithMe.voiceChat.enabledByDefault&quot;: &quot;false&quot;,
    &quot;com.intellij.ml.llm.matterhorn.ej.ui.settings.DefaultModelSelectionForGA.v1&quot;: &quot;true&quot;,
    &quot;git-widget-placeholder&quot;: &quot;main&quot;,
    &quot;junie.onboarding.icon.badge.shown&quot;: &quot;true&quot;,
    &quot;kotlin-language-version-configured&quot;: &quot;true&quot;,
    &quot;last_opened_file_path&quot;: &quot;/Users/sayem/Documents/Study/S5/OOP-Lab-Project/RedGrid&quot;,
    &quot;node.js.detected.package.eslint&quot;: &quot;true&quot;,
    &quot;node.js.detected.package.tslint&quot;: &quot;true&quot;,
    &quot;node.js.selected.package.eslint&quot;: &quot;(autodetect)&quot;,
    &quot;node.js.selected.package.tslint&quot;: &quot;(autodetect)&quot;,
    &quot;nodejs_package_manager_path&quot;: &quot;npm&quot;,
    &quot;to.speed.mode.migration.done&quot;: &quot;true&quot;
  }
}</component>
  <component name="SharedIndexes">
    <attachedChunks>
      <set>
        <option value="bundled-jdk-30f59d01ecdd-a203e0a19954-intellij.indexing.shared.core-IU-262.10968.63" />
        <option value="bundled-js-predefined-d6986cc7102b-4abd2a77f808-JavaScript-IU-262.10968.63" />
      </set>
    </attachedChunks>
  </component>
  <component name="TaskManager">
    <task active="true" id="Default" summary="Default task">
      <changelist id="509511d4-944c-4bf2-bf04-53be55a4232d" name="Changes" comment="" />
      <created>1794604997890</created>
      <option name="number" value="Default" />
      <option name="presentableId" value="Default" />
      <updated>1794604997890</updated>
    </task>
    <servers />
  </component>
  <component name="TypeScriptGeneratedFilesManager">
    <option name="version" value="3" />
  </component>
</project>
````

## Folder: `data/geo/`

### `data/geo/districts.json`

_Geo dataset with 64 records — format and a sample record are documented in **Geo Data Format** above; full contents omitted._

### `data/geo/postcodes.json`

_Geo dataset with 1349 records — format and a sample record are documented in **Geo Data Format** above; full contents omitted._

### `data/geo/unions.json`

_Geo dataset with 4540 records — format and a sample record are documented in **Geo Data Format** above; full contents omitted._

### `data/geo/upazilas.json`

_Geo dataset with 495 records — format and a sample record are documented in **Geo Data Format** above; full contents omitted._

## Folder: `data/`

### `data/records.txt`

_Lines: 27 · Bytes: 471_

````text
id=DN-0001
donorId=U-0002
donorName=01560023324
recipientName=01610288868
bloodGroup=O_POS
hospital=Bandar general hospital
district=Narayanganj
date=2026-12-12
---
id=DN-0002
donorId=U-0002
donorName=01560023324
recipientName=01610288868
bloodGroup=O_POS
hospital=khulna hospital
district=Khulna
date=2026-12-12
---
id=DN-0003
donorId=U-0006
donorName=01811111111
recipientName=01611111111
bloodGroup=O_NEG
hospital=saradr hospital
district=Bagerhat
date=2026-12-13
---
````

### `data/records.txt.dirty`

_Lines: 1 · Bytes: 0_

````text

````

### `data/requests.txt`

_Lines: 63 · Bytes: 1016_

````text
id=RQ-0001
recipientId=U-0001
recipientName=01610288868
bloodGroup=O_POS
bags=1
hospital=Bandar general hospital
district=Narayanganj
urgent=true
status=FULFILLED
lat=23.63366
lng=90.496482
responses=U-0002:ACCEPTED
---
id=RQ-0002
recipientId=U-0001
recipientName=01610288868
bloodGroup=O_POS
bags=1
hospital=khulna hospital
district=Khulna
urgent=true
status=FULFILLED
lat=22.815774
lng=89.568679
responses=U-0002:ACCEPTED
---
id=RQ-0003
recipientId=U-0005
recipientName=Muftasim Fuad
bloodGroup=O_NEG
bags=1
hospital=Ashuganj hospital
district=Brahmanbaria
urgent=true
status=OPEN
lat=23.9570904
lng=91.1119286
---
id=RQ-0004
recipientId=U-0005
recipientName=Muftasim Fuad
bloodGroup=O_NEG
bags=1
hospital=Ashuganj hospital
district=Brahmanbaria
urgent=true
status=OPEN
lat=23.9570904
lng=91.1119286
---
id=RQ-0005
recipientId=U-0007
recipientName=01611111111
bloodGroup=O_NEG
bags=1
hospital=saradr hospital
district=Bagerhat
urgent=true
status=FULFILLED
lat=22.651568
lng=89.785938
responses=U-0006:ACCEPTED
---
````

### `data/requests.txt.dirty`

_Lines: 1 · Bytes: 0_

````text

````

### `data/users.txt`

_Lines: 34 · Bytes: 506_

````text
role=ADMIN
id=A-0001
name=System Admin
phone=01700000000
password=admin
district=Dhaka
lat=23.7259
lng=90.3973
---
role=DONOR
id=U-0006
name=01811111111
phone=01811111111
password=01811111111
district=Bagerhat
bloodGroup=O_NEG
lastDonation=2026-12-13
availableAsDonor=true
lat=22.651568
lng=89.785938
addrDistrict=Bagerhat
addrUpazila=Bagerhat Sadar
addrUnion=
addrPostcode=
addrDetail=
---
role=RECIPIENT
id=U-0007
name=01611111111
phone=01611111111
password=01611111111
district=—
bloodGroup=O_NEG
---
````

### `data/users.txt.dirty`

_Lines: 1 · Bytes: 0_

````text

````

## Folder: `skills/system/run-workflow/`

### `skills/system/run-workflow/SKILL.md`

_Lines: 192 · Bytes: 10331_

````markdown
---
name: run-workflow
description: 'How to write and run a dynamic workflow script with the `run_workflow` tool: a Python script that orchestrates many agents with `agent`, `parallel`, `pipeline`, and `phase`. Use when a task splits into many independent or staged pieces of agent work (fan out over files, modules, bugs, or review angles, then aggregate), or when the user asks for a workflow. Don''t use for a single delegated task (use a subagent) or for legacy workflow files (see migrate-workflows).'
metadata:
    namespace: system
---
# Dynamic workflows with `run_workflow`

A workflow is a short Python script that the `run_workflow` tool executes. The
script decides which agents to start, in what order, and what to do with their
results. Use it instead of many manual subagent calls when the orchestration
itself is code: loops over a list, fan-out then aggregate, or staged pipelines.

## Steps

1.  Pass the script inline as `Script`, or write it to a file (for example in
    the conversation scratch directory) and pass its absolute path as
    `ScriptPath`. Set exactly one of them; a file is easier to fix and rerun.
2.  Call `run_workflow(Script="...", Description="...")` or
    `run_workflow(ScriptPath="/abs/path/workflow.py", Description="...")`.
    `Description` is a one-line goal shown in the UI.
    The workflow runs in the background, and you are notified when it ends.
    For a quick script, such as a `call_tool` fan-out, set
    `WaitMsBeforeAsync` (up to 10000) to get the result in the same turn if it
    finishes in time.
    To pass inputs, set `Args` to a JSON object; the script reads it as the
    `args` dict. When `ScriptPath` is a saved workflow's entry script, `Args`
    is validated against the args schema in its `workflow.json`.
3.  Read the tool result: it contains the `log()` output (`Logs:`) and what the
    script printed (`Output:`). Each agent is also linked from the workflow
    step, so the user can open its conversation.
4.  If the tool returns an error, fix the script at the reported line and run
    it again.

## Script rules

The script runs in its own `python3` process, which needs Python 3.8 or later
on `PATH`:

-   `await` works at the top level, and you can define `async def` helpers.
-   Installed library workflows are importable by name (`import <library>` or
    `from <library> import <name>`); library modules see the same primitives as
    the script.
-   What the script prints (`print()`, `stderr`, child-process output, and the
    `repr` of a trailing expression) is returned in the tool result's `Output:`
    section (and appended to the error when the workflow fails).
-   An uncaught exception stops the workflow and reports the script line.
-   `CONVERSATION_ID` and `STEP_INDEX` identify the `run_workflow` step.
    `WORKSPACES` is a tuple of the workspace directories, primary first (empty
    if there are none).
-   The working directory is `Cwd` if given, else `WORKSPACES[0]`, so relative
    paths resolve against it. Local modules are not importable.

## Primitives

| Primitive | Behavior |
| --- | --- |
| `log(*args)` | Adds a line to the workflow output and the UI. |
| `phase(name)` | Starts a named phase; later logs and agents group under it. |
| `agent(prompt=None, schema=None, role=None, type_name="self", workspace="inherit", model=None)` | Defines an agent; nothing runs yet. `await agent(prompt, schema)` runs it once and returns its result. `a = agent(...)` then `await a(prompt, schema)` runs one turn in a conversation kept across calls. |
| `parallel(items, fn)` | Promise that calls `fn(item)` for each item and awaits all results concurrently; results are in item order. If one fails, the rest are cancelled. |
| `pipeline(items, fn)` | Promise that calls and awaits `fn(item)` one item at a time; results are in item order. |
| `trajectory(last=None, types=None, tools=None, min_index=None, max_index=None)` | `await trajectory()` returns steps before this `run_workflow` call started, oldest first. `min_index` and `max_index` bound `step.index` (inclusive); `types` and `tools` filter by step type or tool name; `last` keeps the last N matching steps. |

Arguments:

-   `type_name`: the agent type to run. `"self"` uses the current agent's
    configuration; any available custom agent name also works.
-   `workspace`: `"inherit"` (the current workspace), `"branch"` (a new isolated
    clone, for agents that edit code in parallel), or `"share"` (a new workspace
    that shares the underlying repository). Other values are errors.
-   `schema` (required): a JSON schema (dict or string) for the agent's result.
    The agent returns the result by calling its `finish` tool, which checks it
    against the schema, and `await agent(...)` returns the parsed value. An
    agent that ends without calling `finish` fails the workflow. Use
    `{"type": "string"}` for a free-form answer.
-   `role`: an optional short title for the agent's card, such as
    `"Security reviewer"`.
-   `model`: the agent's model tier: `"inherit"` (default, your model),
    `"flash_lite"`, `"flash"`, or `"pro"`. Use a lighter tier for simple,
    high-fan-out work.
-   `fn`: usually a `lambda` that returns `agent(...)`, or an `async def`
    helper that awaits several agents. It must return something awaitable:
    an `agent()` or a call on one, a nested `parallel()` / `pipeline()`, or
    an `async def` call. Build per-item prompts and roles with f-strings.

Awaiting the same agent twice runs it once and returns the same result. An
`agent()` that is never awaited or called never runs, so always `await` it, or
pass it to `parallel` / `pipeline` and await that.

The workflow step shows one card per agent, in the order agents start, titled
with its `role`, or else the first line of its prompt, so set a role or start
each prompt with a short line that names the job.

## Agents that keep their context

When one agent should do several related turns, such as a reviewer that checks
the fixes for the bugs it found, call it instead of awaiting it. Each
`a(prompt, schema)` is lazy like an awaited `agent()` and returns that turn's
`finish` result; the agent's own `prompt`, if any, is its standing instructions
and leads the first turn. `schema` on a call defaults to the agent's. Turns on
one agent run one at a time, in the order they were started. A failed turn
raises, but the agent stays usable. An agent is either awaited or called, not
both. `del a` ends the agent, unless something else, such as a lambda, still
references it; every agent ends when the workflow ends.

```python
reviewer = agent("You review Go code for correctness.", role="Reviewer")
bugs = await reviewer("List the bugs in foo.go.", {"type": "array", "items": {"type": "string"}})
fixes = await parallel(bugs, lambda b: agent(f"Fix: {b}", {"type": "string"}))
ok = await reviewer(f"Fixes made: {fixes}. Are all your bugs fixed?", {"type": "boolean"})
del reviewer
```

## Calling tools from the script

Where the `run_workflow` tool description lists tools for `call_tool`, the
script can call them directly:

-   `call_tool(name, **args)` returns a promise like `agent()` does. Awaiting it
    runs the tool with the arguments you would pass to it directly and returns
    the tool's output as a `str`.
-   It raises `ToolError` (with `.tool` and `.message`) if the tool fails or
    the call is denied. `.denied` is `True` when a pre-tool hook or the
    permission check rejected the call before the tool ran, so a script can
    skip denied calls and still fail on real errors.
-   The user cannot be asked anything from a workflow: a call that needs user
    approval that has not already been granted is denied.
-   Tool outputs are not shown to you unless the script logs or prints them.

## Reading earlier conversation steps

Pass inputs you already have in `Args` (or inline in the script). Use
`await trajectory(...)` when the script needs to inspect steps from earlier in
this conversation—such as mining a failed `run_command` output without
rerunning it—and pass only the relevant slice into child `agent()` prompts.

Each returned `Step` is a `dict` that also supports attribute access (missing
fields return `None` as attributes):

-   `index` (`int`): 0-based step index.
-   `type` (`str`): step type, e.g. `"USER_INPUT"`, `"PLANNER_RESPONSE"`,
    `"SYSTEM_MESSAGE"`, or `"GENERIC"` (tool calls).
-   `status` (`str`): e.g. `"DONE"`, `"ERROR"`, or `"CLEARED"`.
-   Message steps set `text` (`str`); tool steps set `tool` (`str`), `args`
    (parsed `dict`), and `output` (`str`, truncated at 200k characters).

```python
steps = await trajectory(tools=["run_command"], last=20)
errors = [s.output for s in steps if s.status == "ERROR" and s.output]
log(f"Found {len(errors)} failed command(s)")
```

`trajectory()` only returns steps before the `run_workflow` call started (steps
added while the workflow runs in the background are not included). Older tool
steps evicted from memory have `status == "CLEARED"` and `output == None`; read
the conversation's `transcript.jsonl` / `transcript_full.jsonl` when you need
cleared tool outputs or steps added after the workflow started.

## Behavior to know

-   Workflow agents are main agents, not subagents. They are hidden from the
    conversation list and reachable from the workflow step. An awaited agent
    is single-use; a called agent lasts until deleted or the workflow ends.
-   `await agent(...)` returns when the agent's run ends, with the result it
    passed to `finish`.
-   If one agent in `parallel` fails, the whole call fails and the other agents
    in it are cancelled. Stopping the parent conversation stops all running
    workflow agents.
-   Agents do not see the script or each other. Put all the context an agent
    needs in its prompt, and ask for a short, well-defined output.

## Example

Fan out over a list that an agent produces:

```python
phase("Discover")
files = await agent(
    "List the Go files under pkg/foo that call Bar(). Paths only.",
    schema={"type": "array", "items": {"type": "string"}},
)

phase("Review")
reviews = await parallel(files, lambda f: agent(
    f"Review {f} for misuse of Bar(). Reply in 3 bullets or 'OK'.",
    schema={"type": "string"},
    role=f"Review {f}",
))
for r in reviews:
    log(r)
```
````

## Folder: `src/redgrid/`

### `src/redgrid/Main.java`

_Lines: 34 · Bytes: 1207_

````java
package redgrid;

import redgrid.service.AlertDispatcher;
import redgrid.service.Store;
import redgrid.ui.LoginFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * RedGrid — Real-Time Blood Donor Network and Management System.
 * Pure Java desktop application: Swing front end, OOP domain model,
 * serialized binary persistence in ./data.
 */
public final class Main {

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        // boxy flat buttons everywhere — no macOS Aqua rounding, even in dialogs
        UIManager.put("ButtonUI", "javax.swing.plaf.basic.BasicButtonUI");
        UIManager.put("OptionPane.messageFont", redgrid.ui.Theme.SANS);
        UIManager.put("OptionPane.buttonFont", redgrid.ui.Theme.SANS);

        // Load the registry before the login window so its sync status is accurate.
        Store.getUsers();

        SwingUtilities.invokeLater(() -> {
            UIManager.put("OptionPane.background", redgrid.ui.Theme.SURFACE);
            UIManager.put("Panel.background", redgrid.ui.Theme.SURFACE);
            new LoginFrame();
            AlertDispatcher.start();
        });
    }
}
````

## Folder: `src/redgrid/model/`

### `src/redgrid/model/Admin.java`

_Lines: 13 · Bytes: 407_

````java
package redgrid.model;

import java.io.Serializable;

/** System administrator: audits users, donations and emergency matching. */
public class Admin extends User implements Serializable {

    private static final long serialVersionUID = 1L;

    public Admin(String id, String name, String phone, String password, String district) {
        super(id, name, phone, password, district, Role.ADMIN);
    }
}
````

### `src/redgrid/model/BloodGroup.java`

_Lines: 48 · Bytes: 1949_

````java
package redgrid.model;

import java.io.Serializable;

/**
 * The eight human ABO/Rh blood groups with full medical receive-compatibility.
 * A donor group can give to a recipient group if and only if
 * {@code recipient.canReceiveFrom(donor)} is true.
 */
public enum BloodGroup implements Serializable {
    O_NEG("O-"), O_POS("O+"),
    A_NEG("A-"), A_POS("A+"),
    B_NEG("B-"), B_POS("B+"),
    AB_NEG("AB-"), AB_POS("AB+");

    private final String label;

    BloodGroup(String label) { this.label = label; }

    public String label() { return label; }

    public static BloodGroup fromLabel(String label) {
        for (BloodGroup g : values()) if (g.label.equals(label)) return g;
        throw new IllegalArgumentException("Unknown blood group: " + label);
    }

    @Override public String toString() { return label; }

    /** True when a donor with this group may safely give blood to {@code recipient}. */
    public boolean canDonateTo(BloodGroup recipient) {
        return recipient.canReceiveFrom(this);
    }

    /** True when a recipient with this group may safely receive from {@code donor}. */
    public boolean canReceiveFrom(BloodGroup donor) {
        switch (this) {
            case AB_POS: return true;                                  // universal recipient
            case AB_NEG: return donor == O_NEG || donor == A_NEG || donor == B_NEG || donor == AB_NEG;
            case A_POS:  return donor == O_NEG || donor == O_POS || donor == A_NEG || donor == A_POS;
            case A_NEG:  return donor == O_NEG || donor == A_NEG;
            case B_POS:  return donor == O_NEG || donor == O_POS || donor == B_NEG || donor == B_POS;
            case B_NEG:  return donor == O_NEG || donor == B_NEG;
            case O_POS:  return donor == O_NEG || donor == O_POS;
            case O_NEG:  return donor == O_NEG;                        // universal donor only
            default:     return false;
        }
    }
}
````

### `src/redgrid/model/BloodRequest.java`

_Lines: 130 · Bytes: 5111_

````java
package redgrid.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An emergency blood request filed by a recipient. For every compatible,
 * eligible donor we track the alert response (PENDING / ACCEPTED / DECLINED).
 */
public class BloodRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Status { OPEN, FULFILLED, CLOSED }
    public enum Response { PENDING, ACCEPTED, DECLINED }

    private final String id;
    private final String recipientId;
    private final String recipientName;
    private final BloodGroup bloodGroup;
    private final int bags;
    private final String hospital;
    private final String district;
    private final GeoPoint location;
    private redgrid.model.location.Address fullAddress;
    private final boolean urgent;
    private final LocalDateTime createdAt;
    private Status status = Status.OPEN;
    /** donorId -> alert response */
    private final Map<String, Response> responses = new LinkedHashMap<>();

    public BloodRequest(String id, User requester, BloodGroup bloodGroup, int bags,
                        String hospital, String district, GeoPoint location, boolean urgent) {
        this(id, requester, bloodGroup, bags, hospital, district, location, null, urgent);
    }

    public BloodRequest(String id, User requester, BloodGroup bloodGroup, int bags,
                        String hospital, String district, GeoPoint location,
                        redgrid.model.location.Address fullAddress, boolean urgent) {
        this.id = id;
        this.recipientId = requester.getId();
        this.recipientName = requester.getName();
        this.bloodGroup = bloodGroup;
        this.bags = bags;
        this.hospital = hospital;
        this.district = district;
        this.location = location;
        this.fullAddress = fullAddress;
        this.urgent = urgent;
        this.createdAt = LocalDateTime.now();
    }

    public BloodRequest(String id, String recipientId, String recipientName, BloodGroup bloodGroup, int bags,
                        String hospital, String district, GeoPoint location, boolean urgent) {
        this.id = id;
        this.recipientId = recipientId;
        this.recipientName = recipientName;
        this.bloodGroup = bloodGroup;
        this.bags = bags;
        this.hospital = hospital;
        this.district = district;
        this.location = location;
        this.urgent = urgent;
        this.createdAt = LocalDateTime.now();
    }

    public String getId()            { return id; }
    public String getRecipientId()   { return recipientId; }
    public String getRecipientName() { return recipientName; }
    public BloodGroup getBloodGroup(){ return bloodGroup; }
    public int getBags()             { return bags; }
    public String getHospital()      { return hospital; }
    public String getDistrict()      { return district; }
    public GeoPoint getLocation()    { return location; }
    public redgrid.model.location.Address getFullAddress() { return fullAddress; }
    public boolean isUrgent()        { return urgent; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Status getStatus()        { return status; }

    public void setStatus(Status s)  { this.status = s; }

    /** Seeds an alert for a matched donor; donors already on the list are untouched. */
    public synchronized void addAlertedDonor(String donorId) {
        responses.putIfAbsent(donorId, Response.PENDING);
    }

    public synchronized Response responseOf(String donorId) {
        return responses.getOrDefault(donorId, Response.PENDING);
    }

    /** True when this donor is already tracked on the request (any response state). */
    public synchronized boolean hasAlert(String donorId) {
        return responses.containsKey(donorId);
    }

    /** Records a donor's decision. All response access is synchronized. */
    public synchronized void recordResponse(String donorId, Response response) {
        responses.put(donorId, response);
    }

    /** Copy of the donor -> response map, safe to iterate off the EDT. */
    public synchronized Map<String, Response> responsesSnapshot() {
        return new LinkedHashMap<>(responses);
    }

    public synchronized int alertedCount() {
        return responses.size();
    }

    public synchronized int acceptedCount() {
        return (int) responses.values().stream().filter(r -> r == Response.ACCEPTED).count();
    }

    /** Snapshot of donor ids that accepted, in the order their responses were recorded. */
    public synchronized List<String> acceptedDonorIds() {
        List<String> ids = new ArrayList<>();
        for (Map.Entry<String, Response> e : responses.entrySet()) {
            if (e.getValue() == Response.ACCEPTED) ids.add(e.getKey());
        }
        return ids;
    }

    @Override public String toString() {
        return id + " | " + bloodGroup + " x" + bags + " | " + hospital + " | " + status;
    }
}
````

### `src/redgrid/model/DonationRecord.java`

_Lines: 54 · Bytes: 1967_

````java
package redgrid.model;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * An immutable audit entry: one completed donation, written when a donor
 * accepts an emergency request and confirms the handover.
 */
public class DonationRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String donorId;
    private final String donorName;
    private final String recipientName;
    private final BloodGroup bloodGroup;
    private final String hospital;
    private final String district;
    private final LocalDate date;

    public DonationRecord(String id, Donor donor, BloodRequest request) {
        this.id = id;
        this.donorId = donor.getId();
        this.donorName = donor.getName();
        this.recipientName = request.getRecipientName();
        this.bloodGroup = donor.getBloodGroup();
        this.hospital = request.getHospital();
        this.district = request.getDistrict();
        this.date = LocalDate.now();
    }

    public DonationRecord(String id, String donorId, String donorName, String recipientName,
                          BloodGroup bloodGroup, String hospital, String district, LocalDate date) {
        this.id = id;
        this.donorId = donorId;
        this.donorName = donorName;
        this.recipientName = recipientName;
        this.bloodGroup = bloodGroup;
        this.hospital = hospital;
        this.district = district;
        this.date = date;
    }

    public String getId()            { return id; }
    public String getDonorId()       { return donorId; }
    public String getDonorName()     { return donorName; }
    public String getRecipientName() { return recipientName; }
    public BloodGroup getBloodGroup(){ return bloodGroup; }
    public String getHospital()      { return hospital; }
    public String getDistrict()      { return district; }
    public LocalDate getDate()       { return date; }
}
````

### `src/redgrid/model/Donor.java`

_Lines: 59 · Bytes: 2339_

````java
package redgrid.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * A voluntary blood donor. Carries blood group + last donation date; the
 * mandatory 90-day rest rule is enforced through {@link #daysUntilEligible()}.
 */
public class Donor extends User implements Serializable {

    private static final long serialVersionUID = 1L;

    private BloodGroup bloodGroup;
    private LocalDate lastDonation;      // null = never donated
    private boolean availableAsDonor;    // user must explicitly opt-in to receive alerts

    public Donor(String id, String name, String phone, String password,
                 String district, BloodGroup bloodGroup) {
        super(id, name, phone, password, district, Role.DONOR);
        this.bloodGroup = bloodGroup;
    }

    public BloodGroup getBloodGroup()  { return bloodGroup; }
    public void setBloodGroup(BloodGroup g) { this.bloodGroup = g; }

    /** Whether the user has opted in to being a donor and receiving emergency alerts. */
    public boolean isAvailableAsDonor() { return availableAsDonor; }
    public void setAvailableAsDonor(boolean available) { this.availableAsDonor = available; }

    public LocalDate getLastDonation() { return lastDonation; }

    /** Records a donation made today. */
    public void recordDonationToday() { lastDonation = LocalDate.now(); }

    public void setLastDonation(LocalDate d) { lastDonation = d; }

    /** Days elapsed since the last donation (Long.MAX_VALUE when never donated). */
    public long daysSinceLastDonation() {
        return lastDonation == null ? Long.MAX_VALUE
               : ChronoUnit.DAYS.between(lastDonation, LocalDate.now());
    }

    /** True when the mandatory 90-day recovery interval has fully elapsed. */
    public boolean isEligible() { return daysSinceLastDonation() >= EligibilityValidator.REST_DAYS; }

    /** Days remaining before the donor becomes eligible again (0 when eligible). */
    public long daysUntilEligible() {
        if (isEligible()) return 0;
        return REST_MS_DAYS - daysSinceLastDonation();
    }

    private static final long REST_MS_DAYS = EligibilityValidator.REST_DAYS;

    public String eligibilityText() {
        return isEligible() ? "Eligible" : "Resting (" + daysUntilEligible() + "d left)";
    }
}
````

### `src/redgrid/model/EligibilityValidator.java`

_Lines: 14 · Bytes: 403_

````java
package redgrid.model;

/**
 * Central place for the medical rest-period rule shared by model and UI layers.
 */
public final class EligibilityValidator {

    /** Mandatory minimum recovery interval between whole-blood donations. */
    public static final long REST_DAYS = 90;

    private EligibilityValidator() {}

    public static boolean check90Days(Donor donor) { return donor.isEligible(); }
}
````

### `src/redgrid/model/GeoPoint.java`

_Lines: 42 · Bytes: 1435_

````java
package redgrid.model;

import java.io.Serializable;

/**
 * A geographic coordinate (WGS-84). Distance between two points is computed
 * with the Haversine formula — the same great-circle math used by map engines.
 */
public class GeoPoint implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Mean Earth radius in kilometers. */
    private static final double EARTH_R_KM = 6371.0088;

    private final double lat;
    private final double lon;

    public GeoPoint(double lat, double lon) {
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180)
            throw new IllegalArgumentException("Invalid coordinate: " + lat + "," + lon);
        this.lat = lat;
        this.lon = lon;
    }

    public double lat() { return lat; }
    public double lon() { return lon; }

    /** Great-circle distance to another point, in kilometers. */
    public double distanceKm(GeoPoint other) {
        double dLat = Math.toRadians(other.lat - lat);
        double dLon = Math.toRadians(other.lon - lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_R_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    @Override public String toString() {
        return String.format("%.5f, %.5f", lat, lon);
    }
}
````

### `src/redgrid/model/LocationCatalog.java`

_Lines: 50 · Bytes: 2698_

````java
package redgrid.model;

import java.util.List;

/**
 * Curated catalogue of Bangladeshi hospitals and city centres with real
 * coordinates — this is what users pick instead of typing an address.
 */
public final class LocationCatalog {

    public record Place(String name, String district, double lat, double lon) {
        public GeoPoint geo() { return new GeoPoint(lat, lon); }
        @Override public String toString() { return name + " · " + district; }
    }

    public static final List<Place> PLACES = List.of(
        new Place("Dhaka Medical College Hospital",   "Dhaka",       23.7259,  90.3973),
        new Place("Square Hospital",                  "Dhaka",       23.7529,  90.3776),
        new Place("BSMMU",                            "Dhaka",       23.7386,  90.3958),
        new Place("United Hospital",                  "Dhaka",       23.8022,  90.4152),
        new Place("Evercare Hospital",                "Dhaka",       23.8103,  90.4350),
        new Place("Kurmitola General Hospital",       "Dhaka",       23.8340,  90.4040),
        new Place("Narayanganj 300-bed Hospital",     "Narayanganj", 23.6205,  90.4996),
        new Place("Gazipur City Hospital",            "Gazipur",     23.9999,  90.4203),
        new Place("Cumilla Medical College Hospital", "Cumilla",     23.4645,  91.1780),
        new Place("Chattogram Medical College",       "Chattogram",  22.3616,  91.8318),
        new Place("Cox's Bazar Sadar Hospital",       "Cox's Bazar", 21.4400,  92.0060),
        new Place("Sylhet MAG Osmani Medical College","Sylhet",      24.8990,  91.8697),
        new Place("Mymensingh Medical College",       "Mymensingh",  24.7508,  90.3990),
        new Place("Rajshahi Medical College",         "Rajshahi",    24.3675,  88.6032),
        new Place("Bogura Shaheed Ziaur Rahman Med.", "Bogura",      24.8481,  89.3720),
        new Place("Khulna Medical College",           "Khulna",      22.8137,  89.5427),
        new Place("Jashore 250-bed Hospital",         "Jashore",     23.1665,  89.2080),
        new Place("Barishal Sher-e-Bangla Medical",   "Barishal",    22.7000,  90.3515),
        new Place("Rangpur Medical College",          "Rangpur",     25.7439,  89.2753),
        new Place("Dinajpur M Abdur Rahim Med.",      "Dinajpur",    25.6200,  88.6350)
    );

    private LocationCatalog() {}

    public static String[] names() {
        return PLACES.stream().map(Place::toString).toArray(String[]::new);
    }

    /** Finds a place by its display string ("Name · District"). */
    public static Place byName(String display) {
        for (Place p : PLACES) if (p.toString().equals(display)) return p;
        return PLACES.get(0);
    }
}
````

### `src/redgrid/model/Recipient.java`

_Lines: 20 · Bytes: 663_

````java
package redgrid.model;

import java.io.Serializable;

/** An account that searches for blood and files emergency requests. */
public class Recipient extends User implements Serializable {

    private static final long serialVersionUID = 1L;

    private BloodGroup bloodGroup;

    public Recipient(String id, String name, String phone, String password,
                     String district, BloodGroup bloodGroup) {
        super(id, name, phone, password, district, Role.RECIPIENT);
        this.bloodGroup = bloodGroup;
    }

    public BloodGroup getBloodGroup() { return bloodGroup; }
    public void setBloodGroup(BloodGroup g) { this.bloodGroup = g; }
}
````

### `src/redgrid/model/User.java`

_Lines: 56 · Bytes: 2146_

````java
package redgrid.model;

import java.io.Serializable;

/**
 * Abstract base of every RedGrid account. Holds the shared identity fields;
 * specialized subclasses (Donor, Recipient, Admin) extend it with role data.
 */
public abstract class User implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Role { DONOR, RECIPIENT, ADMIN }

    private String id;
    private String name;
    private String phone;
    private String password;
    private String district;
    private GeoPoint location;
    private redgrid.model.location.Address fullAddress;
    private Role role;

    protected User(String id, String name, String phone, String password, String district, Role role) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.password = password;
        this.district = district;
        this.role = role;
    }

    public String getId()       { return id; }
    public String getName()     { return name; }
    public String getPhone()    { return phone; }
    public String getDistrict() { return district; }
    public GeoPoint getLocation() { return location; }
    public Role getRole()       { return role; }

    /** Package-private read used by the authentication service only. */
    public String getPassword() { return password; }

    void setPassword(String password) { this.password = password; }

    public void setName(String name)         { this.name = name; }
    public void setPhone(String phone)       { this.phone = phone; }
    public void setDistrict(String district) { this.district = district; }
    public void setLocation(GeoPoint location) { this.location = location; }
    public redgrid.model.location.Address getFullAddress() { return fullAddress; }
    public void setFullAddress(redgrid.model.location.Address fullAddress) { this.fullAddress = fullAddress; }

    /** Returns true when the given plain-text password matches this account. */
    public boolean checkPassword(String attempt) { return password != null && password.equals(attempt); }

    @Override public String toString() { return name + " (" + id + ")"; }
}
````

## Folder: `src/redgrid/model/location/`

### `src/redgrid/model/location/Address.java`

_Lines: 48 · Bytes: 1684_

````java
package redgrid.model.location;

import java.io.Serializable;

/**
 * Encapsulates the selected address.
 */
public class Address implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String district;
    private final String upazila;
    private final String union;
    private final String postcode;
    private final String hospitalOrDetail;

    public Address(String district, String upazila, String union, String postcode, String hospitalOrDetail) {
        this.district = district != null ? district : "";
        this.upazila = upazila != null ? upazila : "";
        this.union = union != null ? union : "";
        this.postcode = postcode != null ? postcode : "";
        this.hospitalOrDetail = hospitalOrDetail != null ? hospitalOrDetail : "";
    }

    public String getDistrict() { return district; }
    public String getUpazila() { return upazila; }
    public String getUnion() { return union; }
    public String getPostcode() { return postcode; }
    public String getHospitalOrDetail() { return hospitalOrDetail; }

    /**
     * Formats address for display.
     */
    public String getFormattedAddress() {
        StringBuilder sb = new StringBuilder();
        if (!hospitalOrDetail.isEmpty()) sb.append(hospitalOrDetail).append(", ");
        if (!union.isEmpty()) sb.append(union).append(", ");
        if (!upazila.isEmpty()) sb.append(upazila).append(", ");
        if (!district.isEmpty()) sb.append(district);
        if (!postcode.isEmpty()) sb.append(" - ").append(postcode);
        return sb.toString();
    }

    @Override
    public String toString() {
        return getFormattedAddress();
    }
}
````

### `src/redgrid/model/location/District.java`

_Lines: 35 · Bytes: 881_

````java
package redgrid.model.location;

import java.io.Serializable;

/**
 * Represents a District in Bangladesh.
 */
public class District implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String name;
    private final String bnName;
    private final double lat;
    private final double lon;

    public District(String id, String name, String bnName, double lat, double lon) {
        this.id = id;
        this.name = name;
        this.bnName = bnName;
        this.lat = lat;
        this.lon = lon;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getBnName() { return bnName; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }

    @Override
    public String toString() {
        return name;
    }
}
````

### `src/redgrid/model/location/Postcode.java`

_Lines: 35 · Bytes: 1004_

````java
package redgrid.model.location;

import java.io.Serializable;

/**
 * Represents a Post Office / Postcode.
 */
public class Postcode implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String districtId;
    private final String upazilaId;
    private final String postOffice;
    private final String code;

    public Postcode(String id, String districtId, String upazilaId, String postOffice, String code) {
        this.id = id;
        this.districtId = districtId;
        this.upazilaId = upazilaId;
        this.postOffice = postOffice;
        this.code = code;
    }

    public String getId() { return id; }
    public String getDistrictId() { return districtId; }
    public String getUpazilaId() { return upazilaId; }
    public String getPostOffice() { return postOffice; }
    public String getCode() { return code; }

    @Override
    public String toString() {
        return code + " - " + postOffice;
    }
}
````

### `src/redgrid/model/location/Union.java`

_Lines: 32 · Bytes: 810_

````java
package redgrid.model.location;

import java.io.Serializable;

/**
 * Represents a Union or Ward under an Upazila.
 */
public class Union implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String upazilaId;
    private final String name;
    private final String bnName;

    public Union(String id, String upazilaId, String name, String bnName) {
        this.id = id;
        this.upazilaId = upazilaId;
        this.name = name;
        this.bnName = bnName;
    }

    public String getId() { return id; }
    public String getUpazilaId() { return upazilaId; }
    public String getName() { return name; }
    public String getBnName() { return bnName; }

    @Override
    public String toString() {
        return name;
    }
}
````

### `src/redgrid/model/location/Upazila.java`

_Lines: 32 · Bytes: 823_

````java
package redgrid.model.location;

import java.io.Serializable;

/**
 * Represents an Upazila / Thana under a District.
 */
public class Upazila implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String districtId;
    private final String name;
    private final String bnName;

    public Upazila(String id, String districtId, String name, String bnName) {
        this.id = id;
        this.districtId = districtId;
        this.name = name;
        this.bnName = bnName;
    }

    public String getId() { return id; }
    public String getDistrictId() { return districtId; }
    public String getName() { return name; }
    public String getBnName() { return bnName; }

    @Override
    public String toString() {
        return name;
    }
}
````

## Folder: `src/redgrid/persistence/`

### `src/redgrid/persistence/FilePersistenceManager.java`

_Lines: 419 · Bytes: 19495_

````java
package redgrid.persistence;

import redgrid.model.*;
import redgrid.model.location.Address;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

/**
 * Pure Java human-readable .txt persistence manager.
 * Syncs with the live RedGridServer on VPS when reachable, and always
 * maintains a local fallback copy in {@code ./data}.
 */
public final class FilePersistenceManager {

    private static final File DIR = new File("data");
    private static final String DEFAULT_SERVER = "https://5000-agrgd4tojxxomdkgbhvrd26e4u.instabox.tech";
    private static final String SERVER_URL = resolveServerUrl();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    /** Whether the last remote request reached the server (for the login status line). */
    private static volatile boolean lastRemoteOk = false;
    /** Auto-offline: set after a failed remote call, cleared when the server answers. */
    private static volatile boolean offline = false;
    private static volatile long lastRemoteAttempt = 0;
    private static final long RETRY_INTERVAL_MS = 20_000;

    static { if (!DIR.exists()) DIR.mkdirs(); }

    /** False after a failed remote read/write, true once the server answers again. */
    public static boolean lastSyncOk() { return lastRemoteOk; }

    /** True when the app is currently using local files only. */
    public static boolean isOffline() { return offline && !isLocalMode(); }

    /** True when the app is pinned to local-only storage (no remote server). */
    public static boolean isLocalMode() { return "local".equalsIgnoreCase(SERVER_URL); }

    /** Offline mode retries the server periodically so it can recover automatically. */
    private static boolean shouldTryRemote() {
        if (isLocalMode()) return false;
        if (!offline) return true;
        return System.currentTimeMillis() - lastRemoteAttempt >= RETRY_INTERVAL_MS;
    }

    private static void markRemoteOk() {
        offline = false;
        lastRemoteOk = true;
        lastRemoteAttempt = System.currentTimeMillis();
    }

    private static void markRemoteOffline() {
        offline = true;
        lastRemoteOk = false;
        lastRemoteAttempt = System.currentTimeMillis();
    }

    private FilePersistenceManager() {}

    private static String resolveServerUrl() {
        String prop = System.getProperty("redgrid.server");
        if (prop != null && !prop.isBlank()) return prop.replaceAll("/+$", "");
        String env = System.getenv("REDGRID_SERVER");
        if (env != null && !env.isBlank()) return env.replaceAll("/+$", "");
        return DEFAULT_SERVER;
    }

    public static <T extends Serializable> void write(String fileName, List<T> items) {
        String text = serializeToText(fileName, items);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        writeLocal(fileName, bytes);
        // If the server write fails, keep a marker so the next startup pushes
        // this local copy instead of silently overwriting it with stale data.
        boolean synced = writeRemote(fileName, bytes);
        setDirty(fileName, !synced);
    }

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> List<T> read(String fileName) {
        // A previous write never reached the server: local is newer. Keep it
        // and try to flush it up before anything can overwrite it.
        if (isDirty(fileName)) {
            File f = new File(DIR, fileName);
            if (f.exists()) {
                try {
                    byte[] local = java.nio.file.Files.readAllBytes(f.toPath());
                    if (writeRemote(fileName, local)) setDirty(fileName, false);
                    System.err.println("[RedGrid] keeping unsynced local " + fileName);
                    return (List<T>) deserializeFromText(fileName, new String(local, StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                    // fall through to the normal path
                }
            }
        }

        byte[] remote = readRemote(fileName);
        if (remote != null) {
            writeLocal(fileName, remote);
            return (List<T>) deserializeFromText(fileName, new String(remote, StandardCharsets.UTF_8));
        }

        File f = new File(DIR, fileName);
        if (!f.exists()) return new ArrayList<>();
        try {
            byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
            return (List<T>) deserializeFromText(fileName, new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[RedGrid] could not load " + fileName + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private static void setDirty(String fileName, boolean dirty) {
        File marker = new File(DIR, fileName + ".dirty");
        try {
            if (dirty) {
                if (!marker.exists()) marker.createNewFile();
            } else if (marker.exists()) {
                marker.delete();
            }
        } catch (IOException e) {
            System.err.println("[RedGrid] could not update dirty marker for " + fileName + ": " + e.getMessage());
        }
    }

    private static boolean isDirty(String fileName) {
        return new File(DIR, fileName + ".dirty").exists();
    }

    // ---------- Text Serialization ----------

    private static String serializeToText(String fileName, List<?> items) {
        StringBuilder sb = new StringBuilder();
        for (Object obj : items) {
            if ("users.txt".equals(fileName) && obj instanceof User u) {
                sb.append("role=").append(u.getRole().name()).append('\n');
                sb.append("id=").append(safe(u.getId())).append('\n');
                sb.append("name=").append(safe(u.getName())).append('\n');
                sb.append("phone=").append(safe(u.getPhone())).append('\n');
                sb.append("password=").append(safe(u.getPassword())).append('\n');
                sb.append("district=").append(safe(u.getDistrict())).append('\n');
                if (u instanceof Donor d) {
                    sb.append("bloodGroup=").append(d.getBloodGroup() != null ? d.getBloodGroup().name() : "").append('\n');
                    sb.append("lastDonation=").append(d.getLastDonation() != null ? d.getLastDonation().toString() : "").append('\n');
                    sb.append("availableAsDonor=").append(d.isAvailableAsDonor()).append('\n');
                } else if (u instanceof Recipient r) {
                    sb.append("bloodGroup=").append(r.getBloodGroup() != null ? r.getBloodGroup().name() : "").append('\n');
                }
                if (u.getLocation() != null) {
                    sb.append("lat=").append(u.getLocation().lat()).append('\n');
                    sb.append("lng=").append(u.getLocation().lon()).append('\n');
                }
                if (u.getFullAddress() != null) {
                    Address a = u.getFullAddress();
                    sb.append("addrDistrict=").append(safe(a.getDistrict())).append('\n');
                    sb.append("addrUpazila=").append(safe(a.getUpazila())).append('\n');
                    sb.append("addrUnion=").append(safe(a.getUnion())).append('\n');
                    sb.append("addrPostcode=").append(safe(a.getPostcode())).append('\n');
                    sb.append("addrDetail=").append(safe(a.getHospitalOrDetail())).append('\n');
                }
                sb.append("---\n");
            } else if ("requests.txt".equals(fileName) && obj instanceof BloodRequest r) {
                sb.append("id=").append(safe(r.getId())).append('\n');
                sb.append("recipientId=").append(safe(r.getRecipientId())).append('\n');
                sb.append("recipientName=").append(safe(r.getRecipientName())).append('\n');
                sb.append("bloodGroup=").append(r.getBloodGroup().name()).append('\n');
                sb.append("bags=").append(r.getBags()).append('\n');
                sb.append("hospital=").append(safe(r.getHospital())).append('\n');
                sb.append("district=").append(safe(r.getDistrict())).append('\n');
                sb.append("urgent=").append(r.isUrgent()).append('\n');
                sb.append("status=").append(r.getStatus().name()).append('\n');
                if (r.getLocation() != null) {
                    sb.append("lat=").append(r.getLocation().lat()).append('\n');
                    sb.append("lng=").append(r.getLocation().lon()).append('\n');
                }
                Map<String, BloodRequest.Response> resps = r.responsesSnapshot();
                if (!resps.isEmpty()) {
                    StringBuilder resp = new StringBuilder();
                    resps.forEach((k, v) -> {
                        if (resp.length() > 0) resp.append(',');
                        resp.append(k).append(':').append(v.name());
                    });
                    sb.append("responses=").append(resp).append('\n');
                }
                sb.append("---\n");
            } else if ("records.txt".equals(fileName) && obj instanceof DonationRecord rec) {
                sb.append("id=").append(safe(rec.getId())).append('\n');
                sb.append("donorId=").append(safe(rec.getDonorId())).append('\n');
                sb.append("donorName=").append(safe(rec.getDonorName())).append('\n');
                sb.append("recipientName=").append(safe(rec.getRecipientName())).append('\n');
                sb.append("bloodGroup=").append(rec.getBloodGroup().name()).append('\n');
                sb.append("hospital=").append(safe(rec.getHospital())).append('\n');
                sb.append("district=").append(safe(rec.getDistrict())).append('\n');
                sb.append("date=").append(rec.getDate().toString()).append('\n');
                sb.append("---\n");
            }
        }
        return sb.toString();
    }

    private static List<Serializable> deserializeFromText(String fileName, String text) {
        List<Serializable> list = new ArrayList<>();
        if (text == null || text.isBlank()) return list;

        Map<String, String> map = new LinkedHashMap<>();
        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim();
            if (line.equals("---")) {
                if (!map.isEmpty()) {
                    Serializable obj = buildObject(fileName, map);
                    if (obj != null) list.add(obj);
                    map.clear();
                }
            } else if (!line.isEmpty()) {
                int idx = line.indexOf('=');
                if (idx > 0) {
                    map.put(line.substring(0, idx), line.substring(idx + 1));
                }
            }
        }
        if (!map.isEmpty()) {
            Serializable obj = buildObject(fileName, map);
            if (obj != null) list.add(obj);
        }
        return list;
    }

    private static Serializable buildObject(String fileName, Map<String, String> m) {
        try {
            if ("users.txt".equals(fileName)) {
                User.Role role = User.Role.valueOf(m.getOrDefault("role", "DONOR"));
                String id = m.get("id");
                String name = m.get("name");
                String phone = m.get("phone");
                String pass = m.get("password");
                String dist = m.getOrDefault("district", "—");
                User u;
                if (role == User.Role.ADMIN) {
                    u = new Admin(id, name, phone, pass, dist);
                } else if (role == User.Role.RECIPIENT) {
                    BloodGroup bg = parseGroup(m.get("bloodGroup"));
                    u = new Recipient(id, name, phone, pass, dist, bg);
                } else {
                    BloodGroup bg = parseGroup(m.get("bloodGroup"));
                    Donor d = new Donor(id, name, phone, pass, dist, bg);
                    String ld = m.get("lastDonation");
                    if (ld != null && !ld.isBlank()) d.setLastDonation(LocalDate.parse(ld));
                    d.setAvailableAsDonor(Boolean.parseBoolean(m.getOrDefault("availableAsDonor", "false")));
                    u = d;
                }
                if (m.containsKey("lat") && m.containsKey("lng")) {
                    u.setLocation(new GeoPoint(Double.parseDouble(m.get("lat")), Double.parseDouble(m.get("lng"))));
                }
                if (m.containsKey("addrDistrict")) {
                    u.setFullAddress(new Address(
                        m.getOrDefault("addrDistrict", ""),
                        m.getOrDefault("addrUpazila", ""),
                        m.getOrDefault("addrUnion", ""),
                        m.getOrDefault("addrPostcode", ""),
                        m.getOrDefault("addrDetail", "")));
                }
                return u;
            } else if ("requests.txt".equals(fileName)) {
                GeoPoint gp = (m.containsKey("lat") && m.containsKey("lng"))
                        ? new GeoPoint(Double.parseDouble(m.get("lat")), Double.parseDouble(m.get("lng")))
                        : null;
                BloodRequest r = new BloodRequest(
                        m.get("id"),
                        m.get("recipientId"),
                        m.get("recipientName"),
                        parseGroup(m.get("bloodGroup")),
                        Integer.parseInt(m.getOrDefault("bags", "1")),
                        m.get("hospital"),
                        m.getOrDefault("district", "—"),
                        gp,
                        Boolean.parseBoolean(m.getOrDefault("urgent", "false"))
                );
                r.setStatus(BloodRequest.Status.valueOf(m.getOrDefault("status", "OPEN")));
                String resp = m.get("responses");
                if (resp != null && !resp.isBlank()) {
                    for (String pair : resp.split(",")) {
                        String[] kv = pair.split(":", 2);
                        if (kv.length == 2) {
                            r.recordResponse(kv[0], BloodRequest.Response.valueOf(kv[1]));
                        }
                    }
                }
                return r;
            } else if ("records.txt".equals(fileName)) {
                return new DonationRecord(
                        m.get("id"),
                        m.get("donorId"),
                        m.get("donorName"),
                        m.get("recipientName"),
                        parseGroup(m.get("bloodGroup")),
                        m.get("hospital"),
                        m.getOrDefault("district", "—"),
                        LocalDate.parse(m.get("date"))
                );
            }
        } catch (Exception e) {
            System.err.println("[RedGrid] skipped malformed record in " + fileName + ": " + e.getMessage());
        }
        return null;
    }

    private static BloodGroup parseGroup(String s) {
        return (s == null || s.isBlank()) ? BloodGroup.O_POS : BloodGroup.valueOf(s);
    }

    private static String safe(String s) {
        return s == null ? "" : s.replace("\n", " ").replace("\r", " ");
    }

    // ---------- Local & Remote I/O ----------

    private static void writeLocal(String fileName, byte[] bytes) {
        File f = new File(DIR, fileName);
        File tmp = new File(DIR, fileName + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(bytes);
            if (!tmp.renameTo(f)) {
                f.delete();
                tmp.renameTo(f);
            }
        } catch (IOException e) {
            System.err.println("[RedGrid] could not save local " + fileName + ": " + e.getMessage());
        }
    }

    private static byte[] readRemote(String fileName) {
        if (!shouldTryRemote()) return null;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            markRemoteOk();
            if (res.statusCode() == 200) return res.body();
        } catch (Exception e) {
            markRemoteOffline();
            System.err.println("[RedGrid] offline, using local " + fileName + ": " + e.getMessage());
        }
        return null;
    }

    /** Returns true only when the server confirmed the write. */
    private static boolean writeRemote(String fileName, byte[] bytes) {
        if (isLocalMode()) return true;
        // Offline: keep the local copy and a dirty marker; no network delay.
        if (!shouldTryRemote()) return false;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "text/plain; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();
            HttpResponse<Void> res = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            boolean ok = res.statusCode() >= 200 && res.statusCode() < 300;
            if (ok) {
                markRemoteOk();
            } else {
                markRemoteOffline();
                System.err.println("[RedGrid] remote write rejected (" + fileName + "): HTTP " + res.statusCode());
            }
            return ok;
        } catch (Exception e) {
            markRemoteOffline();
            System.err.println("[RedGrid] offline, saved " + fileName + " locally: " + e.getMessage());
            return false;
        }
    }

    /**
     * Opens a persistent Server-Sent Events (SSE) stream to the VPS server.
     * Whenever another client saves new data, the server pushes an event and
     * {@code onUpdate} runs immediately without polling.
     */
    public static void subscribe(Runnable onUpdate) {
        if ("local".equalsIgnoreCase(SERVER_URL)) return;
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    HttpRequest req = HttpRequest.newBuilder()
                            .uri(URI.create(SERVER_URL + "/events"))
                            .GET()
                            .build();
                    HttpResponse<java.util.stream.Stream<String>> res =
                            HTTP.send(req, HttpResponse.BodyHandlers.ofLines());
                    if (res.statusCode() == 200) {
                        res.body().forEach(line -> {
                            if (line.startsWith("data: ")) {
                                onUpdate.run();
                            }
                        });
                    }
                } catch (Exception ignored) {
                    // reconnect silently if network drops
                }
                try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
            }
        }, "redgrid-sse-listener");
        t.setDaemon(true);
        t.start();
    }

}
````

## Folder: `src/redgrid/server/`

### `src/redgrid/server/RedGridServer.java`

_Lines: 129 · Bytes: 4989_

````java
package redgrid.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Pure Java HTTP-backed persistence server for RedGrid.
 * Uses only built-in JDK classes (com.sun.net.httpserver.HttpServer) so it
 * requires zero external libraries and works behind HTTPS reverse proxies.
 */
public final class RedGridServer {

    private static final Set<String> ALLOWED_FILES = Set.of("users.txt", "requests.txt", "records.txt");
    private static final File DATA_DIR = new File(System.getProperty("redgrid.data.dir", "data"));
    private static final List<OutputStream> SUBSCRIBERS = new CopyOnWriteArrayList<>();

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getProperty("redgrid.port", "5000"));
        if (!DATA_DIR.exists()) DATA_DIR.mkdirs();

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/health", RedGridServer::handleHealth);
        server.createContext("/data", RedGridServer::handleData);
        server.createContext("/events", RedGridServer::handleEvents);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("[RedGridServer] Listening on port " + port + ", data dir: " + DATA_DIR.getAbsolutePath());
    }

    private static void handleHealth(HttpExchange ex) throws IOException {
        byte[] ok = "OK\n".getBytes();
        ex.sendResponseHeaders(200, ok.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(ok);
        }
    }

    private static void handleData(HttpExchange ex) throws IOException {
        String file = queryParam(ex.getRequestURI().getQuery(), "file");
        if (file == null || !ALLOWED_FILES.contains(file)) {
            sendText(ex, 400, "Invalid file parameter");
            return;
        }

        Path target = DATA_DIR.toPath().resolve(file);
        String method = ex.getRequestMethod();

        if ("GET".equalsIgnoreCase(method)) {
            synchronized (RedGridServer.class) {
                if (!Files.exists(target)) {
                    ex.sendResponseHeaders(404, -1);
                    ex.close();
                    return;
                }
                byte[] bytes = Files.readAllBytes(target);
                ex.getResponseHeaders().set("Content-Type", "application/octet-stream");
                ex.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(bytes);
                }
            }
        } else if ("POST".equalsIgnoreCase(method)) {
            byte[] body = ex.getRequestBody().readAllBytes();
            synchronized (RedGridServer.class) {
                Path tmp = DATA_DIR.toPath().resolve(file + ".tmp");
                Files.write(tmp, body);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            sendText(ex, 200, "SAVED");
            broadcast(file);
        } else {
            sendText(ex, 405, "Method Not Allowed");
        }
    }

    private static void handleEvents(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.getResponseHeaders().set("Connection", "keep-alive");
        ex.sendResponseHeaders(200, 0);
        OutputStream os = ex.getResponseBody();
        os.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
        os.flush();
        SUBSCRIBERS.add(os);
    }

    private static void broadcast(String file) {
        byte[] msg = ("data: " + file + "\n\n").getBytes(StandardCharsets.UTF_8);
        for (OutputStream os : SUBSCRIBERS) {
            try {
                os.write(msg);
                os.flush();
            } catch (IOException e) {
                SUBSCRIBERS.remove(os);
            }
        }
    }

    private static String queryParam(String query, String key) {
        if (query == null) return null;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) return kv[1];
        }
        return null;
    }

    private static void sendText(HttpExchange ex, int status, String msg) throws IOException {
        byte[] bytes = msg.getBytes();
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
````

## Folder: `src/redgrid/service/`

### `src/redgrid/service/AlertDispatcher.java`

_Lines: 69 · Bytes: 2394_

````java
package redgrid.service;

import redgrid.model.*;

import javax.swing.SwingUtilities;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Multithreaded alert dispatcher. A daemon worker scans the request registry
 * every few seconds and pushes emergency pop-ups to matching donors through a
 * callback (the DonorHub registers itself as the observer while logged in).
 */
public final class AlertDispatcher {

    private static final long POLL_MS = 4000;

    /** donorId -> handler that shows the accept/decline dialog for a request */
    private static final Map<String, Consumer<BloodRequest>> observers = new ConcurrentHashMap<>();

    private static Thread worker;

    private AlertDispatcher() {}

    /** Registers the currently logged-in donor's hub as alert observer. */
    public static void notifyObserver(Donor donor, Consumer<BloodRequest> handler) {
        observers.put(donor.getId(), handler);
    }

    public static void removeObserver(Donor donor) {
        observers.remove(donor.getId());
    }

    /** Starts (once) the background broadcast task. */
    public static synchronized void start() {
        if (worker != null && worker.isAlive()) return;
        worker = new Thread(AlertDispatcher::loop, "AlertDispatcher");
        worker.setDaemon(true);
        worker.start();
    }

    private static void loop() {
        while (true) {
            try {
                Thread.sleep(POLL_MS);
                broadcastTask();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** Finds pending alerts whose donor has a registered observer and dispatches them. */
    private static void broadcastTask() {
        for (BloodRequest req : Store.getRequests()) {
            if (req.getStatus() != BloodRequest.Status.OPEN) continue;
            for (Map.Entry<String, BloodRequest.Response> e : req.responsesSnapshot().entrySet()) {
                if (e.getValue() != BloodRequest.Response.PENDING) continue;
                Consumer<BloodRequest> handler = observers.get(e.getKey());
                if (handler != null) {
                    BloodRequest r = req;
                    SwingUtilities.invokeLater(() -> handler.accept(r));
                }
            }
        }
    }
}
````

### `src/redgrid/service/LocationDataManager.java`

_Lines: 212 · Bytes: 8563_

````java
package redgrid.service;

import redgrid.model.location.District;
import redgrid.model.location.Postcode;
import redgrid.model.location.Union;
import redgrid.model.location.Upazila;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads Bangladesh geocode data from local JSON files without any external library.
 * Provides fast filtered lists for District, Upazila, Union, and Postcode.
 */
public class LocationDataManager {

    private static final LocationDataManager INSTANCE = new LocationDataManager();

    private final List<District> districts = new ArrayList<>();
    private final Map<String, List<Upazila>> upazilasByDistrict = new HashMap<>();
    private final Map<String, List<Union>> unionsByUpazila = new HashMap<>();
    private final Map<String, List<Postcode>> postcodesByDistrict = new HashMap<>();
    private final Map<String, List<Postcode>> postcodesByUpazila = new HashMap<>();

    private boolean loaded = false;

    private LocationDataManager() {
        loadData();
    }

    public static LocationDataManager getInstance() {
        return INSTANCE;
    }

    /**
     * Reads and parses districts, upazilas, unions, and postcodes.
     */
    public synchronized void loadData() {
        if (loaded) return;
        try {
            loadDistricts(new File("data/geo/districts.json"));
            loadUpazilas(new File("data/geo/upazilas.json"));
            loadUnions(new File("data/geo/unions.json"));
            loadPostcodes(new File("data/geo/postcodes.json"));
            loaded = true;
        } catch (Exception e) {
            System.err.println("Failed to load geo data: " + e.getMessage());
        }
    }

    private void loadDistricts(File file) throws IOException {
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("{\"id\":")) {
                    String id = extractValue(line, "id");
                    String name = extractValue(line, "name");
                    String bnName = extractValue(line, "bn_name");
                    double lat = parseDouble(extractValue(line, "lat"));
                    double lon = parseDouble(extractValue(line, "lon"));
                    if (id != null && name != null) {
                        districts.add(new District(id, name, bnName, lat, lon));
                    }
                }
            }
        }
        districts.sort(Comparator.comparing(District::getName));
    }

    private void loadUpazilas(File file) throws IOException {
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("{\"id\":")) {
                    String id = extractValue(line, "id");
                    String districtId = extractValue(line, "district_id");
                    String name = extractValue(line, "name");
                    String bnName = extractValue(line, "bn_name");
                    if (id != null && districtId != null && name != null) {
                        Upazila upazila = new Upazila(id, districtId, name, bnName);
                        upazilasByDistrict.computeIfAbsent(districtId, k -> new ArrayList<>()).add(upazila);
                    }
                }
            }
        }
        for (List<Upazila> list : upazilasByDistrict.values()) {
            list.sort(Comparator.comparing(Upazila::getName));
        }
    }

    private void loadUnions(File file) throws IOException {
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("{\"id\":")) {
                    String id = extractValue(line, "id");
                    String upazilaId = extractValue(line, "upazilla_id");
                    String name = extractValue(line, "name");
                    String bnName = extractValue(line, "bn_name");
                    if (id != null && upazilaId != null && name != null) {
                        Union union = new Union(id, upazilaId, name, bnName);
                        unionsByUpazila.computeIfAbsent(upazilaId, k -> new ArrayList<>()).add(union);
                    }
                }
            }
        }
        for (List<Union> list : unionsByUpazila.values()) {
            list.sort(Comparator.comparing(Union::getName));
        }
    }

    private void loadPostcodes(File file) throws IOException {
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("{\"id\":")) {
                    String id = extractValue(line, "id");
                    String districtId = extractValue(line, "district_id");
                    String upazilaId = extractValue(line, "upazila_id");
                    String postOffice = extractValue(line, "post_office");
                    String code = extractValue(line, "postcode");
                    if (id != null && code != null) {
                        Postcode p = new Postcode(id, districtId, upazilaId, postOffice, code);
                        if (districtId != null && !districtId.isEmpty()) {
                            postcodesByDistrict.computeIfAbsent(districtId, k -> new ArrayList<>()).add(p);
                        }
                        if (upazilaId != null && !upazilaId.isEmpty() && !"null".equals(upazilaId)) {
                            postcodesByUpazila.computeIfAbsent(upazilaId, k -> new ArrayList<>()).add(p);
                        }
                    }
                }
            }
        }
    }

    /**
     * Simple key-value string extractor for JSON lines.
     * e.g., line containing "name":"Dhaka" returns Dhaka.
     */
    private String extractValue(String line, String key) {
        String pattern = "\"" + key + "\":";
        int start = line.indexOf(pattern);
        if (start == -1) return null;
        start += pattern.length();

        if (start < line.length() && line.charAt(start) == '"') {
            start++;
            int end = line.indexOf('"', start);
            if (end == -1) return null;
            return line.substring(start, end);
        } else {
            int endComma = line.indexOf(',', start);
            int endBrace = line.indexOf('}', start);
            int end = line.length();
            if (endComma != -1 && endComma < end) end = endComma;
            if (endBrace != -1 && endBrace < end) end = endBrace;
            String val = line.substring(start, end).trim();
            return "null".equals(val) ? null : val;
        }
    }

    private double parseDouble(String str) {
        if (str == null || str.isEmpty() || "null".equals(str)) return 0.0;
        try {
            return Double.parseDouble(str);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    // ---------- Query API ----------

    public List<District> getDistricts() {
        return Collections.unmodifiableList(districts);
    }

    public List<Upazila> getUpazilas(String districtId) {
        if (districtId == null) return Collections.emptyList();
        return upazilasByDistrict.getOrDefault(districtId, Collections.emptyList());
    }

    public List<Union> getUnions(String upazilaId) {
        if (upazilaId == null) return Collections.emptyList();
        return unionsByUpazila.getOrDefault(upazilaId, Collections.emptyList());
    }

    public List<Postcode> getPostcodes(String districtId, String upazilaId) {
        if (upazilaId != null && postcodesByUpazila.containsKey(upazilaId)) {
            return postcodesByUpazila.get(upazilaId);
        }
        if (districtId != null && postcodesByDistrict.containsKey(districtId)) {
            return postcodesByDistrict.get(districtId);
        }
        return Collections.emptyList();
    }
}
````

### `src/redgrid/service/MatchingEngine.java`

_Lines: 49 · Bytes: 1805_

````java
package redgrid.service;

import redgrid.model.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * District-level matcher: ABO/Rh safety + 90-day cooldown + same district.
 * Finer locality (upazila / union / ward) is intentionally out of scope for now.
 */
public final class MatchingEngine {

    private MatchingEngine() {}

    /**
     * Returns every eligible, medically compatible donor in the request's
     * district, ordered by name then id. Same input always yields the same
     * ordering.
     */
    public static List<Donor> findDonors(BloodRequest req) {
        List<Donor> result = new ArrayList<>();
        for (Donor d : Store.donors()) {
            if (!d.isAvailableAsDonor()) continue;           // skip users who haven't opted in
            if (!evaluateABO_Rh(d.getBloodGroup(), req.getBloodGroup())) continue;
            if (!EligibilityValidator.check90Days(d)) continue;
            if (!sameDistrict(d, req)) continue;
            result.add(d);
        }
        result.sort(Comparator
            .comparing((Donor d) -> d.getName() == null ? "" : d.getName().toLowerCase())
            .thenComparing(User::getId));
        return result;
    }

    /** Pure ABO/Rh medical compatibility check. */
    public static boolean evaluateABO_Rh(BloodGroup donor, BloodGroup recipient) {
        return donor.canDonateTo(recipient);
    }

    /** Locality rule: a donor and a request must be in the same district. */
    public static boolean sameDistrict(Donor donor, BloodRequest req) {
        String donorDistrict = donor.getDistrict();
        String requestDistrict = req.getDistrict();
        return donorDistrict != null && requestDistrict != null
                && donorDistrict.equalsIgnoreCase(requestDistrict);
    }
}
````

### `src/redgrid/service/Store.java`

_Lines: 330 · Bytes: 14203_

````java
package redgrid.service;

import redgrid.model.*;
import redgrid.persistence.FilePersistenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * Central in-memory registry of every RedGrid entity, backed by the
 * FilePersistenceManager. The UI always reads from / mutates through here.
 */
public final class Store {

    // Copy-on-write lists: the alert dispatcher thread reads them while the
    // EDT adds users/requests, so iteration must never throw CME.
    private static final List<User> users = new CopyOnWriteArrayList<>();
    private static final List<BloodRequest> requests = new CopyOnWriteArrayList<>();
    private static final List<DonationRecord> records = new CopyOnWriteArrayList<>();

    private static int nextUserId = 1;
    private static int nextRequestId = 1;
    private static int nextRecordId = 1;

    private static final Pattern PHONE = Pattern.compile("^01[3-9]\\d{8}$");

    static {
        load();
        FilePersistenceManager.subscribe(Store::reload);
    }

    private Store() {}

    // ---------- boot ----------

    public static synchronized void reload() {
        List<User> loadedUsers = (List<User>) (List<?>) FilePersistenceManager.read("users.txt");
        List<BloodRequest> loadedReq = (List<BloodRequest>) (List<?>) FilePersistenceManager.read("requests.txt");
        List<DonationRecord> loadedRec = (List<DonationRecord>) (List<?>) FilePersistenceManager.read("records.txt");
        users.clear();
        users.addAll(loadedUsers);
        requests.clear();
        requests.addAll(loadedReq);
        records.clear();
        records.addAll(loadedRec);
        bumpCounters();
    }

    @SuppressWarnings("unchecked")
    private static void load() {
        List<User> loadedUsers = (List<User>) (List<?>) FilePersistenceManager.read("users.txt");
        users.addAll(loadedUsers);
        List<BloodRequest> loadedReq = (List<BloodRequest>) (List<?>) FilePersistenceManager.read("requests.txt");
        requests.addAll(loadedReq);
        List<DonationRecord> loadedRec = (List<DonationRecord>) (List<?>) FilePersistenceManager.read("records.txt");
        records.addAll(loadedRec);
        bumpCounters();
        if (users.stream().noneMatch(u -> u.getRole() == User.Role.ADMIN)) seedAdmin();
    }

    private static void bumpCounters() {
        nextUserId = maxSequence(users.stream().map(User::getId).toList(), "U-") + 1;
        nextRequestId = maxSequence(requests.stream().map(BloodRequest::getId).toList(), "RQ-") + 1;
        nextRecordId = maxSequence(records.stream().map(DonationRecord::getId).toList(), "DN-") + 1;
    }

    /** Highest numeric suffix among ids that start with {@code prefix} (0 when none). */
    private static int maxSequence(List<String> ids, String prefix) {
        int max = 0;
        for (String id : ids) {
            if (id == null || !id.startsWith(prefix)) continue;
            try {
                max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
            } catch (NumberFormatException ignored) {
                // malformed id — just skip it rather than crash the loader
            }
        }
        return max;
    }

    /** Built-in administrator so the admin console is reachable on first run. */
    private static void seedAdmin() {
        Admin a = new Admin("A-0001", "System Admin", "01700000000", "admin", "Dhaka");
        a.setLocation(new GeoPoint(23.7259, 90.3973));
        users.add(a);
        saveUsers();
    }

    // ---------- persistence ----------

    public static void saveUsers()    { FilePersistenceManager.write("users.txt", users); }
    public static void saveRequests() { FilePersistenceManager.write("requests.txt", requests); }
    public static void saveRecords()  { FilePersistenceManager.write("records.txt", records); }
    public static void saveAll()      { saveUsers(); saveRequests(); saveRecords(); }

    // ---------- users ----------

    public static List<User> getUsers()      { return Collections.unmodifiableList(users); }
    public static List<BloodRequest> getRequests() { return Collections.unmodifiableList(requests); }
    public static List<DonationRecord> getRecords() { return Collections.unmodifiableList(records); }

    public static List<Donor> donors() {
        List<Donor> list = new ArrayList<>();
        for (User u : users) if (u instanceof Donor d) list.add(d);
        return list;
    }

    public static Donor findDonor(String id) {
        for (User u : users) if (u.getId().equals(id) && u instanceof Donor d) return d;
        return null;
    }

    public static User findById(String id) {
        for (User u : users) if (u.getId().equals(id)) return u;
        return null;
    }

    /** Donors who accepted this request, in the order they responded. */
    public static List<Donor> acceptedDonors(BloodRequest req) {
        List<Donor> result = new ArrayList<>();
        for (String id : req.acceptedDonorIds()) {
            Donor d = findDonor(id);
            if (d != null) result.add(d);
        }
        return result;
    }

    // ---------- validation ----------

    /** Bangladeshi mobile pattern 01[3-9] + 8 digits. */
    public static boolean validPhone(String phone) {
        return phone != null && PHONE.matcher(phone).matches();
    }

    /** Registers a donor or recipient account (no location yet — set from the profile). */
    public static String registerUser(String name, String phone, String password,
                                      BloodGroup group, User.Role role) {
        String err = validate(name, phone, password);
        if (err != null) return err;
        if (phoneTaken(phone)) return "This phone number is already registered.";
        String id = nextId("U");
        User account = role == User.Role.RECIPIENT
                ? new Recipient(id, name.trim(), phone, password, "—", group)
                : new Donor(id, name.trim(), phone, password, "—", group);
        // New donors are available by default; they can still opt out in Profile.
        if (account instanceof Donor d) d.setAvailableAsDonor(true);
        users.add(account);
        saveUsers();
        return null;
    }

    private static String validate(String name, String phone, String password) {
        if (name == null || name.isBlank()) return "Name is required.";
        if (!validPhone(phone)) return "Phone must be a valid BD number (e.g. 01712345678).";
        if (password == null || password.length() < 4) return "Password must be at least 4 characters.";
        return null;
    }

    private static boolean phoneTaken(String phone) {
        return users.stream().anyMatch(u -> u.getPhone().equals(phone));
    }

    /** True when another account (not {@code ownerId}) already uses this phone. */
    public static boolean phoneTakenByOther(String phone, String ownerId) {
        return users.stream().anyMatch(u -> u.getPhone().equals(phone) && !u.getId().equals(ownerId));
    }

    private static String nextId(String prefix) {
        return String.format("%s-%04d", prefix, nextUserId++);
    }

    private static String nextRequestId() {
        return String.format("RQ-%04d", nextRequestId++);
    }

    private static String nextRecordId() {
        return String.format("DN-%04d", nextRecordId++);
    }

    // ---------- auth ----------

    /** True when an account with this id or phone exists (for a clearer login error). */
    public static boolean accountExists(String idOrPhone) {
        if (idOrPhone == null || idOrPhone.isBlank()) return false;
        for (User u : users) {
            if (u.getId().equalsIgnoreCase(idOrPhone) || u.getPhone().equals(idOrPhone)) return true;
        }
        return false;
    }

    /** Verifies credentials and returns the account, or null on failure. */
    public static User verifyCredentials(String idOrPhone, String password) {
        for (User u : users) {
            if ((u.getId().equalsIgnoreCase(idOrPhone) || u.getPhone().equals(idOrPhone))
                    && u.checkPassword(password)) {
                return u;
            }
        }
        return null;
    }

    // ---------- requests ----------

    /** Creates a request, runs the matching engine and seeds donor alerts. */
    public static BloodRequest createRequest(User requester, BloodGroup group, int bags,
                                             LocationCatalog.Place place, boolean urgent) {
        BloodRequest req = new BloodRequest(nextRequestId(), requester, group, bags,
                place.name(), place.district(), place.geo(), urgent);
        List<Donor> matches = MatchingEngine.findDonors(req);
        for (Donor d : matches) {
            if (d.getId().equals(requester.getId())) continue; // never alert the requester
            req.addAlertedDonor(d.getId());
        }
        requests.add(req);
        saveRequests();
        return req;
    }

    /** Creates a request with cascading address, runs matching engine and alerts donors. */
    public static BloodRequest createRequest(User requester, BloodGroup group, int bags,
                                             redgrid.model.location.Address addr,
                                             GeoPoint geo, boolean urgent) {
        String hospital = addr.getHospitalOrDetail().isEmpty() ? "Hospital" : addr.getHospitalOrDetail();
        BloodRequest req = new BloodRequest(nextRequestId(), requester, group, bags,
                hospital, addr.getDistrict(), geo, addr, urgent);
        List<Donor> matches = MatchingEngine.findDonors(req);
        for (Donor d : matches) {
            if (d.getId().equals(requester.getId())) continue;
            req.addAlertedDonor(d.getId());
        }
        requests.add(req);
        saveRequests();
        return req;
    }

    /** Lets a recipient close (cancel) their own open request. */
    public static String closeRequest(BloodRequest req, User byUser) {
        if (!req.getRecipientId().equals(byUser.getId()))
            return "You can only close your own requests.";
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is already " + req.getStatus().name().toLowerCase() + ".";
        req.setStatus(BloodRequest.Status.CLOSED);
        saveRequests();
        return null;
    }

    /** Lets any administrator close an open request (stale or no longer needed). */
    public static String adminCloseRequest(BloodRequest req) {
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is already " + req.getStatus().name().toLowerCase() + ".";
        req.setStatus(BloodRequest.Status.CLOSED);
        saveRequests();
        return null;
    }

    /** Removes a non-admin account from the registry. */
    public static String removeAccount(User target) {
        if (target instanceof Admin)
            return "Administrator accounts cannot be removed.";
        users.removeIf(u -> u.getId().equals(target.getId()));
        saveUsers();
        return null;
    }

    /**
     * Seeds alerts on every OPEN request for a donor who is only now eligible
     * for them — e.g. they opted in, set a location, or finished their rest
     * period after the request was created. Matching otherwise only runs once,
     * at request-creation time.
     */
    public static void syncAlertsFor(Donor donor) {
        if (!donor.isAvailableAsDonor()) return;
        boolean changed = false;
        for (BloodRequest req : requests) {
            if (req.getStatus() != BloodRequest.Status.OPEN) continue;
            if (req.getRecipientId().equals(donor.getId())) continue;
            if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup())) continue;
            if (!donor.isEligible()) continue;
            if (!MatchingEngine.sameDistrict(donor, req)) continue;
            if (!req.hasAlert(donor.getId())) {
                req.addAlertedDonor(donor.getId());
                changed = true;
            }
        }
        if (changed) saveRequests();
    }

    /**
     * Registers a donor's accept/decline decision. Returns a human-readable
     * error when the acceptance is not allowed (request closed, donor resting,
     * opted out, incompatible or already enough donors), or {@code null} on success.
     */
    public static String setResponse(BloodRequest req, Donor donor, BloodRequest.Response resp) {
        if (resp == BloodRequest.Response.ACCEPTED) {
            String err = validateAcceptance(req, donor);
            if (err != null) return err;
            req.recordResponse(donor.getId(), BloodRequest.Response.ACCEPTED);
            donor.recordDonationToday();
            records.add(new DonationRecord(nextRecordId(), donor, req));
            if (req.acceptedCount() >= req.getBags()) req.setStatus(BloodRequest.Status.FULFILLED);
            saveRecords();
            saveUsers();
            saveRequests();
            return null;
        }
        req.recordResponse(donor.getId(), resp);
        saveRequests();
        return null;
    }

    /** Guards every rule the UI relies on so an accept can never bypass them. */
    private static String validateAcceptance(BloodRequest req, Donor donor) {
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is no longer accepting donors.";
        if (req.responseOf(donor.getId()) == BloodRequest.Response.ACCEPTED)
            return "You have already accepted this request.";
        if (!donor.isAvailableAsDonor())
            return "Enable 'Available as Donor' in your profile before accepting.";
        if (!donor.isEligible())
            return "You are resting (" + donor.daysUntilEligible() + " days left) and cannot donate yet.";
        if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup()))
            return "Your blood group is not compatible with this request.";
        if (req.acceptedCount() >= req.getBags())
            return "This request already has enough donors.";
        return null;
    }
}
````

## Folder: `src/redgrid/ui/`

### `src/redgrid/ui/AddressSelectorPanel.java`

_Lines: 245 · Bytes: 8543_

````java
package redgrid.ui;

import redgrid.model.location.Address;
import redgrid.model.location.District;
import redgrid.model.location.Postcode;
import redgrid.model.location.Union;
import redgrid.model.location.Upazila;
import redgrid.service.LocationDataManager;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Reusable cascading dropdown panel for selecting location:
 * District -> Upazila -> Union -> Postcode -> Hospital / Clinic.
 */
public class AddressSelectorPanel extends JPanel {

    private final JComboBox<Object> districtCombo = new JComboBox<>();
    private final JComboBox<Object> upazilaCombo = new JComboBox<>();
    private final JComboBox<Object> unionCombo = new JComboBox<>();
    private final JComboBox<Object> postcodeCombo = new JComboBox<>();
    private final JTextField hospitalField = Theme.textField();
    private final boolean showHospitalField;

    private static final String PLACEHOLDER_DISTRICT = "Select District";
    private static final String PLACEHOLDER_UPAZILA  = "Select Upazila / Thana";
    private static final String PLACEHOLDER_UNION    = "Select Union / Ward";
    private static final String PLACEHOLDER_POSTCODE = "Select Postcode";

    public AddressSelectorPanel(boolean showHospitalField, String hospitalLabelText) {
        this.showHospitalField = showHospitalField;

        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        setupComboBoxStyles();
        buildUI(hospitalLabelText != null ? hospitalLabelText : "Hospital / Clinic Name");
        initListeners();
        loadDistricts();
    }

    public AddressSelectorPanel(boolean showHospitalField) {
        this(showHospitalField, "Hospital / Clinic Name");
    }

    private void setupComboBoxStyles() {
        styleCombo(districtCombo);
        styleCombo(upazilaCombo);
        styleCombo(unionCombo);
        styleCombo(postcodeCombo);
    }

    private void styleCombo(JComboBox<?> box) {
        Theme.styleComboBox(box);
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private void buildUI(String hospitalLabelText) {
        add(createSectionLabel("District *"));
        add(Box.createVerticalStrut(6));
        add(districtCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Upazila / Thana *"));
        add(Box.createVerticalStrut(6));
        add(upazilaCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Union / Ward (Optional)"));
        add(Box.createVerticalStrut(6));
        add(unionCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Postcode (Optional)"));
        add(Box.createVerticalStrut(6));
        add(postcodeCombo);

        if (showHospitalField) {
            add(Box.createVerticalStrut(14));
            add(createSectionLabel(hospitalLabelText + " *"));
            add(Box.createVerticalStrut(6));
            hospitalField.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(hospitalField);
        }
    }

    private JLabel createSectionLabel(String text) {
        JLabel l = Theme.label(text, Theme.sans(Font.BOLD, 13), Theme.INK);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void initListeners() {
        districtCombo.addActionListener(e -> onDistrictSelected());
        upazilaCombo.addActionListener(e -> onUpazilaSelected());
    }

    private void loadDistricts() {
        districtCombo.removeAllItems();
        districtCombo.addItem(PLACEHOLDER_DISTRICT);
        List<District> list = LocationDataManager.getInstance().getDistricts();
        for (District d : list) {
            districtCombo.addItem(d);
        }
        districtCombo.setSelectedIndex(0);
        resetUpazilas();
    }

    private void resetUpazilas() {
        upazilaCombo.removeAllItems();
        upazilaCombo.addItem(PLACEHOLDER_UPAZILA);
        upazilaCombo.setSelectedIndex(0);
        resetUnions();
        resetPostcodes();
    }

    private void resetUnions() {
        unionCombo.removeAllItems();
        unionCombo.addItem(PLACEHOLDER_UNION);
        unionCombo.setSelectedIndex(0);
    }

    private void resetPostcodes() {
        postcodeCombo.removeAllItems();
        postcodeCombo.addItem(PLACEHOLDER_POSTCODE);
        postcodeCombo.setSelectedIndex(0);
    }

    private void onDistrictSelected() {
        Object item = districtCombo.getSelectedItem();
        resetUpazilas();

        if (item instanceof District selected) {
            List<Upazila> upazilas = LocationDataManager.getInstance().getUpazilas(selected.getId());
            for (Upazila u : upazilas) {
                upazilaCombo.addItem(u);
            }
            loadPostcodes(selected.getId(), null);
        }
    }

    private void onUpazilaSelected() {
        Object item = upazilaCombo.getSelectedItem();
        resetUnions();
        resetPostcodes();

        District selectedDistrict = getSelectedDistrict();
        String distId = selectedDistrict != null ? selectedDistrict.getId() : null;

        if (item instanceof Upazila selectedUpazila) {
            List<Union> unions = LocationDataManager.getInstance().getUnions(selectedUpazila.getId());
            for (Union u : unions) {
                unionCombo.addItem(u);
            }
            loadPostcodes(distId, selectedUpazila.getId());
        } else if (distId != null) {
            loadPostcodes(distId, null);
        }
    }

    private void loadPostcodes(String districtId, String upazilaId) {
        postcodeCombo.removeAllItems();
        postcodeCombo.addItem(PLACEHOLDER_POSTCODE);
        List<Postcode> list = LocationDataManager.getInstance().getPostcodes(districtId, upazilaId);
        for (Postcode p : list) {
            postcodeCombo.addItem(p);
        }
        postcodeCombo.setSelectedIndex(0);
    }

    /** Preselects a saved address (best effort by display name / postcode code). */
    public void setSelectedAddress(Address address) {
        if (address == null) return;
        selectByName(districtCombo, address.getDistrict());
        selectByName(upazilaCombo, address.getUpazila());
        selectByName(unionCombo, address.getUnion());
        selectPostcode(address.getPostcode());
        if (showHospitalField) hospitalField.setText(address.getHospitalOrDetail());
    }

    private void selectByName(JComboBox<Object> box, String name) {
        if (name == null || name.isBlank()) return;
        for (int i = 0; i < box.getItemCount(); i++) {
            Object item = box.getItemAt(i);
            if (item != null && item.toString().equals(name)) {
                box.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectPostcode(String code) {
        if (code == null || code.isBlank()) return;
        for (int i = 0; i < postcodeCombo.getItemCount(); i++) {
            Object item = postcodeCombo.getItemAt(i);
            if (item instanceof Postcode p && p.getCode().equals(code)) {
                postcodeCombo.setSelectedIndex(i);
                return;
            }
        }
    }

    // ---------- Public Getters ----------

    public Address getSelectedAddress() {
        District d = getSelectedDistrict();
        Upazila u = getSelectedUpazila();
        Union un = getSelectedUnion();
        Postcode pc = getSelectedPostcode();

        String distName = d != null ? d.getName() : "";
        String upName = u != null ? u.getName() : "";
        String unionName = un != null ? un.getName() : "";
        String pcCode = pc != null ? pc.getCode() : "";
        String detail = showHospitalField ? hospitalField.getText().trim() : "";

        return new Address(distName, upName, unionName, pcCode, detail);
    }

    public District getSelectedDistrict() {
        Object item = districtCombo.getSelectedItem();
        return (item instanceof District) ? (District) item : null;
    }

    public Upazila getSelectedUpazila() {
        Object item = upazilaCombo.getSelectedItem();
        return (item instanceof Upazila) ? (Upazila) item : null;
    }

    public Union getSelectedUnion() {
        Object item = unionCombo.getSelectedItem();
        return (item instanceof Union) ? (Union) item : null;
    }

    public Postcode getSelectedPostcode() {
        Object item = postcodeCombo.getSelectedItem();
        return (item instanceof Postcode) ? (Postcode) item : null;
    }

    public JTextField getHospitalField() {
        return hospitalField;
    }
}
````

### `src/redgrid/ui/AdminConsole.java`

_Lines: 149 · Bytes: 6330_

````java
package redgrid.ui;

import redgrid.model.*;
import redgrid.service.Store;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/**
 * Admin console: registry audit (users), request monitor, and donation log
 * in deck-styled tables with mono headers. Requests can be closed and
 * non-admin accounts removed from here.
 */
public class AdminConsole extends JFrame {

    public AdminConsole(Admin me) {
        super("RedGrid — Admin Console");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 680);
        setMinimumSize(new Dimension(880, 600));
        setLocationRelativeTo(null);

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());

        JComponent tabs = TabStrip.build(
            new String[]{"User registry", "Emergency requests", "Donation log"},
            new JComponent[]{registryAudit(), requestMonitor(), donationLog()},
            ThemeKits.brandTitle("Admin console"),
            ThemeKits.userArea(me.getName(), me.getId(), () -> { dispose(); new LoginFrame(); }));

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
        setVisible(true);
    }

    private JPanel registryAudit() {
        String[] cols = {"ID", "Name", "Phone", "District", "Role", "Blood group", "Status"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (User u : Store.getUsers()) {
            String group = "—", status = "—";
            if (u instanceof Donor d) {
                group = d.getBloodGroup().label();
                status = d.eligibilityText();
            } else if (u instanceof Recipient r) {
                group = r.getBloodGroup().label();
            }
            rows.add(new String[]{u.getId(), u.getName(), u.getPhone(),
                    u.getDistrict(), u.getRole().name(), group, status});
        }
        DefaultTableModel model = readOnlyModel(rows, cols);
        JTable table = styledTable(model);

        JButton remove = Theme.button("Remove Selected Account", false);
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { ThemeKits.error(this, "Select an account to remove."); return; }
            String id = String.valueOf(table.getValueAt(row, 0));
            User target = Store.findById(id);
            if (target == null) { model.removeRow(row); return; }
            int ok = JOptionPane.showConfirmDialog(this,
                "Remove " + target.getName() + " (" + id + ")?",
                "Confirm removal", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ok != JOptionPane.YES_OPTION) return;
            String err = Store.removeAccount(target);
            if (err != null) { ThemeKits.error(this, err); return; }
            model.removeRow(row);
        });

        return wrapTable(table, actionRow(remove));
    }

    private JPanel requestMonitor() {
        String[] cols = {"ID", "Group", "Bags", "Hospital", "District", "Urgent",
                         "Accepted", "Alerted", "Status"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (BloodRequest r : Store.getRequests()) {
            rows.add(new String[]{r.getId(), r.getBloodGroup().label(),
                    String.valueOf(r.getBags()), r.getHospital(), r.getDistrict(),
                    r.isUrgent() ? "YES" : "no",
                    r.acceptedCount() + "/" + r.getBags(),
                    String.valueOf(r.alertedCount()),
                    r.getStatus().name()});
        }
        DefaultTableModel model = readOnlyModel(rows, cols);
        JTable table = styledTable(model);

        JButton close = Theme.button("Close Selected Request", false);
        close.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { ThemeKits.error(this, "Select a request to close."); return; }
            String id = String.valueOf(table.getValueAt(row, 0));
            BloodRequest req = null;
            for (BloodRequest r : Store.getRequests()) if (r.getId().equals(id)) { req = r; break; }
            if (req == null) { model.removeRow(row); return; }
            String err = Store.adminCloseRequest(req);
            if (err != null) { ThemeKits.error(this, err); return; }
            model.setValueAt(req.getStatus().name(), row, 8);
        });

        return wrapTable(table, actionRow(close));
    }

    private JPanel donationLog() {
        String[] cols = {"ID", "Donor", "Recipient", "Group", "Hospital", "District", "Date"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (DonationRecord d : Store.getRecords()) {
            rows.add(new String[]{d.getId(), d.getDonorName(), d.getRecipientName(),
                    d.getBloodGroup().label(), d.getHospital(), d.getDistrict(),
                    d.getDate().toString()});
        }
        JTable table = styledTable(readOnlyModel(rows, cols));
        table.setEnabled(false);
        return wrapTable(table, null);
    }

    private DefaultTableModel readOnlyModel(java.util.List<String[]> rows, String[] cols) {
        return new DefaultTableModel(rows.toArray(new String[0][]), cols) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    private JTable styledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        Theme.styleTable(table);
        table.setRowSelectionAllowed(true);
        return table;
    }

    private JPanel actionRow(JButton button) {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 10));
        footer.setOpaque(false);
        footer.add(button);
        return footer;
    }

    private JPanel wrapTable(JTable table, JComponent footer) {
        JPanel panel = Theme.panel(Theme.BG);
        panel.setLayout(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));
        JScrollPane scroll = new JScrollPane(table);
        Theme.hideVerticalScroll(scroll);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        panel.add(scroll, BorderLayout.CENTER);
        if (footer != null) panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }
}
````

### `src/redgrid/ui/Dashboard.java`

_Lines: 971 · Bytes: 45179_

````java
package redgrid.ui;

import redgrid.model.*;
import redgrid.service.AlertDispatcher;
import redgrid.service.MatchingEngine;
import redgrid.service.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Unified member dashboard — one account can both file emergency requests
 * and receive donor alerts. Tabs: overview (cooldown + alerts + contact
 * exchange), blood request, and profile with district-level address.
 */
public class Dashboard extends JFrame {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM d, yyyy");
    private static final DateTimeFormatter FMT_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm");

    private User me;
    /** Non-null only when this account is a Donor; recipients get no alerts. */
    private Donor donor;
    private final JLabel statDonorStatus = Theme.label("", Theme.sans(Font.BOLD, 16), Theme.INK);
    private final JLabel statDonorSubtitle = Theme.label("", Theme.mono(11), Theme.MUTED);
    private final JLabel statAlertCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.ACCENT);
    private final JLabel statAcceptedDonorCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.ACCENT);
    private final JLabel statReqCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.INK);
    private final JLabel statReqSubtitle = Theme.label("No active requests", Theme.mono(11), Theme.MUTED);

    private final DefaultListModel<String> myRequests = new DefaultListModel<>();
    private final java.util.Map<String, BloodRequest> myReqById = new java.util.LinkedHashMap<>();
    private final DefaultListModel<String> alertLog = new DefaultListModel<>();
    private final DefaultListModel<String> pendingModel = new DefaultListModel<>();
    private final java.util.Map<String, BloodRequest> pendingById = new java.util.LinkedHashMap<>();
    private final JList<String> pendingList = new JList<>(pendingModel);
    private final JList<String> myReqList = new JList<>(myRequests);
    private final JList<String> historyList = new JList<>(alertLog);
    private final DefaultListModel<String> myAcceptedDonors = new DefaultListModel<>();
    private final DefaultListModel<String> patientContacts = new DefaultListModel<>();
    private final JList<String> myAcceptedDonorsList = new JList<>(myAcceptedDonors);
    private final JList<String> patientContactsList = new JList<>(patientContacts);
    private javax.swing.Timer liveRefresh;
    private String lastDataSignature = "";

    public Dashboard(User me) {
        super("RedGrid — Dashboard");
        this.me = me;
        this.donor = me instanceof Donor d ? d : null;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1020, 700);
        setMinimumSize(new Dimension(1000, 620));
        setLocationRelativeTo(null);

        Runnable logout = () -> {
            stopLiveRefresh();
            if (donor != null) AlertDispatcher.removeObserver(donor);
            dispose();
            new LoginFrame();
        };
        JComponent tabs = TabStrip.build(
            new String[]{"Overview", "Blood Request", "Profile"},
            new JComponent[]{overviewTab(), requestTab(), profileTab()},
            ThemeKits.brandTitle(null),
            ThemeKits.userArea(me.getName(), me.getId(), logout));

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
        installDeselectOnBlank(root);
        refreshStatus();
        refreshRequests();
        if (donor != null) Store.syncAlertsFor(donor);
        refreshAlerts();
        setVisible(true);

        // in-app alert refresh: dispatcher thread nudges the list while logged in
        if (donor != null) {
            AlertDispatcher.notifyObserver(donor, r -> SwingUtilities.invokeLater(this::refreshAlerts));
            AlertDispatcher.start();
        }

        // Live refresh for every role. Previously only donors refreshed; a
        // recipient sat on (0/2) until they acted. Rebuild only on real change.
        lastDataSignature = dataSignature();
        liveRefresh = new javax.swing.Timer(2000, e -> {
            String sig = dataSignature();
            if (sig.equals(lastDataSignature)) return;
            lastDataSignature = sig;
            reloadIdentity();
            refreshStatus();
            refreshRequests();
            if (donor != null) refreshAlerts();
        });
        liveRefresh.start();

        // unregister on close so a disposed dashboard is never refreshed again
        WindowAdapter unregister = new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { stopLiveRefresh(); }
            @Override public void windowClosed(WindowEvent e)  { stopLiveRefresh(); }
        };
        addWindowListener(unregister);
    }

    private void stopLiveRefresh() {
        if (liveRefresh != null) liveRefresh.stop();
        if (donor != null) AlertDispatcher.removeObserver(donor);
    }

    /** Cheap fingerprint of request/user state so the live timer rebuilds only on real change. */
    private String dataSignature() {
        StringBuilder sb = new StringBuilder();
        for (BloodRequest r : Store.getRequests()) {
            sb.append(r.getId()).append('|').append(r.getStatus()).append('|')
              .append(r.acceptedCount()).append('|').append(r.alertedCount()).append('|');
            for (java.util.Map.Entry<String, BloodRequest.Response> e : r.responsesSnapshot().entrySet())
                sb.append(e.getKey()).append(':').append(e.getValue()).append(',');
            sb.append(';');
        }
        for (User u : Store.getUsers())
            sb.append(u.getId()).append(':').append(u.getName()).append(':')
              .append(u.getPhone()).append(':').append(u.getDistrict()).append(',');
        return sb.toString();
    }

    /**
     * Re-resolves this account from the Store. A sync reload replaces every
     * user object, so the dashboard must not keep writing to the old instance.
     */
    private void reloadIdentity() {
        User fresh = Store.findById(me.getId());
        if (fresh == null) return;
        me = fresh;
        donor = fresh instanceof Donor d ? d : null;
    }

    /** Blood group shared by donor and recipient accounts. */
    private BloodGroup myBloodGroup() {
        return donor != null ? donor.getBloodGroup() : ((Recipient) me).getBloodGroup();
    }

    private void setMyBloodGroup(BloodGroup group) {
        if (donor != null) donor.setBloodGroup(group);
        else ((Recipient) me).setBloodGroup(group);
    }

    // ---------- overview ----------

    private JPanel createMetricCard(String kicker, JComponent primary, JComponent secondary) {
        JPanel card = Theme.panel(Theme.SURFACE);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(16, 18, 16, 18)));
        card.add(Theme.kicker(kicker));
        card.add(Box.createVerticalStrut(10));
        primary.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(primary);
        card.add(Box.createVerticalStrut(4));
        secondary.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(secondary);
        return card;
    }

    private JPanel overviewTab() {
        JPanel body = Theme.panel(Theme.BG);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(24, 48, 32, 48));

        // 1. Top Metric Cards (3 columns)
        JPanel statsGrid = Theme.panel(Theme.BG);
        statsGrid.setLayout(new GridLayout(1, 3, 16, 0));
        statsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        statsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 115));

        JPanel profileCard = createMetricCard(
                donor != null ? "DONOR PROFILE" : "RECIPIENT PROFILE",
                statDonorStatus, statDonorSubtitle);
        JPanel middleCard = donor != null
                ? createMetricCard("ACTIVE ALERTS IN YOUR DISTRICT", statAlertCount,
                        Theme.label("Matching donors in your district", Theme.mono(11), Theme.MUTED))
                : createMetricCard("DONORS COMING TO HELP", statAcceptedDonorCount,
                        Theme.label("Accepted your requests", Theme.mono(11), Theme.MUTED));
        JPanel reqCountCard = createMetricCard("MY BLOOD REQUESTS", statReqCount, statReqSubtitle);

        statsGrid.add(profileCard);
        statsGrid.add(middleCard);
        statsGrid.add(reqCountCard);

        body.add(statsGrid);
        body.add(Box.createVerticalStrut(20));

        // 2. Urgent Live Alerts Section
        JPanel alertsCard = ThemeKits.card("EMERGENCY REQUESTS IN YOUR DISTRICT");
        alertsCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        pendingList.setFont(Theme.mono(12));
        pendingList.setBackground(Theme.SURFACE);
        pendingList.setForeground(Theme.INK);
        pendingList.setSelectionBackground(Theme.ACCENT_SOFT);
        pendingList.setSelectionForeground(Theme.INK);
        pendingList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scrollAlerts = new JScrollPane(pendingList);
        Theme.hideVerticalScroll(scrollAlerts);
        scrollAlerts.setPreferredSize(new Dimension(760, 115));
        scrollAlerts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        scrollAlerts.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(scrollAlerts);

        JPanel alertActionRow = Theme.panel(Theme.SURFACE);
        alertActionRow.setLayout(new FlowLayout(FlowLayout.LEFT, 12, 0));
        alertActionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton acceptBtn = Theme.button("Accept Selected", true);
        acceptBtn.setPreferredSize(new Dimension(160, 38));
        acceptBtn.addActionListener(e -> actOnSelected(true));
        alertActionRow.add(acceptBtn);
        JButton declineBtn = Theme.button("Decline", false);
        declineBtn.setPreferredSize(new Dimension(110, 38));
        declineBtn.addActionListener(e -> actOnSelected(false));
        alertActionRow.add(declineBtn);
        JLabel alertHelp = Theme.label("Select a request above to respond as a donor.", Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        alertActionRow.add(alertHelp);

        alertsCard.add(scrollAlerts);
        alertsCard.add(Box.createVerticalStrut(12));
        alertsCard.add(alertActionRow);

        if (donor != null) {
            body.add(alertsCard);
            body.add(Box.createVerticalStrut(20));
        }

        // 3. Two Column Section (My Posted Requests + Activity / Cooldown)
        JPanel twoCol = Theme.panel(Theme.BG);
        twoCol.setLayout(new GridLayout(1, donor != null ? 2 : 1, 16, 0));
        twoCol.setAlignmentX(Component.LEFT_ALIGNMENT);
        twoCol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));

        // Left Col: My Requests
        JPanel myReqCard = ThemeKits.card("MY POSTED REQUESTS");
        myReqList.setFont(Theme.mono(12));
        myReqList.setBackground(Theme.SURFACE);
        myReqList.setForeground(Theme.INK);
        myReqList.setSelectionBackground(Theme.ACCENT_SOFT);
        myReqList.setSelectionForeground(Theme.INK);
        JScrollPane myReqScroll = new JScrollPane(myReqList);
        Theme.hideVerticalScroll(myReqScroll);
        myReqScroll.setPreferredSize(new Dimension(360, 140));
        myReqScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(myReqScroll);
        myReqCard.add(myReqScroll);
        myReqCard.add(Box.createVerticalStrut(10));
        JButton closeBtn = Theme.button("Close Selected Request", false);
        closeBtn.addActionListener(e -> closeSelectedRequest());
        myReqCard.add(closeBtn);

        // Right Col: Activity / Cooldown History
        JPanel historyCard = ThemeKits.card("ACTIVITY & DONATION LOG");
        historyList.setFont(Theme.mono(12));
        historyList.setBackground(Theme.SURFACE);
        historyList.setForeground(Theme.INK);
        historyList.setSelectionBackground(Theme.ACCENT_SOFT);
        historyList.setSelectionForeground(Theme.INK);
        JScrollPane histScroll = new JScrollPane(historyList);
        Theme.hideVerticalScroll(histScroll);
        histScroll.setPreferredSize(new Dimension(360, 140));
        histScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(histScroll);
        historyCard.add(histScroll);

        twoCol.add(myReqCard);
        if (donor != null) twoCol.add(historyCard);

        body.add(twoCol);
        body.add(Box.createVerticalStrut(20));

        // 4. Contact exchange: donors see the patient, recipients see their donors.
        if (donor != null) {
            body.add(patientContactCard());
            body.add(Box.createVerticalStrut(20));
        }
        body.add(acceptedDonorContactCard());
        body.add(Box.createVerticalStrut(20));

        return wrapTab(body);
    }

    /** Read-only card listing the donors who accepted the current user's requests. */
    private JPanel acceptedDonorContactCard() {
        JPanel card = ThemeKits.card("DONORS COMING TO HELP — CONTACT");
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        styleContactList(myAcceptedDonorsList);
        JScrollPane scroll = new JScrollPane(myAcceptedDonorsList);
        Theme.hideVerticalScroll(scroll);
        scroll.setPreferredSize(new Dimension(760, 105));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        forwardMouseWheel(scroll);
        card.add(scroll);
        card.add(Box.createVerticalStrut(8));
        JLabel help = Theme.label("Name, phone and address of each accepted donor appear here.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        help.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(help);
        return card;
    }

    /** Read-only card listing the patients whose requests the current donor accepted. */
    private JPanel patientContactCard() {
        JPanel card = ThemeKits.card("PATIENTS YOU ACCEPTED — CONTACT");
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        styleContactList(patientContactsList);
        JScrollPane scroll = new JScrollPane(patientContactsList);
        Theme.hideVerticalScroll(scroll);
        scroll.setPreferredSize(new Dimension(760, 105));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        forwardMouseWheel(scroll);
        card.add(scroll);
        card.add(Box.createVerticalStrut(8));
        JLabel help = Theme.label("Call the patient's attendant to coordinate your arrival.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        help.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(help);
        return card;
    }

    private void styleContactList(JList<String> list) {
        list.setFont(Theme.mono(12));
        list.setBackground(Theme.SURFACE);
        list.setForeground(Theme.INK);
        list.setSelectionBackground(Theme.ACCENT_SOFT);
        list.setSelectionForeground(Theme.INK);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    }

    private void forwardMouseWheel(JScrollPane childScroll) {
        childScroll.addMouseWheelListener(e -> {
            JScrollPane parent = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, childScroll);
            if (parent != null) {
                // If child cannot scroll further in that direction, dispatch to parent scrollpane
                JScrollBar bar = childScroll.getVerticalScrollBar();
                int val = bar.getValue();
                int min = bar.getMinimum();
                int max = bar.getMaximum() - bar.getVisibleAmount();
                if ((e.getWheelRotation() < 0 && val <= min) || (e.getWheelRotation() > 0 && val >= max)) {
                    parent.dispatchEvent(SwingUtilities.convertMouseEvent(childScroll, e, parent));
                }
            }
        });
    }

    private void refreshStatus() {
        reloadIdentity();
        if (donor == null) {
            statDonorStatus.setText(myBloodGroup().label() + " · Recipient Account");
            statDonorStatus.setForeground(Theme.INK);
            statDonorSubtitle.setText("Post blood requests from the Blood Request tab");
            return;
        }
        if (!donor.isAvailableAsDonor()) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Alerts Disabled");
            statDonorStatus.setForeground(Theme.DIM);
            statDonorSubtitle.setText("Enable donor alerts in Profile");
            return;
        }

        if (donor.getDistrict() == null || donor.getDistrict().isBlank()
                || "—".equals(donor.getDistrict())) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · District Needed");
            statDonorStatus.setForeground(Theme.ACCENT);
            statDonorSubtitle.setText("Set your district in Profile");
            return;
        }

        if (donor.isEligible()) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Eligible to Donate");
            statDonorStatus.setForeground(Theme.SUCCESS);
            statDonorSubtitle.setText(donor.getLastDonation() == null
                ? "Ready for emergency calls"
                : "Last donated " + FMT.format(donor.getLastDonation()));
        } else {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Resting (" + donor.daysUntilEligible() + "d left)");
            statDonorStatus.setForeground(Theme.ACCENT);
            statDonorSubtitle.setText("90-day recovery active · " + donor.getDistrict());
        }
    }

    /** Shared by the profile preview and its post-save refresh. */
    private void updateProfileStatusLabels(JLabel pStatus, JLabel pDonorStatus) {
        if (donor == null) {
            pStatus.setText("Account Type:  Recipient (blood requester)");
            pStatus.setForeground(Theme.INK);
            pDonorStatus.setText("Donor Alerts:  Recipient accounts do not receive alerts");
            pDonorStatus.setForeground(Theme.DIM);
            return;
        }
        if (!donor.isAvailableAsDonor()) {
            pStatus.setText("Donation Status:  Donor mode off");
            pStatus.setForeground(Theme.DIM);
        } else {
            pStatus.setText("Donation Status:  " + (donor.isEligible()
                ? "Eligible to Donate"
                : "Cooldown (" + donor.daysUntilEligible() + " days left)"));
            pStatus.setForeground(donor.isEligible() ? Theme.SUCCESS : Theme.ACCENT);
        }
        pDonorStatus.setText(donor.isAvailableAsDonor()
            ? "Donor Alerts:  Active — you will receive emergency alerts"
            : "Donor Alerts:  Off — enable in Edit Profile to receive alerts");
        pDonorStatus.setForeground(donor.isAvailableAsDonor() ? Theme.SUCCESS : Theme.DIM);
    }

    private void refreshRequests() {
        reloadIdentity();
        myRequests.clear();
        myReqById.clear();
        int openCount = 0;
        int totalCount = 0;
        for (BloodRequest r : Store.getRequests()) {
            if (!r.getRecipientId().equals(me.getId())) continue;
            totalCount++;
            if (r.getStatus() == BloodRequest.Status.OPEN) openCount++;
            String flag = r.isUrgent() ? "URGENT" : "NORMAL";
            String row = String.format("%s [%s] %s x%d  %s | %s (%d/%d)",
                r.getId(), flag, r.getBloodGroup(), r.getBags(),
                r.getHospital(), r.getStatus(), r.acceptedCount(), r.getBags());
            myRequests.addElement(row);
            myReqById.put(row, r);
        }
        if (myRequests.isEmpty()) {
            myRequests.addElement("No requests posted by you.");
            statReqCount.setText("0");
            statReqSubtitle.setText("No requests posted yet");
        } else {
            statReqCount.setText(String.valueOf(totalCount));
            statReqSubtitle.setText(openCount + " open");
        }
        refreshContacts();
    }

    /** Rebuilds both contact cards: my accepted donors and the patients I accepted. */
    private void refreshContacts() {
        myAcceptedDonors.clear();
        java.util.Set<String> acceptedDonorIds = new java.util.LinkedHashSet<>();
        for (BloodRequest r : Store.getRequests()) {
            if (!r.getRecipientId().equals(me.getId())) continue;
            if (r.getStatus() == BloodRequest.Status.CLOSED) continue;
            for (Donor d : Store.acceptedDonors(r)) {
                acceptedDonorIds.add(d.getId());
                myAcceptedDonors.addElement(String.format("%s  ·  %s  ·  %s  ·  %s",
                    r.getId(), d.getName(), d.getPhone(), contactAddress(d)));
            }
        }
        statAcceptedDonorCount.setText(String.valueOf(acceptedDonorIds.size()));
        if (myAcceptedDonors.isEmpty())
            myAcceptedDonors.addElement("No donor has accepted your requests yet.");

        patientContacts.clear();
        if (donor != null) {
            for (BloodRequest r : Store.getRequests()) {
                if (r.responseOf(donor.getId()) != BloodRequest.Response.ACCEPTED) continue;
                if (r.getStatus() == BloodRequest.Status.CLOSED) continue;
                User patient = Store.findById(r.getRecipientId());
                String phone = patient != null ? patient.getPhone() : "—";
                String addr = r.getFullAddress() != null
                    ? r.getFullAddress().getFormattedAddress()
                    : r.getHospital() + ", " + r.getDistrict();
                patientContacts.addElement(String.format("%s  ·  %s  ·  %s  ·  %s",
                    r.getId(), r.getRecipientName(), phone, addr));
            }
        }
        if (patientContacts.isEmpty())
            patientContacts.addElement("You have not accepted any request yet.");
    }

    private static String contactAddress(Donor d) {
        if (d.getFullAddress() != null && !d.getFullAddress().getFormattedAddress().isBlank())
            return d.getFullAddress().getFormattedAddress();
        String district = d.getDistrict();
        return (district == null || district.isBlank() || "—".equals(district)) ? "—" : district;
    }

    /** Closes the request selected in the recipient's own-request list. */
    private void closeSelectedRequest() {
        reloadIdentity();
        String selected = myReqList.getSelectedValue();
        BloodRequest req = selected == null ? null : myReqById.get(selected);
        if (req == null) {
            ThemeKits.error(this, "Select one of your open requests first.");
            return;
        }
        for (BloodRequest fresh : Store.getRequests()) {
            if (fresh.getId().equals(req.getId())) { req = fresh; break; }
        }
        String err = Store.closeRequest(req, me);
        if (err != null) { ThemeKits.error(this, err); return; }
        refreshRequests();
        ThemeKits.info(this, req.getId() + " closed — donors will no longer see it.");
    }

    // ---------- request tab ----------

    private JPanel requestTab() {
        String[] labels = new String[]{"Select Blood Group", "O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};
        JComboBox<String> group = Theme.comboBox(labels);
        group.setSelectedIndex(0);

        SpinnerNumberModel bagsModel = new SpinnerNumberModel(1, 1, 10, 1);
        JSpinner bags = new JSpinner(bagsModel);
        bags.setFont(Theme.sans(Font.PLAIN, 14));
        bags.setPreferredSize(new Dimension(300, 42));
        bags.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        AddressSelectorPanel addressSelector = new AddressSelectorPanel(true, "Hospital / Clinic Name");

        JCheckBox urgent = new JCheckBox("Urgent (Critical / Emergency requirement)");
        urgent.setFont(Theme.sans(Font.BOLD, 14));
        urgent.setBackground(Theme.SURFACE);
        urgent.setForeground(Theme.ACCENT);
        JButton submit = Theme.button("Broadcast Request", true);
        submit.setPreferredSize(new Dimension(240, 46));

        submit.addActionListener(e -> {
            try {
                reloadIdentity();
                if (group.getSelectedIndex() <= 0) {
                    ThemeKits.error(this, "Please select a valid blood group.");
                    return;
                }

                redgrid.model.location.Address addr = addressSelector.getSelectedAddress();
                if (addr.getDistrict().isEmpty()) {
                    ThemeKits.error(this, "Please select a district.");
                    return;
                }
                if (addr.getUpazila().isEmpty()) {
                    ThemeKits.error(this, "Please select an upazila / thana.");
                    return;
                }
                if (addr.getHospitalOrDetail().isEmpty()) {
                    ThemeKits.error(this, "Please enter the hospital or clinic name.");
                    return;
                }

                BloodGroup bg = BloodGroup.fromLabel((String) group.getSelectedItem());
                int n = (Integer) bags.getValue();
                redgrid.model.location.District d = addressSelector.getSelectedDistrict();
                GeoPoint geo = (d != null && d.getLat() != 0) ? new GeoPoint(d.getLat(), d.getLon()) : me.getLocation();

                BloodRequest req = Store.createRequest(me, bg, n, addr, geo, urgent.isSelected());
                int matched = req.alertedCount();
                ThemeKits.info(this, "Request " + req.getId() + " broadcasted successfully!\nAlerted "
                        + matched + " eligible donor" + (matched == 1 ? "" : "s")
                        + " in " + addr.getDistrict() + ".");
                refreshRequests();
            } catch (Throwable t) {
                // Never fail silently: surface the real reason to the user.
                t.printStackTrace();
                ThemeKits.error(this, "Could not broadcast the request.\n\n"
                        + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        });

        JPanel form = ThemeKits.card("Emergency Blood Request");
        form.add(Theme.label("Specify blood details and patient hospital location accurately.",
                Theme.sans(Font.PLAIN, 14), Theme.MUTED));
        form.add(Box.createVerticalStrut(18));
        ThemeKits.formRow(form, "Blood Group Needed *", group);
        ThemeKits.formRow(form, "Bags Required (1-10) *", bags);
        form.add(Box.createVerticalStrut(8));
        form.add(addressSelector);
        form.add(Box.createVerticalStrut(14));
        form.add(urgent);
        form.add(Box.createVerticalStrut(18));
        form.add(submit);

        JPanel body = Theme.panel(Theme.BG);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        body.add(form);
        body.add(Box.createVerticalGlue());
        return wrapTab(body);
    }

    // ---------- profile tab ----------

    private JPanel profileTab() {
        JPanel container = Theme.panel(Theme.BG);
        CardLayout cardLayout = new CardLayout();
        container.setLayout(cardLayout);

        // --- PREVIEW MODE PANEL ---
        JPanel previewCard = ThemeKits.card("User Profile");

        // Identity Badge + Basic info row (BorderLayout keeps height tight in BoxLayout card)
        JPanel idRow = Theme.panel(Theme.SURFACE);
        idRow.setLayout(new BorderLayout(16, 0));
        idRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        idRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        JLabel bloodBadge = Theme.label(myBloodGroup().label(), Theme.display(Font.BOLD, 32), Theme.ACCENT);
        idRow.add(bloodBadge, BorderLayout.WEST);

        JPanel nameBox = Theme.panel(Theme.SURFACE);
        nameBox.setLayout(new BoxLayout(nameBox, BoxLayout.Y_AXIS));
        nameBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        JLabel nameLabel = Theme.label(me.getName(), Theme.sans(Font.BOLD, 17), Theme.INK);
        JLabel metaLabel = Theme.label("ID: " + me.getId() + "  ·  " + me.getRole(), Theme.mono(12), Theme.DIM);
        nameBox.add(nameLabel);
        nameBox.add(Box.createVerticalStrut(2));
        nameBox.add(metaLabel);
        idRow.add(nameBox, BorderLayout.CENTER);

        previewCard.add(idRow);
        previewCard.add(Box.createVerticalStrut(20));

        // Details list
        JLabel pName = Theme.label("Full Name:  " + me.getName(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pName.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pPhone = Theme.label("Phone Number:  " + me.getPhone(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pPhone.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pBlood = Theme.label("Blood Group:  " + myBloodGroup().label(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pBlood.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pAddress = Theme.label(
            "Registered Location:  " + (me.getFullAddress() != null ? me.getFullAddress().toString() : "No location set yet"),
            Theme.sans(Font.PLAIN, 14), Theme.INK
        );
        pAddress.setAlignmentX(Component.LEFT_ALIGNMENT);
        final JLabel pStatus = Theme.label("", Theme.sans(Font.BOLD, 14), Theme.INK);
        pStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        final JLabel pDonorStatus = Theme.label("", Theme.sans(Font.PLAIN, 13), Theme.DIM);
        pDonorStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        updateProfileStatusLabels(pStatus, pDonorStatus);

        previewCard.add(pName);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pPhone);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pBlood);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pAddress);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pStatus);
        previewCard.add(Box.createVerticalStrut(6));
        previewCard.add(pDonorStatus);
        previewCard.add(Box.createVerticalStrut(22));

        JButton editBtn = Theme.button("Edit Profile", true);
        editBtn.setPreferredSize(new Dimension(140, 42));
        editBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewCard.add(editBtn);

        JPanel previewBody = Theme.panel(Theme.BG);
        previewBody.setLayout(new BoxLayout(previewBody, BoxLayout.Y_AXIS));
        previewBody.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        previewBody.add(previewCard);
        previewBody.add(Box.createVerticalGlue());

        // --- EDIT MODE PANEL ---
        JPanel editCard = ThemeKits.card("Edit Profile");
        editCard.add(Theme.label("Update your personal details and location.", Theme.sans(Font.PLAIN, 13), Theme.MUTED));
        editCard.add(Box.createVerticalStrut(16));

        JTextField nameField = Theme.textField();
        nameField.setText(me.getName());

        JTextField phoneField = Theme.textField();
        phoneField.setText(me.getPhone());

        String[] groups = new String[]{"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};
        JComboBox<String> bloodCombo = Theme.comboBox(groups);
        bloodCombo.setSelectedItem(myBloodGroup().label());

        ThemeKits.formRow(editCard, "Full Name *", nameField);
        ThemeKits.formRow(editCard, "Phone Number *", phoneField);
        ThemeKits.formRow(editCard, "Blood Group *", bloodCombo);

        // Donor opt-in checkbox — donors only
        final JCheckBox donorToggle = donor != null
            ? new JCheckBox("Available as Donor — receive emergency blood requests near me")
            : null;
        if (donorToggle != null) {
            donorToggle.setFont(Theme.sans(Font.BOLD, 13));
            donorToggle.setBackground(Theme.SURFACE);
            donorToggle.setForeground(Theme.INK);
            donorToggle.setAlignmentX(Component.LEFT_ALIGNMENT);
            donorToggle.setSelected(donor.isAvailableAsDonor());
            editCard.add(Box.createVerticalStrut(8));
            editCard.add(donorToggle);
        }

        editCard.add(Box.createVerticalStrut(6));
        AddressSelectorPanel addressSelector = new AddressSelectorPanel(false);
        editCard.add(addressSelector);
        editCard.add(Box.createVerticalStrut(20));

        JButton saveBtn = Theme.button("Save Changes", true);
        saveBtn.setPreferredSize(new Dimension(150, 42));

        JButton cancelBtn = Theme.button("Cancel", false);
        cancelBtn.setPreferredSize(new Dimension(120, 42));

        JPanel btnRow = Theme.panel(Theme.SURFACE);
        btnRow.setLayout(new FlowLayout(FlowLayout.LEFT, 12, 0));
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRow.add(saveBtn);
        btnRow.add(cancelBtn);
        editCard.add(btnRow);

        JPanel editBody = Theme.panel(Theme.BG);
        editBody.setLayout(new BoxLayout(editBody, BoxLayout.Y_AXIS));
        editBody.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        editBody.add(editCard);
        editBody.add(Box.createVerticalGlue());

        // Switch to Edit Mode
        editBtn.addActionListener(e -> {
            reloadIdentity();
            nameField.setText(me.getName());
            phoneField.setText(me.getPhone());
            bloodCombo.setSelectedItem(myBloodGroup().label());
            if (donorToggle != null) donorToggle.setSelected(donor.isAvailableAsDonor());
            if (me.getFullAddress() != null) addressSelector.setSelectedAddress(me.getFullAddress());
            cardLayout.show(container, "edit");
        });

        // Cancel
        cancelBtn.addActionListener(e -> cardLayout.show(container, "preview"));

        // Save
        saveBtn.addActionListener(e -> {
            reloadIdentity();
            String newName = nameField.getText().trim();
            String newPhone = phoneField.getText().trim();
            if (newName.isEmpty()) {
                ThemeKits.error(this, "Name cannot be empty.");
                return;
            }
            if (!newPhone.matches("^01[3-9]\\d{8}$")) {
                ThemeKits.error(this, "Phone must be a valid 11-digit Bangladeshi number (e.g. 01712345678).");
                return;
            }
            if (Store.phoneTakenByOther(newPhone, me.getId())) {
                ThemeKits.error(this, "This phone number is already registered to another account.");
                return;
            }

            BloodGroup newBg = BloodGroup.fromLabel((String) bloodCombo.getSelectedItem());
            me.setName(newName);
            me.setPhone(newPhone);
            setMyBloodGroup(newBg);
            if (donorToggle != null) donor.setAvailableAsDonor(donorToggle.isSelected());

            redgrid.model.location.Address addr = addressSelector.getSelectedAddress();
            if (addr != null && !addr.getDistrict().isEmpty()) {
                me.setDistrict(addr.getDistrict());
                me.setFullAddress(addr);
                redgrid.model.location.District d = addressSelector.getSelectedDistrict();
                if (d != null && d.getLat() != 0) {
                    me.setLocation(new GeoPoint(d.getLat(), d.getLon()));
                }
            }

            Store.saveUsers();
            if (donor != null) Store.syncAlertsFor(donor);
            refreshStatus();
            refreshAlerts();

            // Update preview labels
            nameLabel.setText(me.getName());
            metaLabel.setText("ID: " + me.getId() + "  ·  " + me.getRole());
            bloodBadge.setText(myBloodGroup().label());
            pName.setText("Full Name:  " + me.getName());
            pPhone.setText("Phone Number:  " + me.getPhone());
            pBlood.setText("Blood Group:  " + myBloodGroup().label());
            pAddress.setText("Registered Location:  " + (me.getFullAddress() != null ? me.getFullAddress().toString() : "No location set yet"));
            updateProfileStatusLabels(pStatus, pDonorStatus);

            ThemeKits.info(this, "Profile updated successfully!");
            cardLayout.show(container, "preview");
        });

        container.add(previewBody, "preview");
        container.add(editBody, "edit");
        cardLayout.show(container, "preview");

        return wrapTab(container);
    }

    private JPanel wrapTab(JComponent inner) {
        JScrollPane scroll = new JScrollPane();
        ScrollablePanel view = new ScrollablePanel(new BorderLayout());
        view.setBackground(Theme.BG);
        view.add(inner, BorderLayout.CENTER);
        scroll.setViewportView(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.BG);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        Theme.hideVerticalScroll(scroll);

        JPanel wrap = Theme.panel(Theme.BG);
        wrap.setLayout(new BorderLayout());
        wrap.add(scroll, BorderLayout.CENTER);
        return wrap;
    }

    /**
     * Lets the tab content shrink to the viewport width instead of keeping its
     * wide preferred size (which clipped the right side on small windows) while
     * still growing tall enough to scroll vertically.
     */
    private static final class ScrollablePanel extends JPanel implements Scrollable {
        ScrollablePanel(LayoutManager layout) { super(layout); }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) { return visibleRect.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // ---------- selection cleanup ----------

    /**
     * Clears list selection when the user clicks anywhere outside a list, and
     * also when they click a list's empty area, so a highlighted row never
     * lingers after the interaction is over.
     */
    private void installDeselectOnBlank(Component c) {
        if (c instanceof JList<?> list) {
            list.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int idx = list.locationToIndex(e.getPoint());
                    Rectangle bounds = idx >= 0 ? list.getCellBounds(idx, idx) : null;
                    if (bounds == null || !bounds.contains(e.getPoint())) list.clearSelection();
                }
            });
            return;
        }
        if (c instanceof AbstractButton || c instanceof JComboBox
                || c instanceof javax.swing.text.JTextComponent) return;
        c.addMouseListener(blankClickDeselect);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) installDeselectOnBlank(child);
        }
    }

    private final MouseAdapter blankClickDeselect = new MouseAdapter() {
        @Override public void mousePressed(MouseEvent e) {
            pendingList.clearSelection();
            myReqList.clearSelection();
            historyList.clearSelection();
        }
    };

    // ---------- alerts ----------

    /** Rebuilds the in-app pending alert list (no pop-ups). */
    public void refreshAlerts() {
        reloadIdentity();
        String selected = pendingList.getSelectedValue();
        String selectedId = selected == null ? null : selected.split("  ")[0];

        pendingModel.clear();
        pendingById.clear();
        if (donor == null) {
            statAlertCount.setText("0");
            return;
        }
        int alertCount = 0;
        for (BloodRequest req : Store.getRequests()) {
            if (req.getStatus() != BloodRequest.Status.OPEN) continue;
            if (req.responseOf(donor.getId()) != BloodRequest.Response.PENDING) continue;
            // Show matching requests even when alerts are off; accepting will
            // offer to enable them. A resting donor still cannot help.
            if (!donor.isEligible()) continue;
            if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup())) continue;
            if (!MatchingEngine.sameDistrict(donor, req)) continue;
            pendingById.put(req.getId(), req);
            alertCount++;
            pendingModel.addElement(String.format("%s  %s%s x%d  %s, %s  ·  %s",
                req.getId(), req.isUrgent() ? "URGENT " : "", req.getBloodGroup(),
                req.getBags(), req.getHospital(), req.getDistrict(),
                req.getRecipientName()));
        }
        statAlertCount.setText(String.valueOf(alertCount));
        if (pendingModel.isEmpty()) {
            pendingModel.addElement("No emergency alerts in your district right now.");
        } else if (selectedId != null) {
            for (int i = 0; i < pendingModel.size(); i++) {
                if (pendingModel.get(i).startsWith(selectedId + "  ")) {
                    pendingList.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void actOnSelected(boolean accept) {
        reloadIdentity();
        if (donor == null) return;
        String id = pendingList.getSelectedValue();
        if (id == null) { ThemeKits.error(this, "Select an alert from the list first."); return; }
        BloodRequest req = pendingById.get(id.split("  ")[0]);
        if (req == null) return;
        for (BloodRequest fresh : Store.getRequests()) {
            if (fresh.getId().equals(req.getId())) { req = fresh; break; }
        }

        if (!accept) {
            String err = Store.setResponse(req, donor, BloodRequest.Response.DECLINED);
            if (err != null) { ThemeKits.error(this, err); return; }
            alertLog.add(0, String.format("DECLINED   %s  %s x%d  %s",
                req.getId(), req.getBloodGroup(), req.getBags(), req.getHospital()));
            refreshAlerts();
            ThemeKits.info(this, "Alert declined — you won't be prompted for this request again.");
            return;
        }

        if (!donor.isAvailableAsDonor()) {
            int enable = JOptionPane.showConfirmDialog(this,
                "Donor alerts are currently off. Enable them and accept this request?",
                "Enable donor alerts", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (enable != JOptionPane.YES_OPTION) return;
            donor.setAvailableAsDonor(true);
            Store.saveUsers();
            refreshStatus();
        }

        int confirm = JOptionPane.showConfirmDialog(this,
            "Confirm helping this request at " + req.getHospital() + ", " + req.getDistrict() + ".\n"
                + "The patient needs " + req.getBags() + " bag(s) of " + req.getBloodGroup() + ".\n"
                + "Your acceptance logs one donation and starts your 90-day rest period.",
            "Confirm donation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        String err = Store.setResponse(req, donor, BloodRequest.Response.ACCEPTED);
        if (err != null) {
            ThemeKits.error(this, err);
            refreshAlerts();
            refreshStatus();
            return;
        }
        alertLog.add(0, String.format("ACCEPTED   %s  %s x%d  %s",
            req.getId(), req.getBloodGroup(), req.getBags(), req.getHospital()));
        refreshAlerts();
        refreshStatus();
        refreshRequests();
        User patient = Store.findById(req.getRecipientId());
        String phone = patient != null ? patient.getPhone() : "—";
        String addr = req.getFullAddress() != null
            ? req.getFullAddress().getFormattedAddress()
            : req.getHospital() + ", " + req.getDistrict();
        ThemeKits.info(this, "Thank you — your acceptance is recorded.\n\n"
            + "Patient: " + req.getRecipientName() + "\n"
            + "Phone: " + phone + "\n"
            + "Place: " + addr + "\n\n"
            + "Call the patient's attendant to coordinate your arrival.");
    }
}
````

### `src/redgrid/ui/LoginFrame.java`

_Lines: 201 · Bytes: 8089_

````java
package redgrid.ui;

import redgrid.model.*;
import redgrid.persistence.FilePersistenceManager;
import redgrid.service.Store;

import javax.swing.*;
import java.awt.*;

/**
 * Entry window: deck-style hero on the left ("Red" in ink, "Grid" in accent)
 * and a login card on the right. Registering an account logs straight in.
 */
public class LoginFrame extends JFrame {

    private static final String[] GROUPS = {"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};

    public LoginFrame() {
        super("");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 640);
        setMinimumSize(new Dimension(920, 620));
        setLocationRelativeTo(null);

        setContentPane(buildHero());
        setVisible(true);
    }

    private JPanel buildHero() {
        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());

        // left — display type
        JPanel left = Theme.panel(Theme.BG);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBorder(BorderFactory.createEmptyBorder(0, 72, 120, 30));

        JLabel kicker = Theme.kicker("Real-Time Blood Donor Network");
        kicker.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel title = new JPanel(false);
        title.setBackground(Theme.BG);
        title.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel red = Theme.label("Red", Theme.display(Font.PLAIN, 92), Theme.ACCENT);
        JLabel grid = Theme.label("Grid", Theme.display(Font.BOLD, 92), Theme.INK);
        title.add(red);
        title.add(grid);

        JTextArea sub = new JTextArea(
            "Bridge the gap between emergency recipients and\nvoluntary donors — instant matching, real-time alerts,\nand systematic 90-day donor cooldown tracking.");
        sub.setEditable(false);
        sub.setLineWrap(false);
        sub.setFont(Theme.sans(Font.PLAIN, 16));
        sub.setForeground(Theme.MUTED);
        sub.setBackground(Theme.BG);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(Box.createVerticalGlue());
        left.add(kicker);
        left.add(Box.createVerticalStrut(18));
        left.add(title);
        left.add(Box.createVerticalStrut(24));
        left.add(sub);
        left.add(Box.createVerticalGlue());

        // right — login card
        JPanel right = Theme.panel(Theme.BG);
        right.setLayout(new GridBagLayout());
        right.setBorder(BorderFactory.createEmptyBorder(40, 30, 40, 72));
        right.add(loginCard());

        root.add(left, BorderLayout.CENTER);
        root.add(right, BorderLayout.EAST);
        return root;
    }

    private JPanel loginCard() {
        JTextField idField = Theme.textField();
        JPasswordField passField = Theme.passwordField();
        JButton login = Theme.button("Log in", true);
        JButton register = Theme.button("Register", false);

        login.addActionListener(e -> {
            String idText = idField.getText().trim();
            String passText = new String(passField.getPassword()).trim();
            User u = Store.verifyCredentials(idText, passText);
            if (u == null) {
                if (!Store.accountExists(idText)) {
                    ThemeKits.error(this, "No account found for \"" + idText + "\".\n"
                            + "Click Register to create an account first.");
                } else {
                    ThemeKits.error(this, "Wrong password for this account. Please try again.");
                }
                return;
            }
            dispose();
            openConsole(u);
        });

        register.addActionListener(e -> showRegisterDialog());

        JPanel card = Theme.panel(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(32, 32, 32, 32)));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        card.add(Box.createVerticalGlue());
        card.add(Theme.kicker("Authentication"));
        card.add(Box.createVerticalStrut(14));
        card.add(Theme.label("Welcome back", Theme.display(Font.BOLD, 26), Theme.INK));
        card.add(Box.createVerticalStrut(24));

        ThemeKits.formRow(card, "ID / Phone", idField);
        ThemeKits.formRow(card, "Password", passField);

        card.add(Box.createVerticalStrut(10));
        card.add(ThemeKits.row(login, register));
        card.add(Box.createVerticalStrut(14));

        JLabel hint = Theme.label("New here? Click Register to create an account.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(hint);
        card.add(Box.createVerticalStrut(6));

        JLabel sync = Theme.label(syncStatusText(), Theme.mono(10), syncStatusColor());
        sync.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(sync);
        card.add(Box.createVerticalGlue());
        return card;
    }

    /** Tells the user which data source login is checking, so stale/offline data is obvious. */
    private String syncStatusText() {
        if (FilePersistenceManager.isLocalMode()) return "● LOCAL MODE — data stays on this computer";
        return FilePersistenceManager.lastSyncOk()
                ? "● CONNECTED — synced with the RedGrid server"
                : "● OFFLINE — using local files; changes sync when the server returns";
    }

    private Color syncStatusColor() {
        if (FilePersistenceManager.isLocalMode()) return Theme.MUTED;
        return FilePersistenceManager.lastSyncOk() ? Theme.SUCCESS : Theme.ACCENT;
    }

    /** Minimal sign-up: name, phone, password, blood group — then straight in. */
    private void showRegisterDialog() {
        JDialog d = new JDialog(this, "Register — RedGrid", true);
        d.setSize(430, 540);
        d.setLocationRelativeTo(this);

        JTextField name = Theme.textField();
        JTextField phone = Theme.textField();
        JPasswordField pass = Theme.passwordField();
        JComboBox<String> group = Theme.comboBox(GROUPS);
        JComboBox<String> roleBox = Theme.comboBox(new String[]{"Donor", "Recipient"});
        JButton create = Theme.button("Create account", true);
        JButton cancel = Theme.button("Cancel", false);

        create.addActionListener(e -> {
            BloodGroup bg = BloodGroup.fromLabel((String) group.getSelectedItem());
            User.Role role = "Recipient".equals(roleBox.getSelectedItem())
                    ? User.Role.RECIPIENT : User.Role.DONOR;
            String err = Store.registerUser(name.getText(), phone.getText().trim(),
                    new String(pass.getPassword()), bg, role);
            if (err != null) { ThemeKits.error(d, err); return; }
            User u = Store.verifyCredentials(phone.getText().trim(),
                    new String(pass.getPassword()));
            d.dispose();
            dispose();
            openConsole(u);
        });
        cancel.addActionListener(e -> d.dispose());

        JPanel body = Theme.panel(Theme.SURFACE);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        body.add(Theme.kicker("Registration"));
        body.add(Box.createVerticalStrut(16));
        ThemeKits.formRow(body, "Full name", name);
        ThemeKits.formRow(body, "Phone (01XXXXXXXXX)", phone);
        ThemeKits.formRow(body, "Password", pass);
        ThemeKits.formRow(body, "Account type", roleBox);
        ThemeKits.formRow(body, "Blood group", group);
        body.add(Box.createVerticalStrut(4));
        body.add(ThemeKits.row(create, cancel));

        d.setContentPane(body);
        d.setVisible(true);
    }

    private void openConsole(User u) {
        if (u instanceof Admin admin) {
            new AdminConsole(admin);
        } else {
            new Dashboard(u); // donor or recipient — the dashboard adapts by role
        }
    }
}
````

### `src/redgrid/ui/TabStrip.java`

_Lines: 90 · Bytes: 3505_

````java
package redgrid.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Flat rectangular tab strip built from theme buttons — selected tab is an
 * accent-filled button, the rest are hairline outlines. No platform tab UI.
 * The bar can carry a leading brand/title and a trailing user area so the
 * whole navigation stays on a single horizontal row.
 */
public final class TabStrip {

    public record Strip(JComponent view, Runnable[] nothing) {}

    private TabStrip() {}

    public static JComponent build(String[] labels, JComponent[] pages) {
        return build(labels, pages, null, null);
    }

    /**
     * Builds a single-row navbar: {@code leading} on the left, the tab buttons
     * beside it, and {@code trailing} on the right, above the card deck.
     */
    public static JComponent build(String[] labels, JComponent[] pages,
                                   JComponent leading, JComponent trailing) {
        JPanel bar = Theme.panel(Theme.SURFACE);
        bar.setLayout(new BorderLayout());
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE),
            BorderFactory.createEmptyBorder(12, 28, 12, 28)));

        CardLayout cards = new CardLayout();
        JPanel deck = Theme.panel(Theme.BG);
        deck.setLayout(cards);

        JPanel tabs = new JPanel();
        tabs.setOpaque(false);
        tabs.setLayout(new BoxLayout(tabs, BoxLayout.X_AXIS));

        JButton[] buttons = new JButton[labels.length];
        tabs.add(Box.createHorizontalGlue());
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            JButton b = Theme.button(labels[i], i == 0);
            b.setFont(Theme.sans(Font.PLAIN, 13));
            b.setPreferredSize(new Dimension(150, 40));
            b.setMaximumSize(new Dimension(150, 40));
            b.setAlignmentY(Component.CENTER_ALIGNMENT);
            b.addActionListener(e -> {
                for (int j = 0; j < buttons.length; j++) applyStyle(buttons[j], j == idx);
                cards.show(deck, "page" + idx);
            });
            buttons[i] = b;
            if (i > 0) tabs.add(Box.createHorizontalStrut(8));
            tabs.add(b);
            deck.add(pages[i], "page" + i);
        }
        tabs.add(Box.createHorizontalGlue());

        if (leading != null) bar.add(leading, BorderLayout.WEST);
        bar.add(tabs, BorderLayout.CENTER);
        if (trailing != null) bar.add(trailing, BorderLayout.EAST);

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());
        root.add(bar, BorderLayout.NORTH);
        root.add(deck, BorderLayout.CENTER);
        SwingUtilities.invokeLater(() -> applyStyle(buttons[0], true));
        return root;
    }

    private static void applyStyle(JButton b, boolean selected) {
        if (selected) {
            b.setBackground(Theme.ACCENT);
            b.setForeground(Theme.SURFACE);
            b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.ACCENT, 1, false),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        } else {
            b.setBackground(Theme.SURFACE);
            b.setForeground(Theme.INK);
            b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE_STRONG, 1, false),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        }
        b.repaint();
    }
}
````

### `src/redgrid/ui/Theme.java`

_Lines: 221 · Bytes: 8732_

````java
package redgrid.ui;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Visual design tokens lifted from the RedGrid proposal deck: warm paper
 * background, off-white surfaces, near-black ink, a single red accent and
 * hairline rules. Sharp corners, generous whitespace, mono metadata.
 */
public final class Theme {

    public static final Color BG          = new Color(0xF4EFEB);
    public static final Color BG_SOFT     = new Color(0xECE4DF);
    public static final Color SURFACE     = new Color(0xFFFDFB);
    public static final Color INK         = new Color(0x171214);
    public static final Color MUTED       = new Color(23, 18, 20, 143);
    public static final Color DIM         = new Color(23, 18, 20, 87);
    public static final Color LINE        = new Color(23, 18, 20, 33);
    public static final Color LINE_STRONG = new Color(23, 18, 20, 61);
    public static final Color ACCENT      = new Color(0xE2574C);
    public static final Color ACCENT_SOFT = new Color(226, 87, 76, 31);
    public static final Color SUCCESS     = new Color(0x2E7D4F);

    public static final Font SANS  = sans(Font.PLAIN, 14);
    public static final Font MONO  = mono(12);

    private Theme() {}

    public static Font sans(int style, int size) {
        return new Font("Helvetica Neue", style, size);
    }

    public static Font display(int style, int size) { return sans(style, size); }

    public static Font mono(int size) {
        String name = "Menlo";
        if (!isFontPresent(name)) name = Font.MONOSPACED;
        return new Font(name, Font.PLAIN, size);
    }

    private static boolean isFontPresent(String name) {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (Font f : ge.getAllFonts()) if (f.getFontName().equals(name)) return true;
        return false;
    }

    // ---------- component factories ----------

    public static JPanel panel(Color bg) {
        JPanel p = new JPanel();
        p.setBackground(bg);
        p.setBorder(BorderFactory.createEmptyBorder());
        return p;
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Small mono kicker text (deck-style section labels like "01 — AUTH"). */
    public static JLabel kicker(String text) {
        JLabel l = label(text.toUpperCase(), MONO, ACCENT);
        return l;
    }

    public static JTextField textField() {
        JTextField f = new JTextField();
        f.setFont(sans(Font.PLAIN, 14));
        f.setForeground(INK);
        f.setBackground(SURFACE);
        f.setCaretColor(INK);
        f.setBorder(fieldBorder());
        f.setPreferredSize(new Dimension(300, 46));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return f;
    }

    public static JPasswordField passwordField() {
        JPasswordField f = new JPasswordField();
        f.setFont(sans(Font.PLAIN, 14));
        f.setForeground(INK);
        f.setBackground(SURFACE);
        f.setCaretColor(INK);
        f.setBorder(fieldBorder());
        f.setPreferredSize(new Dimension(300, 46));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return f;
    }

    public static JComboBox<String> comboBox(String[] items) {
        JComboBox<String> c = new JComboBox<>(items);
        styleComboBox(c);
        return c;
    }

    /** Applies the flat, theme-matching look to any combo box. */
    public static void styleComboBox(JComboBox<?> c) {
        c.setUI(new FlatComboBoxUI());
        c.setFont(sans(Font.PLAIN, 14));
        c.setBackground(SURFACE);
        c.setForeground(INK);
        c.setOpaque(true);
        c.setFocusable(false);
        c.setBorder(new EmptyBorder(8, 12, 8, 12));
        c.setPreferredSize(new Dimension(300, 42));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        c.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setFont(sans(Font.PLAIN, 14));
                setBorder(new EmptyBorder(5, 10, 5, 10));
                setText(value == null ? "" : value.toString());
                // the value shown in the closed box blends into the surface;
                // popup rows get the accent highlight
                setOpaque(index >= 0);
                if (isSelected && index >= 0) {
                    setBackground(ACCENT_SOFT);
                    setForeground(INK);
                } else {
                    setBackground(SURFACE);
                    setForeground(INK);
                }
                return this;
            }
        });
    }

    /** Basic combo UI with a flat chevron instead of the glossy platform arrow. */
    private static final class FlatComboBoxUI extends javax.swing.plaf.basic.BasicComboBoxUI {
        @Override protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                        RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(MUTED);
                    int cx = getWidth() / 2, cy = getHeight() / 2, w = 9, h = 5;
                    g2.fillPolygon(
                        new int[]{cx - w / 2, cx + w / 2, cx},
                        new int[]{cy - h / 2, cy - h / 2, cy + h / 2}, 3);
                    g2.dispose();
                }
            };
            b.setOpaque(false);
            b.setContentAreaFilled(false);
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setFocusable(false);
            b.setPreferredSize(new Dimension(22, 20));
            return b;
        }
    }

    private static javax.swing.border.Border fieldBorder() {
        return new CompoundBorder(new LineBorder(LINE_STRONG, 1, false),
                                  new EmptyBorder(10, 14, 10, 14));
    }

    /** Deck-style flat button. {@code filled} = accent, otherwise hairline outline. */
    public static JButton button(String text, boolean filled) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
            @Override public void updateUI() { /* keep Basic UI — no macOS Aqua */ }
        };
        // strip the platform look (rounded Aqua on macOS) so the boxy theme wins
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setOpaque(true);
        b.setFont(sans(Font.PLAIN, 14));
        b.setFocusPainted(false);
        b.setBorderPainted(true);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(140, 42));
        if (filled) {
            b.setBackground(ACCENT);
            b.setForeground(SURFACE);
            b.setBorder(new EmptyBorder(10, 22, 10, 22));
        } else {
            b.setBackground(SURFACE);
            b.setForeground(INK);
            b.setBorder(new LineBorder(LINE_STRONG, 1, false));
        }
        return b;
    }

    /** Hides a vertical scrollbar from view while keeping wheel scrolling. */
    public static void hideVerticalScroll(JScrollPane scroll) {
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(0, 0));
    }

    public static void styleTable(JTable t) {
        t.setFont(SANS);
        t.setForeground(INK);
        t.setBackground(SURFACE);
        t.setRowHeight(34);
        t.setShowGrid(true);
        t.setGridColor(LINE);
        t.setSelectionBackground(ACCENT_SOFT);
        t.setSelectionForeground(INK);
        t.setFillsViewportHeight(true);
        JTableHeader h = t.getTableHeader();
        h.setBackground(BG_SOFT);
        h.setForeground(MUTED);
        h.setFont(mono(11));
        h.setReorderingAllowed(false);
        ((DefaultTableCellRenderer) h.getDefaultRenderer()).setHorizontalAlignment(SwingConstants.LEFT);
    }
}
````

### `src/redgrid/ui/ThemeKits.java`

_Lines: 108 · Bytes: 4379_

````java
package redgrid.ui;

import javax.swing.*;
import java.awt.*;

/** Shared little helpers for the RedGrid forms and dialogs. */
final class ThemeKits {

    private ThemeKits() {}

    /** Adds one labelled form row to a vertical BoxLayout panel. */
    static void formRow(JPanel box, String labelText, JComponent field) {
        JPanel wrap = Theme.panel(box.getBackground());
        wrap.setLayout(new BoxLayout(wrap, BoxLayout.Y_AXIS));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = Theme.label(labelText, Theme.mono(10), Theme.DIM);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        wrap.add(l);
        wrap.add(Box.createVerticalStrut(5));
        wrap.add(field);
        box.add(wrap);
        box.add(Box.createVerticalStrut(14));
    }

    /** Horizontal row of components, left aligned inside a BoxLayout panel. */
    static JPanel row(JComponent... items) {
        JPanel p = Theme.panel(new Color(0, 0, 0, 0));
        p.setOpaque(false);
        p.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 0));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (JComponent c : items) p.add(c);
        return p;
    }

    /** Brand for the left side of the navbar, with an optional page title beside it. */
    static JPanel brandTitle(String roleTitle) {
        JPanel left = Theme.panel(Theme.SURFACE);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        JLabel brand = Theme.label("RedGrid", Theme.sans(Font.BOLD, 22), Theme.ACCENT);
        brand.setAlignmentY(Component.CENTER_ALIGNMENT);
        left.add(brand);
        if (roleTitle != null && !roleTitle.isBlank()) {
            JLabel sep = Theme.label("/", Theme.sans(Font.PLAIN, 16), Theme.DIM);
            JLabel title = Theme.label(roleTitle, Theme.sans(Font.BOLD, 18), Theme.INK);
            sep.setAlignmentY(Component.CENTER_ALIGNMENT);
            title.setAlignmentY(Component.CENTER_ALIGNMENT);
            left.add(Box.createHorizontalStrut(10));
            left.add(sep);
            left.add(Box.createHorizontalStrut(10));
            left.add(title);
        }
        return left;
    }

    /** Right side of the navbar: phone · id on top, logout below. */
    static JPanel userArea(String userName, String userId, Runnable onLogout) {
        JPanel right = Theme.panel(Theme.SURFACE);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));

        JLabel meta = Theme.label(userName + " · " + userId, Theme.mono(11), Theme.MUTED);
        meta.setAlignmentX(Component.RIGHT_ALIGNMENT);

        JButton out = Theme.button("Log out", false);
        out.setFont(Theme.sans(Font.PLAIN, 12));
        out.setPreferredSize(new Dimension(90, 30));
        out.setMaximumSize(new Dimension(90, 30));
        out.setAlignmentX(Component.RIGHT_ALIGNMENT);
        out.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE_STRONG, 1, false),
            BorderFactory.createEmptyBorder(5, 16, 5, 16)));
        out.addActionListener(e -> onLogout.run());

        right.add(meta);
        right.add(Box.createVerticalStrut(6));
        right.add(out);
        return right;
    }

    /** Deck-styled card: surface, hairline border, kicker header. */
    static JPanel card(String kickerText) {
        JPanel p = Theme.panel(Theme.SURFACE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(24, 28, 24, 28)));
        p.add(Theme.kicker(kickerText));
        p.add(Box.createVerticalStrut(16));
        return p;
    }

    static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "RedGrid", JOptionPane.ERROR_MESSAGE);
    }

    static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "RedGrid", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Builds a styled JTable from a two-dimensional snapshot. */
    static JTable table(String[] cols, String[][] rows) {
        JTable t = new JTable(rows, cols);
        Theme.styleTable(t);
        t.setEnabled(false);
        return t;
    }
}
````

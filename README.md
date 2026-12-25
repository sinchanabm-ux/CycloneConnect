# CycloneConnect

**Cyclone data engineering, deep-learning forecasting and an offline-first disaster-preparedness Android app**

CycloneConnect is an academic project from the Department of Computer Science and Engineering (Data Science), BMS College of Engineering. It brings together three courses, **Big Data Analytics**, **Deep Learning** and **Mobile Application Development**, as three connected workstreams:

| Workstream | What it does | Where it lives |
|---|---|---|
| **Big Data Analytics** | Ingests NOAA GridSat-B1 satellite imagery and IBTrACS best-track records into HDFS, cleans and time-matches them with Apache Spark, extracts storm-centred image patches, and publishes curated records and model predictions to MongoDB Atlas. | [`big_data/`](big_data/) |
| **Deep Learning** | Trains and compares seven satellite-image models for 3-, 6- and 9-hour cyclone wind-speed forecasting, exports them to TensorFlow Lite, and fine-tunes a DistilBERT classifier that assigns SOS messages a Critical, High or Low priority. | [`deep_learning/`](deep_learning/) |
| **Mobile Application Development** | A Kotlin and Jetpack Compose Android app with a location-aware wind dashboard and 3/6/9-hour wind forecast, on-device SOS priority classification, phone-to-phone SOS relay over Bluetooth Low Energy, SOS upload to a FastAPI demo server, offline-first emergency contacts, a cyclone map, news, volunteer and assistance forms, and accessibility settings. | [`app/`](app/), [`backend/`](backend/) |

> **Important:** CycloneConnect is a research and software prototype. It is not an operational forecast, warning or emergency-response system. Follow advisories from the India Meteorological Department (IMD), the National Disaster Management Authority (NDMA) and local authorities, and call **112** in an emergency.

---

## Contents

- [How the three parts fit together](#how-the-three-parts-fit-together)
- [Repository structure](#repository-structure)
- [Part 1 — Big Data Analytics](#part-1--big-data-analytics)
- [Part 2 — Deep Learning](#part-2--deep-learning)
- [Part 3 — Mobile Application Development](#part-3--mobile-application-development)
- [Integration status](#integration-status)
- [Getting started](#getting-started)
- [Limitations and future work](#limitations-and-future-work)
- [Team](#team)
- [Data sources, credits and references](#data-sources-credits-and-references)

---

## How the three parts fit together

```mermaid
flowchart LR
    subgraph BDA["Big Data Analytics"]
        A1[GridSat-B1 NetCDF<br/>NOAA NCEI] --> H[(HDFS)]
        A2[IBTrACS CSV] --> H
        H --> S1[Spark: clean IBTrACS]
        S1 --> S2[Spark: match image times<br/>+ 6 h target wind]
        S2 --> S3[Spark: 64x64 storm-centred<br/>IR + WV patches]
        S3 --> P[(Curated Parquet<br/>samples_6h, patches_full)]
        P --> M[(MongoDB Atlas<br/>cyclones, predictions,<br/>alerts, users, sos_messages)]
    end
    subgraph DL["Deep Learning"]
        P --> T1[7 forecasting models<br/>3 / 6 / 9 h]
        T1 --> T2[TensorFlow Lite export<br/>+ parity checks]
        T1 -->|test predictions| M
        D1[Disaster-response<br/>messages] --> D2[BiLSTM baseline<br/>DistilBERT fine-tune]
        D2 --> D3[ONNX export<br/>+ INT8 parity]
    end
    subgraph MAD["Android app + demo server"]
        D3 -->|model.onnx| SOS[On-device SOS<br/>priority]
        SOS <-->|Bluetooth LE| PEER[Nearby phone]
        SOS -->|Retry sync| API[FastAPI SOS server<br/>SQLite receipts]
        T1 -->|saved CNN-TCN<br/>test predictions| API
        T2 -.->|planned| MAP[Storm track on map]
        OM[Open-Meteo] --> W[Wind dashboard<br/>+ 3/6/9 h forecast]
        FB[Firebase Auth<br/>+ Firestore] --> C[Accounts and contacts]
    end
```

The satellite pipeline (Big Data) produces the training data for the forecasting models (Deep Learning), whose evaluated predictions are stored back in MongoDB. The SOS classifier (Deep Learning) is deployed inside the Android app and runs entirely on the phone; a classified SOS can then travel to a nearby phone over Bluetooth or be uploaded to the demo server. The demo server also has an endpoint for the CNN-TCN model's saved 3-, 6- and 9-hour test-set predictions. The app's dashboard forecast currently comes from Open-Meteo, and showing the team's own forecasts on the storm-track map is the next integration step.

---

## Repository structure

```text
CycloneConnect/
├── app/                                   Android application (Kotlin, Jetpack Compose)
│   └── src/main/
│       ├── assets/                        place datasets, model.onnx (Git LFS), vocab.txt, tokenizer files,
│       │                                  priority_labels.json
│       ├── java/com/example/cycloneconnect/
│       │   ├── auth/  cyclone/  navigation/  viewmodel/
│       │   ├── data/   assistance, ble, contacts, cyclone, forecast, location, network, news,
│       │   │           preferences, sos, volunteer, weather
│       │   └── ui/     components, screens (auth, ble, news, sidemenu, settings, sos, splash), theme
│       └── res/                           fonts, drawables, backup rules
├── backend/                               FastAPI demo server
│   ├── main.py  requirements.txt  run_windows.bat
│   ├── data/sos_requests.db               SQLite store for received SOS requests
│   └── forecast data/                     CNN-TCN 3 h / 6 h / 9 h test-set predictions (CSV)
├── docs/                                  system architecture (SVG, PNG) and screenshots/ used in this README
├── big_data/                              HDFS / Spark pipeline and MongoDB notebooks
│   ├── download_gridsat.py  step5_ibtracs.py  step6_match.py  step7_patches.py
│   ├── check_patches.py  check_runs.py  plot_patches.py  demo_queries.py
│   ├── CycloneConnect_MongoDB.ipynb  CycloneConnect_MongoDB_Prediction (1).ipynb
│   └── screenshots/patch_check.png
├── deep_learning/
│   ├── Models trained for GridSat/
│   │   ├── All seven models trained using only IRWIN(one-channel)/        01–07 model notebooks + comparison
│   │   ├── All seven models trained using both IRWIN + IRWVP (two-channel)/ 3 h, 6 h, 9 h pipelines
│   │   └── Corrected CNN-TCN Model(Cropping Part)/                         TCN fix and retraining
│   ├── Models trained for SOS/            BiLSTM baseline, DistilBERT fine-tuning
│   └── tflite/                            final 1- and 2-channel horizon runs, channel comparison,
│                                          ablation, TFLite export, DistilBERT ONNX export
├── gradle/, build.gradle.kts, settings.gradle.kts
└── requirements.txt                       Python packages for the notebooks
```

---

## Part 1 — Big Data Analytics

### Goal

Turn two large, independently produced archives—three-hourly global satellite imagery and storm best-track records—into a clean, time-aligned, storm-centred dataset that deep-learning models can train on, and make the curated records queryable for the rest of the system.

### Data sources

| Dataset | Format | Content used | Role |
|---|---|---|---|
| [NOAA NCEI GridSat-B1](https://www.ncei.noaa.gov/products/gridded-geostationary-brightness-temperature) | NetCDF (HDF5), one global file every 3 h | `irwin_cdr` (infrared window) and `irwvp` (water vapour) brightness temperature, 0.07° grid | Satellite input |
| [IBTrACS v4](https://www.ncei.noaa.gov/products/international-best-track-archive) | CSV | `SID`, `ISO_TIME`, `BASIN`, `LAT`, `LON`, `WMO_WIND`, `WMO_PRES` | Storm positions and wind labels |

### Processing pipeline

The scripts run on a Hadoop HDFS + Apache Spark setup (configured separately) and read and write the HDFS paths below.

```text
/project/
├── raw/gridsat/<year>/GRIDSAT-B1.YYYY.MM.DD.HH.v02r01.nc
├── raw/ibtracs/ibtracs.csv
└── curated/
    ├── ibtracs/            cleaned best-track Parquet
    ├── gridsat_times.txt   available image times
    ├── gridsat_paths.txt   HDFS paths of images
    ├── samples_6h/         matched samples with 6 h target and split
    └── patches/            storm-centred image patches
```

| Step | Script | What it does |
|---|---|---|
| 1. Acquire imagery | `download_gridsat.py <list> <workers> [limit]` | Downloads GridSat-B1 files in parallel with `curl` (3 retries, back-off), rejects files under 20 MB or without an HDF5/NetCDF header, skips files already in HDFS, uploads with `hdfs dfs -put`, and stops cleanly if local free space falls below 50 GB. |
| 2. Clean best track | `step5_ibtracs.py [year]` | Trims every column (blanks become null), drops the units row, parses `ISO_TIME`, derives `YEAR`, casts `LAT`/`LON`, renames `WMO_WIND`→`WIND_KT` and `WMO_PRES`→`PRES_MB`, removes duplicate `(SID, ISO_TIME)` rows and writes Parquet. Prints rows, storm count, top-10 years by cyclone count, cyclones per basin for a year, and the most affected basin per year (window function). |
| 3. Match and label | `step6_match.py` | Keeps 2016+ track points that have an image at exactly the same time (broadcast join), requires a 21 h history (`lag 7`) and a target exactly 6 h ahead (`lead 2`), sets `TARGET_WIND`, and splits **by storm start year**: ≤ 2022 train, 2023 validation, ≥ 2024 test. Reports storms, samples, ≥ 64 kt and ≥ 96 kt counts per split, and samples per basin. |
| 4. Extract patches | `step7_patches.py [limit] [out]` | Reads NetCDF files with `sc.binaryFiles`, opens them with xarray (`h5netcdf`) inside Spark tasks, cuts a 64 × 64 window centred on each storm (longitude wrap-around handled), stacks IR + WV as `float16` (16,384 bytes per patch) and writes Parquet. |
| 5. Validate | `check_patches.py`, `check_runs.py`, `plot_patches.py` | Prints per-channel min/mean/max/NaN for sample patches, measures continuous 3-hourly runs in the image archive, and plots the coldest-centre and random patches with the storm centre marked (`screenshots/patch_check.png`). |
| 6. Analyse | `demo_queries.py [year] [basin]` | Spark DataFrame analytics: year with most cyclones, most affected basin in a year with peak wind, and yearly counts of storms reaching ≥ 34 kt in a chosen basin. |

### Design decisions

- **HDFS for raw archives, Parquet for curated data.** Raw NetCDF files are large binary objects written once and read many times, which suits HDFS. Curated tables are columnar Parquet, so later steps read only the columns they need and Spark can push filters down.
- **Broadcast join for time matching.** The list of available image times is small compared with the track table, so `step6_match.py` broadcasts it to every executor instead of shuffling the track data.
- **Window functions instead of self-joins.** `lag`/`lead` over a per-storm window derive the 21 h history check and the 6 h target in one pass, and `row_number` picks the most affected basin per year.
- **Parallel NetCDF decoding.** `sc.binaryFiles(..., minPartitions=32)` spreads whole files across tasks, each task opens its file in memory with xarray and cuts patches for every storm visible at that time, so each large file is read only once.
- **Compact patches.** Two 64 × 64 channels stored as `float16` take 16 KB per sample, about half the size of `float32`, with ample precision for brightness temperatures.
- **Leakage-safe split at the data layer.** Splitting by storm start year in Spark means no storm can appear in both training and test data, whatever model is trained later.

### Curated dataset

| Output | Size |
|---|---|
| `samples_6h` | 4,295 matched samples from 311 cyclones (17 May 2016 – 2 Dec 2025); 2,806 train, 476 validation, 1,013 test |
| Samples per basin | North India 2,049 · Western North Pacific 650 · North Atlantic 533 · Eastern North Pacific 523 · South Indian 407 · South Pacific 133 |
| `patches_full` | 10,814 storm-centred patches in 1,156 Parquet part files (the archive shared with the DL notebooks is 88.3 MB compressed) |
| Missing labels | 244 rows have no `WIND_KT` at the base time (the 6 h target is always present) |

### MongoDB Atlas serving layer

Two notebooks load the curated data into a MongoDB Atlas database named `CycloneConnect`, which is designed as the store a future API (for example FastAPI) and the app would read from. Credentials are entered with `getpass` and are not stored in the notebooks.

| Collection | Contents | Indexes |
|---|---|---|
| `cyclones` | 4,295 `historical` documents: cyclone ID, basin, observation time, position, observed and target wind, horizon, split. Loaded with idempotent bulk upserts keyed on `(cyclone_id, observation_time)`. | — |
| `predictions` | 1,013 ConvLSTM test-set predictions with forecast valid time, error and absolute error. MAE/RMSE recomputed directly from MongoDB (12.525 kt / 17.016 kt) match the saved metrics to within 10⁻⁶. | unique `source_record_id`; `(cyclone_id, observation_time)`; `(model_name, prediction_type)` |
| `alerts` | Schema and project severity rule (LOW < 34 kt, MODERATE 34–47, HIGH 48–63, SEVERE ≥ 64). No synthetic alerts inserted; a read-only check found 321 test predictions ≥ 48 kt. | `(cyclone_id, created_at)`; `(status, severity)` |
| `users` | Schema for a future API (hashed passwords only). Empty. | unique `user_id`, unique `email` |
| `sos_messages` | Schema for triaged SOS messages. Empty. | unique `sos_id`; `(status, created_at)`; `user_id` |

Example queries in the notebooks include observations above 50 kt and 64 kt, counts by basin with an aggregation pipeline, and a single cyclone's timeline.

### Notes

- Several scripts contain machine-specific paths (`/home/sinchu/...`, `/mnt/c`, `~/gridsat_tmp`); adjust them before running elsewhere.
- `step6_match.py` checks the 21-hour history span and the 6-hour target offset; it does not separately assert that every intermediate image is exactly 3 hours apart. The DL notebooks build their own 4-frame sequences with an exact 3-hour check.

---

## Part 2 — Deep Learning

Two model families were developed: satellite-image models that forecast cyclone wind speed, and text models that prioritise SOS messages.

### 2A. Satellite-based wind-speed forecasting

**Task.** Given storm-centred GridSat-B1 patches up to time *t*, predict the IBTrACS WMO wind (knots) at *t* + 3 h, *t* + 6 h or *t* + 9 h.

**Models.**

| Model | Role | Input | Notes |
|---|---|---|---|
| Baseline CNN | baseline | 1 frame | 3 conv blocks, global pooling, dense head |
| ResNet | baseline | 1 frame | compact residual network trained from scratch |
| ConvLSTM | baseline | 4 frames, 3 h apart | `ConvLSTM2D` + conv + pooling |
| CNN + CBAM | proposed | 1 frame | convolutional block attention (channel + spatial) |
| Inception / GoogLeNet | proposed | 1 frame | multi-branch Inception blocks |
| CNN + Transformer | proposed | 4 frames | per-frame CNN tokens, trainable positional embedding, self-attention |
| CNN + TCN | proposed | 4 frames + 4 past winds | per-frame CNN + causal temporal convolution; predicts the **change** in wind, added to the current wind |

All models use MSE loss with Adam, early stopping on validation loss, learning-rate halving on plateau and seed 42.

**Stage 1 — first 6-hour experiments (infrared only, all basins).** The notebooks in `All seven models trained using only IRWIN(one-channel)/` train each model separately on the storm-year split from `samples_6h`.

| Model | Test samples | MAE (kt) | RMSE (kt) | Parameters |
|---|---:|---:|---:|---:|
| Inception / GoogLeNet | 1,013 | 10.95 | 14.26 | 508,057 |
| ResNet | 1,013 | 11.39 | 15.01 | 409,377 |
| ConvLSTM | 1,013 | 12.53 | 17.02 | 12,817 |
| CNN baseline | 1,013 | 12.82 | 17.67 | 25,857 |
| CNN + Transformer | 1,013 | 13.76 | 18.35 | 230,625 |
| CNN + CBAM | 686 | 12.37 | 16.33 | 106,515 |
| CNN + TCN | 97 | 3.58 | 5.04 | 21,473 |

Because CBAM and TCN were evaluated on smaller subsets with different inputs, `All_Models_Comparison (1).ipynb` re-scores all seven on the **97 test observations they share**: CNN + TCN 3.58 kt MAE (R² 0.68), CNN + Transformer 6.71, Inception 7.32, CBAM 8.42, CNN 8.80, ResNet 9.28, ConvLSTM 9.35.

**Stage 2 — CNN-TCN correction.** The original TCN cropped the *first* time step (`Cropping1D((0, 3))`), so its output did not see the latest frame. `Corrected CNN-TCN Model(Cropping Part)/` changes this to `Cropping1D((3, 0))` (keep the last step), verifies oldest-to-newest frame order, and retrains TCN for 3, 6 and 9 h while keeping the other six models' results.

**Stage 3 — final controlled experiments (`deep_learning/tflite/one_channel`, `both_channels`).** Each notebook runs one setting end to end with stricter controls:

- **Population:** North India basin only (2,049 label rows; 79–92 storms with valid image–label pairs depending on horizon), so every model sees the same storms and the results match IMD categories.
- **Split:** whole storms assigned 70/15/15 (seed 42) before any filtering—no storm appears in two splits.
- **Quality:** a patch is rejected if a channel is missing or has > 10 % missing pixels; the 1- and 2-channel runs use exactly the same samples.
- **Normalisation:** per-channel mean/std from the training split only.
- **Evaluation:** all seven models on the **same matched test samples**, against a **persistence** baseline (forecast = current wind), with storm-level bootstrap 95 % confidence intervals.

Matched-test MAE in knots (119 samples at 3 h and 6 h, 111 at 9 h; 8 test storms):

| Model | 3 h, IR | 3 h, IR+WV | 6 h, IR | 6 h, IR+WV | 9 h, IR | 9 h, IR+WV |
|---|---:|---:|---:|---:|---:|---:|
| **CNN + TCN** | **2.32** | **2.42** | **4.02** | **4.14** | **5.67** | **5.57** |
| Persistence (reference) | 2.14 | 2.14 | 4.29 | 4.29 | 6.40 | 6.40 |
| ConvLSTM | 10.35 | 12.11 | 10.29 | 14.12 | 13.43 | 17.57 |
| Inception / GoogLeNet | 10.33 | 13.60 | 12.56 | 16.94 | 10.35 | 14.02 |
| CNN + Transformer | 11.57 | 13.61 | 11.71 | 15.00 | 9.65 | 16.31 |
| ResNet | 11.83 | 13.46 | 12.26 | 16.01 | 11.88 | 12.63 |
| CNN + CBAM | 12.47 | 14.57 | 11.68 | 16.50 | 12.63 | 14.09 |
| Baseline CNN | 16.24 | 15.50 | 12.11 | 15.24 | 12.28 | 13.45 |

R² for CNN + TCN is 0.96, 0.90 and 0.80 at 3, 6 and 9 h (persistence 0.95, 0.86, 0.73).

**What the results show.**

- Image-only models (all except CNN + TCN) are far worse than simply carrying the current wind forward. Short-term wind change is small (6 h change: mean −0.3 kt, standard deviation 6.4 kt), so knowing the current intensity matters more than cloud structure alone.
- CNN + TCN, which sees the past wind history and predicts the change, roughly matches persistence at 3 h and beats it at 6 h and 9 h, with the margin growing with horizon.
- `Comparison_of_one_vs_two_channels.ipynb` finds no clear benefit from adding the water-vapour channel: for most model/horizon pairs the 95 % interval of the MAE difference crosses zero, and where it does not, the infrared-only model is better.
- `5_ablation_and_noise_analysis.ipynb` (North India, 99 storms, 11 test storms) isolates the image contribution: at 6 h, persistence 5.27 kt, wind-history-only TCN 4.59 kt, CNN + TCN 4.29 kt; the paired RMSE difference interval (−1.73, −0.22) shows the imagery helps. Adding Gaussian noise to the input winds degrades CNN + TCN from 4.29 kt (σ = 0) to 11.85 kt (σ = 10 kt), so accurate current-intensity input is essential.

**TensorFlow Lite export.** `1_export_tflite_for_app.ipynb` converts all seven 2-channel 6 h models to `.tflite` (batch 1, float32, built-in ops only) plus dynamic-range-quantised copies, checks every TFLite model against Keras on the full test set (maximum difference < 0.01 kt), and writes `model_metadata.json` with input order, normalisation constants and output meaning, plus a reference `forecast()` function that starts from raw kelvin and knots. CNN + TCN is 0.14 MB (0.08 MB quantised, MAE unchanged at 4.14 kt). The notebook packages an `android_assets` bundle for the app.

### 2B. SOS message priority classification

**Task.** Classify a free-text emergency message as **Critical**, **High** or **Low** priority.

**Data and labels.** Disaster-response message CSVs (train 19,115, validation 2,336, test 2,397 messages). The CSVs carry humanitarian topic tags rather than urgency labels, so provisional priorities were derived with transparent rules:

| Priority | Rule |
|---|---|
| Critical | tagged search-and-rescue, missing people or death, or contains phrases such as "trapped", "not breathing", "under rubble", "people are dying" |
| High | tagged medical help, water, food, shelter, clothing, transport, buildings, electricity, floods, storm, fire, earthquake, security or aid centres, or contains words such as "urgent", "stranded", "injured", "evacuate" |
| Low | everything else |

Class balance (train): Low 10,331 · High 7,357 · Critical 1,427. Class-weighted loss compensates for the imbalance.

**Results on the held-out test split (2,397 messages).**

| Model | Parameters | Accuracy | Macro F1 | Critical precision | Critical recall |
|---|---:|---:|---:|---:|---:|
| BiLSTM baseline | 3.65 M | 0.787 | 0.735 | 0.48 | 0.79 |
| **DistilBERT** (fine-tuned, 2 epochs) | 66.96 M | **0.840** | **0.822** | **0.71** | **0.87** |

DistilBERT confusion matrix (rows = true Low/High/Critical): `[[1040, 139, 17], [170, 843, 37], [11, 9, 131]]`.

**ONNX export for mobile.** `DistilBERT_ONNX_Export,_INT8_Quantization_&_Parity_Verification.ipynb` exports the fine-tuned checkpoint to ONNX and checks parity with PyTorch:

| Variant | Size | Agreement with PyTorch | Max logit difference | Mean CPU latency (Colab) |
|---|---:|---:|---:|---:|
| PyTorch FP32 | 255.5 MB | — | — | 83.2 ms |
| ONNX FP32 | 255.6 MB | 100 % | 9.5 × 10⁻⁷ | 27.4 ms |
| ONNX INT8 (dynamic) | 64.3 MB | 100 % | 0.32 | 20.0 ms |

The parity run did not find the labelled CSVs in its Drive search path and fell back to a 120-item placeholder set, so the accuracy and calibration figures printed in that notebook are not meaningful; the agreement, size and latency figures are. The FP32 ONNX model is the one bundled in the app.

> These priorities come from heuristic labels. They can help order requests but must not replace human judgement or emergency services.

---

## Part 3 — Mobile Application Development

### Overview

A native Android app (minimum Android 7.0, API 24; target API 37) written in Kotlin with Jetpack Compose and Material 3, following MVVM with `ViewModel`, `StateFlow` and coroutines. It has 19 navigation routes, all implemented, across 81 Kotlin source files (about 15,600 lines), plus a small FastAPI server in [`backend/`](backend/) that receives uploaded SOS requests.

### Features

**Home dashboard**
- Fused-location GPS fix (balanced power, last-known fallback), reverse-geocoded place name, and the nearest of 212 bundled coastal places with distance.
- Current 10 m wind from Open-Meteo in km/h and knots, direction in degrees and compass point, and the IMD category (Below Depression → Super Cyclonic Storm) with an expandable reference table.
- **Wind speed forecast** for +3 h, +6 h and +9 h from Open-Meteo's hourly series (in the place's own time zone): each row shows the clock time, knots and km/h, a bar coloured by IMD band, and the change from now with an up or down arrow.
- **LIVE DATA / SAVED DATA** badge with update time. Up to **8 location-tagged readings** (including their forecast) are cached in DataStore; a reading is reused only within 0.05° of the requested place, so another city's data is never shown.
- Offline map preview, search across 7,205 Indian places (GeoNames) with ranked suggestions and a dedicated search mode, ONLINE/OFFLINE badge, offline dialog, pull-to-refresh and automatic refresh when connectivity returns.

**Emergency features**
- **Emergency Services hub** with a circular SOS button, a one-tap **Call 112** button (opens the dialer) and links to Emergency Information, Family & Friends and Volunteer Assistance.
- **On-device SOS priority:** the message is tokenised by a Kotlin WordPiece tokenizer and classified **on the phone** by the DistilBERT ONNX model through ONNX Runtime, with no network. A result card shows the priority and optional GPS coordinates; **Save locally** stores it in Room as `QUEUED_OFFLINE`. Mostly-unknown text is marked "Unclassified — High", and if the model cannot run the user can continue as Unclassified.
- **Bluetooth SOS relay (no network needed):** while the SOS screen is open, each phone advertises a CycloneConnect BLE service and runs a GATT server, so it can receive. After analysis, **Send SOS to nearby phone** scans for that service (25 s timeout), connects, requests a 185-byte MTU and writes the message with its GPS position (165 bytes at most). Receivers **store and forward** it: each message carries an ID and a hop count (3), duplicates are ignored, stored messages expire after 1 hour, and a phone with the SOS screen open passes them on every 30 s. The receiver shows a **Received SOS** banner. Pause/Resume, permission prompts and Bluetooth-enable prompts are built in.
- **SOS upload with receipts:** **Retry sync** posts every queued request to the demo server, which returns a receipt; the request then shows **Synced (demo)**. Each request has its own UUID and the server is idempotent, so a retry never creates a duplicate.
- **Emergency contacts:** per-account contacts in Room with add/edit/soft-delete, search, call (`ACTION_DIAL`) and SMS (`ACTION_SENDTO`), synchronised with Cloud Firestore at `users/{uid}/contacts/{contactId}`. Local `PENDING` changes are never overwritten, and a row is marked synced only if it was not edited during upload.
- **Emergency Information** (searchable before/during/after-cyclone guidance and India helplines), **Volunteer Assistance** (request help) and **Volunteer** (register to help) forms with date/time pickers and validation, saved in Room with schema migrations.

**Other screens**
- **Cyclone Map** (MapLibre + OpenFreeMap): user location, nearest coast and a clearly labelled demonstration storm track.
- **Regional News:** Google News RSS for 8 regions, de-duplicated, last 30 days, newest first.
- **Accounts:** Firebase email/password and Google sign-in via Credential Manager; Profile; password change with re-authentication.
- **Charities** (4 verified organisations, links to their own donation pages), **Help & Support** (searchable FAQs, e-mail support), **Privacy**, **About** (Version 0.1).
- **Settings:** Location & Safety (use device location; share location with SOS), Offline & Connectivity (connection status; force offline mode), Accessibility (text size Normal / Large ×1.15 / Extra Large ×1.30, high contrast, reduce animations), Account Security.

### Demo SOS server

[`backend/main.py`](backend/main.py) is a FastAPI service with SQLite storage:

| Endpoint | Purpose |
|---|---|
| `GET /health` | Liveness check |
| `POST /api/v1/sos` | Store an SOS (`request_id`, `message`, `priority`, `latitude`, `longitude`, `created_at`) and return `receipt_id`, `received_at` and `duplicate` |
| `GET /api/v1/sos?limit=100` | List received requests, newest first |
| `GET /api/v1/sos/{request_id}` | One received request |
| `GET /api/v1/forecast/wind` | CNN-TCN 3 h / 6 h / 9 h predictions for the newest storm time present in all three saved test-set files (labelled "not live forecasts") |

The server validates that the message is not blank and that coordinates are both present (and in range) or both absent. A server receipt confirms storage only; **it does not alert emergency services.**

### Design decisions

- **Offline first.** Every write (SOS, contacts, forms) goes to Room before anything else, and every read shows local data immediately. Network work (weather, sync, upload) is an enhancement on top, and the interface always states whether data is live, saved, queued or synced.
- **Several ways out for an SOS.** The 112 call needs a cellular signal, the Bluetooth relay needs nothing but nearby phones running the app, and the upload needs a network. The app offers all three and labels what each one does.
- **On-device inference.** Classifying SOS text on the phone keeps working without a network and keeps the message private. The tokenizer is written in Kotlin and was verified token for token against the reference.
- **Honest emergency UX.** The 112 button is always visible next to SOS, statuses say "Queued offline" or "Synced (demo)", a note states that saves and receipts do not alert responders, and the demonstration storm track is labelled as such.
- **One theme, every screen.** All components read colours and type from `MaterialTheme`, so dark mode, high contrast and text scaling apply everywhere without per-screen code.
- **Defensive state.** Guarded navigation ignores double taps; ViewModels cancel stale jobs; every Bluetooth call handles a revoked permission without crashing; the BLE advertisement carries only the service UUID, not the device name.

### Screenshots

Captured on Android devices on 18 December 2026; images are in [`docs/screenshots/`](docs/screenshots/). Screens are shown in the light theme, plus one dark-theme and one high-contrast example; the splash animation runs on its dark background. The Bluetooth screenshot predates the relay format, so its priority label no longer appears for newly sent messages.

| Splash | Home dashboard | Forecast, map, search | Navigation drawer |
|---|---|---|---|
| <img src="docs/screenshots/splash.jpg" width="180" alt="Splash"> | <img src="docs/screenshots/home.jpg" width="180" alt="Home dashboard"> | <img src="docs/screenshots/home_lower.jpg" width="180" alt="Forecast, map and search"> | <img src="docs/screenshots/drawer.jpg" width="180" alt="Navigation drawer"> |

| Location search | Viewing another city | Cyclone map | Regional news |
|---|---|---|---|
| <img src="docs/screenshots/search.jpg" width="180" alt="Location search"> | <img src="docs/screenshots/search_result.jpg" width="180" alt="Viewing another city"> | <img src="docs/screenshots/cyclone_map.jpg" width="180" alt="Cyclone map"> | <img src="docs/screenshots/regional_news.jpg" width="180" alt="Regional news"> |

| Emergency Services | Emergency SOS | SOS received over Bluetooth | Emergency information |
|---|---|---|---|
| <img src="docs/screenshots/emergency_services.jpg" width="180" alt="Emergency Services"> | <img src="docs/screenshots/sos.jpg" width="180" alt="Emergency SOS with Bluetooth receiver active"> | <img src="docs/screenshots/sos_bluetooth_received.jpg" width="180" alt="SOS received over Bluetooth and a saved Critical request"> | <img src="docs/screenshots/emergency_info.jpg" width="180" alt="Emergency information"> |

| My Contacts (synced) | Add contact | Family & Friends | Volunteer assistance |
|---|---|---|---|
| <img src="docs/screenshots/contacts.jpg" width="180" alt="My Contacts (synced)"> | <img src="docs/screenshots/add_contact.jpg" width="180" alt="Add contact"> | <img src="docs/screenshots/family_friends.jpg" width="180" alt="Family & Friends"> | <img src="docs/screenshots/volunteer_assistance.jpg" width="180" alt="Volunteer assistance"> |

| Assistance (continued) | Volunteer registration | Volunteer availability | Charities |
|---|---|---|---|
| <img src="docs/screenshots/volunteer_assistance_lower.jpg" width="180" alt="Volunteer assistance, continued"> | <img src="docs/screenshots/volunteer_registration.jpg" width="180" alt="Volunteer registration"> | <img src="docs/screenshots/volunteer_availability.jpg" width="180" alt="Volunteer availability"> | <img src="docs/screenshots/charities.jpg" width="180" alt="Charities"> |

| Login | Create account | Profile (guest) | Profile (continued) |
|---|---|---|---|
| <img src="docs/screenshots/login.jpg" width="180" alt="Login"> | <img src="docs/screenshots/register.jpg" width="180" alt="Create account"> | <img src="docs/screenshots/profile_guest.jpg" width="180" alt="Profile in guest mode"> | <img src="docs/screenshots/profile_guest_lower.jpg" width="180" alt="Profile, continued"> |

| Settings | Location & Safety | Offline & Connectivity | Accessibility (Extra Large) |
|---|---|---|---|
| <img src="docs/screenshots/settings.jpg" width="180" alt="Settings"> | <img src="docs/screenshots/location_safety.jpg" width="180" alt="Location & Safety"> | <img src="docs/screenshots/offline_connectivity.jpg" width="180" alt="Offline & Connectivity"> | <img src="docs/screenshots/accessibility_extra_large.jpg" width="180" alt="Accessibility with Extra Large text"> |

| Password & Security | Help & Support | Privacy | About |
|---|---|---|---|
| <img src="docs/screenshots/password_security.jpg" width="180" alt="Password & Security"> | <img src="docs/screenshots/help_support.jpg" width="180" alt="Help & Support"> | <img src="docs/screenshots/privacy.jpg" width="180" alt="Privacy"> | <img src="docs/screenshots/about.jpg" width="180" alt="About"> |

| Offline dialog | Saved data offline | Dark theme | High contrast |
|---|---|---|---|
| <img src="docs/screenshots/offline_dialog.jpg" width="180" alt="Offline dialog"> | <img src="docs/screenshots/offline_saved_data.jpg" width="180" alt="Saved data offline"> | <img src="docs/screenshots/home_dark.jpg" width="180" alt="Dark theme"> | <img src="docs/screenshots/home_high_contrast.jpg" width="180" alt="High contrast"> |

### System architecture

[![Architecture diagram of sinchanabm-ux/cycloneconnect](https://gitdiagram.com/sinchanabm-ux/cycloneconnect/diagram.png)](https://gitdiagram.com/sinchanabm-ux/cycloneconnect?utm_source=readme&utm_medium=picture)

The full screen-and-data architecture is in [`docs/CycloneConnect_System_Architecture.svg`](docs/CycloneConnect_System_Architecture.svg) (PNG: [`docs/CycloneConnect_System_Architecture.png`](docs/CycloneConnect_System_Architecture.png)). The app flow in short:

```mermaid
flowchart LR
    A[Install and open app] --> B[Splash] --> H{Home}
    H --> N[Regional news feed]
    H --> M[Cyclone map]
    H --> C[My contacts]
    H --> E{Emergency Services}
    H --> S{Side menu}
    E --> E1[SOS] --> D[Phone dialer 112]
    E1 <-.->|Bluetooth LE relay| PH[Nearby phones]
    E1 -.->|Retry sync| SV[(Demo SOS server)]
    E --> E2[Emergency info]
    E --> E3[Family & friends]
    E --> E4[Volunteer assistance]
    S --> P{My profile}
    P --> P1[Create account]
    P --> P2[Log in]
    S --> S1[Home]
    S --> S2[Volunteer]
    S --> S3[Charities]
    S --> S4[Privacy]
    S --> S5[Help & support]
    S --> ST{Settings}
    S --> S6[Dark mode switch]
    S --> S7[About]
    ST --> T1[Location & safety]
    ST --> T2[Offline & connectivity]
    ST --> T3[Accessibility]
    ST --> T4[Account security]
```

| Layer | Components |
|---|---|
| Presentation | Compose screens, `BleSosSection`, `AppTopBar`, `CycloneConnectTheme` (light, dark, high contrast, scaled type) |
| State | `HomeViewModel`, `WindViewModel`, `SosViewModel`, `ContactsViewModel`, `AuthViewModel`, `NewsViewModel`, `ConnectivityViewModel` |
| Data | `WeatherRepository` + `WeatherCacheDataStore`, `LocationHelper`, `DistilBertPriorityClassifier`, `BleSosManager`, `RelayStore`, `SosBackendClient`, `ContactRepository` + DAOs, `AuthManager`, `NewsRepository`, `SettingsDataStore`, `ConnectivityObserver` |
| Storage | Room: `cycloneconnect_sos.db` (v4, with request UUID and server receipt), `cycloneconnect_contacts.db`, `cycloneconnect_assistance.db`, `cycloneconnect_volunteers.db`; DataStore: settings, weather cache; SharedPreferences: relay messages; Firestore: contacts; server: SQLite `sos_requests` |

### Technology stack

| Area | Library / version |
|---|---|
| Language, build | Kotlin 2.2.10, Java 17 target, Gradle 9.6.0, AGP 9.4.1, KSP |
| UI | Compose BOM 2026.02.01, Material 3, Material Icons Extended, Navigation Compose 2.10.2 |
| Architecture | Lifecycle 2.11.0, Coroutines 1.10.2, WorkManager 2.10.1 |
| Storage | Room 2.8.4, DataStore Preferences 1.1.7 |
| Firebase | Firebase BoM 34.15.0 (Auth, Firestore), Credential Manager 1.3.0, Google ID 1.1.1 |
| On-device ML | ONNX Runtime Android 1.20.0 |
| Short-range radio | Android Bluetooth LE APIs (advertiser, scanner, GATT server and client) |
| Maps, location | MapLibre Android 13.8.0, Play Services Location 21.3.0 |
| Networking | Retrofit 2.11.0, OkHttp 4.12.0, kotlinx-serialization 1.7.3 |
| Server | Python 3, FastAPI, Uvicorn, SQLite |

### Privacy and permissions

Declared permissions: `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` (dashboard, map, optional SOS coordinates), `INTERNET` and `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, and for Bluetooth SOS `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_CONNECT` and `BLUETOOTH_ADVERTISE` on Android 12+ (`BLUETOOTH` and `BLUETOOTH_ADMIN` up to Android 11). Bluetooth LE is an optional feature, so the app installs on devices without it. Calls and SMS use intents, so no `CALL_PHONE` or `SEND_SMS` permission is needed. SOS text is classified on the device and leaves it only when the user sends it over Bluetooth or taps Retry sync; Bluetooth SOS messages (including GPS) are unencrypted, are forwarded to other CycloneConnect phones, and are readable by any of them. Backup rules exclude the app's databases, preferences and files. Clear-text HTTP is enabled only for the local demo server.

### Testing

**Automated, on the app's own Kotlin source (JVM, Kotlin 2.2.10) — 54 of 54 passed**
- IMD category at every boundary (16.9/17, 27.9/28, 33.9/34, 47.9/48, 63.9/64, 89.9/90, 119.9/120 kt), non-finite input and km/h conversion.
- Both place datasets (7,205 and 212 entries), blank query, result limit, prefix ranking, case-insensitivity, exact "City, State" match, unknown places and nearest-coast selection.
- The Kotlin WordPiece tokenizer produced **identical token IDs** to the Hugging Face `tokenizers` reference on 12 emergency messages, truncated long input to 128 tokens and marked emoji-only input as Unclassified.
- The forecast selector (`forecastAt`): +3/+6/+9 h, rounding at 30 minutes, crossing midnight, 12 PM label, end of series, missing hourly block, gaps, and the knots shown.

**Automated, on the demo server (FastAPI `TestClient`, empty database) — 13 of 14 passed**
- Health check; valid SOS gets a receipt; the same `request_id` returns the same receipt with `duplicate: true`; blank message, half-present coordinates, out-of-range latitude/longitude and missing `created_at` are rejected with 422; listing, lookup and 404 for an unknown ID.
- The forecast endpoint returns 503 because `main.py` reads `backend/forecast_data/`, but the CSV files are in `backend/forecast data/` (with a space). Rename the folder to fix it.

**Instrumented (`CycloneTests.kt`)**
- Four tests: duplicate relay messages are ignored, the last hop is not forwarded, a phone ignores its own echo, and the SACHET alerts card renders.

**On Android devices** 
- Bluetooth, two real phones: two-way communication works, with each phone able to send and receive. The detailed Bluetooth result below is from an earlier build, before the MTU and relay changes.
- Every screen above was checked against its intended behaviour, including hand-checked numbers (for example 10.0 km/h shown as 5.4 kt, and +3 h 9.4 km/h shown as 5.1 kt, down 0.3).
- Bluetooth: the receiver started automatically, the send button waited for analysis, and an SOS sent from one phone arrived on another as **Received SOS • CRITICAL**. Only the first 18 bytes of the message text arrived (`[CRITICAL] death i` for "death in nearby building"), because the receiver keeps only the first piece of a long GATT write (a fix has since been added).
- Sync: the server database records five requests uploaded by one Retry sync within 0.29 s, including three requests migrated from the previous database version.

Search over 7,205 places takes a median of 0.49 ms per query on the JVM.

---

## Integration status

| Link | Status |
|---|---|
| Big Data → Deep Learning (curated Parquet → training) | ✅ In use by all forecasting notebooks |
| Deep Learning → Big Data (ConvLSTM test predictions → MongoDB `predictions`) | ✅ 1,013 documents loaded and verified |
| Deep Learning → App (DistilBERT ONNX → on-device SOS) | ✅ Bundled and running through ONNX Runtime |
| App → demo server (SOS upload with receipts) | ✅ FastAPI + SQLite, idempotent, tested |
| App ↔ App (SOS over Bluetooth LE) | ✅ Two-way communication tested between two real phones; ⏳ multi-hop relay (three or more phones) not yet tested |
| Deep Learning → demo server (CNN-TCN 3/6/9 h test-set predictions) | ⏳ Endpoint implemented; rename `backend/forecast data/` to `forecast_data/`. The app does not call it yet |
| Deep Learning → App (forecasting models → storm track on the map) | ⏳ TFLite models exported and verified; the app's forecast rows use Open-Meteo and the map uses a demonstration track |
| NDMA SACHET → App (official alerts) | ⏳ Alerts card written, not yet placed on a screen |
| MongoDB → App (alerts, SOS delivery) | ⏳ Collections, indexes and schemas prepared; the app uploads to the SQLite demo server instead |

---

## Getting started

### Android app

1. Install Git LFS **before cloning** and pull the model: `git lfs install && git clone <repo> && git lfs pull`. A GitHub "Download ZIP" contains only a 134-byte LFS pointer instead of the 268 MB `app/src/main/assets/model.onnx`; the app detects this and shows an error on the SOS screen.
2. Open the project in Android Studio and let Gradle sync.
3. Firebase: the repository includes `app/google-services.json` for the team's project. To use your own, create a Firebase project, enable Email/Password and Google sign-in and Cloud Firestore, add the Android app with your SHA-1, and replace the file.
4. Run on a device or emulator with Android 7.0+ and location enabled. For Bluetooth SOS, use two phones with Bluetooth on (one must support BLE advertising) and open the SOS screen on both.

### Demo SOS server

1. On Windows, double-click `backend/run_windows.bat` (it creates a virtual environment, installs FastAPI and Uvicorn, and serves on port 8000). Elsewhere: `cd backend && pip install -r requirements.txt && python -m uvicorn main:app --host 0.0.0.0 --port 8000`.
2. The app posts to `http://127.0.0.1:8000`. On a USB-connected phone run `adb reverse tcp:8000 tcp:8000` so that address reaches the computer.
3. Interactive API docs are at `http://127.0.0.1:8000/docs`; `GET /api/v1/sos` lists what the server has received.

### Big Data pipeline

1. Configure HDFS and Spark, create `/project/raw/ibtracs/ibtracs.csv`, and prepare a list of GridSat relative paths.
2. Run, in order: `download_gridsat.py`, `step5_ibtracs.py`, generate `gridsat_times.txt` and `gridsat_paths.txt`, `step6_match.py`, `step7_patches.py`, then the check and query scripts with `spark-submit`.
3. For MongoDB, open the two notebooks in Colab, enter Atlas credentials when prompted, and upload the curated archive or prediction CSV when asked.

### Deep Learning notebooks

Designed for Google Colab with a T4 GPU (TensorFlow 2.21, Keras 3.15, PyTorch + Transformers for DistilBERT). Install the packages in `requirements.txt`. Place `cyclone_data.tar.gz` in `MyDrive/CycloneConnect/` or upload it when prompted. Recommended order: the final horizon runs in `tflite/one_channel` and `tflite/both_channels`, then `Comparison_of_one_vs_two_channels`, `5_ablation_and_noise_analysis` and `1_export_tflite_for_app`. For SOS, run `CycloneConnect_DistilBERT (1).ipynb` and then the ONNX export notebook.

---

## Limitations and future work

**Big Data:** paths are machine-specific; the cluster setup is not scripted; the pipeline is batch-only (no streaming ingestion of near-real-time imagery).

**Deep Learning:** the final test set has only 8 storms (119 samples), so intervals are wide; image-only models do not beat persistence; CNN + TCN depends on accurate current wind; SOS labels are heuristic and English-only, and should be reviewed and partly hand-labelled with domain experts.

**Mobile:** the Bluetooth relay works only while the SOS screen is open, is unencrypted, and has not been tested across several hops; relayed messages carry no priority label; uploads run when the user taps Retry sync, to a local demo server that does not alert anyone; volunteer and assistance records stay on the device; the map's storm track is demonstration data; the bundled FP32 model makes the app large (the verified INT8 model would cut it to 64 MB); the SACHET alerts card is not yet shown in the app; no push notifications yet.

**Next steps:** test the relay on three or more phones and add the priority to the relayed message; run the relay in the background (`BleRelayService` exists but is not started yet); queue `SosSyncWorker` after each save and host the server on HTTPS; show the CNN-TCN forecasts on the map; add the SACHET alerts card to the home screen; bundle the INT8 SOS model; regional-language support; more UI tests.

---

## Team

| Name | USN |
|---|---|
| Hema Shree G | 1BM24CD071 |
| Sinchana B M | 1BM24CD072 |

**Guide:** Dr. Shyamala G, Professor and Head, Department of Computer Science and Engineering (Data Science), BMS College of Engineering, Bengaluru.

---

## Data sources, credits and references

- Knapp, K. R. et al. (2011). *Globally gridded satellite observations for climate studies*. Bulletin of the American Meteorological Society — GridSat-B1, NOAA NCEI.
- Knapp, K. R. et al. (2010). *The International Best Track Archive for Climate Stewardship (IBTrACS)*. Bulletin of the American Meteorological Society.
- Sanh, V., Debut, L., Chaumond, J., Wolf, T. (2019). *DistilBERT, a distilled version of BERT: smaller, faster, cheaper and lighter*. arXiv:1910.01108.
- India Meteorological Department, classification of cyclonic disturbances over the North Indian Ocean.
- Place names © [GeoNames](https://www.geonames.org/) (CC BY 4.0); see `app/src/main/assets/GEONAMES_ATTRIBUTION.txt`.
- Weather data: [Open-Meteo](https://open-meteo.com/). Map data © OpenStreetMap contributors, tiles © [OpenFreeMap](https://openfreemap.org/).
- Android Developers, [Bluetooth Low Energy](https://developer.android.com/develop/connectivity/bluetooth/ble/ble-overview); [FastAPI](https://fastapi.tiangolo.com/).
- Typeface: Atkinson Hyperlegible, Braille Institute of America.

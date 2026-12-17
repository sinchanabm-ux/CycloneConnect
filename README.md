# CycloneConnect

**Cyclone data engineering, deep-learning forecasting and an offline-first disaster-preparedness Android app**

CycloneConnect is an academic project from the Department of Computer Science and Engineering (Data Science), BMS College of Engineering. It brings together three courses, **Big Data Analytics**, **Deep Learning** and **Mobile Application Development**, as three connected workstreams:

| Workstream | What it does | Where it lives |
|---|---|---|
| **Big Data Analytics** | Ingests NOAA GridSat-B1 satellite imagery and IBTrACS best-track records into HDFS, cleans and time-matches them with Apache Spark, extracts storm-centred image patches, and publishes curated records and model predictions to MongoDB Atlas. | [`big_data/`](big_data/) |
| **Deep Learning** | Trains and compares seven satellite-image models for 3-, 6- and 9-hour cyclone wind-speed forecasting, exports them to TensorFlow Lite, and fine-tunes a DistilBERT classifier that assigns SOS messages a Critical, High or Low priority. | [`deep_learning/`](deep_learning/) |
| **Mobile Application Development** | A Kotlin and Jetpack Compose Android app with a location-aware wind dashboard, on-device SOS priority classification, offline-first emergency contacts, a cyclone map, news, volunteer and assistance forms, and accessibility settings. | [`app/`](app/) |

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
    subgraph MAD["Android app"]
        D3 -->|model.onnx| SOS[On-device SOS<br/>priority]
        T2 -.->|planned| HZ[3H / 6H / 9H<br/>forecast cards]
        OM[Open-Meteo] --> W[Wind dashboard]
        FB[Firebase Auth<br/>+ Firestore] --> C[Accounts and contacts]
    end
```

The satellite pipeline (Big Data) produces the training data for the forecasting models (Deep Learning), whose evaluated predictions are stored back in MongoDB. The SOS classifier (Deep Learning) is deployed inside the Android app and runs entirely on the phone. The forecasting models have been exported to TensorFlow Lite and the app already has 3-, 6- and 9-hour forecast slots and a storm-track map ready for them; connecting the two is the next integration step.

---

## Repository structure

```text
CycloneConnect/
├── app/                                   Android application (Kotlin, Jetpack Compose)
│   └── src/main/
│       ├── assets/                        place datasets, model.onnx (Git LFS), vocab.txt, priority_labels.json
│       ├── java/com/example/cycloneconnect/
│       │   ├── auth/  cyclone/  navigation/  viewmodel/
│       │   ├── data/   assistance, contacts, cyclone, location, network, news,
│       │   │           preferences, sos, volunteer, weather
│       │   └── ui/     components, screens (auth, news, sidemenu, settings, sos, splash), theme
│       └── res/                           fonts, drawables, backup rules
├── docs/screenshots/                      app screenshots used in this README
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

A native Android app (minimum Android 7.0, API 24; target API 37) written in Kotlin with Jetpack Compose and Material 3, following MVVM with `ViewModel`, `StateFlow` and coroutines. It has 19 navigation routes, all implemented, across 69 Kotlin source files (about 12,800 lines).

### Features

**Home dashboard**
- Fused-location GPS fix (balanced power, last-known fallback), reverse-geocoded place name, and the nearest of 212 bundled coastal places with distance.
- Current 10 m wind from Open-Meteo in km/h and knots, direction in degrees and compass point, and the IMD category (Below Depression → Super Cyclonic Storm) with an expandable reference table.
- **LIVE DATA / SAVED DATA** badge with update time. Up to **8 location-tagged readings** are cached in DataStore; a reading is reused only within 0.05° of the requested place, so another city's data is never shown. When offline, the cache is read directly.
- **Cyclone model horizons** cards (3H / 6H / 9H) ready for the forecasting models, and a live MapLibre map preview.
- Search across 7,205 Indian places (GeoNames) with ranked suggestions, recommended coastal cities on an empty query, and a dedicated search mode.
- ONLINE/OFFLINE badge, offline dialog, pull-to-refresh, and automatic refresh when connectivity returns.

**Emergency features**
- **Emergency Help hub** with a circular SOS button, a one-tap **Call 112** button (opens the dialer) and links to Emergency Information, Family & Friends and Volunteer Assistance.
- **SOS:** the message is tokenised by a Kotlin WordPiece tokenizer and classified **on the device** by the DistilBERT ONNX model through ONNX Runtime—no network needed. A review card shows the priority, optional GPS coordinates and the message; saving stores it in Room as `QUEUED_OFFLINE`. Messages with mostly unknown tokens are marked "Unclassified — treat as High". Saving is refused if the text changed after analysis.
- **Emergency contacts:** per-account contacts in Room with add/edit/soft-delete, search, call (`ACTION_DIAL`) and SMS (`ACTION_SENDTO`), synchronised with Cloud Firestore at `users/{uid}/contacts/{contactId}`. Local `PENDING` changes are never overwritten, and a row is marked synced only if it was not edited during upload.
- **Emergency Information:** searchable before/during/after-cyclone guidance, evacuation advice and India helplines.
- **Volunteer Assistance** (request help) and **Volunteer** (register to help) forms with date/time pickers and validation, saved in Room with schema migrations.

**Other screens**
- **Cyclone Map** (MapLibre + OpenFreeMap): user location, nearest coast and a clearly labelled demonstration storm track.
- **Regional News:** Google News RSS for 8 regions, de-duplicated, last 30 days, newest first.
- **Accounts:** Firebase email/password and Google sign-in via Credential Manager; Profile; password change with re-authentication.
- **Charities** (4 verified organisations, links to their own donation pages), **Help & Support** (searchable FAQs, e-mail support), **Privacy**, **About**.
- **Settings:** Location & Safety (use device location; share location with SOS), Offline & Connectivity (connection status; force offline mode), Accessibility (text size Normal / Large ×1.15 / Extra Large ×1.30, high contrast, reduce animations), Account Security.

### Design decisions

- **Offline first.** Every write (SOS, contacts, forms) goes to Room before anything else, and every read shows local data immediately. Network work (weather, sync) is an enhancement on top, and the interface always states whether data is live, saved, queued or synced.
- **On-device inference.** Classifying SOS text on the phone keeps working without a network and keeps the message private. The tokenizer is written in Kotlin so the app needs no Python or tokenizer library, and its output was verified token for token against the reference.
- **Honest emergency UX.** The 112 button is always visible next to SOS, saved requests are labelled "not delivered", and the demonstration storm track and model cards are labelled as such.
- **One theme, every screen.** All components read colours and type from `MaterialTheme`, so dark mode, high contrast and text scaling apply everywhere without per-screen code.
- **Defensive navigation and state.** Guarded navigation ignores double taps; ViewModels cancel stale jobs so a slow response for an old location cannot overwrite a newer one; coroutine cancellation is never mistaken for a network error.
- **Minimal permissions.** Location only when a feature needs it, with separate switches for device location and SOS coordinates; no call, SMS, contacts, camera or Bluetooth permissions.

### Screenshots

Captured on an Android phone (1080 × 2400) on 17 December 2026. Images are in [`docs/screenshots/`](docs/screenshots/).

| Splash | Home dashboard | Search and Stay Connected | Cyclone map |
|---|---|---|---|
| <img src="docs/screenshots/splash.jpg" width="180" alt="Splash"> | <img src="docs/screenshots/home.jpg" width="180" alt="Home dashboard"> | <img src="docs/screenshots/home_lower.jpg" width="180" alt="Search and Stay Connected"> | <img src="docs/screenshots/cyclone_map.jpg" width="180" alt="Cyclone map"> |

| Location search | Viewing another city | Dark theme | High contrast |
|---|---|---|---|
| <img src="docs/screenshots/search.jpg" width="180" alt="Location search"> | <img src="docs/screenshots/search_result.jpg" width="180" alt="Viewing another city"> | <img src="docs/screenshots/home_dark.jpg" width="180" alt="Dark theme"> | <img src="docs/screenshots/home_high_contrast.jpg" width="180" alt="High contrast"> |

| Emergency Help | Emergency SOS | Emergency information | Family & Friends |
|---|---|---|---|
| <img src="docs/screenshots/emergency_help.jpg" width="180" alt="Emergency Help"> | <img src="docs/screenshots/sos.jpg" width="180" alt="Emergency SOS"> | <img src="docs/screenshots/emergency_info.jpg" width="180" alt="Emergency information"> | <img src="docs/screenshots/family_friends.jpg" width="180" alt="Family & Friends"> |

| My Contacts (synced) | Add contact | Volunteer assistance | Volunteer registration |
|---|---|---|---|
| <img src="docs/screenshots/contacts.jpg" width="180" alt="My Contacts (synced)"> | <img src="docs/screenshots/add_contact.jpg" width="180" alt="Add contact"> | <img src="docs/screenshots/volunteer_assistance.jpg" width="180" alt="Volunteer assistance"> | <img src="docs/screenshots/volunteer_registration.jpg" width="180" alt="Volunteer registration"> |

| Offline & Connectivity | Offline dialog | Saved data offline | Accessibility |
|---|---|---|---|
| <img src="docs/screenshots/offline_connectivity.jpg" width="180" alt="Offline & Connectivity"> | <img src="docs/screenshots/offline_dialog.jpg" width="180" alt="Offline dialog"> | <img src="docs/screenshots/offline_saved_data.jpg" width="180" alt="Saved data offline"> | <img src="docs/screenshots/accessibility.jpg" width="180" alt="Accessibility"> |

| Settings | Location & Safety | Password & Security | Profile |
|---|---|---|---|
| <img src="docs/screenshots/settings.jpg" width="180" alt="Settings"> | <img src="docs/screenshots/location_safety.jpg" width="180" alt="Location & Safety"> | <img src="docs/screenshots/password_security.jpg" width="180" alt="Password & Security"> | <img src="docs/screenshots/profile.jpg" width="180" alt="Profile"> |

| Login | Create account | Volunteer availability | Privacy (continued) |
|---|---|---|---|
| <img src="docs/screenshots/login.jpg" width="180" alt="Login"> | <img src="docs/screenshots/register.jpg" width="180" alt="Create account"> | <img src="docs/screenshots/volunteer_availability.jpg" width="180" alt="Volunteer availability"> | <img src="docs/screenshots/privacy_lower.jpg" width="180" alt="Privacy (continued)"> |

| Regional news | Charities | Help & Support | Privacy |
|---|---|---|---|
| <img src="docs/screenshots/regional_news.jpg" width="180" alt="Regional news"> | <img src="docs/screenshots/charities.jpg" width="180" alt="Charities"> | <img src="docs/screenshots/help_support.jpg" width="180" alt="Help & Support"> | <img src="docs/screenshots/privacy.jpg" width="180" alt="Privacy"> |

### App flow

```mermaid
flowchart LR
    A[Install and open app] --> B[Splash] --> H{Home}
    H --> N[Regional news feed]
    H --> M[Cyclone map]
    H --> C[My contacts]
    H --> E{Emergency help}
    H --> S{Side menu}
    E --> E1[SOS] --> D[Phone dialer 112]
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

### Architecture

| Layer | Components |
|---|---|
| Presentation | Compose screens, `AppTopBar`, `CycloneConnectTheme` (light, dark, high contrast, scaled type) |
| State | `HomeViewModel`, `WindViewModel`, `SosViewModel`, `ContactsViewModel`, `AuthViewModel`, `NewsViewModel`, `ConnectivityViewModel` |
| Data | `WeatherRepository` + `WeatherCacheDataStore`, `LocationHelper`, `DistilBertPriorityClassifier`, `ContactRepository` + DAOs, `AuthManager`, `NewsRepository`, `SettingsDataStore`, `ConnectivityObserver` |
| Storage | Room: `cycloneconnect_sos.db`, `cycloneconnect_contacts.db`, `cycloneconnect_assistance.db`, `cycloneconnect_volunteers.db`; DataStore: settings, weather cache; Firestore: contacts |

### Technology stack

| Area | Library / version |
|---|---|
| Language, build | Kotlin 2.2.10, Java 17 target, Gradle 9.6.0, AGP 9.4.1, KSP |
| UI | Compose BOM 2026.02.01, Material 3, Material Icons Extended, Navigation Compose 2.10.2 |
| Architecture | Lifecycle 2.11.0, Coroutines 1.10.2 |
| Storage | Room 2.8.4, DataStore Preferences 1.1.7 |
| Firebase | Firebase BoM 34.15.0 (Auth, Firestore), Credential Manager 1.3.0, Google ID 1.1.1 |
| On-device ML | ONNX Runtime Android 1.20.0 |
| Maps, location | MapLibre Android 13.8.0, Play Services Location 21.3.0 |
| Networking | Retrofit 2.11.0, OkHttp 4.12.0, kotlinx-serialization 1.7.3 |

### Privacy and permissions

Only `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `INTERNET` and `ACCESS_NETWORK_STATE` are requested. Calls and SMS use intents, so no `CALL_PHONE` or `SEND_SMS` permission is needed. SOS text is classified on the device and not uploaded. Backup and device-transfer rules exclude the app's databases, preferences and files. Open-Meteo and OpenFreeMap need no API keys.

### Testing

The pure-Kotlin logic was compiled from the project's own source files with the Kotlin 2.2.10 compiler and run on the JVM (with small stand-ins for Android's `Context`/`AssetManager`). **42 of 42 tests passed:**

- IMD category at every boundary (16.9/17, 27.9/28, 33.9/34, 47.9/48, 63.9/64, 89.9/90, 119.9/120 kt), non-finite input and km/h conversion.
- Loading both place datasets (7,205 and 212 entries), blank query, result limit, prefix ranking, case-insensitivity, exact "City, State" match, rejection of unknown places, and nearest-coast selection.
- The app's WordPiece tokenizer produced **identical token IDs** to the Hugging Face `tokenizers` reference on 12 emergency messages, truncated long input to 128 tokens with `[SEP]`, and marked emoji-only input as Unclassified.

Search over 7,205 places took a median of 0.49 ms per query (95th percentile 0.70 ms) on the JVM.

The app was also checked on an Android phone (see the screenshots above). The checks confirmed GPS location and nearest coast, live wind with correct km/h-to-knot conversion, search for another city, contact sync ("Contacts synchronised successfully"), the offline dialog followed by SAVED DATA, disabled buttons until required fields are filled, and dark, high-contrast and large-text modes.

---

## Integration status

| Link | Status |
|---|---|
| Big Data → Deep Learning (curated Parquet → training) | ✅ In use by all forecasting notebooks |
| Deep Learning → Big Data (ConvLSTM test predictions → MongoDB `predictions`) | ✅ 1,013 documents loaded and verified |
| Deep Learning → App (DistilBERT ONNX → on-device SOS) | ✅ Bundled and running through ONNX Runtime |
| Deep Learning → App (forecasting TFLite → 3H/6H/9H cards, storm track) | ⏳ Models exported and verified; app slots and map ready, model not yet wired in |
| MongoDB → App (alerts, SOS delivery via an API) | ⏳ Collections, indexes and schemas prepared; API not yet built |

---

## Getting started

### Android app

1. Install Git LFS **before cloning** and pull the model: `git lfs install && git clone <repo> && git lfs pull`. A GitHub "Download ZIP" contains only a 134-byte LFS pointer instead of the 268 MB `app/src/main/assets/model.onnx`; the app detects this and shows an error on the SOS screen.
2. Open the project in Android Studio and let Gradle sync.
3. Firebase: the repository includes `app/google-services.json` for the team's project. To use your own, create a Firebase project, enable Email/Password and Google sign-in and Cloud Firestore, add the Android app with your SHA-1, and replace the file.
4. Run on a device or emulator with Android 7.0+ and location enabled.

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

**Mobile:** SOS, volunteer and assistance records are stored on the device and not yet delivered to responders; the map's storm track is demonstration data; the bundled FP32 model makes the app large (the verified INT8 model would cut it to 64 MB); no push notifications or official-alert ingestion yet.

**Next steps:** an API over MongoDB for SOS delivery and alerts; wiring the CNN + TCN TFLite model (or an API) into the 3H/6H/9H cards and map; bundling the INT8 SOS model; ingesting CAP alerts (SACHET); regional-language support; Compose UI and instrumented tests.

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
- Typeface: Atkinson Hyperlegible, Braille Institute of America.

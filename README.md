# CycloneConnect

**Cyclone data engineering, deep-learning forecasting and an offline-first disaster-preparedness Android app**

CycloneConnect is an academic project from the Department of Computer Science and Engineering (Data Science), BMS College of Engineering. It brings together three courses, **Big Data Analytics**, **Deep Learning** and **Mobile Application Development**, as three connected workstreams. Each part below is self-contained, with its own goal, method, results, setup and limitations:

| Workstream | What it does | Where it lives |
|---|---|---|
| **Big Data Analytics** | Ingests NOAA GridSat-B1 satellite imagery and IBTrACS best-track records into HDFS, cleans and time-matches them with Apache Spark, extracts storm-centred image patches, and publishes curated records and model predictions to MongoDB Atlas. | [`big_data/`](big_data/) |
| **Deep Learning** | Trains and compares seven satellite-image models for 3-, 6- and 9-hour cyclone wind-speed forecasting, exports them to TensorFlow Lite, and fine-tunes a DistilBERT classifier that assigns SOS messages a Critical, High or Low priority. | [`deep_learning/`](deep_learning/) |
| **Mobile Application Development** | A Kotlin and Jetpack Compose Android app with a location-aware wind dashboard and 3/6/9-hour wind forecast, on-device SOS priority classification, two-way encrypted SOS relay between phones over Bluetooth Low Energy, automatic SOS upload to a FastAPI demo server, offline-first emergency contacts with encrypted backups, volunteer and assistance forms, a cyclone map, news and accessibility settings. Three web pages let administrators and volunteers handle what the app sends. | [`app/`](app/), [`backend/`](backend/), [`firestore.rules`](firestore.rules) |

> **Important:** CycloneConnect is a research and software prototype. It is not an operational forecast, warning or emergency-response system. Follow advisories from the India Meteorological Department (IMD), the National Disaster Management Authority (NDMA) and local authorities, and call **112** in an emergency.

---

## Contents

- [How the three parts fit together](#how-the-three-parts-fit-together)
- [Repository structure](#repository-structure)
- [Part 1 — Big Data Analytics](#part-1--big-data-analytics)
- [Part 2 — Deep Learning](#part-2--deep-learning)
- [Part 3 — Mobile Application Development](#part-3--mobile-application-development)
- [How the parts connect today](#how-the-parts-connect-today)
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
    subgraph MAD["Android app, server and web pages"]
        D3 -->|model.onnx| SOS[On-device SOS<br/>priority]
        SOS <-->|Bluetooth LE<br/>SOS and replies| PEER[Nearby phones]
        SOS -->|automatic upload| API[FastAPI server<br/>SQLite receipts]
        API --> CTRL[SOS Control Room]
        FORMS[Volunteer and<br/>assistance forms] --> FS[(Cloud Firestore)]
        C[Accounts and<br/>contacts] <--> FS
        FS <--> DESK[Rescue Admin and<br/>Volunteer Desk]
        T1 -->|saved CNN-TCN<br/>test predictions| API
        T2 -.->|planned| MAP[Storm track on map]
        OM[Open-Meteo] --> W[Wind dashboard<br/>+ 3/6/9 h forecast]
    end
```

The satellite pipeline (Big Data) produces the training data for the forecasting models (Deep Learning), whose evaluated predictions are stored back in MongoDB. The SOS classifier (Deep Learning) is deployed inside the Android app and runs entirely on the phone; a classified SOS can then travel between nearby phones over Bluetooth or be uploaded to the demo server, where an administrator sees it in the SOS Control Room. The demo server also has an endpoint for the CNN-TCN model's saved 3-, 6- and 9-hour test-set predictions. The app's dashboard forecast currently comes from Open-Meteo, and showing the team's own forecasts on the storm-track map is the next integration step.

---

## Repository structure

```text
CycloneConnect/
├── app/                                   Android application (Kotlin, Jetpack Compose)
│   └── src/
│       ├── main/assets/                   place datasets, offline_map/ (coastline, font), model.onnx (Git LFS), vocab.txt, priority_labels.json
│       ├── main/java/com/example/cycloneconnect/
│       │   ├── auth/  cyclone/  domain/  navigation/  viewmodel/
│       │   ├── data/   account, assistance, ble, contacts, cyclone, demo, forecast, location, map, network,
│       │   │           news, preferences, sos, sync, volunteer, weather
│       │   └── ui/     components, screens (home, sidemenu, sos, splash), theme
│       ├── main/res/                      fonts, drawables, network and backup rules
│       ├── debug/                         allows plain HTTP to a local server in debug builds only
│       ├── test/                          JVM unit tests
│       └── androidTest/                   tests that run on a device or emulator
├── backend/                               FastAPI server and web pages
│   ├── main.py  rescue.py  requirements.txt  run_windows.bat
│   ├── dashboard.html, .css, .js          SOS Control Room
│   ├── admin.html, .js                    Rescue Admin
│   ├── volunteer.html, .css, .js          Volunteer Desk
│   └── forecast_data/                     CNN-TCN 3 h / 6 h / 9 h test-set predictions (CSV)
├── firestore.rules                        Cloud Firestore access rules
├── scripts/                               download and verify the SOS model without Git LFS
├── docs/                                  architecture diagrams (SVG, PNG) and screenshots/ used in this README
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
| `patches_full` | 10,814 storm-centred patches in 1,155 Parquet part files (the archive shared with the DL notebooks is 88.3 MB compressed) |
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

### Running the pipeline

1. Configure HDFS and Spark, place the IBTrACS file at `/project/raw/ibtracs/ibtracs.csv`, and prepare a list of GridSat relative paths (`<year>/GRIDSAT-B1.YYYY.MM.DD.HH.v02r01.nc`).
2. Run in order: `download_gridsat.py`, `step5_ibtracs.py`, then write `gridsat_times.txt` (one `YYYY.MM.DD.HH` per line) and `gridsat_paths.txt` (one HDFS path per line) to `/project/curated/`, then `step6_match.py` and `step7_patches.py`. The numbered steps and `demo_queries.py` run with `spark-submit`; the check and plot scripts are plain Python and read a local copy of the patches.
3. For MongoDB, open the two notebooks in Google Colab, enter the Atlas credentials when prompted, and upload the curated archive or the prediction CSV when asked.

### Limitations and next steps

- Several scripts contain machine-specific paths (`/home/sinchu/...`, `/mnt/c`, `~/gridsat_tmp`); adjust them before running elsewhere.
- `step6_match.py` checks the 21-hour history span and the 6-hour target offset; it does not separately assert that every intermediate image is exactly 3 hours apart. The Deep Learning notebooks build their own 4-frame sequences with an exact 3-hour check.
- The cluster setup and the creation of the two image lists are not scripted.
- The pipeline is batch-only. Next: streaming ingestion of near-real-time imagery, and an API on top of MongoDB Atlas.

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

**Stage 1 — first 6-hour experiments (all basins).** The notebooks in `All seven models trained using only IRWIN(one-channel)/` train each model separately on the storm-year split from `samples_6h`. Five of them use the infrared channel only; despite the folder name, the CBAM and TCN notebooks read both channels.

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

`All seven models trained using both IRWIN + IRWVP (two-channel)/` holds the first 3, 6 and 9 h two-channel training runs that came before this correction.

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
- `5_ablation_and_noise_analysis.ipynb` (North India, 99 storms, 11 test storms) isolates the image contribution: at 6 h, persistence 5.27 kt, wind-history-only TCN 4.59 kt, CNN + TCN 4.29 kt; the paired RMSE difference interval (−1.73, −0.22) shows the imagery helps. Adding Gaussian noise to the input winds degrades CNN + TCN from 4.29 kt (σ = 0) to 11.85 kt (σ = 10 kt), so accurate current-intensity input is essential. The same pattern holds at 9 h (persistence 7.73 kt, wind only 6.48 kt, CNN + TCN 5.91 kt).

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

### Running the notebooks

The notebooks are designed for Google Colab with a T4 GPU (TensorFlow 2.21 and Keras 3.15 for the forecasting models, PyTorch and Transformers for DistilBERT). `requirements.txt` lists the common packages. Place `cyclone_data.tar.gz` in `MyDrive/CycloneConnect/` or upload it when prompted; the archive is not in this repository.

1. **Forecasting:** the six horizon runs in `tflite/one_channel` and `tflite/both_channels`, then `Comparison_of_one_vs_two_channels.ipynb`, `5_ablation_and_noise_analysis.ipynb` and `1_export_tflite_for_app.ipynb`.
2. **SOS priority:** `CycloneConnect_BiLSTM_Baseline (1).ipynb` and `CycloneConnect_DistilBERT (1).ipynb`, then the ONNX export notebook.

### Limitations and next steps

- The final test set has only 8 storms (119 samples at 3 h and 6 h, 111 at 9 h), so the confidence intervals are wide.
- Image-only models do not beat persistence, and CNN + TCN depends on an accurate current wind.
- SOS labels are heuristic and English-only. Next: review and partly hand-label them with domain experts, and add regional languages.
- Next for the app: show the CNN + TCN forecasts on the map and bundle the verified INT8 SOS model.

> These priorities come from heuristic labels. They can help order requests but must not replace human judgement or emergency services.

---

## Part 3 — Mobile Application Development

### Overview

A native Android app (minimum Android 7.0, API 24; target API 37) written in Kotlin with Jetpack Compose and Material 3, following MVVM with `ViewModel`, `StateFlow` and coroutines. It has 19 navigation routes, all implemented, across 97 Kotlin source files (about 19,200 lines). A small FastAPI server in [`backend/`](backend/) receives uploaded SOS requests and serves three web pages for administrators and volunteers.

### Features

**Home dashboard**
- Fused-location GPS fix (balanced power, last-known fallback), reverse-geocoded place name, and the nearest of 212 bundled coastal places with distance.
- Current 10 m wind from Open-Meteo in km/h and knots, direction in degrees and compass point, and the IMD category (Below Depression → Super Cyclonic Storm) with an expandable reference table.
- **Wind speed forecast** for +3 h, +6 h and +9 h from Open-Meteo's hourly series (in the place's own time zone): each row shows the clock time, knots and km/h, a bar coloured by IMD band, and the change from now with an up or down arrow.
- **LIVE DATA / SAVED DATA** badge with update time. Up to **8 location-tagged readings** (including their forecast) are cached in DataStore; a reading is reused only within 0.05° of the requested place, so another city's data is never shown.
- Map preview that also works offline, search across 7,205 Indian places (GeoNames) with ranked suggestions and a dedicated search mode, ONLINE/OFFLINE badge, offline dialog, pull-to-refresh and automatic refresh when connectivity returns.

**Emergency features**
- **Emergency Services hub** with a circular SOS button, a one-tap **Call 112** button (opens the dialer) and links to Emergency Information, Family & Friends and Volunteer Assistance.
- **On-device SOS priority:** the message is tokenised by a Kotlin WordPiece tokenizer and classified **on the phone** by the DistilBERT ONNX model through ONNX Runtime, with no network. A result card shows the priority and optional GPS coordinates (the app waits at most 8 seconds for a GPS fix); **Save locally** stores it in Room as `QUEUED_OFFLINE`. Mostly-unknown text is marked "Unclassified — High". If the model cannot run, the SOS can still be sent or saved, marked Unclassified.
- **Bluetooth SOS relay (no network or cell tower needed):** an SOS travels directly between phones running CycloneConnect, and people can answer it. See [How the Bluetooth SOS relay works](#how-the-bluetooth-sos-relay-works).
- **Automatic SOS upload with receipts:** every SOS saved or sent over Bluetooth is stored on the phone first, which schedules a WorkManager job that uploads it as soon as there is a connection and retries with a growing delay. **Retry sync** does the same on demand. The server returns a receipt and the request then shows **Synced (demo)**. Each request has its own UUID and the server is idempotent, so a retry never creates a duplicate.
- **Text my emergency contacts:** opens the phone's SMS app with the SOS text, a map link (if location sharing is on) and every saved contact filled in. The user presses send.
- **Emergency contacts:** per-account contacts in Room with add/edit/soft-delete, search, call (`ACTION_DIAL`) and SMS (`ACTION_SENDTO`), synchronised with Cloud Firestore at `users/{uid}/contacts/{contactId}`. Local `PENDING` changes are never overwritten, and a row is marked synced only if it was not edited during upload.
- **Encrypted contact backup:** contacts can be exported to a password-protected `.ccbackup` file (AES-256-GCM, key derived with PBKDF2-HMAC-SHA256 and 310,000 iterations, password of at least 8 characters). Restoring works without internet or sign-in, never overwrites existing contacts, and refuses a backup from another signed-in account.
- **Emergency Information** (searchable before/during/after-cyclone guidance and India helplines), **Volunteer Assistance** (request help) and **Volunteer** (register to help, sign-in required) forms with validation. Volunteers can add several availability periods with a date-range picker.
- **Help requests that reach people:** forms are saved in Room first. If the user is signed in and agreed to be contacted, `RescueSync` uploads them to Cloud Firestore when online, and the assistance screen shows each request's live status. Guest requests stay on the phone.

**Other screens**
- **Cyclone Map** (MapLibre + OpenFreeMap), showing a clearly labelled **demonstration** storm. See [Cyclone map](#cyclone-map).
- **Regional News:** Google News RSS for 8 regions, filtered to headlines that mention India or an Indian place, de-duplicated, last 30 days, newest first.
- **Accounts:** Firebase email/password and Google sign-in via Credential Manager; Profile; password change with re-authentication; account deletion, which asks for the password or Google sign-in again, then removes the account with its cloud and local records.
- **Charities** (4 verified organisations, links to their own donation pages), **Help & Support** (searchable FAQs with links to the right screen, e-mail support, Call 112), **Privacy**, **About** (version 1.0, with links to this repository).
- **Settings:** Location & Safety (use device location; share location with SOS), Offline & Connectivity (connection status; force offline mode; saved contacts), Accessibility (text size Normal / Large ×1.15 / Extra Large ×1.30, high contrast, reduce animations), Account Security (password, delete account).
- **Splash and loading:** the logo moves from the splash screen into the Home bar while location and place data load, and placeholder shapes show while content is on its way.

### Cyclone map

| Feature | Behaviour |
|---|---|
| Storm tracker | Track, widening uncertainty cone and IMD category, with a slider for now, +3 h, +6 h and +9 h. |
| Risk card | Distance and direction to the storm, closest approach and nearest coast. **Danger** if the track comes within 150 km, **Watch** within 400 km, otherwise no threat in 9 h. It can be hidden. |
| Wind zones and rings | Three shaded zones around the storm; optional 150 km and 400 km rings. |
| Point weather | Tap for coordinates, wind, gusts, rain, temperature, humidity, pressure and IMD wind band (Open-Meteo). |
| Layers | Switches for wind zones, rings, wind dots, rain dots, latitude/longitude grid and city names. |
| Offline map | After an online visit the app saves India at zoom 0–7, plus zoom 8–11 around the user. A bundled coastline (Natural Earth) is the backup if nothing was saved. |
| Offline weather | Up to 3 days of forecast are saved for a 2° grid and the user's position; the card shows the age and distance of the saved value. |

The storm's winds, cone, zone sizes and risk distances are **illustrative values, not a forecast or IMD warning limits**.

### How the Bluetooth SOS relay works

Many pairs of Android devices can find each other only one way round: some tablets cannot advertise at all, and some phones scan poorly. The relay is therefore symmetrical. Every phone advertises, scans, runs a GATT server and acts as a GATT client, and **one connection carries messages in both directions, whichever phone opened it**.

```mermaid
sequenceDiagram
    participant A as Phone A
    participant B as Phone B
    Note over A,B: Both advertise a message digest<br/>and scan for each other
    A->>B: Connect and introduce itself
    A->>B: Messages B does not have yet
    B-->>A: Confirmed once stored on disk
    B-->>A: Messages A does not have yet
    A->>B: Confirmed once stored on disk
    Note over A,B: Both are up to date, disconnect
```

| Aspect | Behaviour |
|---|---|
| Sending | An SOS is stored first, then offered to every CycloneConnect phone in range for up to 1 hour. It shows **Waiting for a nearby device**, then **Delivered** only after another phone has confirmed saving it. |
| Priority | Critical, High, Low or Unclassified travels with the message. Replies go first, then Critical, High and Unclassified, then Low. |
| Replies | A receiver can answer **Help is coming**; the sender sees how many people replied. The sender can report **I'm safe now**, which stops the SOS spreading and tells the people who received it. Both ask for confirmation. |
| Store and forward | Each message has an ID and at most 3 hops (a higher number from another phone is cut to 3), so it and its replies can cross phones that are not in direct range. Duplicates are ignored, and IDs are remembered for 24 hours. |
| Background | `BleRelayService`, a foreground service with a permanent notification, keeps the relay running after the SOS screen is closed. A received SOS or reply raises its own notification. |
| Recovery | Failed connections are retried with a growing delay, every step has a timeout, and the radio is rebuilt after Bluetooth is switched off and on. Scan restarts stay under Android's limit. |
| Message size | Up to 175 bytes including the priority tag and GPS position, in one packet at a 247-byte MTU, or in several pieces if a device supports less. |
| Encryption | AES-256-GCM on everything exchanged. All copies of the app share one key, because any CycloneConnect phone must be able to read an SOS. This stops ordinary Bluetooth tools from reading, changing or inventing messages, but not someone who extracts the key from the app or this source code. It is not end-to-end encryption and does not prove who the sender is. Each message carries a key version, so a new key can be introduced without cutting off older installs. |

The code is in [`data/ble/`](app/src/main/java/com/example/cycloneconnect/data/ble/): `BleSosManager` (radio and protocol), `RelayStore` (messages on disk), `RelayCrypto` (encryption), `LongWriteBuffer` (reassembles long messages), `BleRelayService` (background operation).

### Server and web pages

[`backend/main.py`](backend/main.py) is a FastAPI service with SQLite storage for SOS requests:

| Endpoint | Access | Purpose |
|---|---|---|
| `GET /health` | Open | Liveness check |
| `POST /api/v1/sos` | Open | Store an SOS (`request_id`, `message`, `priority`, `latitude`, `longitude`, `created_at`) and return `receipt_id`, `received_at` and `duplicate` |
| `GET /api/v1/sos?limit=100` | Admin | List received requests, newest first |
| `GET /api/v1/sos/{request_id}` | Admin | One received request |
| `DELETE /api/v1/sos/{request_id}` | Admin | Delete a received request |
| `GET /api/v1/forecast/wind` | Open | CNN-TCN 3 h / 6 h / 9 h predictions for the newest storm time present in all three saved test-set files (labelled "not live forecasts") |

Sending an SOS needs no account, so that a guest can ask for help. Admin endpoints need a Firebase sign-in token from a user listed in `ADMIN_UIDS`. The server validates that the message is not blank and that coordinates are both present (and in range) or both absent. A server receipt confirms storage only; **it does not alert emergency services.**

The same server hosts three web pages:

| Page | Who uses it | What it does | Data |
|---|---|---|---|
| **SOS Control Room** `/dashboard` | Administrators | Lists uploaded SOS requests with search, priority filters and counts, a map link for each position, delete, Unclassified requests shown as High, and a refresh every 30 seconds | FastAPI and SQLite |
| **Rescue Admin** `/admin` | Administrators | Reviews assistance requests and volunteers, adds, edits and deletes records, ranks approved volunteers by matching place and skills, and assigns them | Cloud Firestore, live |
| **Volunteer Desk** `/volunteer` | Volunteers | Shows the requests assigned to the signed-in volunteer, who accepts or declines, starts and completes them | Cloud Firestore, live |

```mermaid
flowchart LR
    A[Assistance form<br/>in the app] --> B[(Firestore<br/>assistance)]
    V[Volunteer form<br/>in the app] --> D[(Firestore<br/>volunteers)]
    B --> R[Rescue Admin<br/>reviews and assigns]
    D --> R
    R --> G[(Firestore<br/>assignments)]
    G --> K[Volunteer Desk<br/>accept, start, complete]
    K -->|status| B
    B -->|live status| A
```

[`backend/rescue.py`](backend/rescue.py) checks the sign-in tokens. It also holds an earlier SQLite version of the volunteer, assistance and assignment endpoints; the app and the web pages use Firestore instead.

[`firestore.rules`](firestore.rules) controls who can read and change cloud data. Users reach only their own contacts, registrations and requests; a volunteer reaches only their own assignments and can change only the status of those and of the requests assigned to them; administrators are the users with a document in `admins/{uid}`; everything else is denied.

### Design decisions

- **Offline first.** Every write (SOS, contacts, forms) goes to Room before anything else, and every read shows local data immediately. Network work (weather, sync, upload) is an enhancement on top, and the interface always states whether data is live, saved, queued or synced.
- **Works if either phone can find the other.** The relay does not depend on the sender finding the receiver, which is what makes Bluetooth messaging fail one way on many device pairs.
- **Several ways out for an SOS.** The 112 call and the SMS need a cellular signal, the Bluetooth relay needs only nearby phones running the app, and the upload needs a network. The app offers all of them and labels what each one does.
- **Consent before sharing.** Volunteer and assistance forms leave the phone only if the user is signed in and agreed to be contacted.
- **On-device inference.** Classifying SOS text on the phone keeps working without a network and keeps the message private. The tokenizer is written in Kotlin and was verified token for token against the reference.
- **Honest emergency UX.** The 112 button is always visible next to SOS, statuses say "Queued offline" or "Synced (demo)", a note states that saves and receipts do not alert responders, and the demonstration storm track is labelled as such.
- **One theme, every screen.** All components read colours and type from `MaterialTheme`, so dark mode, high contrast and text scaling apply everywhere without per-screen code.
- **Defensive state.** Guarded navigation ignores double taps; ViewModels cancel stale jobs; every Bluetooth call handles a revoked permission without crashing; the BLE advertisement carries the service UUID, a random ID that changes each time the relay starts and a message digest, never the device name.

### Screenshots

Screens are grouped alphabetically. The Bluetooth exchange and the Emergency Information screen were captured in December 2026, the Cyclone Map on 2 January 2027 and the rest on 1 January 2027. All images are in [`docs/screenshots/`](docs/screenshots/). Names and phone numbers are test data. Exact GPS coordinates of the user are covered; the Cyclone Map shows the position at city level.

#### Account

| Create account | Delete account | Login | Password and Security |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/register.jpg" width="200" alt="Create account"> | <img src="docs/screenshots/delete_account.jpg" width="200" alt="Delete account"> | <img src="docs/screenshots/login.jpg" width="200" alt="Login"> | <img src="docs/screenshots/password_security.jpg" width="200" alt="Password and Security"> |

| Profile (guest) | Profile (signed in) |
|:---:|:---:|
| <img src="docs/screenshots/profile_guest.jpg" width="200" alt="Profile (guest)"> | <img src="docs/screenshots/profile_signed_in.jpg" width="200" alt="Profile (signed in)"> |

#### Bluetooth SOS (phone and tablet, in order of steps)

| 1. Phone ready, 1 device nearby | 2. Phone sends SOS | 3. Tablet receives it | 4. Tablet confirms reply |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/sos.jpg" width="200" alt="1. Phone ready, 1 device nearby"> | <img src="docs/screenshots/sos_sending.jpg" width="200" alt="2. Phone sends SOS"> | <img src="docs/screenshots/sos_received.jpg" width="200" alt="3. Tablet receives it"> | <img src="docs/screenshots/sos_help_confirm.jpg" width="200" alt="4. Tablet confirms reply"> |

| 5. Phone sees help is coming | 6. Phone notification | 7. Tablet sees sender is safe |
|:---:|:---:|:---:|
| <img src="docs/screenshots/sos_help_reply.jpg" width="200" alt="5. Phone sees help is coming"> | <img src="docs/screenshots/sos_notification.jpg" width="200" alt="6. Phone notification"> | <img src="docs/screenshots/sos_sender_safe.jpg" width="200" alt="7. Tablet sees sender is safe"> |

#### Cyclone Map

| Storm now, with wind zones | Position at +6 h | Layer switches and point weather | Distance rings and wind dots |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/cyclone_map.jpg" width="200" alt="Storm now, with wind zones"> | <img src="docs/screenshots/cyclone_map_forecast.jpg" width="200" alt="Position at +6 h"> | <img src="docs/screenshots/cyclone_map_layers.jpg" width="200" alt="Layer switches and point weather"> | <img src="docs/screenshots/cyclone_map_rings.jpg" width="200" alt="Distance rings and wind dots"> |

#### Emergency and SOS

| Emergency information | Emergency Services | Emergency SOS | SOS history and receipts |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/emergency_info.jpg" width="200" alt="Emergency information"> | <img src="docs/screenshots/emergency_services.jpg" width="200" alt="Emergency Services"> | <img src="docs/screenshots/sos_screen.jpg" width="200" alt="Emergency SOS"> | <img src="docs/screenshots/sos_history.jpg" width="200" alt="SOS history and receipts"> |

#### Family and Friends

| Add contact | Encrypted backup | Family and Friends | My Contacts |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/add_contact.jpg" width="200" alt="Add contact"> | <img src="docs/screenshots/contact_backup.jpg" width="200" alt="Encrypted backup"> | <img src="docs/screenshots/family_friends.jpg" width="200" alt="Family and Friends"> | <img src="docs/screenshots/contacts.jpg" width="200" alt="My Contacts"> |

#### Home, navigation and news

| Splash | Dashboard | Map, search and shortcuts | IMD intensity guide |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/splash.jpg" width="200" alt="Splash"> | <img src="docs/screenshots/home.jpg" width="200" alt="Dashboard"> | <img src="docs/screenshots/home_lower.jpg" width="200" alt="Map, search and shortcuts"> | <img src="docs/screenshots/intensity_guide.jpg" width="200" alt="IMD intensity guide"> |

| Location search | Viewing another city | Offline notice | Saved data offline |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/search.jpg" width="200" alt="Location search"> | <img src="docs/screenshots/search_result.jpg" width="200" alt="Viewing another city"> | <img src="docs/screenshots/offline_dialog.jpg" width="200" alt="Offline notice"> | <img src="docs/screenshots/offline_saved_data.jpg" width="200" alt="Saved data offline"> |

| Dark theme | High contrast | Navigation drawer | Regional news |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home_dark.jpg" width="200" alt="Dark theme"> | <img src="docs/screenshots/home_high_contrast.jpg" width="200" alt="High contrast"> | <img src="docs/screenshots/drawer.jpg" width="200" alt="Navigation drawer"> | <img src="docs/screenshots/regional_news.jpg" width="200" alt="Regional news"> |

#### Information and support

| About | About (continued) | Charities | Help and Support |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/about.jpg" width="200" alt="About"> | <img src="docs/screenshots/about_lower.jpg" width="200" alt="About (continued)"> | <img src="docs/screenshots/charities.jpg" width="200" alt="Charities"> | <img src="docs/screenshots/help_support.jpg" width="200" alt="Help and Support"> |

| Help (continued) | Privacy Policy |
|:---:|:---:|
| <img src="docs/screenshots/help_support_lower.jpg" width="200" alt="Help (continued)"> | <img src="docs/screenshots/privacy.jpg" width="200" alt="Privacy Policy"> |

#### Settings and accessibility

| Accessibility settings | Extra Large text | Location and Safety | Offline and Connectivity |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/accessibility.jpg" width="200" alt="Accessibility settings"> | <img src="docs/screenshots/accessibility_extra_large.jpg" width="200" alt="Extra Large text"> | <img src="docs/screenshots/location_safety.jpg" width="200" alt="Location and Safety"> | <img src="docs/screenshots/offline_connectivity.jpg" width="200" alt="Offline and Connectivity"> |

| Settings |
|:---:|
| <img src="docs/screenshots/settings.jpg" width="200" alt="Settings"> |

#### Volunteer

| Volunteer assistance | Assistance (continued) | Volunteer registration | Registration (continued) |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/volunteer_assistance.jpg" width="200" alt="Volunteer assistance"> | <img src="docs/screenshots/volunteer_assistance_lower.jpg" width="200" alt="Assistance (continued)"> | <img src="docs/screenshots/volunteer_registration.jpg" width="200" alt="Volunteer registration"> | <img src="docs/screenshots/volunteer_availability.jpg" width="200" alt="Registration (continued)"> |

#### Web pages

<p align="center"><img src="docs/screenshots/web_admin_assignments.jpg" width="820" alt="Rescue Admin: volunteers assigned to requests"><br><em>Rescue Admin: volunteers assigned to requests</em></p>

<p align="center"><img src="docs/screenshots/web_admin_requests.jpg" width="820" alt="Rescue Admin: assistance requests"><br><em>Rescue Admin: assistance requests</em></p>

<p align="center"><img src="docs/screenshots/web_admin_volunteers.jpg" width="820" alt="Rescue Admin: registered volunteers"><br><em>Rescue Admin: registered volunteers</em></p>

<p align="center"><img src="docs/screenshots/web_sos_control_room.jpg" width="820" alt="SOS Control Room: requests uploaded by the app"><br><em>SOS Control Room: requests uploaded by the app</em></p>

<p align="center"><img src="docs/screenshots/web_volunteer_desk.jpg" width="820" alt="Volunteer Desk: a request accepted by the volunteer"><br><em>Volunteer Desk: a request accepted by the volunteer</em></p>

### System architecture

![CycloneConnect architecture diagram](docs/cycloneconnect-diagram.png)

The screen map below shows how a user moves through the app. Diamonds are hubs: screens or menus that offer several options. An editable [SVG version](docs/CycloneConnect_System_Architecture.svg) is included.

![CycloneConnect screen map](docs/CycloneConnect_System_Architecture.png)

| Layer | Components |
|---|---|
| Presentation | Compose screens, `BleSosSection`, `MyRequestsStatus`, `AppTopBar`, `LinkedText`, `CycloneConnectTheme` (light, dark, high contrast, scaled type) |
| State | `HomeViewModel`, `WindViewModel`, `SosViewModel`, `ContactsViewModel`, `AuthViewModel`, `NewsViewModel`, `ConnectivityViewModel` |
| Data | `WeatherRepository` + `WeatherCacheDataStore`, `LocationHelper`, `DistilBertPriorityClassifier`, `BleSosManager`, `BleRelayService`, `RelayStore`, `RelayCrypto`, `SosSyncEngine` + `SosSyncWorker`, `SosBackendClient`, `RescueSync`, `ContactRepository` + DAOs, `ContactBackupCrypto`, `AccountDeletionRepository`, `AuthManager`, `NewsRepository`, `SettingsDataStore`, `ConnectivityObserver` |
| Storage | Room: `cycloneconnect_sos.db` (v4, with request UUID and server receipt), `cycloneconnect_contacts.db` (v1), `cycloneconnect_assistance.db` (v2), `cycloneconnect_volunteers.db` (v4); DataStore: settings, weather cache; SharedPreferences: relay messages, received SOS, own SOS and reply marks; Firestore: contacts, `volunteers`, `assistance`, `assignments`; server: SQLite `sos_requests` |

### Technology stack

| Area | Library / version |
|---|---|
| Language, build | Kotlin 2.2.10, Java 17 target, Gradle 9.6.0, AGP 9.4.1, KSP |
| UI | Compose BOM 2026.02.01, Material 3, Material Icons Extended, Navigation Compose 2.10.2 |
| Architecture | Lifecycle 2.11.0, Coroutines 1.10.2, WorkManager 2.10.1 |
| Storage | Room 2.8.4, DataStore Preferences 1.1.7 |
| Firebase | Firebase BoM 34.15.0 (Auth, Firestore), Credential Manager 1.3.0, Google ID 1.1.1 |
| On-device ML | ONNX Runtime Android 1.20.0 |
| Short-range radio | Android Bluetooth LE APIs (advertiser, scanner, GATT server and client), `javax.crypto` AES-256-GCM |
| Maps, location | MapLibre Android 13.8.0, Play Services Location 21.3.0 |
| Networking | Retrofit 2.11.0, OkHttp 4.12.0, kotlinx-serialization 1.7.3 |
| Server | Python 3, FastAPI, Uvicorn, SQLite, google-auth |
| Web pages | HTML, CSS, JavaScript, Firebase JS SDK 11.0.0 |

### Privacy and permissions

Declared permissions: `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` (dashboard, map, optional SOS coordinates), `INTERNET` and `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, and for Bluetooth SOS `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_CONNECT` and `BLUETOOTH_ADVERTISE` on Android 12+ (`BLUETOOTH` and `BLUETOOTH_ADMIN` up to Android 11), plus `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CONNECTED_DEVICE` for the background relay. Up to Android 11, Android also requires the location permission and Location switched on to find nearby devices. Bluetooth LE is an optional feature, so the app installs on devices without it. Calls and SMS use intents, so no `CALL_PHONE` or `SEND_SMS` permission is needed. The map sends the user's position and tapped points to Open-Meteo to fetch weather. SOS text is classified on the device and leaves it when the user sends it over Bluetooth, sends it by SMS or saves it. Sending over Bluetooth or saving also queues it for upload to the configured server; Bluetooth SOS messages, including the GPS position, are encrypted with a key shared by all copies of the app, are forwarded to other CycloneConnect phones, and are readable by any of them. Volunteer and assistance forms are uploaded only for signed-in users who agreed to be contacted. Android backup is switched off. Clear-text HTTP is allowed only in debug builds, for a local demo server; release builds require an HTTPS server address.

### Testing

| Area | Evidence | Result |
|---|---|---|
| SOS upload queue | Automated, fake server | 2 of 2 passed |
| Relay rules, message pieces and encryption | Automated, JVM | 12 of 12 passed |
| Parsing, priority and IMD categories | Automated, JVM | 5 of 5 passed |
| Relay duplicate and forwarding rules | Automated, on device | 4 of 4 passed |
| SOS database migrations | Automated, on device | 4 of 4 passed |
| Weather cache and place lookup | Automated, fake weather service | 6 of 6 passed |
| Assistance and volunteer records | Automated, on device | 12 of 12 passed |
| Server endpoints and access control | FastAPI `TestClient`, empty database | 24 of 24 checks passed |
| Bluetooth relay | Simulated Android Bluetooth stack | All scenarios passed; details below |
| SOS classification speed | Measured on a phone | 311 ms median after loading |
| App startup time | Measured on a phone | 1.63 s median |
| Memory increase with the model | Measured on a phone | 436 MB median |

#### Automated tests in this repository

| Test file | Type | Tests | What it checks |
|---|---|---|---|
| `SosSyncEngineTest.kt` | JVM | 2 | SOS requests stay queued offline and sync on reconnect; one failed upload does not block the others |
| `ParsingAndPriorityTest.kt` | JVM | 5 | Highest score wins, unknown-word threshold, SOS text round trip, forecast parsing, IMD category boundaries |
| `RelayStoreTest.kt` | JVM | 8 | Duplicates, restarts, replays, hop limit, a phone clock moved back or forward, urgent messages first, malformed messages |
| `RelayTransportTest.kt` | JVM | 4 | Messages rebuilt from small pieces, gaps and oversize rejected, altered messages refused, change of encryption key |
| `CycloneTests.kt` | Instrumented | 3 | Duplicate frames are ignored; the last hop is not forwarded; a phone ignores its own echo |
| `RelayStoreDedupTest.kt` | Instrumented | 1 | A repeated frame is accepted once (overlaps with `CycloneTests`) |
| `SosMigrationTest.kt` | Instrumented | 4 | A queued SOS survives migration from versions 1, 2, 3 and 5 to version 4 |
| `WeatherLocationTest.kt` | Instrumented | 6 | Live responses, cache fallback, offline behaviour, errors with no cache, nearest and exact place lookup |
| `ClassifierMemoryTest.kt` | Instrumented | 1 | Records process memory while loading and running the classifier |
| `ClassifierLatencyTest.kt` | Instrumented | 1 | Times on-device SOS classification |
| `DatabaseMigrationTest.kt` | Instrumented | 2 | Saved assistance and volunteer records survive a database upgrade |
| `AssistanceRequestDatabaseTest.kt` | Instrumented | 4 | Requests persist, move through their statuses, and stay separate between accounts and guests |
| `VolunteerRegistrationDatabaseTest.kt` | Instrumented | 4 | The same checks for volunteer registrations |
| `VolunteerAssistanceDatabaseTest.kt` | Instrumented | 2 | Both record types are limited to their owner |

- **JVM tests:** all 19 passed on 1 January 2027, compiled with Kotlin 2.2.10 outside Gradle, with a small stand-in for the `org.json` library.
- **Instrumented tests:** the relay, SOS migration, weather, memory and latency tests passed on a device on 28 December 2026. The last four files in the table (12 tests, added on 1 January 2027) passed on a device on 2 January 2027.

The instrumented relay tests call `RelayStore` directly and do not use the Bluetooth radio. The version 1 and 2 SOS database layouts in the migration tests are assumed. The weather tests do not call the live service or GPS, and they write test locations to the app's weather cache.

#### SOS classification latency

vivo V2416, Android 16, debug build, 268 MB DistilBERT ONNX model, one test sentence, one session.

| Measure | Time |
|---|---|
| First classification, including model load | 2.22 s |
| Median of the next 20 | 311 ms |
| 95th percentile of the next 20 | 525 ms |
| Range of the next 20 | 227–541 ms |

This measures speed, not classification accuracy.

#### Memory use during classification

vivo V2416, Android 16, debug build, three runs, each loading the model and classifying one sentence 10 times. Figures are PSS for the whole app process, including test overhead.

| Run | Before | Sampled peak | Increase |
|---|---|---|---|
| 1 | 312 MB | 769 MB | 457 MB |
| 2 | 330 MB | 766 MB | 436 MB |
| 3 | 340 MB | 766 MB | 426 MB |

Memory stayed near the peak after classification. This is a limitation on low-memory phones; a smaller (quantized) model is a possible improvement, subject to an accuracy check.

#### App startup time

vivo V2416, Android 16, debug build, ten cold launches, each after force-stopping the app, 2 January 2027.

| Measure | Time |
|---|---|
| Median | 1.63 s |
| Range | 1.57–1.66 s |

Measured with `adb shell am start -W` (`TotalTime`): time until the first screen is drawn, not until all content has loaded.

#### Firestore access rules

Adding, editing, deleting and syncing contacts was checked by hand in the app. The access rules have no automated test.

#### Running the tests

On Windows, use `.\gradlew.bat` in place of `./gradlew`.

```bash
./gradlew test                    # JVM tests
./gradlew connectedAndroidTest    # instrumented tests, needs a device or emulator
```

Use a test device: the relay tests clear saved relay data, and Gradle may uninstall the app afterwards.

To run one instrumented test class directly (used for the latency, memory, migration, weather and database tests):

```bash
./gradlew installDebug installDebugAndroidTest
adb shell am instrument -w -e class com.example.cycloneconnect.ClassifierLatencyTest com.example.cycloneconnect.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s CyclonePerf      # latency results
```

For the other classes, replace `ClassifierLatencyTest` with the class name. `DatabaseMigrationTest`, `AssistanceRequestDatabaseTest` and `VolunteerRegistrationDatabaseTest` are in the `data` package, so put `data.` before their names. `ClassifierMemoryTest` prints its result in the terminal.

```bash
# startup time: force-stop, then launch
adb shell am force-stop com.example.cycloneconnect
adb shell am start -W -n com.example.cycloneconnect/.MainActivity
```

#### Further verification

The harnesses for these checks are not part of this repository.

**App logic (JVM, Kotlin 2.2.10), December 2026: 54 of 54 passed**

- IMD category boundaries, non-finite input and km/h conversion.
- Place search over both datasets (7,205 and 212 entries) and nearest-coast selection. Median search time over 7,205 places was 0.49 ms.
- The Kotlin tokenizer produced token IDs identical to Hugging Face `tokenizers` on 12 emergency messages; truncation and emoji-only input were also checked.
- Forecast selection for +3, +6 and +9 h, including rounding, midnight and gaps.

**Bluetooth relay on a simulated Android Bluetooth stack, 1 January 2027**

| Scenario | Result |
|---|---|
| Healthy pair; tablet or phone that cannot advertise; phone whose scan finds nothing; both faults; broken hardware filter; 23-byte MTU; unanswered MTU request; advertising that stops after each connection | 40 of 40 runs each |
| Bluetooth switched off and on; message sent with nobody near; three phones in a chain | 40 of 40 runs each |
| Five phones all sending at once | 20 of 20 runs |
| Half of connection attempts failing and 5% of requests dropping the link | 39,999 of 40,000 runs delivered everything within 10 minutes, half of them within 10.3 s. In 20,000 repeats of the slow case every message arrived, the slowest after about 12 minutes |
| **Help is coming** and **I'm safe now**, including three phones, two helpers and a called-off SOS | 300 of 300 runs each |
| Plain-text or altered messages | Refused |

**Server (FastAPI `TestClient`, empty database), 1 January 2027**

- All three web pages and their files load, and the forecast endpoint returns the saved predictions.
- Receipts, duplicate requests, blank messages, a position with one coordinate missing, listing, lookup and deletion behave as described.
- Admin endpoints answer 401 without a valid token and 403 for a signed-in user who is not an administrator. Administrator access was tested with a stand-in for Firebase sign-in.

**On Android devices**

- Screens were checked against their intended behaviour, including hand-checked wind-speed conversions.
- On 25 December 2026, a phone sent an SOS to a tablet with its priority and GPS position, received **Help is coming**, then sent **I'm safe now**.
- The server database recorded five requests uploaded by one Retry sync within 0.29 s, including three migrated from the previous database version.
- On 1 January 2027, three SOS requests from the phone received server receipts and appeared in the SOS Control Room with the priorities set on the phone.
- On 1 January 2027, an assistance request was assigned to a volunteer in Rescue Admin. The volunteer accepted it in the Volunteer Desk, and Rescue Admin showed the new status.

### Running the app

1. Install [Git LFS](https://git-lfs.com/) **before cloning**, because the SOS model is stored with it:

   ```bash
   git lfs install
   git clone https://github.com/sinchanabm-ux/cycloneconnect.git
   cd cycloneconnect
   git lfs pull
   ```

   GitHub's "Download ZIP" contains only a 134-byte pointer instead of the 268 MB `app/src/main/assets/model.onnx`. In that case run `scripts\fetch_model.bat` on Windows or `sh scripts/fetch_model.sh` on macOS and Linux, which downloads the model and verifies its SHA-256 checksum. Without the model, the app shows an error on the SOS screen.
2. Open the project in Android Studio and let Gradle sync.
3. The repository includes `app/google-services.json` for the team's Firebase project. To use your own, create a Firebase project, enable Email/Password and Google sign-in and Cloud Firestore, add the Android app with your SHA-1, and replace the file. Publish [`firestore.rules`](firestore.rules) under Firestore Database → Rules, and put your web app's Firebase settings at the top of `backend/dashboard.js`, `admin.js` and `volunteer.js`.
4. Run on a device or emulator with Android 7.0 or later and location enabled.
5. For Bluetooth SOS, install **the same version** on two or more physical devices, open the SOS screen on each and allow the permissions. At least one device of each pair must support BLE advertising. Logcat messages use the tag `CycloneBle`.

### Running the server and web pages

1. On Windows, double-click `backend/run_windows.bat`. It asks for the Firebase project ID (press Enter for the team's project) and the Firebase UID of at least one administrator, creates a virtual environment, installs the packages and serves on port 8000. Elsewhere, replace the example UID with your own, found under Firebase → Authentication → Users:

   ```bash
   cd backend
   pip install -r requirements.txt
   export FIREBASE_PROJECT_ID=cycloneconnect-10b07
   export ADMIN_UIDS=abc123exampleUid
   python -m uvicorn main:app --host 0.0.0.0 --port 8000
   ```

2. Tell the app where the server is. The Android emulator works without any change, because debug builds use `http://10.0.2.2:8000`. For a phone, add one of these lines to `local.properties` and rebuild:

   ```properties
   # phone connected by USB, after running: adb reverse tcp:8000 tcp:8000
   SOS_BACKEND_BASE_URL=http://127.0.0.1:8000
   # or phone on the same Wi-Fi, with the computer's own address
   SOS_BACKEND_BASE_URL=http://192.168.1.5:8000
   ```

   Release builds need `SOS_BACKEND_RELEASE_URL` with an `https://` address.
3. Open the web pages on the computer:

   | Address | Sign in with |
   |---|---|
   | `http://localhost:8000/dashboard` | E-mail and password of a user listed in `ADMIN_UIDS` |
   | `http://localhost:8000/admin` | E-mail and password of a user who has a document in the Firestore collection `admins`, with their UID as the document ID |
   | `http://localhost:8000/volunteer` | The volunteer's app account, by e-mail or Google |

   Volunteers must use the account they registered with in the app. An administrator approves a registration before the volunteer can be assigned. Interactive API docs are at `http://localhost:8000/docs`.

### Limitations and next steps

- **Bluetooth relay:** tested between one phone and one tablet; delivery across three or more real devices has only been simulated. All copies share one encryption key. Some manufacturers stop background apps to save battery, which can also stop the relay.
- **SOS upload:** goes to a local demo server that does not alert anyone, and only from the phone that wrote the SOS. An SOS received over Bluetooth is not uploaded. Anyone who can reach the server can submit an SOS. Next: host the server on HTTPS and upload received SOS messages too.
- **Account deletion:** if a request was already assigned to a volunteer, the copy in that assignment stays until an administrator deletes it.
- **Administrators** are set in two places: `ADMIN_UIDS` for the SOS Control Room and the Firestore collection `admins` for Rescue Admin.
- **Cyclone map:** the storm and its risk values are demonstration data. Offline detail is limited to the saved area and zoom levels, offline weather is a saved forecast, and the new map code has no automated tests. Next: show the team's CNN + TCN forecasts.
- **Demo data:** debug builds fill one demonstration account with sample contacts, weather and SOS records. Release builds do not.
- **App size:** the bundled FP32 model is 268 MB; the verified INT8 model would cut it to 64 MB.
- Next: official alerts, regional-language support, and tests for the interface and the access rules.

---

## How the parts connect today

| Link | Status |
|---|---|
| Big Data → Deep Learning (curated Parquet → training) | ✅ In use by all forecasting notebooks |
| Deep Learning → Big Data (ConvLSTM test predictions → MongoDB `predictions`) | ✅ 1,013 documents loaded and verified |
| Deep Learning → App (DistilBERT ONNX → on-device SOS) | ✅ Bundled and running through ONNX Runtime |
| App → demo server (SOS upload with receipts) | ✅ Automatic in the background, idempotent, tested |
| App ↔ Firestore ↔ web pages (volunteers, assistance, assignments) | ✅ Implemented with live status updates; access rules have no automated test |
| App ↔ App (SOS over Bluetooth LE) | ✅ Two-way, encrypted, with priority and replies; tested between a real phone and tablet. ⏳ Three or more devices only simulated so far |
| Deep Learning → demo server (CNN-TCN 3/6/9 h test-set predictions) | ✅ Served by `/api/v1/forecast/wind`. ⏳ `ForecastBackendClient` is written, but no screen uses it yet |
| Deep Learning → App (forecasting models → storm track on the map) | ⏳ TFLite models exported and verified; the app's forecast rows use Open-Meteo and the map uses a demonstration track |
| MongoDB → App (alerts, SOS delivery) | ⏳ Collections, indexes and schemas prepared; the app uses the SQLite demo server and Cloud Firestore instead |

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
- Android Developers, [Bluetooth Low Energy](https://developer.android.com/develop/connectivity/bluetooth/ble/ble-overview) and [Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions); [FastAPI](https://fastapi.tiangolo.com/).
- Offline backup coastline: [Natural Earth](https://www.naturalearthdata.com/) (public domain); map label font: Noto Sans (SIL Open Font License), from Protomaps basemaps-assets.
- Typeface: Atkinson Hyperlegible, Braille Institute of America.

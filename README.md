# CycloneConnect

**Satellite-based tropical-cyclone wind-speed research and a disaster-preparedness Android prototype**

CycloneConnect is an academic project combining **Big Data Analytics, Deep Learning, and Android application development**. It has two connected workstreams:

1. A data pipeline that prepares NOAA GridSat-B1 satellite observations and IBTrACS best-track records for cyclone wind-speed modelling.
2. An Android application prototype that brings together location-aware wind information, Indian city search, regional cyclone news, account screens, persisted settings, and emergency-support navigation.

The modelling experiments estimate **cyclone wind speed six hours after an observation time** from satellite imagery. The Android app has a working live-weather/location workflow and user-facing information screens, but it is not yet connected to the research models. The wind it shows is the *current observed* wind from Open-Meteo, not a model prediction.

> **Important:** CycloneConnect is a research and software prototype, not an operational forecast, warning, or emergency-response system. Do not use its experimental model results or app content as a substitute for official advisories from the India Meteorological Department (IMD), local authorities, or emergency services.

---

## Contents

- [Project overview](#project-overview)
- [What is implemented in the Android app](#what-is-implemented-in-the-android-app)
- [Android navigation and current status](#android-navigation-and-current-status)
- [Proposed end-to-end system architecture](#proposed-end-to-end-system-architecture)
- [Big Data pipeline](#big-data-pipeline)
- [Datasets and sample preparation](#datasets-and-sample-preparation)
- [Deep Learning experiments](#deep-learning-experiments)
- [Experimental results](#experimental-results)
- [Deep Learning design in the implementation draft](#deep-learning-design-in-the-implementation-draft)
- [Technology stack](#technology-stack)
- [Repository structure](#repository-structure)
- [Getting started](#getting-started)
- [Known gaps in this repository snapshot](#known-gaps-in-this-repository-snapshot)
- [Limitations and future work](#limitations-and-future-work)
- [Team](#team)
- [References](#references)

---

## Project overview

Tropical cyclones affecting the Bay of Bengal and Arabian Sea can create serious risks for coastal communities. Satellite imagery captures cloud structures over time, while best-track archives provide storm positions and observed intensity values. Combining these sources requires cleaning, time alignment, spatial extraction, and careful dataset splitting before model training.

The mobile workstream addresses a related preparedness challenge: people need accessible cyclone-related information and emergency resources, including in areas where connectivity may be unreliable. The current Android implementation provides location-aware wind information with an offline cache, Indian city search, regional news browsing, account management, persisted preferences, and help/about screens. Offline SOS relay and other emergency coordination functions remain proposed work.

### Main objectives

- Store and process satellite and cyclone-track data using Hadoop HDFS and Apache Spark.
- Match satellite scan timestamps with IBTrACS storm observations.
- Extract storm-centred satellite patches and prepare model-ready samples.
- Train and compare CNN, ResNet-style CNN, and ConvLSTM regression models.
- Evaluate six-hour-ahead wind-speed estimates using MAE and RMSE.
- Build an Android application using Kotlin, Jetpack Compose, and Material 3.
- Provide location-aware wind information and regional cyclone-news browsing.
- Develop account, profile, settings, help/support, emergency-information, and app-information screens.
- Explore future on-device prediction and offline emergency communication.

---

## What is implemented in the Android app

The Android client is built with Kotlin, Jetpack Compose, and Material 3, using an MVVM structure (`AndroidViewModel` + `StateFlow`). The checked-in source covers the following areas.

### Home dashboard, location, and wind information

- The Home screen is the main dashboard and provides the app's navigation drawer (Home, Profile, Notifications, Volunteer, Donate, Privacy, Help, Settings, About, and a dark-theme switch).
- The app requests coarse and fine location permission and obtains the device's current GPS fix through the Play Services fused location provider. It also reverse-geocodes a readable place name.
- The Home UI shows the place name and coordinates, with loading, permission-denied, and unavailable states and a "Use my current location" action.
- A bundled `coastal_cities.json` (212 coastal places with coordinates) is used to compute the **nearest coastal reference location and its distance in km**.
- The `LocationSearch` component searches the bundled `indian_cities.json` (7,205 places, derived from GeoNames) and lets the user view another location instead of their GPS position.
- **Weather & Cyclone card:** fetches current wind speed and direction from Open-Meteo for the selected coordinates and shows speed in km/h and knots, direction in degrees with a compass point, and the observation/last-updated time.
- **Live vs saved data:** every successful response is cached with DataStore. If a later request fails, the last response is shown with a "SAVED DATA" badge, but only if it was fetched within about 0.05° of the requested latitude and longitude.
- **Intensity classification:** `IntensityScale.kt` converts the wind speed to knots and maps it to IMD bands, from "Below Depression threshold" through Depression (D), Deep Depression (DD), Cyclonic Storm (CS), Severe Cyclonic Storm (SCS), Very Severe Cyclonic Storm (VSCS) and Extremely Severe Cyclonic Storm (ESCS), up to Super Cyclonic Storm (SuCS). The Home screen shows the category and an expandable guide table.
- A "Cyclone Map" card is present, but it is a placeholder ("Map integration coming soon").
- When the device is offline (or "Force offline mode" is on), the Home screen shows an "You're offline" dialog with a "Continue offline" option.

**Note:** the category shown on Home is derived from the *current local wind speed*. It does not mean a cyclone is present, because ordinary winds simply fall in the lowest bands.

### Regional cyclone news

The Regional News screen includes selectable query regions:

- All India
- Bay of Bengal
- Arabian Sea
- Odisha
- Andhra Pradesh
- Tamil Nadu
- West Bengal
- Gujarat

Articles come from the Google News RSS search feed (`en-IN` edition) through Retrofit, and are parsed with `XmlPullParser`. `NewsRepository` removes duplicate links, keeps only articles from the last 30 days, and sorts them newest first. The UI includes loading, error, refresh, and article-list states, formats publication dates, and opens an article externally.

### Verified charities directory

The Donate destination is implemented as a searchable, filterable directory rather than a payment flow. The current directory contains four organizations: SEEDS India, Goonj, Indian Red Cross Society, and Habitat for Humanity India. Users can search by organization name, summary, or focus area; filter by All, Disaster relief, Healthcare, Shelter, or Rehabilitation; expand organization details; and open the organization’s donation page or official website in an external browser. The cards are text-only and do not require locally bundled charity logos. CycloneConnect does not collect or process donations. Users are advised in the UI to verify recipient and payment details on the organization’s official website.

### Authentication and profile

- Email/password registration and login screens.
- Google sign-in using Android Credential Manager and Google ID token credentials.
- Firebase Authentication integration through `AuthManager` and `AuthViewModel`.
- Registration updates the Firebase user's display name.
- An authentication-state listener updates the profile screen's signed-in state.
- The Profile screen displays the available user name and email and provides login, registration, and logout actions. Its app bar uses the shared `AppTopBar` component and the profile content below it is contained in one vertical scroll region.
- Logout signs out of Firebase and attempts to clear Credential Manager state.

The archive includes `app/google-services.json` (Firebase project `cycloneconnect-10b07`). Configure your own Firebase project and use its matching configuration when building your own copy. Do not publish project-specific configuration or credentials unnecessarily.

### Emergency Help

The Emergency Help screen acts as a navigation hub for emergency-related resources. It includes an SOS banner and links to Emergency Information, Family & Friends, and Volunteer Assistance. The SOS banner is currently a UI entry point only; it does not send an SOS request. The linked destinations are placeholders in the current navigation graph.

### Help & Support and About

- Help & Support provides searchable, expandable FAQ entries and an email-support action that opens the device's email handler.
- About provides app information and uses the shared app-bar styling.

### Settings and preferences

The Settings screen links to individual settings pages. `SettingsDataStore` persists them with Jetpack DataStore:

- **Cyclone Alerts** — intensity updates, minimum intensity, forecast updates, alert sound, vibration.
- **Location & Safety** — use device location, location-based alerts, share location with SOS, include coordinates, nearby shelters.
- **Offline & Connectivity** — download guides, save emergency contacts, offline access, Bluetooth mesh, device discovery, auto-reconnect, Wi-Fi-only downloads, and **force offline mode**.
- **Accessibility** — text size, high contrast, reduce animations, colour-independent alerts.

**Which settings actually change behaviour:** dark theme (applied app-wide) and force-offline mode (combined with live network state in `ConnectivityViewModel`) are consumed by the app. For the other toggles, the code only stores and displays the values. No code was found that reads them to send alerts, apply accessibility changes outside the settings screen, or drive Bluetooth behaviour, and the app declares no Bluetooth or notification permissions.

### Theme and visual design

- Light and dark Material 3 colour schemes are defined in the app theme.
- `MainActivity` waits for the saved dark-theme preference before rendering, to avoid a flash of the wrong theme, and shows a splash screen on a fresh launch.
- Atkinson Hyperlegible font resources are included.
- `AppTopBar` provides shared app-bar styling across screens. The Home screen and Profile screen both use it; Profile places a matching surface-colour region behind the status bar and keeps the app bar fixed while its content scrolls.
- The app includes launcher artwork and branded visual assets.

---

## Android navigation and current status

The navigation graph is defined in `navigation/AppNavigation.kt` (start destination: Home).

| Destination | Current implementation |
|---|---|
| Home | Dashboard, GPS/city location, nearest coast, live/cached wind, IMD category, drawer |
| My Profile | Profile UI connected to Firebase authentication state |
| Login | Email/password and Google sign-in flows |
| Register | Registration UI and Firebase account creation |
| Regional News | Region filter, Google News RSS feed, 30-day window |
| Help & Support | Searchable FAQ and email-support action |
| About | App information screen |
| Settings | Settings landing page with links to setting categories |
| Cyclone Alerts | Settings page; preferences persisted, not yet acted on |
| Location & Safety | Settings page; preferences persisted, not yet acted on |
| Offline & Connectivity | Settings page; force-offline is applied, the rest are persisted only |
| Accessibility | Settings page; preferences persisted, not yet applied |
| Emergency Help / SOS | Emergency resource hub UI; SOS sending is not implemented |
| Emergency Information | Placeholder (`ComingSoonScreen`) |
| Family & Friends | Placeholder (`ComingSoonScreen`) |
| Notifications | Placeholder (`ComingSoonScreen`) |
| Official Cyclone Alerts | Placeholder (`ComingSoonScreen`) |
| Volunteer | Placeholder (`ComingSoonScreen`) |
| Donate | Searchable/filterable charity directory with four Indian organizations; external donation and website links |
| Privacy | Placeholder (`ComingSoonScreen`) |
| Search results | Placeholder (`ComingSoonScreen`) |
| Language, Permissions, Account Security, Data & Privacy | Placeholder screens (settings keys with no dedicated page) |

A destination being present in the navigation graph does not mean its underlying service is implemented. In particular, emergency dispatch, official-alert ingestion, push notifications, and mesh messaging are not available in this archive.

## Proposed end-to-end system architecture

The project implementation draft describes CycloneConnect as an integrated disaster-management concept with three connected areas: distributed cyclone-data preparation, research-model development/inference, and an Android-facing information and emergency-support application. The architecture diagram supplied with the project materials is not included in this repository, so the description below summarises it.

### Big Data Analytics architecture shown in the diagram

1. **Data sources:** NOAA NCEI GridSat-B1 infrared brightness-temperature NetCDF files (three-hourly) and IBTrACS best-track CSV records containing time, latitude, longitude, and wind-speed information.
2. **Ingestion:** selected regions/years are downloaded and loaded into HDFS using Hadoop filesystem commands.
3. **Distributed cluster:** the proposed two-laptop setup uses HDFS for distributed storage and Apache Spark for distributed processing. Laptop 1 is shown as the NameNode/DataNode and Spark Master/Worker; Laptop 2 is shown as a DataNode and Spark Worker.
4. **Prepared data store:** the diagram shows MongoDB as the intended NoSQL destination for an ML-ready JSON/BSON dataset with storm identifiers, timestamps, locations, features, and labels.
5. **Downstream use:** the diagram identifies ConvLSTM training, a FastAPI inference service, and an Android application for cyclone visualisation and alerts.

**Implementation boundary:** the checked-in `big_data/` scripts currently demonstrate HDFS/Spark processing and write curated Parquet datasets. The repository does not contain MongoDB loading code, a FastAPI service, or an end-to-end production deployment. Those elements are intended downstream components, not verified running services.

### Overall project workstreams

| Workstream | Purpose | Evidence/status in this repository |
|---|---|---|
| Big Data Analytics | Ingest, clean, match, and prepare satellite and best-track data at scale | Python/PySpark scripts are present; cluster setup and raw datasets are external prerequisites |
| Cyclone research modelling | Estimate future cyclone wind speed from satellite observations | CNN, ResNet-style CNN, and ConvLSTM wind-speed regression notebooks are present; the separate location/intensity-classification design is described in the implementation draft only |
| Android application | Present location-aware wind information, cyclone-related content, and emergency-support navigation | Android source is present and the location, weather, news, auth, and settings data layers are implemented; emergency features are placeholders |
| Offline emergency communication | Prioritise SOS messages and relay them when internet/cellular service is unavailable | Proposed in the implementation draft; BLE mesh/store-and-forward and on-device SOS classifier are not implemented |

## Big Data pipeline

The `big_data/` directory contains Python scripts for acquiring GridSat-B1 files, preparing IBTrACS records, matching satellite times, extracting image patches, validating outputs, plotting patches, and running Spark analytics.

### Processing workflow

1. **Satellite acquisition** — `download_gridsat.py` downloads selected GridSat-B1 NetCDF files from NOAA and places them in HDFS. It supports parallel downloads, retries failed transfers, validates the file header and minimum size, skips files already in HDFS, and stops if local free disk space falls below its configured threshold.
2. **IBTrACS cleaning** — `step5_ibtracs.py` reads the raw CSV from HDFS, trims fields, removes the units row, parses timestamps, derives year, casts coordinates and wind/pressure values, removes duplicate storm-time rows, writes Parquet output, and prints summary queries (top years by cyclone count, cyclones per basin for a year, most affected basin per year).
3. **Time matching and labels** — `step6_match.py` keeps track points from 2016 onward that have a GridSat image at exactly that time, derives `TARGET_WIND` from the observation two rows later, and assigns storm-year-based splits: storms starting 2016–2022 are `1_train`, 2023 is `2_val`, and 2024 onward is `3_test`. It also reports hurricane-strength (≥ 64 kt) and major (≥ 96 kt) sample counts per split and writes `samples_6h`.
4. **Satellite patch extraction** — `step7_patches.py` reads matching NetCDF files, extracts 64 × 64 storm-centred patches for the infrared-window and water-vapour channels (with longitude wrap-around), stores pixel data as `float16` bytes, and writes Parquet output.
5. **Validation and inspection** — `check_patches.py`, `check_runs.py`, and `plot_patches.py` inspect patch values, satellite time coverage, and example imagery (`screenshots/patch_check.png`).
6. **Distributed analytics** — `demo_queries.py` uses Spark DataFrames to explore cyclone counts by year and basin, peak wind speed, and basin-specific yearly counts.

### HDFS layout used by the scripts

The scripts refer to the following logical directories:

```text
/project/
├── raw/
│   ├── gridsat/
│   └── ibtracs/
│       └── ibtracs.csv
└── curated/
    ├── ibtracs/
    ├── gridsat_times.txt
    ├── gridsat_paths.txt
    ├── samples_6h/
    └── patches/
```

The output paths are embedded in the scripts. Review and change them before running the pipeline in another environment. (The notebooks refer to the patch dataset as `patches_full`, which is the folder name used in the exported archive.)

### Important timing detail

`step6_match.py` uses a seven-row lag to require a 21-hour span before the current observation and a two-row lead to obtain a six-hour-ahead target. Its comment describes an eight-observation, three-hourly sequence. The filter checks the 21-hour endpoint difference and the six-hour target offset; it does not independently assert that every intermediate timestamp is exactly three hours apart.

The ConvLSTM notebook later constructs **four** images separated by exactly three hours. Treat the Big Data sample-selection rule and the ConvLSTM sequence-building rule as separate stages, and verify their intended alignment when regenerating the dataset.

The Deep Learning implementation draft separately proposes a cyclone-level train/test split for its future-location and intensity-classification experiment. The checked-in wind-regression notebooks use the storm-year partitions described here. These are different experiment designs and should not be conflated.

### Operational assumptions and script-specific paths

- The acquisition script expects a text file of relative GridSat paths as its first argument, a worker count as its second argument, and an optional file limit as its third argument. It also checks free space on `/mnt/c` (a WSL-style path) and uses `~/gridsat_tmp` for temporary files.
- `step5_ibtracs.py` accepts an optional year (default 2020) for its per-basin query.
- `step7_patches.py` accepts an optional row limit and output path.
- Several validation/plotting scripts use machine-specific paths such as `/home/sinchu/...`.
- The patch extraction script uses xarray with the `h5netcdf` engine inside Spark tasks.
- A Hadoop/Spark cluster, HDFS input data, and network connectivity between cluster nodes must be configured separately. The archive does not contain a cluster bootstrap script or a complete end-to-end runner.

---

## Datasets and sample preparation

### NOAA GridSat-B1

- **Source:** [NOAA NCEI GridSat-B1 Climate Data Record](https://www.ncei.noaa.gov/data/geostationary-ir-channel-brightness-temperature-gridsat-b1/access/)
- **Format:** NetCDF
- **Role:** Satellite infrared brightness-temperature imagery.
- **Patch format in the pipeline:** Two channels, each 64 × 64 pixels, stored together as `float16` bytes (16,384 bytes) in the `PATCH` column.
- **Channels extracted by `step7_patches.py`:** `irwin_cdr` (infrared-window) and `irwvp` (water-vapour).

### IBTrACS

- **Source:** [IBTrACS v4.01](https://doi.org/10.25921/82ty-9e16)
- **Format:** CSV
- **Relevant fields:** Storm identifier (`SID`), timestamp (`ISO_TIME`), basin, latitude, longitude, WMO wind, and WMO pressure.
- **Role:** Supplies storm-track positions and observed wind-speed labels.

The Spark cleaning step maps `WMO_WIND` to `WIND_KT` and `WMO_PRES` to `PRES_MB`. The later matching step derives `TARGET_WIND` from the wind observation six hours after the current satellite-matched timestamp. The target is in knots.

### Other datasets bundled in the Android app

- `indian_cities.json` — 7,205 Indian places derived from [GeoNames](https://www.geonames.org/) under CC BY 4.0 (feature class P: populated places with population > 500, plus administrative-seat codes). Attribution is in `GEONAMES_ATTRIBUTION.txt`.
- `coastal_cities.json` — 212 Indian coastal places with state and coordinates.

### Model-ready image data

The notebooks decode the two-channel patch bytes and select **Channel 1 only** (`patch[0]`, the infrared window) for the CNN, ResNet, and ConvLSTM experiments documented here.

The executed notebook outputs report (311 distinct cyclones):

| Preparation result | Count |
|---|---:|
| Patches assigned to a storm-year split | 10,814 |
| Usable Channel 1 images | 10,811 |
| Fully missing Channel 1 images skipped | 3 |
| Images matched with wind targets | 4,290 |
| Four-frame ConvLSTM sequences | 4,286 |

The image-level split shown in the notebooks is:

| Split | Samples |
|---|---:|
| Training | 2,801 |
| Validation | 476 |
| Test | 1,013 |
| **Total** | **4,290** |

The ConvLSTM sequence preparation loses four samples that do not form valid four-image sequences. Its resulting split is 2,797 training, 476 validation, and 1,013 test sequences. Target wind speed over the 4,290 samples has a mean of about 48.8 kt, a standard deviation of about 24.6 kt, and a range of 15–165 kt.

The notebooks calculate pixel-normalisation statistics from the training partition only, replace missing pixel values using the training mean, and then standardise the inputs. Each cyclone is assigned to exactly one split, and the notebooks raise an error if a cyclone appears in more than one, to avoid leakage.

---

## Deep Learning experiments

All three model experiments use Channel 1 satellite imagery and perform **regression**, predicting `TARGET_WIND` in knots six hours after the final input timestamp. They share the same recipe: Adam, mean-squared-error loss, early stopping on validation loss (patience 8), learning-rate reduction on plateau, up to 50 epochs, and seed 42.

### CNN baseline

- Input: one 64 × 64 grayscale satellite image (`64 × 64 × 1`).
- Architecture: three convolution blocks (16, 32, 64 filters) with batch normalisation and pooling, global average pooling, a 32-unit dense layer with dropout, and a single linear output.
- Parameters reported in the notebook: 25,857.
- The notebook also exports a TensorFlow Lite model (`cyclone_cnn.tflite`) and a `preprocessing.json` (training pixel mean/std) for a mobile demonstration, but these export artifacts are not checked into this repository.
- Notebook: `01_CNN_Channel1.ipynb`.

### ConvLSTM

- Input: four 64 × 64 grayscale satellite images (`4 × 64 × 64 × 1`).
- The four images are spaced exactly three hours apart (a nine-hour window), and a sequence may not cross a train/validation/test boundary.
- Architecture: ConvLSTM2D (16 filters) followed by batch normalisation, convolution, global average pooling, and a dense regression output.
- Parameters reported in the notebook: 12,817.
- Notebook: `02_ConvLSTM_Channel1.ipynb`.

### ResNet-style CNN

- Input: one 64 × 64 grayscale satellite image (`64 × 64 × 1`).
- Architecture: compact residual network with skip connections (projection shortcuts where shapes change), trained from scratch.
- Parameters reported in the notebook: 409,377.
- Notebook: `04_ResNet_Channel1.ipynb`.

### Training and evaluation

- Target: six-hour-ahead wind speed (`TARGET_WIND`), in knots.
- The notebooks use the storm-year partitions already assigned during data preparation.
- Normalisation uses training-set pixel statistics.
- Training notebooks save model metrics and test predictions to Google Drive paths configured in the notebooks.
- MAE and RMSE are used to measure regression error; lower values indicate smaller errors.

### Model comparison

`03_Model_Comparison.ipynb` loads the saved model metrics and prediction CSV files, matches predictions by storm identifier and timestamp, checks that actual target values agree, and recomputes MAE/RMSE on the common observations.

Run the individual model notebooks first, then run the comparison notebook. The output files are expected under a Google Drive `cyclone/model_results/` directory; the CNN notebook currently reads its archive from, and writes to, a different folder (`CycloneConnect/dataset_from_BDA/...` and `CycloneConnect/DLG_docs/cyclone/model_results`) from the other notebooks (`cyclone/...`). Align those paths before running the complete workflow.

---

## Experimental results

### Three-model common-observation comparison

The executed output in `03_Model_Comparison.ipynb` reports all three models on the same **1,013 test observations**, with identical actual target values after matching by storm and timestamp.

| Model | Input | Common test samples | MAE (knots) | RMSE (knots) |
|---|---|---:|---:|---:|
| ResNet-style CNN | One Channel 1 image with residual connections | 1,013 | **11.3928** | **15.0061** |
| ConvLSTM | Four Channel 1 images, three hours apart | 1,013 | 12.5253 | 17.0156 |
| CNN | One Channel 1 image | 1,013 | 13.6508 | 18.3410 |

On this common-sample comparison, the ResNet-style model has the lowest MAE and RMSE. ConvLSTM performs better than the CNN in this comparison.

**Reproducibility note:** The standalone output saved in `01_CNN_Channel1.ipynb` reports CNN MAE 12.8231 and RMSE 17.6671, while the comparison notebook reports 13.6508 and 18.3410 for the CNN. This README keeps the comparison notebook's common-sample table as the cross-model comparison, but the discrepancy should be investigated by ensuring the standalone CNN notebook and the comparison notebook use the same saved prediction file/model run.

These are experimental results on the prepared dataset and split. With a target standard deviation of roughly 24.6 kt, errors of 11–14 kt are substantial. They do not demonstrate operational forecasting skill, calibration, uncertainty, or generalisation to future storms.

---

## Deep Learning design in the implementation draft

The separate *Implementation Draft for Deep Learning* describes two research/deployment components in addition to the wind-speed regression experiments represented by the checked-in notebooks. These are documented here as **proposed design**, not as completed model implementations.

### Satellite-based cyclone location and intensity design

- **Input:** time-ordered NOAA GridSat-B1 infrared satellite images.
- **Reference labels:** corresponding IBTrACS storm-centre positions and intensity records.
- **Preparation described in the draft:** select a fixed-size region around the storm, clean and normalise image values, and convert storm-centre latitude/longitude into image coordinates.
- **Model:** a ConvLSTM processes image sequences, learning spatial cloud structure and how it changes over time.
- **Intended outputs:** future storm-centre coordinates `(x, y)` and one of five intensity classes: Depression (D), Deep Depression (DD), Cyclonic Storm (CS), Severe Cyclonic Storm (SCS), or Very Severe Cyclonic Storm (VSCS).
- **Evaluation described in the draft:** split data by cyclone so a storm in the test set is not used for training; compare predicted classes with recorded classes and measure mean location error in kilometres. Example predicted tracks and intensity classes are intended for map display.

The draft explicitly positions this as a research prototype, not a replacement for official cyclone forecasts or warnings. This design is distinct from the notebooks' six-hour-ahead `TARGET_WIND` regression task, which does not produce the five-class or location output described above. (In the app, the IMD category is instead derived from wind speed by a fixed lookup.)

### SOS message classification design

The implementation draft also proposes an on-device text classifier to assign incoming emergency messages one of three priorities:

| Priority | Draft's label-mapping rule |
|---|---|
| Critical | Message labelled as search and rescue, medical help, or death |
| High | Message labelled as a request and also related to water, food, or shelter |
| Low | Message does not meet either of the above rules |

The proposed training source is the Kaggle Disaster Response Messages dataset. The draft describes this preprocessing/model configuration:

- Lowercase text, remove punctuation, and normalise whitespace.
- Build a vocabulary from the 5,000 most frequent words.
- Convert each message to a 50-token sequence, padding shorter messages and truncating longer ones.
- Use a 64-dimensional embedding, a 1D convolution with 64 filters and kernel size 3, global max pooling, a 32-unit dense layer, dropout of 0.3, and a three-class softmax output.
- Convert the trained model to TensorFlow Lite using dynamic-range quantization for on-device inference; measure final model size and prediction speed on the target device.

The draft notes that priority labels are derived from dataset categories rather than supplied as direct urgency labels, so the mapping requires consistency checks. It also notes that the model may not reliably interpret every negation and that this must be evaluated rather than assumed.

### Offline SOS delivery design

The proposed Android-side flow stores message text, timestamp, predicted priority, and delivery status in a local Room database. When a device connects through the proposed BLE store-and-forward network, queued messages are sent in priority order: **Critical, then High, then Low**. Messages with the same priority are ordered oldest-first by timestamp.

This is a design described in the draft. The Android source does not include the Room message store, BLE peer discovery/relay implementation, priority queue delivery, or the TensorFlow Lite SOS classifier. See [Known gaps](#known-gaps-in-this-repository-snapshot).

### Evaluation measures proposed in the draft

The draft lists accuracy, precision, recall/sensitivity, F1-score, confusion matrix, MAE, MSE, RMSE, R², AUC-ROC, validation loss, and training loss. The appropriate subset depends on the task: classification metrics for intensity/SOS classes, location error for storm-centre prediction, and regression metrics for numeric wind-speed prediction. These are proposed evaluation measures; do not interpret the list as evidence that every metric has already been computed.

---

## Technology stack

| Area | Technologies evidenced in the repository |
|---|---|
| Android language/UI | Kotlin 2.2.10, Jetpack Compose (BOM 2026.02.01), Material 3, Material icons extended |
| Android navigation | Navigation Compose |
| Android lifecycle/state | ViewModel, StateFlow, Kotlin Coroutines |
| Authentication | Firebase Authentication (BoM 34.15.0) |
| Google sign-in | Android Credential Manager, Google ID |
| Location | Google Play Services Location (fused provider), Android `Geocoder`/`Location` APIs |
| Weather | Open-Meteo `v1/forecast`, Retrofit + OkHttp + kotlinx.serialization |
| News | Google News RSS via Retrofit/OkHttp, `XmlPullParser` |
| Local storage | Jetpack DataStore Preferences (settings and weather cache) |
| Connectivity | `ConnectivityManager` network callbacks exposed as a Flow |
| Big Data | Hadoop HDFS, Apache Spark, PySpark |
| Scientific data | xarray, h5netcdf, NumPy, PyArrow, pandas |
| Data formats | NetCDF, CSV, Parquet, JSON, NumPy/float16 patch bytes |
| Deep Learning | TensorFlow, Keras (TensorFlow Lite export in the CNN notebook) |
| Model architectures | CNN, ResNet-style CNN, ConvLSTM |
| Analysis | scikit-learn, Matplotlib |
| Build | Gradle Kotlin DSL, Android Gradle Plugin 9.4.1, Kotlin Compose and serialization plugins |

The Android module declares `minSdk 24`, `targetSdk 37`, and `compileSdk 37`. Its application ID is `com.example.cycloneconnect`; Java source and target compatibility are set to 11. Refer to `app/build.gradle.kts` and `gradle/libs.versions.toml` for the authoritative dependency versions.

The checked-in `requirements.txt` (numpy, pandas, matplotlib, pyarrow, tensorflow, scikit-learn) is a minimal Python list for the notebook/data-analysis workflow; it is not a complete environment specification for the distributed Spark pipeline.

## Repository structure

```text
CycloneConnect/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/
│       │   │   ├── coastal_cities.json
│       │   │   ├── indian_cities.json
│       │   │   └── GEONAMES_ATTRIBUTION.txt
│       │   ├── java/com/example/cycloneconnect/
│       │   │   ├── MainActivity.kt
│       │   │   ├── auth/
│       │   │   │   ├── AuthManager.kt
│       │   │   │   └── GoogleAuthManager.kt
│       │   │   ├── cyclone/
│       │   │   │   └── IntensityScale.kt
│       │   │   ├── data/
│       │   │   │   ├── location/
│       │   │   │   │   ├── CoastalCities.kt
│       │   │   │   │   ├── IndianCities.kt
│       │   │   │   │   └── LocationHelper.kt
│       │   │   │   ├── network/
│       │   │   │   │   └── ConnectivityObserver.kt
│       │   │   │   ├── news/
│       │   │   │   │   ├── model/CycloneArticle.kt
│       │   │   │   │   ├── remote/
│       │   │   │   │   │   ├── GoogleNewsApi.kt
│       │   │   │   │   │   ├── GoogleNewsXmlParser.kt
│       │   │   │   │   │   └── RetrofitClient.kt
│       │   │   │   │   └── repository/NewsRepository.kt
│       │   │   │   ├── preferences/
│       │   │   │   │   └── SettingsDataStore.kt
│       │   │   │   └── weather/
│       │   │   │       ├── WeatherApiClient.kt
│       │   │   │       ├── WeatherApiService.kt
│       │   │   │       ├── WeatherCacheDataStore.kt
│       │   │   │       ├── WeatherRepository.kt
│       │   │   │       └── WindResponse.kt
│       │   │   ├── navigation/
│       │   │   │   └── AppNavigation.kt
│       │   │   ├── ui/
│       │   │   │   ├── components/
│       │   │   │   │   ├── CoastalCitySearch.kt
│       │   │   │   │   └── LocationSearch.kt
│       │   │   │   ├── screens/
│       │   │   │   │   ├── HomeScreen.kt
│       │   │   │   │   ├── EmergencyHelpScreen.kt
│       │   │   │   │   ├── ComingSoonScreen.kt
│       │   │   │   │   ├── auth/
│       │   │   │   │   │   ├── LoginScreen.kt
│       │   │   │   │   │   └── RegisterScreen.kt
│       │   │   │   │   ├── news/
│       │   │   │   │   │   └── RegionalNewsScreen.kt
│       │   │   │   │   ├── splash/
│       │   │   │   │   │   └── SplashScreen.kt
│       │   │   │   │   └── sidemenu/
│       │   │   │   │       ├── AboutScreen.kt
│   │   │   │       ├── CharitiesScreen.kt
│       │   │   │   │       ├── HelpSupportScreen.kt
│       │   │   │   │       ├── ProfileScreen.kt
│       │   │   │   │       ├── SettingsScreen.kt
│       │   │   │   │       └── settings/
│       │   │   │   │           ├── CycloneAlertSettingsScreen.kt
│       │   │   │   │           ├── LocationSafetySettingsScreen.kt
│       │   │   │   │           ├── OfflineConnectivitySettingsScreen.kt
│       │   │   │   │           └── AccessibilitySettingsScreen.kt
│       │   │   │   └── theme/
│       │   │   │       ├── AppTopBar.kt
│       │   │   │       ├── Color.kt
│       │   │   │       ├── Theme.kt
│       │   │   │       └── Type.kt
│       │   │   └── viewmodel/
│       │   │       ├── AuthViewModel.kt
│       │   │       ├── ConnectivityViewModel.kt
│       │   │       ├── HomeViewModel.kt
│       │   │       ├── NewsViewModel.kt
│       │   │       └── WindViewModel.kt
│       │   └── res/
│       │       ├── drawable/
│       │       ├── font/
│       │       ├── mipmap-*/
│       │       ├── values/
│       │       └── xml/
│       ├── test/            (template ExampleUnitTest only)
│       └── androidTest/     (template ExampleInstrumentedTest only)
├── big_data/
│   ├── download_gridsat.py
│   ├── step5_ibtracs.py
│   ├── step6_match.py
│   ├── step7_patches.py
│   ├── check_patches.py
│   ├── check_runs.py
│   ├── demo_queries.py
│   ├── plot_patches.py
│   └── screenshots/
├── deep_learning/
│   └── notebooks/
│       ├── 01_CNN_Channel1.ipynb
│       ├── 02_ConvLSTM_Channel1.ipynb
│       ├── 03_Model_Comparison.ipynb
│       └── 04_ResNet_Channel1.ipynb
├── gradle/
│   ├── gradle-daemon-jvm.properties
│   ├── libs.versions.toml
│   └── wrapper/
├── requirements.txt
├── build.gradle.kts
├── settings.gradle.kts
├── Pixel-6-Android-17_2026-12-06_180256.logcat   (debug log)
└── README.md
```

**Repository audit note:** this archive contains 138 files (excluding directory entries), including 49 Kotlin source files, 31 XML resource/configuration files, 8 Python scripts, and 4 Jupyter notebooks. The tree above focuses on the application and research source; the complete file-level inventory is summarised in [Repository audit and end-to-end status](#repository-audit-and-end-to-end-status). The archive itself does not provide a build log proving that this exact snapshot was compiled during this review.

## Getting started

### Android application

**Project configuration in this snapshot**

- Android Gradle Plugin (9.4.1) and Kotlin (2.2.10) versions are declared in `gradle/libs.versions.toml`.
- `minSdk`: 24.
- `compileSdk` / `targetSdk`: 37.
- Application ID: `com.example.cycloneconnect`.
- Java source/target compatibility: 11.
- Permissions declared: coarse and fine location, internet, network state.

**Steps**

1. Clone or download the repository.
2. Open the project root (the directory containing `settings.gradle.kts`) in Android Studio (a version that supports AGP 9.x) and let Gradle sync.
3. Firebase: the repository ships a `google-services.json` for the application ID `com.example.cycloneconnect`. To use your own backend, replace it with your Firebase project's file, enable the **Email/Password** and **Google** sign-in providers, and register your debug SHA-1 fingerprint. Google sign-in reads the web client ID from the generated `default_web_client_id` resource.
4. Run the `app` configuration on an Android device or emulator (API 24+). Grant location permission when asked. Internet access is needed for weather and news; the last wind reading is cached for offline use.

Command line: `./gradlew assembleDebug`

### Big Data pipeline

**Environment described by the project**

- Hadoop HDFS 3.3.6.
- Apache Spark 3.5.3 in standalone mode.
- Python environment with PySpark, NumPy, xarray, h5netcdf, pandas, and PyArrow.
- Network connectivity between the cluster machines.
- Sufficient local disk space for temporary satellite downloads.

**High-level execution order**

1. Configure Hadoop/HDFS and Spark on the cluster.
2. Prepare a text file containing relative GridSat-B1 file paths.
3. Run `download_gridsat.py <file_list> <workers> [limit]` to download and upload the selected files.
4. Place the IBTrACS CSV at `/project/raw/ibtracs/ibtracs.csv`.
5. Ensure the satellite timestamp/path manifest files (`gridsat_times.txt`, `gridsat_paths.txt`) expected by the later scripts exist in HDFS.
6. Run `step5_ibtracs.py [year]`.
7. Run `step6_match.py`.
8. Run `step7_patches.py [limit] [output_path]`.
9. Inspect the Parquet outputs with the validation scripts and run `demo_queries.py [year] [basin]`.

The exact command lines depend on your HDFS/Spark installation and input manifests. Inspect each script's paths and arguments before execution. The archive does not include the raw satellite/IBTrACS datasets or a complete cluster provisioning procedure.

### Deep Learning notebooks

**Environment**

- Python 3.
- TensorFlow/Keras.
- NumPy, pandas, Matplotlib, scikit-learn, and PyArrow.
- Access to the prepared Parquet datasets (`samples_6h` and `patches_full`, packaged as `cyclone_data.tar.gz`).
- Google Colab/Google Drive paths matching the notebook configuration, or updated local paths.

**Notebook order**

1. `01_CNN_Channel1.ipynb`
2. `02_ConvLSTM_Channel1.ipynb`
3. `04_ResNet_Channel1.ipynb`
4. `03_Model_Comparison.ipynb`

Run the first three notebooks to train/evaluate the models and save their metrics and prediction CSV files. Then run the comparison notebook. Update all dataset and output paths for your own environment before execution.

---

## Known gaps in this repository snapshot

This section records what is and is not present in the repository. It is intentionally explicit so that the README does not imply that referenced but absent code is already implemented.

### Model deployment is not included in the Android source

The repository contains the deep-learning notebooks, but the Android module does **not** contain:

- A model-inference class (no TensorFlow Lite or LiteRT dependency in `app/build.gradle.kts`).
- `.tflite` model files in the Android assets directory.
- A model preprocessing JSON file.
- Bundled sample image/sequence input assets for Android inference.
- A backend/API service connecting trained models to the Android app. The app would also need a way to obtain satellite patches, which it currently has no pipeline for.

The CNN notebook contains export logic for a TensorFlow Lite model and `preprocessing.json`, but the exported files are saved to the notebook environment and are not checked in. The draft proposes a TensorFlow Lite SOS-message classifier, but no trained SOS `.tflite` model or Android inference integration is included. The current Android source should not be described as running on-device TensorFlow Lite cyclone or SOS predictions.

### Settings that are stored but not yet used

The alert, location-and-safety, Bluetooth-mesh, accessibility, and most offline preferences are saved to DataStore but, as far as the source shows, are not read by any feature. Only dark theme and force-offline mode alter app behaviour. There is no notification/FCM code and no Bluetooth code or permission.

### Placeholder or partial UI

- The "Cyclone Map" card on Home is a placeholder.
- The Donate destination is a text-only charity directory for SEEDS India, Goonj, Indian Red Cross Society, and Habitat for Humanity India. It opens external donation/website pages and does not handle payments.
- `CoastalCitySearch.kt` exists but is not used by the Home screen; Home uses `LocationSearch` over the full Indian-city list. The coastal list is used only to compute the nearest coastal place.
- The wind category on Home reflects local wind speed at the chosen point, not the presence of a cyclone, and no cyclone track or storm data is displayed.
- Official Cyclone Alerts, Notifications, Emergency Information, Family & Friends, Volunteer, and Privacy are `ComingSoonScreen` placeholders. Donate is implemented as a directory, but it does not process payments.

### Emergency/offline functionality remains future work

The current emergency screen is an interface/navigation prototype. This archive does not implement:

- Sending an SOS request.
- BLE peer discovery or mesh/store-and-forward messaging.
- Message acknowledgements or relay priority.
- Emergency-contact management.
- Volunteer dispatch or verified resource coordination.
- A working official-alert ingestion service.

### Big Data reproducibility gaps

- The raw GridSat-B1 and IBTrACS data are not included.
- The scripts expect HDFS manifests and directories that must be prepared separately.
- Some scripts contain machine-specific local paths (`/home/sinchu/...`, `/mnt/c`).
- `requirements.txt` does not specify all Spark/NetCDF dependencies.
- There is no one-command end-to-end pipeline runner.
- The timing assumptions in the Spark matching step and the four-frame ConvLSTM notebook should be reviewed together before regenerating samples.

### Other implementation notes

- `google-services.json` is included in this archive, but developers should configure their own Firebase app and avoid committing project-specific credentials unnecessarily.
- `versionName` is `1.0` in `app/build.gradle.kts`, but the About screen displays "Version 0.1".
- Release builds have optimisation (code shrinking) disabled.
- The only automated tests are the default Android template tests.
- A ~3.6 MB debug log (`Pixel-6-Android-17_2026-12-06_180256.logcat`) and the `.idea/` folder are committed (the latter despite the `.gitignore` entry).
- The CNN notebook and model-comparison notebook use different Google Drive folder paths, and the CNN standalone metric output differs from its value in the saved three-model comparison; investigate the prediction artifacts before publishing updated results.
- The Help & Support email action uses a hard-coded address.

---

## Repository audit and end-to-end status

This section records the full contents and implementation boundaries of the supplied `CycloneConnect-main` archive. The review covered the README, Gradle configuration and wrapper, Android manifest, all Kotlin source files, XML resources, bundled JSON/text assets, Python pipeline scripts, Jupyter notebook code/markdown/output cells, and included image/font/binary assets. Binary resources were inventoried by path and type; their binary payloads are not represented as source text in this report.

### File inventory by area

| Area | Files in the archive | Responsibility |
|---|---|---|
| Android application | 49 Kotlin files | Activity setup, navigation, screens, authentication, repositories, data models, view models, theme and reusable components |
| Android resources | 31 XML files plus image/font assets | Manifest, app themes, strings, launcher icons, splash artwork, Atkinson Hyperlegible font resources, backup/data-extraction rules |
| Bundled location data | 2 JSON files and GeoNames attribution text | Indian city search dataset and coastal reference-city dataset |
| Big Data pipeline | 8 Python scripts and one diagnostic screenshot | GridSat acquisition, IBTrACS cleaning, timestamp matching, patch extraction, Spark queries, validation and visual inspection |
| Deep Learning | 4 Jupyter notebooks | CNN, ConvLSTM, ResNet-style regression, and common-test-set model comparison |
| Build and project configuration | Gradle Kotlin DSL files, version catalog, wrapper, properties, requirements and ignore rules | Android build configuration and Python dependency declaration |
| IDE/project metadata | `.idea/` configuration files | Android Studio project and run configuration metadata |

### Android application: end-to-end flow

1. **Launch and theme:** `MainActivity.kt` enables edge-to-edge rendering, reads the persisted dark-theme preference, applies `CycloneConnectTheme`, shows the splash screen on startup, and hosts the app navigation.
2. **Navigation:** `AppNavigation.kt` starts at Home, registers the application destinations, observes Firebase authentication state, and uses guarded navigation/back-stack helpers to prevent rapid repeated navigation from emptying the stack. Screen transitions use short fade animations.
3. **Location:** `HomeViewModel` requests the current device location through `LocationHelper`, resolves a place name, and calculates the nearest entry in `coastal_cities.json`. `LocationSearch` searches the bundled `indian_cities.json` data and allows the dashboard to use a selected city. The coastal-city search component is present separately but is not the Home screen's active city-search component in this snapshot.
4. **Wind data:** `WindViewModel` requests current wind speed and direction through `WeatherRepository` and the Open-Meteo Retrofit service. The repository stores successful results in `WeatherCacheDataStore`; if a later request fails, it attempts to return a cached result for sufficiently nearby coordinates. The UI distinguishes live data from saved data and shows loading/error states.
5. **Wind interpretation:** `IntensityScale.kt` converts the displayed wind speed from km/h to knots and maps it to the configured IMD intensity bands. The dashboard also provides an expandable intensity guide. This is a local wind-speed classification, not cyclone detection or an official warning.
6. **Dashboard refresh:** the Home screen uses Material 3 `PullToRefreshBox`. Refreshing a searched city fetches wind for the selected coordinates; refreshing the default view requests the device location again. Network recovery also triggers a weather refresh. The separate loading indicator beside the location text was removed in the latest UI iteration; the pull-to-refresh indicator communicates refresh activity.
7. **News:** `NewsViewModel` and `NewsRepository` retrieve regional Google News RSS results, parse XML, filter/deduplicate articles, and expose UI state to `RegionalNewsScreen`.
8. **Authentication:** `AuthManager`, `GoogleAuthManager`, and `AuthViewModel` connect email/password Firebase Authentication and Google Credential Manager sign-in to the login and registration screens. The navigation graph observes Firebase's current user and supplies account state to Profile.
9. **Preferences/connectivity:** `SettingsDataStore` persists theme, alert, location/safety, offline/connectivity, and accessibility preferences. `ConnectivityObserver` and `ConnectivityViewModel` expose network state; force-offline mode is combined with connectivity state in the app. The settings screens currently persist many preference values without a corresponding operational alert, accessibility, Bluetooth, or SOS feature consuming them.
10. **Emergency and information screens:** Emergency Help is a navigation hub. Help & Support, About, Settings, and its four detail pages are implemented UI screens. Family & Friends, Emergency Information, Volunteer, Notifications, Official Cyclone Alerts, Privacy, and search-result destinations remain placeholder routes.
11. **Charities:** Donate opens `CharitiesScreen`, which filters and searches four Indian organizations, expands details, and launches official external pages. The app does not take donations.
12. **Shared visual system:** `Theme.kt`, `Color.kt`, and `Type.kt` define Material 3 themes and typography. `AppTopBar.kt` centralises the top app bar. The Home and Profile screens use this shared component; Profile keeps its app bar fixed and places the content beneath it in one vertical scroll container.

### Big Data pipeline: end-to-end flow

| Stage | Source file | Input | Output / purpose |
|---|---|---|---|
| GridSat acquisition | `big_data/download_gridsat.py` | Text list of relative NOAA GridSat-B1 paths | Downloads NetCDF files, validates size/header, and uploads to HDFS under `/project/raw/gridsat` |
| IBTrACS preparation | `big_data/step5_ibtracs.py` | `/project/raw/ibtracs/ibtracs.csv` | Cleans fields, parses time and numeric values, deduplicates storm-time records, writes curated Parquet and runs summary queries |
| Satellite/track matching | `big_data/step6_match.py` | Curated IBTrACS Parquet and GridSat timestamp manifest | Matches observations to image times, creates six-hour-ahead `TARGET_WIND`, assigns storm-year splits, and writes `samples_6h` |
| Patch extraction | `big_data/step7_patches.py` | Matched track samples and GridSat NetCDF paths | Extracts two-channel 64 × 64 storm-centred patches and stores float16 byte arrays in Parquet |
| Patch validation | `big_data/check_patches.py` | Patch Parquet | Checks patch dimensions, values, and data integrity |
| Run/time validation | `big_data/check_runs.py` | Curated run/timestamp data | Checks availability and temporal coverage |
| Patch visualisation | `big_data/plot_patches.py` | Patch data | Produces image previews for visual inspection |
| Spark analytics | `big_data/demo_queries.py` | Curated IBTrACS data | Demonstrates cyclone counts and wind/basin/year aggregations |

The pipeline depends on an external Hadoop/Spark environment, HDFS data and manifests. Machine-specific paths remain in some scripts. The repository does not include a cluster provisioning script, raw GridSat/IBTrACS archives, or a single command that provisions and executes every stage.

### Deep Learning workflow: end-to-end flow

- `01_CNN_Channel1.ipynb` prepares single-frame Channel 1 inputs, trains a CNN regression model, evaluates six-hour-ahead wind speed in knots, and includes TensorFlow Lite export code.
- `02_ConvLSTM_Channel1.ipynb` constructs four-frame sequences at three-hour intervals and trains a ConvLSTM regression model.
- `04_ResNet_Channel1.ipynb` trains a residual CNN-style model using one Channel 1 image.
- `03_Model_Comparison.ipynb` aligns the three saved test-prediction sets by storm and timestamp and computes metrics on their common observations.

The notebook outputs included in this archive report 4,290 image/label matches and 4,286 valid four-frame sequences, with 1,013 common test observations. The common-observation comparison reports ResNet-style CNN MAE/RMSE of 11.3928/15.0061 kt, ConvLSTM 12.5253/17.0156 kt, and CNN 13.6508/18.3410 kt. The CNN standalone notebook's saved metric output differs from the CNN value in the comparison notebook; the comparison table is retained as the common-sample comparison and that discrepancy is explicitly documented above.

### Research-to-application integration boundary

The Android application currently obtains current wind information from Open-Meteo. The Big Data pipeline prepares satellite patches and IBTrACS-derived labels, and the notebooks train research regression models. There is no checked-in backend service, live satellite-ingestion connection to the app, Android inference runtime/model asset, or app-to-model API integration joining these workstreams. The model experiments therefore remain a separate research workflow rather than a prediction feature available in the mobile application.

### Automated verification represented in the archive

The archive contains the default template unit and instrumented test files (`ExampleUnitTest.kt` and `ExampleInstrumentedTest.kt`). It does not contain a comprehensive automated test suite for the location, weather/cache, news, authentication, navigation, settings, charity directory, or research pipeline workflows. This review documents source structure and implementation status; it does not claim that the uploaded archive was built, installed, or executed as part of this documentation pass.

## Limitations and future work

- Add automated tests for location permission states, weather conversion and caching, regional query handling, and authentication state.
- Connect official warning sources and clearly distinguish official alerts from general news.
- Implement the cyclone map and push notifications, and make the stored alert and accessibility preferences take effect.
- Integrate a trained wind-speed model (or an inference API) into the app, including a source of satellite imagery.
- Validate the satellite model on additional storms, years, and basins.
- Investigate performance across cyclone intensity categories and class/sample imbalance.
- Evaluate the effect of missing satellite observations and uncertainty in best-track labels.
- Reconcile the Spark sample-selection timing with the four-frame ConvLSTM input sequence.
- Make model training and comparison outputs reproducible from a single documented run.
- Export and version model artifacts with their preprocessing metadata if on-device inference is added.
- Implement and test the SOS workflow, emergency contacts, BLE communication, and store-and-forward relay.
- Evaluate usability, accessibility, battery use, reliability, and operation under low-connectivity conditions.
- Add a documented end-to-end development environment and CI build/test workflow.

---

## Team

**Team members**

- Hema Shree G — 1BM24CD071
- Sinchana B M — 1BM24CD072

**Project guide:** Dr. Shyamala G, Dr. Kalyan N, Prof. Sandhya G  
**Institution:** BMS College of Engineering  
**Project areas:** Mobile Application Development, Deep Learning, and Big Data Analytics

---

## References

1. NOAA National Centers for Environmental Information. [GridSat-B1 Climate Data Record](https://www.ncei.noaa.gov/data/geostationary-ir-channel-brightness-temperature-gridsat-b1/access/).
2. NOAA. [International Best Track Archive for Climate Stewardship (IBTrACS), v4.01](https://doi.org/10.25921/82ty-9e16).
3. Manju et al. (2025). *ConvLSTM-based Tropical Cyclone Intensity Estimation and Classification Using Satellite Imagery over the North Indian Ocean*. PLOS ONE. [https://doi.org/10.1371/journal.pone.0330705](https://doi.org/10.1371/journal.pone.0330705).
4. Duong et al. (2023). *Objective Satellite Methods Including AI Algorithms Reviewed for the Tenth International Workshop on Tropical Cyclones*. Tropical Cyclone Research and Review. [https://doi.org/10.1016/j.tcrr.2023.11.001](https://doi.org/10.1016/j.tcrr.2023.11.001).
5. Kabir and Madria (2019). *A Deep Learning Approach for Tweet Classification and Rescue Scheduling for Effective Disaster Management*. ACM SIGSPATIAL GIS.
6. [Open-Meteo API – weather and wind observations](https://api.open-meteo.com/v1/forecast)
7. Google News RSS – regional news retrieval.
8. [GeoNames](https://www.geonames.org/) – city data, CC BY 4.0.

---

*CycloneConnect is an academic research and software prototype. Model outputs are experimental and must not be used as the sole basis for safety-critical decisions.*
EOF
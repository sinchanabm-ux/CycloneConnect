# CycloneConnect

**Satellite-based tropical-cyclone wind-speed research and a disaster-preparedness Android prototype**

CycloneConnect is an academic project combining **Big Data Analytics, Deep Learning, and Android application development**. It has two connected workstreams:

1. A data pipeline that prepares NOAA GridSat-B1 satellite observations and IBTrACS best-track records for cyclone wind-speed modelling.
2. An Android application prototype that brings together location-aware wind information, coastal-location search, regional cyclone news, account screens, and emergency-support navigation.

The modelling experiments estimate **cyclone wind speed six hours after an observation time** from satellite imagery. The Android app currently includes a live-weather/location workflow and user-facing information screens, but it is not yet connected to the research models as a live forecasting service.

> **Important:** CycloneConnect is a research and software prototype, not an operational forecast, warning, or emergency-response system. Do not use its experimental model results or app content as a substitute for official advisories from the India Meteorological Department (IMD), local authorities, or emergency services.

---

## Contents

- [Project overview](#project-overview)
- [What is implemented in the Android app](#what-is-implemented-in-the-android-app)
- [Android navigation and current status](#android-navigation-and-current-status)
- [Proposed end-to-end system architecture](#proposed-end-to-end-system-architecture)
- [Big Data pipeline](#big-data-pipeline)
- [Deep Learning design in the implementation draft](#deep-learning-design-in-the-implementation-draft)
- [Datasets and sample preparation](#datasets-and-sample-preparation)
- [Deep Learning experiments](#deep-learning-experiments)
- [Experimental results](#experimental-results)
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

The mobile workstream addresses a related preparedness challenge: people need accessible cyclone-related information and emergency resources, including in areas where connectivity may be unreliable. The current Android implementation provides location-aware wind information, coastal-city search, regional news browsing, account management, and help/about screens. Offline SOS relay and other emergency coordination functions remain proposed work.

### Main objectives

- Store and process satellite and cyclone-track data using Hadoop HDFS and Apache Spark.
- Match satellite scan timestamps with IBTrACS storm observations.
- Extract storm-centred satellite patches and prepare model-ready samples.
- Train and compare CNN, ResNet-style CNN, and ConvLSTM regression models.
- Evaluate six-hour-ahead wind-speed estimates using MAE and RMSE.
- Build an Android application using Kotlin, Jetpack Compose, and Material 3.
- Provide location-aware wind information and regional cyclone-news browsing.
- Develop account, profile, help/support, emergency-information, and app-information screens.
- Explore future on-device prediction and offline emergency communication.

---

## What is implemented in the Android app

The Android client is built with Kotlin, Jetpack Compose, and Material 3. The checked-in UI source covers the following areas.

### Home dashboard, location, and wind information

- The Home screen is the main dashboard and provides the app's navigation drawer.
- The app requests coarse and fine location permissions and attempts to obtain the device's current location.
- The Home UI displays a readable place name and coordinates when location data is available, with permission-denied and unavailable states.
- A bundled `coastal_cities.json` dataset is used by the Home flow to identify a nearby coastal reference location.
- The Home screen includes a coastal-location search component. Selecting a coastal city requests wind information for that location.
- The separate `LocationSearch` component uses the bundled `indian_cities.json` asset to suggest Indian cities and areas.
- The wind UI is designed to show wind speed, direction, observation time, and a cyclone-intensity category.
- `IntensityScale.kt` maps wind speed in knots to the listed IMD-style intensity bands.

**Data-layer caveat:** The UI and ViewModel source refer to weather, location, and city-data classes that are not included in this ZIP snapshot. The screen design and integration points are present, but the live workflows cannot be reproduced from this archive alone. See [Known gaps](#known-gaps-in-this-repository-snapshot).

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

The UI includes loading, error, refresh, and article-list states, formats publication dates, and provides an action to open an article externally. Data retrieval is delegated to `NewsViewModel` and a `NewsRepository` abstraction. The repository and article model source files are absent from this archive.

### Authentication and profile

- Email/password registration and login screens.
- Google sign-in using Android Credential Manager and Google ID token credentials.
- Firebase Authentication integration through `AuthManager`.
- Registration updates the Firebase user's display name.
- An authentication-state listener updates the profile screen's signed-in state.
- The Profile screen displays the available user name and email and provides login, registration, and logout actions.
- Logout signs out of Firebase and attempts to clear Credential Manager state.

The archive includes `app/google-services.json`. Configure your own Firebase project and use its matching configuration when building your own copy. Do not publish project-specific configuration or credentials unnecessarily.

### Emergency Help

The Emergency Help screen acts as a navigation hub for emergency-related resources. It includes an SOS banner and links to Emergency Information, Family & Friends, and Volunteer Assistance. The SOS banner is currently a UI entry point only; it does not send an SOS request. The linked destinations are placeholders in the current navigation graph.

### Help & Support and About

- Help & Support provides searchable, expandable FAQ entries and an email-support action that opens the device's email handler.
- About provides app information and uses the shared app-bar styling.

### Settings and preferences

The Settings screen links to individual settings pages. The current navigation graph connects these pages:

- **Cyclone Alerts** — alert preferences, including intensity-related settings.
- **Location & Safety** — location and safety preferences.
- **Offline & Connectivity** — offline/connectivity preferences.
- **Accessibility** — accessibility preferences.

The Settings UI uses `SettingsDataStore` and preference data classes for persistence. However, the corresponding `data.preferences` source package is missing from this ZIP snapshot, so the settings screens cannot be built from this archive without restoring it.

### Theme and visual design

- Light and dark Material 3 colour schemes are defined in the app theme.
- The Home navigation drawer exposes the theme switch.
- `MainActivity` reads and updates the dark-theme preference through `SettingsDataStore`.
- Atkinson Hyperlegible font resources are included.
- `AppTopBar` provides shared app-bar styling across screens.
- The app includes launcher artwork and branded visual assets.

---

## Android navigation and current status

The navigation graph is defined in `navigation/AppNavigation.kt`. The table below reflects the destinations and screen composables wired in the uploaded source snapshot.

| Destination | Current implementation |
|---|---|
| Home | Dashboard, location/wind UI, coastal-city search, drawer, and navigation |
| My Profile | Profile UI connected to Firebase authentication state |
| Login | Email/password and Google sign-in flows |
| Register | Registration UI and Firebase account creation |
| Regional News | Regional query/filter UI backed by the `NewsViewModel` abstraction |
| Help & Support | Searchable FAQ and email-support action |
| About | App information screen |
| Settings | Settings landing page with links to setting categories |
| Cyclone Alerts | Settings page for cyclone-alert preferences |
| Location & Safety | Settings page for location and safety preferences |
| Offline & Connectivity | Settings page for offline/connectivity preferences |
| Accessibility | Accessibility settings page |
| Emergency Help / SOS | Emergency resource hub UI; SOS sending is not implemented |
| Emergency Information | Placeholder (`ComingSoonScreen`) |
| Family & Friends | Placeholder (`ComingSoonScreen`) |
| Notifications | Placeholder (`ComingSoonScreen`) |
| Official Cyclone Alerts | Placeholder (`ComingSoonScreen`) |
| Volunteer | Placeholder (`ComingSoonScreen`) |
| Donate | Placeholder (`ComingSoonScreen`) |
| Privacy | Placeholder (`ComingSoonScreen`) |
| Search result destination | Placeholder screen for the selected city |
| Other settings categories | Placeholder screens where no dedicated page is wired |

A destination being present in the navigation graph does not mean its underlying service is implemented. In particular, emergency dispatch, official-alert ingestion, and the missing live data repositories are not available in this archive.

## Proposed end-to-end system architecture

The project implementation draft describes CycloneConnect as an integrated disaster-management concept with three connected areas: distributed cyclone-data preparation, research-model development/inference, and an Android-facing information and emergency-support application. The architecture diagram supplied with the project materials is included at [`docs/architecture/bda-architecture.webp`](docs/architecture/bda-architecture.webp).

![Big Data Analytics architecture: GridSat-B1 and IBTrACS ingestion, a two-laptop HDFS/Spark cluster, MongoDB storage, and downstream model/application use](docs/architecture/bda-architecture.webp)

### Big Data Analytics architecture shown in the diagram

1. **Data sources:** NOAA NCEI GridSat-B1 infrared brightness-temperature NetCDF files (three-hourly) and IBTrACS best-track CSV records containing time, latitude, longitude, and wind-speed information.
2. **Ingestion:** selected regions/years are downloaded and loaded into HDFS using Hadoop filesystem commands.
3. **Distributed cluster:** the proposed two-laptop setup uses HDFS for distributed storage and Apache Spark for distributed processing. Laptop 1 is shown as the NameNode/DataNode and Spark Master/Worker; Laptop 2 is shown as a DataNode and Spark Worker.
4. **Prepared data store:** the diagram shows MongoDB as the intended NoSQL destination for an ML-ready JSON/BSON dataset with storm identifiers, timestamps, locations, features, and labels.
5. **Downstream use:** the diagram identifies ConvLSTM training, a FastAPI inference service, and an Android application for cyclone visualisation and alerts.

**Implementation boundary:** the checked-in `big_data/` scripts currently demonstrate HDFS/Spark processing and write curated Parquet datasets. The uploaded repository snapshot does not contain MongoDB loading code, a FastAPI service, or an end-to-end production deployment. Those elements are represented in the supplied architecture as intended downstream components, not as verified running services in this archive.

### Overall project workstreams

| Workstream | Purpose | Evidence/status in this repository and project documents |
|---|---|---|
| Big Data Analytics | Ingest, clean, match, and prepare satellite and best-track data at scale | Python/PySpark scripts are present; cluster setup and raw datasets are external prerequisites |
| Cyclone research modelling | Estimate future cyclone characteristics from sequential satellite observations | CNN, ResNet-style CNN, and ConvLSTM wind-speed regression notebooks are present; the separate location/intensity-classification design is described in the implementation draft |
| Android application | Present location-aware wind information, cyclone-related content, and emergency-support navigation | Android UI/authentication source is partially present; several data-layer packages are absent from this ZIP |
| Offline emergency communication | Prioritise SOS messages and relay them when internet/cellular service is unavailable | Proposed in the implementation draft; BLE mesh/store-and-forward and on-device SOS classifier are not implemented in the uploaded Android source |

## Big Data pipeline

The `big_data/` directory contains Python scripts for acquiring GridSat-B1 files, preparing IBTrACS records, matching satellite times, extracting image patches, validating outputs, plotting patches, and running Spark analytics.

### Processing workflow

1. **Satellite acquisition** — `download_gridsat.py` downloads selected GridSat-B1 NetCDF files from NOAA and places them in HDFS. It supports parallel downloads, retries failed transfers, skips files already in HDFS, and stops if local free disk space falls below its configured threshold.
2. **IBTrACS cleaning** — `step5_ibtracs.py` reads the raw CSV from HDFS, trims fields, removes the units row, parses timestamps, derives year, casts coordinates and wind/pressure values, removes duplicate storm-time rows, and writes Parquet output.
3. **Time matching and labels** — `step6_match.py` matches IBTrACS timestamps to available GridSat scan times, keeps records with valid coordinates, derives `TARGET_WIND` from a later best-track observation, and assigns storm-year-based train/validation/test labels.
4. **Satellite patch extraction** — `step7_patches.py` reads matching NetCDF files, extracts 64 × 64 storm-centred patches for the infrared-window and water-vapour channels, stores pixel data as `float16` bytes, and writes Parquet output.
5. **Validation and inspection** — `check_patches.py`, `check_runs.py`, and `plot_patches.py` inspect patch values, satellite time coverage, and example imagery.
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

The output paths are embedded in the scripts. Review and change them before running the pipeline in another environment.

### Important timing detail

`step6_match.py` currently uses a seven-row lag to require a 21-hour span before the current observation and a two-row lead to obtain a six-hour-ahead target. Its comment describes an eight-observation, three-hourly sequence. The filter checks the 21-hour endpoint difference and six-hour target offset; it does not independently assert that every intermediate timestamp is exactly three hours apart.

The ConvLSTM notebook later constructs **four** images separated by exactly three hours. Treat the Big Data sample-selection rule and the ConvLSTM sequence-building rule as separate stages, and verify their intended alignment when regenerating the dataset.

The Deep Learning implementation draft separately proposes a cyclone-level train/test split for its future-location and intensity-classification experiment. The checked-in wind-regression notebooks use the storm-year partitions described in this README. These are different experiment designs and should not be conflated.

### Operational assumptions and script-specific paths

- The acquisition script expects a text file of relative GridSat paths as its first argument, a worker count as its second argument, and an optional file limit as its third argument.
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
- **Patch format in the pipeline:** Two channels, each 64 × 64 pixels, stored together as `float16` bytes in the `PATCH` column.
- **Channels extracted by `step7_patches.py`:** `irwin_cdr` (infrared-window) and `irwvp` (water-vapour).

### IBTrACS

- **Source:** [IBTrACS v4.01](https://doi.org/10.25921/82ty-9e16)
- **Format:** CSV
- **Relevant fields:** Storm identifier (`SID`), timestamp (`ISO_TIME`), basin, latitude, longitude, WMO wind, and WMO pressure.
- **Role:** Supplies storm-track positions and observed wind-speed labels.

The Spark cleaning step maps `WMO_WIND` to `WIND_KT` and `WMO_PRES` to `PRES_MB`. The later matching step derives `TARGET_WIND` from the wind observation six hours after the current satellite-matched timestamp. The target is in knots.

### Model-ready image data

The notebooks decode the two-channel patch bytes and select **Channel 1 only** (`patch[0]`) for the CNN, ResNet, and ConvLSTM experiments documented here.

The executed notebook outputs report:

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

The ConvLSTM sequence preparation loses four samples that do not form valid four-image sequences. Its resulting split is 2,797 training, 476 validation, and 1,013 test sequences.

The notebooks calculate pixel-normalisation statistics from the training partition only, replace missing pixel values using the training mean, and then standardise the inputs. This avoids calculating normalisation parameters from validation/test imagery.

---

## Deep Learning experiments

All three model experiments use Channel 1 satellite imagery and perform **regression**, predicting `TARGET_WIND` in knots six hours after the final input timestamp.

### CNN baseline

- Input: one 64 × 64 grayscale satellite image (`64 × 64 × 1`).
- Architecture: convolution, batch normalisation, pooling, global feature aggregation, and a dense regression output.
- Parameters reported in the notebook: 25,857.
- Training uses validation monitoring and callbacks.
- Notebook: `01_CNN_Channel1.ipynb`.

### ConvLSTM

- Input: four 64 × 64 grayscale satellite images (`4 × 64 × 64 × 1`).
- The four images are spaced exactly three hours apart.
- Architecture: ConvLSTM2D followed by batch normalisation, convolution, global average pooling, and a dense regression output.
- Parameters reported in the notebook: 12,817.
- Notebook: `02_ConvLSTM_Channel1.ipynb`.

### ResNet-style CNN

- Input: one 64 × 64 grayscale satellite image (`64 × 64 × 1`).
- Architecture: compact residual network with skip connections, trained from scratch.
- Parameters reported in the notebook: 409,377.
- Notebook: `04_ResNet_Channel1.ipynb`.

### Training and evaluation

- Target: six-hour-ahead wind speed (`TARGET_WIND`), in knots.
- The notebooks use storm-year partitions already assigned during data preparation.
- Normalisation uses training-set pixel statistics.
- Training notebooks save model metrics and test predictions to Google Drive paths configured in the notebooks.
- MAE and RMSE are used to measure regression error; lower values indicate smaller errors.

### Model comparison

`03_Model_Comparison.ipynb` loads the saved model metrics and prediction CSV files, matches predictions by storm identifier and timestamp, checks that actual target values agree, and recomputes MAE/RMSE on the common observations.

Run the individual model notebooks first, then run the comparison notebook. The output files are expected under a Google Drive `cyclone/model_results/` directory; the CNN notebook currently writes to a slightly different folder path (`CycloneConnect/DLG_docs/cyclone/model_results`) from the comparison notebook (`cyclone/model_results`). Align those paths before running the complete workflow.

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

**Reproducibility note:** The standalone output saved in `01_CNN_Channel1.ipynb` reports CNN MAE 12.8231 and RMSE 17.6671, while the three-model comparison notebook's saved-prediction comparison reports 13.6508 and 18.3410 for CNN. The README preserves the comparison notebook's common-sample table as the cross-model comparison, but this CNN discrepancy should be investigated by ensuring the standalone CNN notebook and comparison notebook use the same saved prediction file/model run.

These are experimental results on the prepared dataset and split. They do not demonstrate operational forecasting skill, calibration, uncertainty, or generalisation to future storms.

---

## Deep Learning design in the implementation draft

The separate *Implementation Draft for Deep Learning* describes two research/deployment components in addition to the wind-speed regression experiments already represented by the checked-in notebooks. These are documented here as **proposed design**, not as completed model implementations.

### Satellite-based cyclone location and intensity design

- **Input:** time-ordered NOAA GridSat-B1 infrared satellite images.
- **Reference labels:** corresponding IBTrACS storm-centre positions and intensity records.
- **Preparation described in the draft:** select a fixed-size region around the storm, clean and normalise image values, and convert storm-centre latitude/longitude into image coordinates.
- **Model:** a ConvLSTM processes image sequences, learning spatial cloud structure and how it changes over time.
- **Intended outputs:** future storm-centre coordinates `(x, y)` and one of five intensity classes: Depression (D), Deep Depression (DD), Cyclonic Storm (CS), Severe Cyclonic Storm (SCS), or Very Severe Cyclonic Storm (VSCS).
- **Evaluation described in the draft:** split data by cyclone so a storm in the test set is not used for training; compare predicted classes with recorded classes and measure mean location error in kilometres. Example predicted tracks and intensity classes are intended for map display.

The draft explicitly positions this as a research prototype, not a replacement for official cyclone forecasts or warnings. This design is distinct from the checked-in notebooks' current six-hour-ahead `TARGET_WIND` regression task. The notebooks currently document regression rather than the five-class/location-prediction output described above.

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

This is a design described in the draft. The uploaded Android source does not include the Room message store, BLE peer discovery/relay implementation, priority queue delivery, or the TensorFlow Lite SOS classifier. See [Known gaps](#known-gaps-in-this-repository-snapshot).

### Evaluation measures proposed in the draft

The draft lists accuracy, precision, recall/sensitivity, F1-score, confusion matrix, MAE, MSE, RMSE, R², AUC-ROC, validation loss, and training loss. The appropriate subset depends on the task: classification metrics for intensity/SOS classes, location error for storm-centre prediction, and regression metrics for numeric wind-speed prediction. These are proposed evaluation measures; do not interpret the list as evidence that every metric has already been computed.

## Technology stack

| Area | Technologies evidenced in the repository |
|---|---|
| Android language/UI | Kotlin, Jetpack Compose, Material 3 |
| Android navigation | Navigation Compose |
| Android lifecycle/state | ViewModel, StateFlow, Kotlin Coroutines |
| Authentication | Firebase Authentication |
| Google sign-in | Android Credential Manager, Google ID |
| Location | Google Play Services Location APIs |
| Weather/networking | Retrofit, OkHttp, kotlinx.serialization dependencies; Open-Meteo identified in the Home UI |
| Local preferences | Jetpack DataStore Preferences (dependency declared; implementation source is absent from this ZIP) |
| Big Data | Hadoop HDFS, Apache Spark, PySpark |
| Scientific data | xarray, h5netcdf, NumPy, PyArrow, pandas |
| Data formats | NetCDF, CSV, Parquet, NumPy/float16 patch bytes |
| Deep Learning | TensorFlow, Keras |
| Model architectures | CNN, ResNet-style CNN, ConvLSTM |
| Analysis | scikit-learn, Matplotlib |
| Build | Gradle Kotlin DSL, Android Gradle Plugin, Kotlin Compose and serialization plugins |

The Android module declares `minSdk 24`, `targetSdk 37`, and `compileSdk 37`. Its application ID is `com.example.cycloneconnect`; Java source and target compatibility are set to 11. Refer to `app/build.gradle.kts` and `gradle/libs.versions.toml` for the authoritative dependency versions.

The checked-in `requirements.txt` is a minimal Python list for the notebook/data-analysis workflow; it is not a complete environment specification for the distributed Spark pipeline.

## Repository structure

```text
CycloneConnect/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/
│       │   ├── coastal_cities.json
│       │   ├── indian_cities.json
│       │   └── GEONAMES_ATTRIBUTION.txt
│       ├── java/com/example/cycloneconnect/
│       │   ├── MainActivity.kt
│       │   ├── auth/
│       │   │   ├── AuthManager.kt
│       │   │   └── GoogleAuthManager.kt
│       │   ├── cyclone/
│       │   │   └── IntensityScale.kt
│       │   ├── navigation/
│       │   │   └── AppNavigation.kt
│       │   ├── ui/
│       │   │   ├── components/
│       │   │   │   ├── CoastalCitySearch.kt
│       │   │   │   └── LocationSearch.kt
│       │   │   ├── screens/
│       │   │   │   ├── HomeScreen.kt
│       │   │   │   ├── EmergencyHelpScreen.kt
│       │   │   │   ├── ComingSoonScreen.kt
│       │   │   │   ├── auth/
│       │   │   │   │   ├── LoginScreen.kt
│       │   │   │   │   └── RegisterScreen.kt
│       │   │   │   ├── news/
│       │   │   │   │   └── RegionalNewsScreen.kt
│       │   │   │   ├── settings/
│       │   │   │   │   ├── CycloneAlertSettingsScreen.kt
│       │   │   │   │   ├── LocationSafetySettingsScreen.kt
│       │   │   │   │   └── OfflineConnectivitySettingsScreen.kt
│       │   │   │   └── sidemenu/
│       │   │   │       ├── AboutScreen.kt
│       │   │   │       ├── HelpSupportScreen.kt
│       │   │   │       ├── ProfileScreen.kt
│       │   │   │       ├── SettingsScreen.kt
│       │   │   │       └── AccessibilitySettingsScreen.kt
│       │   │   └── theme/
│       │   │       ├── AppTopBar.kt
│       │   │       ├── Color.kt
│       │   │       ├── Theme.kt
│       │   │       └── Type.kt
│       │   └── viewmodel/
│       │       ├── NewsViewModel.kt
│       │       └── WindViewModel.kt
│       └── res/
│           ├── drawable/
│           ├── font/
│           ├── mipmap-*/
│           ├── values/
│           └── xml/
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
│   ├── libs.versions.toml
│   └── wrapper/
├── requirements.txt
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

**Snapshot note:** The tree above lists the main checked-in Android source. Some packages imported by these files (notably `data.location`, `data.weather`, `data.news`, and `data.preferences`) are referenced by the app but are not present in this ZIP. They are described under [Known gaps](#known-gaps-in-this-repository-snapshot).

## Getting started

### Android application

**Project configuration in this snapshot**

- Android Gradle Plugin and Kotlin versions are declared in `gradle/libs.versions.toml`.
- `minSdk`: 24.
- `compileSdk` / `targetSdk`: 37.
- Application ID: `com.example.cycloneconnect`.
- Java source/target compatibility: 11.
- Firebase Authentication and Google Credential Manager dependencies are declared.
- Location, Retrofit, OkHttp, Kotlin serialization, Coroutines, ViewModel, and DataStore dependencies are declared.

**Steps**

1. Clone or download the repository.
2. Open the project root (the directory containing `settings.gradle.kts`) in Android Studio.
3. Configure your Firebase project for the application ID `com.example.cycloneconnect` and add the matching `google-services.json`.
4. Restore the missing Android data-layer source packages listed in [Known gaps](#known-gaps-in-this-repository-snapshot). The uploaded ZIP does not contain these implementations.
5. Sync Gradle and resolve any environment-specific SDK or plugin requirements.
6. Run the `app` configuration on an Android device or emulator.

**Build note:** The uploaded ZIP snapshot is not a complete, build-ready Android source tree. `MainActivity`, screens, and ViewModels import classes from missing `data.preferences`, `data.location`, `data.weather`, and `data.news` packages. A successful build requires restoring those files first. Do not treat the presence of a dependency or UI screen as proof that the corresponding feature is fully wired.

### Proposed end-to-end system architecture

The project implementation draft describes CycloneConnect as an integrated disaster-management concept with three connected areas: distributed cyclone-data preparation, research-model development/inference, and an Android-facing information and emergency-support application. The architecture diagram supplied with the project materials is included at [`docs/architecture/bda-architecture.webp`](docs/architecture/bda-architecture.webp).

![Big Data Analytics architecture: GridSat-B1 and IBTrACS ingestion, a two-laptop HDFS/Spark cluster, MongoDB storage, and downstream model/application use](docs/architecture/bda-architecture.webp)

### Big Data Analytics architecture shown in the diagram

1. **Data sources:** NOAA NCEI GridSat-B1 infrared brightness-temperature NetCDF files (three-hourly) and IBTrACS best-track CSV records containing time, latitude, longitude, and wind-speed information.
2. **Ingestion:** selected regions/years are downloaded and loaded into HDFS using Hadoop filesystem commands.
3. **Distributed cluster:** the proposed two-laptop setup uses HDFS for distributed storage and Apache Spark for distributed processing. Laptop 1 is shown as the NameNode/DataNode and Spark Master/Worker; Laptop 2 is shown as a DataNode and Spark Worker.
4. **Prepared data store:** the diagram shows MongoDB as the intended NoSQL destination for an ML-ready JSON/BSON dataset with storm identifiers, timestamps, locations, features, and labels.
5. **Downstream use:** the diagram identifies ConvLSTM training, a FastAPI inference service, and an Android application for cyclone visualisation and alerts.

**Implementation boundary:** the checked-in `big_data/` scripts currently demonstrate HDFS/Spark processing and write curated Parquet datasets. The uploaded repository snapshot does not contain MongoDB loading code, a FastAPI service, or an end-to-end production deployment. Those elements are represented in the supplied architecture as intended downstream components, not as verified running services in this archive.

### Overall project workstreams

| Workstream | Purpose | Evidence/status in this repository and project documents |
|---|---|---|
| Big Data Analytics | Ingest, clean, match, and prepare satellite and best-track data at scale | Python/PySpark scripts are present; cluster setup and raw datasets are external prerequisites |
| Cyclone research modelling | Estimate future cyclone characteristics from sequential satellite observations | CNN, ResNet-style CNN, and ConvLSTM wind-speed regression notebooks are present; the separate location/intensity-classification design is described in the implementation draft |
| Android application | Present location-aware wind information, cyclone-related content, and emergency-support navigation | Android UI/authentication source is partially present; several data-layer packages are absent from this ZIP |
| Offline emergency communication | Prioritise SOS messages and relay them when internet/cellular service is unavailable | Proposed in the implementation draft; BLE mesh/store-and-forward and on-device SOS classifier are not implemented in the uploaded Android source |

## Big Data pipeline

**Environment described by the project**

- Hadoop HDFS 3.3.6.
- Apache Spark 3.5.3 in standalone mode.
- Python environment with PySpark, NumPy, xarray, h5netcdf, pandas, and PyArrow.
- Network connectivity between the cluster machines.
- Sufficient local disk space for temporary satellite downloads.

**High-level execution order**

1. Configure Hadoop/HDFS and Spark on the cluster.
2. Prepare a text file containing relative GridSat-B1 file paths.
3. Run `download_gridsat.py` to download and upload the selected files.
4. Place the IBTrACS CSV at `/project/raw/ibtracs/ibtracs.csv`.
5. Ensure the satellite timestamp/path manifest files expected by the later scripts exist in HDFS.
6. Run `step5_ibtracs.py`.
7. Run `step6_match.py`.
8. Run `step7_patches.py`.
9. Inspect the Parquet outputs with the validation scripts and run `demo_queries.py`.

The exact command lines depend on your HDFS/Spark installation and input manifests. Inspect each script's paths and arguments before execution. The archive does not include the raw satellite/IBTrACS datasets or a complete cluster provisioning procedure.

### Deep Learning notebooks

**Environment**

- Python 3.
- TensorFlow/Keras.
- NumPy, pandas, Matplotlib, scikit-learn, and PyArrow.
- Access to the prepared Parquet datasets.
- Google Colab/Google Drive paths matching the notebook configuration, or updated local paths.

**Notebook order**

1. `01_CNN_Channel1.ipynb`
2. `02_ConvLSTM_Channel1.ipynb`
3. `04_ResNet_Channel1.ipynb`
4. `03_Model_Comparison.ipynb`

Run the first three notebooks to train/evaluate the models and save their metrics and prediction CSV files. Then run the comparison notebook. Update all dataset and output paths for your own environment before execution.

---

## Known gaps in this repository snapshot

This section records what is and is not present in the uploaded repository archive. It is intentionally explicit so that the README does not imply that referenced but absent code is already implemented.

### Missing Android data-layer source

The checked-in Android UI, `MainActivity`, and ViewModels import data-layer types whose source files are not present in this ZIP snapshot.

**Location and city data (`com.example.cycloneconnect.data.location`)**

The source references:

- `CoastalCity`, `CoastalCities`, and `IndianCities`.
- `LOCATION_PERMISSIONS`.
- `getCurrentFix(...)`.
- `getPlaceName(...)`.
- `hasLocationPermission(...)`.

The JSON assets `coastal_cities.json` and `indian_cities.json` are included, but the Kotlin loaders/models and location helper implementations are not. An asset file alone does not provide the code that reads or searches it.

**Weather (`com.example.cycloneconnect.data.weather`)**

- `WeatherRepository`
- `WindResponse`

`WindViewModel` and the Home screen depend on these types. The Retrofit/OkHttp/serialization dependencies are declared, and the UI identifies Open-Meteo as its weather source, but the repository and response-model implementation are absent from this archive.

**News (`com.example.cycloneconnect.data.news`)**

- `model.CycloneArticle`
- `repository.NewsRepository`

`NewsViewModel` and the Regional News screen depend on these types. The UI is present, but the data repository and article model are not included.

**Preferences (`com.example.cycloneconnect.data.preferences`)**

The source references `SettingsDataStore` and preference models including:

- `AlertPreferences`
- `LocationSafetyPreferences`
- `OfflineConnectivityPreferences`
- `AccessibilityPreferences`

`MainActivity` also expects the DataStore dark-theme flow and update function. The DataStore dependency and preference-consuming screens are present, but the implementation package is absent from this ZIP.

Restore these data-layer and preference files before expecting the Android module to compile or the live location, weather, news, and persistent-settings workflows to run.

### Model deployment is not included in the Android source snapshot

The archive contains the deep-learning notebooks, but it does **not** contain:

- A `CyclonePredictor` implementation.
- `.tflite` model files in the Android assets directory.
- A model preprocessing JSON file.
- Bundled sample image/sequence input assets for Android inference.
- A backend/API service connecting trained models to the Android app.

The notebooks contain model-training/export logic for wind-speed regression, but their exported model artifacts are saved to notebook/Drive output locations and are not checked into this ZIP. The separate draft proposes a TensorFlow Lite SOS-message classifier, but no trained SOS `.tflite` model or Android inference integration is included. Therefore, the current Android source should not be described as running on-device TensorFlow Lite cyclone or SOS predictions.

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
- Some validation scripts contain machine-specific local paths.
- `requirements.txt` does not specify all Spark/NetCDF dependencies.
- There is no one-command end-to-end pipeline runner.
- The timing assumptions in the Spark matching step and four-frame ConvLSTM notebook should be reviewed together before regenerating samples.

### Other implementation notes

- Several navigation routes intentionally lead to `ComingSoonScreen`; the implemented destinations are listed in the navigation table above.
- `google-services.json` is included in this archive, but developers should configure their own Firebase app and avoid committing project-specific credentials unnecessarily.
- The CNN notebook and model-comparison notebook currently use different Google Drive output folder paths.
- The CNN standalone metric output differs from the CNN value in the saved three-model comparison; investigate the prediction artifacts before publishing updated results.

---

## Limitations and future work

- Restore and test the missing Android location, weather, and news repository implementations.
- Add automated tests for location permission states, weather conversion, regional query handling, and authentication state.
- Connect official warning sources and clearly distinguish official alerts from general news.
- Validate the satellite model on additional storms, years, and basins.
- Investigate performance across cyclone intensity categories and class/sample imbalance.
- Evaluate the effect of missing satellite observations and uncertainty in best-track labels.
- Reconcile the Spark sample-selection timing with the four-frame ConvLSTM input sequence.
- Make model training and comparison outputs reproducible from a single documented run.
- Export and version model artifacts with their preprocessing metadata if on-device inference is reintroduced.
- Implement and test the SOS workflow, emergency contacts, BLE communication, and store-and-forward relay.
- Evaluate usability, accessibility, battery use, reliability, and operation under low-connectivity conditions.
- Add a documented end-to-end development environment and CI build/test workflow.

---

## Team

**Team members**

- Hema Shree G — 1BM24CD071
- Sinchana B M — 1BM24CD072

**Project guide:** Dr. Kalyan N  
**Institution:** BMS College of Engineering  
**Project areas:** Big Data Analytics, Deep Learning, and Mobile Application Development

---

## References

1. NOAA National Centers for Environmental Information. [GridSat-B1 Climate Data Record](https://www.ncei.noaa.gov/data/geostationary-ir-channel-brightness-temperature-gridsat-b1/access/).
2. NOAA. [International Best Track Archive for Climate Stewardship (IBTrACS), v4.01](https://doi.org/10.25921/82ty-9e16).
3. Manju et al. (2025). *ConvLSTM-based Tropical Cyclone Intensity Estimation and Classification Using Satellite Imagery over the North Indian Ocean*. PLOS ONE. [https://doi.org/10.1371/journal.pone.0330705](https://doi.org/10.1371/journal.pone.0330705).
4. Duong et al. (2023). *Objective Satellite Methods Including AI Algorithms Reviewed for the Tenth International Workshop on Tropical Cyclones*. Tropical Cyclone Research and Review. [https://doi.org/10.1016/j.tcrr.2023.11.001](https://doi.org/10.1016/j.tcrr.2023.11.001).
5. Kabir and Madria (2019). *A Deep Learning Approach for Tweet Classification and Rescue Scheduling for Effective Disaster Management*. ACM SIGSPATIAL GIS.

---

*CycloneConnect is an academic research and software prototype. Model outputs are experimental and must not be used as the sole basis for safety-critical decisions.*

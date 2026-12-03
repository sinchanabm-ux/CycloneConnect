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
- [Big Data pipeline](#big-data-pipeline)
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

The Android app uses Kotlin and Jetpack Compose with Material 3. The current source contains the following user-facing functionality.

### Home dashboard and location awareness

- Requests coarse/fine location permission through Android's runtime permission flow.
- Attempts to obtain the device's current location.
- Resolves a readable place name and displays coordinates.
- Loads a bundled coastal-city dataset from `app/src/main/assets/coastal_cities.json`.
- Finds the nearest listed coastal city and displays its label and distance.
- Provides retry/permission-denied/unavailable location states.
- Fetches current wind information for the device coordinates through the weather repository referenced by the ViewModel.
- Displays wind speed, wind direction, a local cyclone-intensity category, and the observation time when weather data is available.
- Includes a coastal-city search component; selecting a city requests wind information for that city's coordinates.

The Home screen labels the source as **Open-Meteo** and the wind measurement as **10 m**. The actual weather repository and response model are referenced from the app source but are missing from this uploaded repository snapshot; see [Known gaps](#known-gaps-in-this-repository-snapshot).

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

The screen includes loading, error, refresh, and article-list states. It formats publication dates for display and can open an article externally. The UI delegates data retrieval to `NewsViewModel` and `NewsRepository`; the repository/model source files are not included in this archive, so the feed cannot be reproduced from this snapshot alone.

### Authentication and profile

- Email/password registration.
- Email/password login.
- Google sign-in using Android Credential Manager and Google ID token credentials.
- Firebase Authentication integration.
- Registration updates the Firebase user's display name.
- An authentication-state listener updates the profile screen's signed-in state.
- Profile screen displays the available user name/email and provides login, registration, and logout actions.
- Logout signs out of Firebase and attempts to clear Credential Manager state.

Firebase configuration is present in `app/google-services.json` in this archive. Configure your own Firebase project and use its matching configuration when building your own copy; do not publish private service credentials.

### Help & Support

The Help & Support screen includes:

- A searchable FAQ list.
- Expandable FAQ answers.
- An email-support action that opens the device's email handler using the support address currently defined in the screen source.

### Emergency Help

The Emergency Help screen is an entry point for emergency-related resources:

- Emergency SOS banner.
- Emergency Information navigation.
- Family & Friends navigation.
- Volunteer Assistance navigation.

The SOS banner is currently a visual entry point only; its click handler does not send an SOS. The linked Emergency Information, Family & Friends, and Volunteer destinations currently lead to placeholder screens.

### About, theme, and visual design

- About screen describing the app and its purpose.
- Light and dark Material 3 colour schemes.
- A theme switch in the Home navigation drawer.
- A shared Atkinson Hyperlegible font family.
- Branded app icon and CycloneConnect logo assets.
- Theme-aware surfaces, text, and controls.

---

## Android navigation and current status

The app's navigation graph is defined in `AppNavigation.kt`.

| Destination | Current implementation |
|---|---|
| Home | Implemented dashboard with location, wind information, coastal-city search, drawer, and navigation |
| My Profile | Implemented profile UI connected to Firebase authentication state |
| Login | Email/password and Google sign-in UI/flows |
| Register | Registration UI and Firebase account creation |
| Regional News | Regional query/filter UI backed by the `NewsViewModel` abstraction |
| Help & Support | Searchable FAQ and email-support action |
| About | App information screen |
| Emergency Help / SOS | Emergency resource hub UI; SOS action is not wired to message sending |
| Emergency Information | Placeholder (`ComingSoonScreen`) |
| Family & Friends | Placeholder (`ComingSoonScreen`) |
| Notifications | Placeholder (`ComingSoonScreen`) |
| Official Cyclone Alerts | Placeholder (`ComingSoonScreen`) |
| Volunteer | Placeholder (`ComingSoonScreen`) |
| Donate | Placeholder (`ComingSoonScreen`) |
| Privacy | Placeholder (`ComingSoonScreen`) |
| Settings | Placeholder (`ComingSoonScreen`) |
| Search result destination | Currently a placeholder screen for the selected city |

The existence of a route or navigation item does not mean the corresponding service has been implemented.

---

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

## Technology stack

| Area | Technologies evidenced in the repository |
|---|---|
| Android languages/UI | Kotlin, Jetpack Compose, Material 3 |
| Android navigation | Navigation Compose |
| Android lifecycle/state | ViewModel, StateFlow, Kotlin Coroutines |
| Authentication | Firebase Authentication |
| Google sign-in | Android Credential Manager, Google ID |
| Location | Google Play Services Location APIs (declared dependency) |
| Weather/networking | Retrofit, OkHttp, Kotlin serialization dependencies; Open-Meteo named in the Home UI |
| Big Data | Hadoop HDFS, Apache Spark, PySpark |
| Scientific data | xarray, h5netcdf, NumPy, PyArrow, pandas |
| Data formats | NetCDF, CSV, Parquet, NumPy/float16 patch bytes |
| Deep Learning | TensorFlow, Keras |
| Model architectures | CNN, ResNet-style CNN, ConvLSTM |
| Analysis | scikit-learn, Matplotlib |
| Build | Gradle Kotlin DSL, Android Gradle Plugin, Kotlin Compose plugin |

The checked-in `requirements.txt` is a minimal Python list for the notebook/data-analysis workflow; it is not a complete environment specification for the distributed Spark pipeline.

---

## Repository structure

```text
CycloneConnect/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/
│       │   └── coastal_cities.json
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
│       │   │   │   └── CoastalCitySearch.kt
│       │   │   ├── screens/
│       │   │   │   ├── AboutScreen.kt
│       │   │   │   ├── ComingSoonScreen.kt
│       │   │   │   ├── EmergencyHelpScreen.kt
│       │   │   │   ├── HelpSupportScreen.kt
│       │   │   │   ├── HomeScreen.kt
│       │   │   │   ├── ProfileScreen.kt
│       │   │   │   ├── auth/
│       │   │   │   │   ├── LoginScreen.kt
│       │   │   │   │   └── RegisterScreen.kt
│       │   │   │   └── news/
│       │   │   │       └── RegionalNewsScreen.kt
│       │   │   └── theme/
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
│           └── values/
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

---

## Getting started

### Android application

**Requirements**

- Android Studio with support for the Android Gradle Plugin version declared in the project.
- Android SDK for the configured compile/target SDK.
- A compatible JDK (the app module sets Java source/target compatibility to 11).
- An Android device or emulator.
- A Firebase project configured for the application ID `com.example.cycloneconnect` if using authentication.

**Steps**

1. Clone or download this repository.
2. Open the project root in Android Studio.
3. Configure Firebase for `com.example.cycloneconnect` and use the matching `google-services.json`.
4. Resolve the missing Android data-layer source files listed in [Known gaps](#known-gaps-in-this-repository-snapshot).
5. Sync Gradle.
6. Run the `app` configuration on an emulator or Android device.

The source snapshot currently references weather, location, and news data-layer classes that are not present in the archive. As a result, the Android app should not be assumed to build successfully from this ZIP without restoring those files.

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

The checked-in Kotlin files import the following classes, but their source files are absent from this archive:

- `com.example.cycloneconnect.data.location.CoastalCity`
- `CoastalCities`
- `LOCATION_PERMISSIONS`
- `getCurrentFix(...)`
- `getPlaceName(...)`
- `hasLocationPermission(...)`
- `com.example.cycloneconnect.data.weather.WeatherRepository`
- `WindResponse`
- `com.example.cycloneconnect.data.news.model.CycloneArticle`
- `com.example.cycloneconnect.data.news.repository.NewsRepository`

The `WindViewModel`, `NewsViewModel`, Home screen, and Regional News screen depend on these types. Restore the corresponding data-layer implementation before expecting the Android module to compile or the live wind/news workflows to run.

### Model deployment is not included in the Android source snapshot

The archive contains the deep-learning notebooks, but it does **not** contain:

- A `CyclonePredictor` implementation.
- `.tflite` model files in the Android assets directory.
- A model preprocessing JSON file.
- Bundled sample image/sequence input assets for Android inference.
- A backend/API service connecting trained models to the Android app.

The notebooks contain model-training/export logic, but their exported model artifacts are saved to notebook/Drive output locations and are not checked into this ZIP. Therefore, the current Android source should not be described as running on-device TensorFlow Lite cyclone predictions.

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

- Several navigation routes intentionally lead to `ComingSoonScreen`.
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

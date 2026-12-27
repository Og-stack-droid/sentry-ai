# Architecture

A single `app` module with package-level layers. Dependencies point inward:

    features -> domain <- data
                  ^
                  di binds data implementations to domain interfaces

| Package      | Holds                                              |
|--------------|----------------------------------------------------|
| `core`       | Shared UI theme and utilities                      |
| `domain`     | Plain Kotlin models, interfaces and use cases      |
| `data`       | Android, database and ML implementations           |
| `features`   | Compose screens and ViewModels, one folder each    |
| `navigation` | Destinations and the navigation graph              |
| `di`         | Hilt modules                                       |

## Decisions

- **One module for now.** It keeps builds and setup simple. The package boundaries
  allow a later split into Gradle modules.
- **Domain has no Android imports.** Tracking, scene reasoning and question answering
  can then be tested on the JVM without a device.
- **Services are interfaces** (first example: `DeviceCapabilities`), so tests use fakes
  and a local generative model can later replace the rule-based reasoner.
- **AGP 9 built-in Kotlin**, with KSP (not kapt) for annotation processing.
- **No INTERNET permission declared**, and backups are disabled, to keep data on the
  device. Check the merged manifest after adding ML libraries in Phase 4.

## Vision pipeline (Phases 4 and 5)

    CameraX frame -> MediaPipeDetector -> ScenePipeline -> LiveSceneStore -> screens
                                          (tracker, change detector, scene analyzer)

- Detection runs synchronously on one analysis thread, at most 10 times a second.
  Keep-only-latest backpressure drops frames instead of queueing them.
- Boxes are stored as fractions of the upright, on-screen image.
- Tracking is greedy IoU matching per label. An object must be seen in several frames
  before it counts, which suppresses flicker and duplicate events.
- Scene text is rule based and describes 2D image positions only.

## Storage and assistant (Phases 6 and 7)

- Room schema version 1: user_settings -> sessions -> scenes -> detections and events,
  with cascading deletes, plus conversation. A scene is saved only when events happen.
  No migration exists yet because this is the first schema.
- `user_settings` records the settings a session ran with; current settings stay in DataStore.
- `SessionRecorder` processes writes and alerts in order, off the camera thread.
- The assistant is rule based. Speech uses the phone's own engines.

## Teaching and release (Phases 8 and 9)

- A second model (MobileNet V3 Small) turns a boxed region into a vector. `Relabeler`
  renames a detection when its cosine similarity to a saved view passes the threshold.
  Results are cached for one second per still box. People are never renamed.
- Schema version 2 adds `taught_objects`; `MIGRATION_1_2` keeps existing data.
- The release build is not minified. Database and migration tests are still missing.

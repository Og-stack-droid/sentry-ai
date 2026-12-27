# Development checklist

- [ ] Phase 1: project structure, Gradle, Compose, Hilt, navigation
  - [x] Source, build scripts, unit tests, CI workflow written
  - [x] First successful build and test run (GitHub Actions)
  - [ ] Launches on Galaxy A25
- [ ] Phase 2: theme, dashboard, navigation, settings (DataStore)
  - [x] Written
  - [ ] Build passes and checked on device
- [ ] Phase 3: CameraX preview, permission handling
  - [x] Written
  - [ ] Build passes and checked on device
- [ ] Phase 4: MediaPipe, EfficientDet-Lite0 model download, bounding boxes
  - [x] Written
  - [x] Build passes
  - [ ] Accuracy limited to the model's 80 classes
- [ ] Phase 5: tracking (IoU), scene intelligence, change detection
  - [x] Written, logic unit tested
  - [ ] Checked on device
- [ ] Phase 6: Room, event history, persistence
  - [x] Written
  - [ ] Build passes and checked on device
  - [ ] Room DAO tests and first migration (schema is version 1)
- [ ] Phase 7: assistant, speech, notifications
  - [x] Written, rules unit tested
  - [ ] Build passes and checked on device
- [ ] Phase 8: optimisation, tests, documentation, release APK

- [ ] Phase 8: optimize, test, document, release APK
  - [x] Result caching, README, release workflow written
  - [ ] Build passes and checked on device
  - [ ] Room DAO and migration tests
  - [ ] Performance measured on the Galaxy A25
- [ ] Phase 9: teach your own objects
  - [x] Written, matching logic unit tested
  - [ ] Build passes and accuracy checked on device

- [ ] Phase 10, batch 1: torch and zoom, colour names, spoken alerts, alert hours,
  left behind, missing, "where is", daily summary, CSV export, battery saver
  - [x] Written
  - [ ] Build passes and checked on device
- [ ] Phase 10, batch 2: text reading, barcodes, draw to teach, gallery photos, drawn zones,
  event snapshots, hands-free voice, centring vibration, charts, backup of taught objects

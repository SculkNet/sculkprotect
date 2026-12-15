## 0.3.1

- Improved SQLite legacy text-timestamp migration:
  - Tuned SQLite cache, temp storage, and sync settings during migration and committed the table swap before rebuilding each index separately
  - Skipped the redundant `actions_id` index on SQLite and added progress logging for row count, table conversion, and each index
  - Added startup checks for missing action indexes when `database.updateSchema` is enabled
- Added BetterEnd pedestal compatibility:
  - Tracks player item placement and removal on BetterEnd pedestals (End, Vanilla, Eternal, and Infusion pedestals) and stored items dropped when a pedestal changes state

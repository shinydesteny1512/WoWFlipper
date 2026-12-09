package com.example.wowflipper.snapshot.infrastructure.persistence;

import java.time.Instant;

public interface LatestSnapshotProjection {
  String getSnapshotId();
  String getRealm();
  String getGameBuild();
  Instant getCompletedAt();
  int getItemCount();
  Instant getImportedAt();
  String getScanType();
}

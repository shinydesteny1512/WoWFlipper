# Price Anomalies and Review

## Detection settings

The backend compares Buyouts, next Bids, and daily lows with the median daily low from the seven complete days before a scan. Three history days are required, matching the flip recommendation criteria. Values below or above the configured limits are marked as unusual. Suspicious Buyouts and daily history points remain excluded from flip and reference-price calculations, even after a user reviews the alert.

Configure these backend environment variables in the IntelliJ run configuration, then restart the backend:

| Variable | Default | Meaning |
| --- | ---: | --- |
| `WOWFLIPPER_ANOMALY_LOW_PRICE_FACTOR` | `0.5` | Flag prices below this fraction of the median. Must be greater than 0 and less than 1. |
| `WOWFLIPPER_ANOMALY_HIGH_PRICE_FACTOR` | `3.0` | Flag prices above this multiple of the median. Must be greater than 1. |

The factors are recorded with each imported item so the alert shows the reference median, observed price, thresholds, and available history used at scan time. After changing a threshold, synchronize a new snapshot for the new settings to take effect. The three-day evidence minimum is fixed so anomaly labels and flip eligibility stay consistent.

Items below the history minimum are explicitly counted in the frontend as having insufficient evidence. They are not labeled normal and are ineligible for history-based flip recommendations.

## Reviewing alerts

Use **Mark reviewed** to hide an alert from the notice in the current browser. **Show reviewed** restores hidden entries, and **Undo review** clears the review status. Review state is stored in this browser's local storage and is scoped to the realm and item key.

Reviewing an alert is only an acknowledgement. It never removes anomaly filtering, changes stored prices, or makes an excluded listing eligible for flips. The original snapshot remains available for inspection.

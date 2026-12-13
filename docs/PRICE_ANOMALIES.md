# Price Anomalies and Review

## Detection

The backend compares Buyouts, next Bids, and daily lows with the median low from the seven complete days before a scan. At least three history days are required. Suspicious Buyouts and daily lows stay excluded from flip and reference-price calculations, regardless of review status.

Configure these backend environment variables in the IntelliJ run configuration, then restart the backend:

| Variable | Default | Meaning |
| --- | ---: | --- |
| `WOWFLIPPER_ANOMALY_LOW_PRICE_FACTOR` | `0.5` | Flag prices below this fraction of the median. Must be greater than 0 and less than 1. |
| `WOWFLIPPER_ANOMALY_HIGH_PRICE_FACTOR` | `3.0` | Flag prices above this multiple of the median. Must be greater than 1. |

Each imported item records its factors and history depth. Sync a new snapshot after changing a factor. The three-day minimum is fixed; items below it count as insufficient evidence and cannot qualify for history-based flips.

## Reviewing alerts

**Mark reviewed** hides an alert in this browser; **Show reviewed** restores it and **Undo review** clears the mark. Local storage scopes marks to realm and item key. Review only acknowledges an alert: it does not change prices, filters, or flip eligibility. The original snapshot remains available.

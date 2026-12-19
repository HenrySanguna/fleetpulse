Objective: fix the defects found by the black-box adversarial run, each proven by its adversarial test (RED then GREEN).
Branch: `fix/telemetry-flush-and-rate-limit`. Delivery: ask-on-risk. Runners: `./gradlew test` (backend/), `npx nx test console`.

## Specs

- S1 (high): telemetry periodic flush survives a writer failure and the failed batch is not dropped nor counted as malformed. Test: `TelemetryPositionBufferAdversarialTest`.
- S2 (high): percent-encoded paths (`POST /%6Cogin`, `/%61pi/...`) are rate limited like their decoded form. Test: `RateLimitFilterAdversarialTest`.
- S3 (medium): Douglas-Peucker keeps far excursions on out-and-back tracks and closed loops. Test: `GeoAdversarialTest`.
- S4 (medium): telemetry parser rejects `NaN`/`Infinity` in lat, lon, speedKmh, heading. Test: `TelemetryPayloadParserAdversarialTest.rejectsNonFiniteNumbers`.
- S5 (medium): console rejects out-of-range coordinates and unparseable `recordedAt`; an invalid timestamp never overwrites a valid newer position. Test: `fleet-live-input.adversarial.spec.ts`.
- S6 (low): implausibility filter rejects teleports with identical or older timestamps. Test: `TelemetryImplausibilityFilterAdversarialTest`.
- S7 (low): polygon geofence with a `null` vertex fails validation (400, not 500). Test: `GeofenceRequestAdversarialTest`.
- S8 (low): JSON `null` payload throws `MalformedTelemetryPayloadException`. Test: `TelemetryPayloadParserAdversarialTest.rejectsJsonNullPayloadWithTheContractException`.

## Tasks

- T1 [S1, S2] inline — done; commits 6ed2c44 (S1), a7e25ac (S2); verifier PASS S2, S1 correction applied.
- T2 [S4, S8] inline — done; fb47757.
- T3 [S6] inline — partial; 50f4501 rejects same-instant teleports; late-arriving teleports still accepted (human decision, see L5).
- T4 [S7] inline — done; 581eac5.
- T5 [S3] inline — done; e81ce5d.
- T6 [S5] inline — done; 5e29125.

## Log

- L1 (2026-11-19, user): "sí, arregla los dos de severidad alta"
- L2 (2026-11-19, user): "cuando termine el verificador, haz commit. y sigue trabajando autonomamente mientras puedas"
- L3: Route: all inline; each task is a small understood change, no writer reason. T1 RED observed (4 failures) before the fix.
- L4: Verifier found S1-N1: unbounded re-queue let a deterministically failing batch stall all ingestion (O(n^2) retries). Correction: failed batch parked in a single retry slot apart from new positions, retried after the next successful write or tick, dropped after 3 attempts; pinned by `permanentlyFailingBatchDoesNotStallLaterIngestion` (RED then GREEN). Verifier note kept: `/api` without slash now counts against the API bucket.
- L5: S6 conflicts with existing `TelemetryImplausibilityFilterTest.aLateResentOldPositionIsNeverFlaggedImplausible`, which pins deliberate out-of-order tolerance. Only the same-instant case was fixed; the adversarial `rejectsLateArrivingTeleport` was replaced by `acceptsSameInstantResendWithGpsJitter`. Rejecting older teleports changes that contract and needs the user's decision.
- L6: RED observed for S3 (2), S4 (5), S6 (2), S7 (1), S8 (1), S5 (4) before fixes. RDD is off globally: no native review.
- L7: Closing checks with Docker: `./gradlew test` geo-core 85, domain 48, processor 199, api 150, all passing; `npx nx test console` 314/314; `npx nx build console` OK. Next: user decision on S6 late arrivals; push/PR is the user's call.

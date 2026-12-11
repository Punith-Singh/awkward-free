# Quality and performance checks

## Formatting regression gate

The checked-in debt baseline is derived from the successful Android build on main commit `6d10a403b7f55606725fe138209a35466c1d83fb` (run 48598356605). Its plain ktlint reports contain 6,527 findings across 71 files.

Run the same checks locally with the Android SDK and Java 17 installed:

```sh
bash ./gradlew :app:detekt :app:ktlintCheck --continue
python3 scripts/check-ktlint-debt.py
```

ktlint remains in report mode for legacy debt, but the CI regression check fails when a file exceeds its recorded finding count, when a new file has any findings, or when expected reports cannot be read. This is a per-file debt ceiling, not an exact violation fingerprint or a zero-warning repository. When cleaning files, lower their baseline counts based on freshly generated reports; never raise the baseline to bypass a regression.

For dedicated cleanup, run `bash ./gradlew :app:ktlintFormat` and review the diff, then rerun tests and the gate. Do not combine a repository-wide formatter rewrite with behavioral changes.

## Emulator validation

The visual-preview workflow installs a clean test build on an emulator and exercises:
- Restoring an unfinished New Tab form after the app is backgrounded and its process is terminated with `am kill`; verifies the PID changes, fields survive and unsaved records do not enter the persisted balance.
- Cold-start reporting with `am start -W` after a force-stop.
- Frame-timing reporting with `dumpsys gfxinfo` after resetting counters and exercising navigation and scrolling.

The visual-preview artifact contains screenshots and raw `cold-start.txt` / `frame-timing.txt` reports. These are debug emulator smoke measurements, not physical-device benchmarks. Compare equivalent emulator configurations and repeated runs before making performance claims. Release-build profiling and physical-device verification remain necessary.

The process-death scenario intentionally does not use force-stop for recovery, because force-stop can remove activity state and is not equivalent to normal background process reclamation.

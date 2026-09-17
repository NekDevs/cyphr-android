# Changelog

## [1.0.1] - 2026-09-17

### Fixed

- Encrypted file writes are now interrupt-safe (backup/restore), preventing data loss on crash mid-write
- Replay protection now fails closed when counters are unreadable instead of resetting
- Send counters are only issued after successful persistence
- Fixed race conditions in settings storage (lost updates between app, keyboard, and tile service)
- Fixed keyboard encrypt race that could delete newly typed text or commit to the wrong field
- Saving an existing contact's key no longer resets counters or verification status
- Key rotation now rolls back cleanly if metadata update fails
- Fixed main-thread encrypted I/O at startup and in the keyboard (jank/ANR risk)
- Biometric lock no longer re-prompts on screen rotation
- Crash handler no longer nests on activity recreation; crash log is size-capped
- Accessibility overlay: removed constant 1-second rescan (battery), timed-out payloads can re-show, clipboard cleared if service unbinds
- Localized keyboard decrypt result; replaced deprecated CameraX and permission APIs

## [1.0.0] - 2026-07-22

### Added

- Encrypt/decrypt text for individual contacts using HPKE + AES-256-GCM.
- Multi-profile support with key rotation.
- Contact management with fingerprint verification.
- Biometric app unlock.
- Encrypted local storage.
- Replay protection with send/receive counters.
- Custom keyboard IME with 8 language layouts.
- Accessibility service for screen-scanner decryption.
- QR code scanning and generation for key exchange.
- No network access, no accounts, no analytics.

# Changelog

## [1.1.1] - 2026-12-18

### Changed

- Replaced app logo with new obsidian and ivory Concentric Vault Shield across adaptive launcher icons, monochrome themed icon, Quick Settings tile, mipmaps, and store icon

## [1.1.0] - 2026-12-17

### Changed

- Complete soft monochrome + high-contrast ink UI redesign across all screens and shared components (`CyphrCard`, `CyphrNestedCard`, `CyphrStatusPill`, `CyphrSegmentedControl`, `CyphrFloatingNavDock`)
- Redesigned Home screen with personal profile header, dark ink Hero Card (`Active Identity`, `Add Contact`, `Scan QR code`, `Transform`, `Inspect`), live section count badges, and floating bottom dock
- Redesigned Onboarding with 3-step Cyphr Flow visual preview and bottom sheet card
- Added `All | Received | Sent` filter segmented control and localized timestamps to Message Log
- Updated Contacts screen with 1-tap `Paste Key` alongside `Scan QR code`
- Updated Cyphr Keyboard IME with monochrome hairline borders, pill toolbar with contact verification dot, styled decrypt popup with clear button, and auto-scrolling preview bar
- Added GPU-composited screen transitions and lightweight press feedback

### Fixed

- Cached `MasterKey` in `EncryptedStore` and `DateTimeFormatter` in `FormatUtils` to eliminate repeated Keystore IPC and formatter allocations
- Removed synchronous main-thread `listProfiles()` calls in `HomeScreen` and `MyIdentityScreen`
- Isolated `NavHost` from route-state recompositions, enabled tab state saving/restoring, and deduplicated initial `ON_RESUME` encrypted I/O loads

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

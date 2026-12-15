# Security Architecture

## Security Model & Offline Guarantee

Money Manager is designed so personal financial records never leave the device unless the user explicitly exports a report or password-protected backup:

- **No `INTERNET` permission** in `AndroidManifest.xml`.
- **Android Auto Backup disabled** (`android:allowBackup="false"`, `backup_rules.xml`, `data_extraction_rules.xml` exclude all domains).
- **No external/shared storage** for primary financial data (`Context.filesDir/secure-data/` only).
- **No plaintext persistence** in SharedPreferences, DataStore, databases, cache directories, or logs.
- **Screen capture protection** (`WindowManager.LayoutParams.FLAG_SECURE`) enabled by default and always enforced while locked.
- **In-memory hygiene**: decrypted caches cleared on lock; temporary plaintext `ByteArray` and `CharArray` buffers zeroed in `finally` blocks where practical.

## Encryption at Rest

- **Cipher**: `AES/GCM/NoPadding` (256-bit key, 128-bit authentication tag).
- **Key Management (`KeyStoreManager`)**:
  - Stored under alias `money_manager_master_key_v1` in `AndroidKeyStore`.
  - Requests StrongBox backing on API 28+ with graceful TEE/standard Keystore fallback.
  - Uses `setRandomizedEncryptionRequired(true)`; Android Keystore generates a fresh 12-byte random IV on every encryption call (IVs are never reused).
  - Never silently regenerates a replacement key if encrypted data files already exist on disk (`KeyStatus.MissingWithExistingData`).
- **Envelope Format (`EncryptedEnvelope`)**:
  ```json
  {
    "version": 1,
    "algorithm": "AES-256-GCM",
    "iv": "BASE64_ENCODED_12_BYTE_IV",
    "ciphertext": "BASE64_ENCODED_CIPHERTEXT_WITH_GCM_TAG"
  }
  ```
- **Additional Authenticated Data (AAD)**: binds `v<version>|<algorithm>|<logicalRelativePath>` to the GCM tag so swapping files (e.g. replacing `accounts.enc` with `budgets.enc`) or altering envelope headers fails decryption immediately.

## Atomic Writes & Corruption Recovery

`FileManager.writeAtomicUtf8` protects against interrupted writes and power loss:

1. Writes the encrypted envelope to a sibling `.tmp.<uuid>` file.
2. Flushes and calls `fd.sync()` (fsync).
3. Re-reads and validates the written file (JSON structure, version, algorithm, GCM authentication, decrypted JSON validity).
4. Saves the existing primary file to `.backups/<relativePath>.bak` only if the existing file itself validates cleanly.
5. Replaces the target using `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` (with safe `REPLACE_EXISTING` fallback).

When corruption occurs (`CorruptedFileException`, `InvalidEncryptionTagException`, `InvalidJsonException`, `UnsupportedFileVersionException`, or `KeyLostException`):
- Primary files are **never silently overwritten**.
- `StorageRecoveryManager` quarantines damaged files as `<name>.corrupt.<timestamp>` before restoring from verified `.bak` snapshots.
- If the Keystore key is lost while encrypted files exist, the UI presents explicit recovery guidance and encrypted backup restore rather than fabricating recovery claims.

## App Lock, Multi-Account Login & Authentication (`AccountVaultManager` & `AuthManager`)

Each user registers and signs in offline with their **mobile number** and a **password/passcode (min 6 characters)**:

- **No plaintext mobile numbers or passwords**: `users-registry.enc` (itself encrypted with the Android Keystore master key) stores only:
  - A salted SHA-256 hash of the normalized mobile number (`MM_PHONE_V1|<digits>|<registrySalt>`).
  - A 4-digit suffix mask (`••••••3210`), shown only inside the authenticated user's own Settings screen.
  - A PBKDF2-HMAC-SHA256 (`120,000` iterations, 32-byte random salt) master secret split via domain-separated SHA-256 into an `authVerifier` (constant-time `MessageDigest.isEqual`) and a `kek` (key-encryption key).
- **Per-User Cryptographic Vault Isolation**:
  - Each registered user gets an independent random 256-bit AES **DEK (Data Encryption Key)** wrapped with that user's `kek` (AES-256-GCM + AAD bound to `userId`).
  - Each user's files live inside their own private subfolder: `filesDir/secure-data/users/<userId>/`.
  - User B's DEK cannot decrypt User A's files on disk (`AEADBadTagException`).
- **Long-Term Session (Bound to Phone Boot) & Zero-Logout Until Sign Out / Reboot**:
  - After signing in, the active session (`active-session.enc`, encrypted under Android Keystore AES-256-GCM) records the device's `Settings.Global.BOOT_COUNT` (with `elapsedRealtime` fallback).
  - Closing or swiping the app away on the **same boot** keeps the user signed in without forcing mobile-number + password login again.
  - **Restarting the phone** increments `BOOT_COUNT`, causing the app to delete `active-session.enc` and require full mobile-number + password login.
  - **Manual Sign Out** deletes `active-session.enc`, clears the biometric pointer, wipes the DEK (`fill(0)`), and resets all in-memory data immediately.
- **Optional 4-Digit Quick PIN & Biometric Unlock on Reopen**:
  - Each account can independently enable a **4-digit Quick PIN** (hashed via PBKDF2-HMAC-SHA256 inside that user's `auth-config.enc`, with persistent exponential lockout) and/or **Biometric Unlock** in **Settings → Security & Privacy**.
  - When enabled, reopening the app (or returning after the configured Auto-Lock Timeout) opens `AppLockScreen` with zero financial records loaded in memory until unlocked; users can always tap **Sign Out / Use Mobile Number** to switch accounts or reset a forgotten PIN.
- **Zero Data Visible While Logged Out or Quick-Locked**:
  - On cold start, logout, or background auto-lock timeout, the app renders only `AuthPortalScreen` (blank Sign In / Create Account screen — no list of registered numbers, names, balances, or counts).
  - Login errors are generic (`"Invalid mobile number or password."`) to prevent account enumeration.
  - Logout and lock immediately zero the active in-memory DEK (`fill(0)`), detach the user's vault from `StorageRepository`, and reset `FinanceSnapshot` to empty.
- **Per-Account Exponential Lockout**:
  - Attempts 1–4: no delay; 5: 30s; 6: 60s; 7: 120s; 8: 300s; 9+: 900s (15 min).
  - Tracked independently per account so locking one account never locks out another. Failed attempts **never delete** encrypted financial data.
- **Biometric Quick Unlock**:
  - Optional per-account `BiometricPrompt` unlock after enabling it inside that account's Settings. Fully signing out clears the biometric quick-unlock pointer.
- **Password Change**:
  - Re-wraps the user's existing DEK under a newly salted PBKDF2 `kek` without requiring re-encryption of every transaction shard.
- **Legacy Single-Vault Migration**:
  - If pre-existing single-vault data is detected on upgrade, the first user creating an account can explicitly opt in to migrate it into their new private vault; it is never silently attached or exposed.

## Password-Protected Backups (`BackupManager`)

- Uses a **separate user password** (minimum 8 characters), independent of the Android Keystore key so backups restore cleanly across devices or after Keystore key loss.
- Key derivation: **PBKDF2WithHmacSHA256** with random 32-byte salt and **210,000 iterations**.
- Payload encryption: **AES-256-GCM** with random 12-byte IV and header AAD binding (`MMBACKUP|v1|1|<appVersion>|<createdAt>`).
- Record counts and financial metadata are encrypted inside the ciphertext — only minimal envelope metadata and a SHA-256 ciphertext checksum appear outside.
- Restore verifies checksum, version, algorithm, KDF threshold, and GCM authentication tag, displays decrypted counts for user confirmation, snapshots existing data to `.pre-restore-<ts>`, writes and re-validates every restored shard, and rolls back automatically on any error.

# RentLedger

<p>
  <img src="https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-0F5132?style=for-the-badge&logo=android&logoColor=FCFBF7" alt="Android API 24+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.4.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.12.00-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose BOM 2026.12.00" />
  <img src="https://img.shields.io/badge/Material%203-Expressive%201.5.0-0F5132?style=for-the-badge&logo=materialdesign&logoColor=FCFBF7" alt="Material 3 Expressive 1.5.0" />
  <img src="https://img.shields.io/badge/Firebase%20Firestore-BoM%2035.1.0-DD2C00?style=for-the-badge&logo=firebase&logoColor=white" alt="Firebase Firestore BoM 35.1.0" />
  <img src="https://img.shields.io/badge/Auth-Google%20Sign--In%20(Credential%20Manager)-4285F4?style=for-the-badge&logo=google&logoColor=white" alt="Google Sign-In via Credential Manager" />
  <img src="https://img.shields.io/badge/Security-Zero--Trust%20Firestore%20Rules-B33A32?style=for-the-badge&logo=firebase&logoColor=white" alt="Zero-Trust Firestore Rules" />
  <img src="https://img.shields.io/badge/Architecture-MVVM%20%2B%20UDF-A86418?style=for-the-badge" alt="Architecture MVVM + UDF" />
  <img src="https://img.shields.io/badge/AGP-9.1.1-1B211E?style=for-the-badge&logo=gradle&logoColor=white" alt="AGP 9.1.1" />
  <img src="https://img.shields.io/badge/Sync-Cloud%20%2B%20Offline%20Cache-0F5132?style=for-the-badge" alt="Cloud Sync + Offline Cache" />
</p>

**RentLedger** is a cloud-synced, offline-capable, fully adaptive Android rent management application crafted for independent landlords. It combines a warm, paper-inspired Material 3 Expressive ledger interface with **Google Sign-In (Jetpack Credential Manager)**, **Cloud Firestore**, **Financial Analytics**, **Multi-Currency Settings**, **Formatted Ledger Exports**, and **Daily WorkManager Reminders**—keeping properties, units, tenant leases, monthly rent collections, shareable payment receipts, and overdue/lease-expiry alerts synced securely across devices and isolated privately per landlord account.

> [!NOTE]
> **Experimental Project Disclaimer:** This repository is an experimental project created primarily to explore, observe, and evaluate the Android app-building capabilities of **Google AI Studio**—including end-to-end Jetpack Compose UI generation, Material 3 Expressive design, Firebase Firestore integration, automated testing, and CI/CD workflows. While functional, it is intended for learning, demonstration, and experimentation rather than production financial bookkeeping without independent review.

---

## Table of Contents

- [Features](#features)
- [Design System (Material 3 Expressive)](#design-system-material-3-expressive)
- [Architecture](#architecture)
- [Cloud Firestore Data Model](#cloud-firestore-data-model)
- [Zero-Trust Security Rules (`firestore.rules`)](#zero-trust-security-rules-firestorerules)
- [Complete Setup Guide](#complete-setup-guide)
- [Testing & Verification](#testing--verification)
- [GitHub Actions CI/CD](#github-actions-cicd)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Privacy & Permissions](#privacy--permissions)
- [Troubleshooting](#troubleshooting)

---

## Features

### Google Sign-In & Real-Time Cloud Sync
- **Jetpack Credential Manager Authentication**:
  - Silent startup session restore via `GetGoogleIdOption` (`setFilterByAuthorizedAccounts(true)`, `setAutoSelectEnabled(true)`).
  - Interactive Google Sign-In via `GetSignInWithGoogleOption` using a single credential option per `GetCredentialRequest` for responsive bottom sheets on Android 16+.
  - Clean `NonCancellable` sign-out that clears Credential Manager state and signs out of Firebase Auth without listener race conditions.
- **Multi-Device Real-Time Sync + Offline Cache**: Backed by Cloud Firestore real-time `.snapshots()` flows with Firestore's built-in offline persistence enabled, allowing landlords to record payments without signal and automatically sync when back online.
- **Account & Cloud Sync Sheet**: Accessible from the Overview banner avatar/profile button, displaying landlord name/email, active backup counts, sync status, a direct **App Settings** shortcut, and a one-tap **Sign Out** button.

### Portfolio, Units & Tenant Leases
- **Property Management**: Create, search, edit, and delete rental properties across five types (*Apartment, House, Duplex, Studio, Commercial*) with street address, notes, live occupancy counts, and expected monthly rent totals.
- **Unit Tracking**: Manage units inside each property with monthly rent amounts, due day (`1–31`), security deposit, and **Occupied / Vacant** badges. Deleting a property or unit automatically cascades batched cleanup of child units, leases, and payments.
- **Tenant & Lease Profiles**: Assign or edit active tenants with phone/email contacts, lease start and end dates, `6 / 12 / 24 month` quick term presets, and a **Vacate Unit** flow that archives the lease (`active = false`) while preserving historical receipts.

### Monthly Rent Roll, Payment Receipts & Report Exports
- **Dynamic Monthly Rent Roll**: Navigate across any billing month (`< Month Year >`) with real-time computed statuses (*Paid, Partial, Overdue, Due Soon, Upcoming*) and connected status filter toggle buttons.
- **Full & Partial Payments**: Pre-fills remaining balance, supports payment date picker, method selection (*Bank Transfer, Cash, Check, Card, Mobile Pay*), reference memo, and a **50% partial** shortcut via expressive split button menus.
- **Immutable Numbered Receipts**: Generates sequential monthly receipt numbers (`RL-YYYYMM-XXXX`), tracks multiple partial payments within a single month, and shares formatted text receipts via Android's native Share Sheet (`ACTION_SEND`).
- **Formatted Ledger & Analytics Exports**: Export Monthly Rent Ledgers or Financial Analytics summaries as formatted plain-text reports (`.txt`) or spreadsheets (`.csv`) via Copy, Android Share Sheet (`ACTION_SEND`), or Save to Device (Storage Access Framework `CreateDocument`) using your active currency.

### Financial Analytics Dashboard
- **Interactive Bar Charts**: Track **Monthly Rent Collection Trends** (expected vs. collected) and **Occupancy Rates** across **3M / 6M / 12M** windows with interactive month selection and per-property filtering.
- **Portfolio Breakdowns**: Inspect collection rate KPIs, payment method distributions, and property-by-property performance cards.

### Overdue Rent, Lease Expiry Alerts & Daily Notifications
- **Live Alert Center**: Badged navigation tab tracking:
  - **Overdue & Due-Soon Rent**: Unpaid or partially paid balances past their due day (including prior-month arrears) and rent due within your configurable notice window (`3 / 5 / 7 days`).
  - **Expiring Leases**: Active leases ending within your configurable warning window (`30 / 60 / 90 days`), highlighting urgent leases expiring within 30 days or already expired.
- **One-Tap Actions**: Log full/partial payments directly from an alert, extend leases atomically via **Renew Lease** (`+6 / +12 / +24 months` or custom date + optional rent adjustment in a single `WriteBatch`), or launch the native dialer (`ACTION_DIAL`) / SMS composer (`ACTION_SENDTO`) with a pre-filled reminder.
- **Daily Local Notifications (`WorkManager`)**:
  - Opt-in Android 13+ `POST_NOTIFICATIONS` runtime permission flow with a system-settings fallback when denied and a quick setup banner on the Alerts screen.
  - Battery-friendly daily `PeriodicWorkRequest` (`8:00 AM`, `9:00 AM`, or `6:00 PM`) with zero exact-alarm permissions; evaluates your latest Firestore ledger (including offline cache) and posts separate **Rent Due & Overdue** and **Expiring Lease** channel digests formatted in your active currency.
  - Tapping any notification opens RentLedger directly into the **Alerts** tab, and a **Send Test Notification** button in Settings lets you verify alerts immediately.

### Settings, Theme & Multi-Currency Preferences (DataStore)
- **Appearance**: Switch **System / Light / Dark** themes and toggle Android 12+ **Dynamic Color (Material You)** with live edge-to-edge status/navigation bar contrast updates.
- **Built-In & Custom Currencies**: Switch instantly between 10 built-in currencies (**USD `$`**, **LKR `Rs.`**, **EUR `€`**, **GBP `£`**, **INR `₹`**, **AUD `A$`**, **CAD `C$`**, **AED**, **SGD `S$`**, **JPY `¥`**) or define your own custom currency code, symbol, and spacing with live preview across the entire app and exports.
- **Ledger, Alerts, Legal & Version Info**: Configure default payment method, due-soon and lease-expiry notice windows, default export format, hosted Privacy Policy / Terms / Data Deletion URL slots (`LegalLinks`), Reset to Defaults, and app version footer.

---

## Design System (Material 3 Expressive)

Built with **Compose BOM `2026.12.00`** (Material 3 `1.5.0`) using `MaterialExpressiveTheme` and `MotionScheme.expressive()`:

- **Warm Stone & Deep Emerald Palette**: Light, Dark, and Android 12+ Dynamic Color support (`#F6F3EC` alabaster stone canvas, `#FCFBF7` ivory paper cards, `#0F5132` deep emerald primary, `#A86418` burnished amber warnings, `#B33A32` muted terracotta overdue indicators).
- **Locally Bundled Google Fonts (`res/font/`)**:
  - **Fraunces** for editorial display headers and screen titles
  - **Plus Jakarta Sans** for clean UI body copy and labels
  - **JetBrains Mono** with tabular numerals (`tnum`) for aligned currency figures, balances, and receipt IDs
- **Expressive M3 Components**:
  - `LinearWavyProgressIndicator` for animated monthly collection progress
  - `ContainedLoadingIndicator` for morphing loading transitions
  - Connected `ToggleButton` groups (`ButtonGroupDefaults`) for status filters, property types, payment methods, reminder times, and lease presets
  - `SplitButtonLayout` for primary payment logging paired with quick secondary actions
  - `HorizontalFloatingToolbar` (scroll-responsive) on Property Detail
  - `FloatingActionButtonMenu` + `ToggleFloatingActionButton` on Overview
  - Shape-morphing `ButtonDefaults.shapes()` and `IconButtonDefaults.shapes()`
- **Fully Adaptive & Edge-to-Edge**: Mandatory `enableEdgeToEdge()`, safe-area `WindowInsets`, `48.dp` minimum touch targets, custom adaptive launcher icon, and canonical multi-form-factor layouts:
  - **Compact (Phones)**: Bottom `NavigationBar` + stacked single-column cards
  - **Medium (Foldables / Small Tablets)**: Side `NavigationRail` + 2-column grids
  - **Expanded / Large (Tablets / Desktop)**: Side `NavigationRail` or scrollable `PermanentDrawerSheet` + **List-Detail** Properties view + **2-column Bento** Overview, Analytics & Settings layouts.

---

## Architecture

RentLedger follows **MVVM (Model–View–ViewModel)** with **Unidirectional Data Flow (UDF)**, the **Repository Pattern** (behind a testable `RentLedgerDataSource` interface), and **auth-gated multi-account ViewModel scoping**.

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    Auth-Gated Jetpack Compose UI Layer                  │
│  MainActivity (Edge-to-Edge • Notification Channels • Deep-Link Intent) │
│  └── RentLedgerRoot (FirebaseAuth.AuthStateListener)                    │
│      ├── currentUser == null ──▶ AuthScreen (Credential Manager)        │
│      └── currentUser != null ──▶ key(uid) { RentLedgerApp }             │
│          • NavigationBar / NavigationRail / PermanentDrawerSheet        │
│          • Overview • Properties & Detail • Rent Roll • Analytics       │
│          • Alerts • Settings • Account / Export / CRUD Modal Sheets     │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ collects StateFlow / dispatches intents
┌───────────────────────────────────▼─────────────────────────────────────┐
│                          Presentation Layer                             │
│  RentLedgerViewModel (keyed per Firebase UID via ViewModelFactory)      │
│  • Two-tier Flow error unwrapping (FirebaseFirestoreException + Retry)  │
│  • Combines Firestore streams + DataStore preferences + filters         │
│  • Handles Result<T> mutations and emits Snackbar/Receipt SharedFlow    │
└───────────────────┬───────────────────────────────────────┬─────────────┘
                    │ RentLedgerDataSource                  │ Flow<AppPreferences>
┌───────────────────▼────────────────────┐  ┌───────────────▼─────────────┐
│        Cloud Data & Domain Layer       │  │   Local Preferences & Jobs  │
│  RentLedgerRepository ──▶ Firestore    │  │  AppPreferencesRepository   │
│  • Named DB (firestore_database_id)    │  │  • Jetpack DataStore (theme,│
│  • Real-time snapshots() + one-shot    │  │    currency, alerts, notif) │
│    fetchLedgerSnapshotOnce()           │  │  RentReminderScheduler /    │
│  • Atomic WriteBatch cascades & swaps  │  │  RentReminderWorker         │
│  • LedgerDate, CurrencyFormat &        │  │  • Daily WorkManager digest │
│    LedgerReportFormatter (.txt / .csv) │  │    & tap-to-Alerts routing  │
└────────────────────────────────────────┘  └─────────────────────────────┘
```

### Reliability & Crash-Safety Patterns
- **Auth-Gated Multi-Account Isolation**: Feature UI and `RentLedgerViewModel` are never instantiated until `Firebase.auth.currentUser != null`. Wrapping authenticated screens in `key(uid)` and `viewModel(key = uid)` ensures switching accounts disposes previous Firestore listeners cleanly.
- **Two-Tier Flow Error Unwrapping**: Repository streams unwrap `CancellationException` causes down to `FirebaseFirestoreException`, re-throw pure coroutine cancellations, log structured diagnostics via `FirestoreErrorHandler`, and emit a recoverable `errorMessage` into `RentLedgerUiState` with an in-app **Retry** action.
- **Crash-Free Mutations**: Every write/delete validates inputs against `firestore.rules` bounds up front and returns `Result<T>` so offline or permission errors surface cleanly via snackbars.
- **Context-Safe Credential Manager**: Unwraps `ContextWrapper` via recursive `Context?.findActivity()` before launching Google Sign-In so it never crashes inside themed wrappers, dialogs, or modal sheets.

---

## Cloud Firestore Data Model

All records live under user-scoped subcollections documented in `firebase-blueprint.json`. Every Kotlin entity carries `@Keep`, `@IgnoreExtraProperties`, default values for every property, `@DocumentId val id: String = ""` (never written into document maps), and `@ServerTimestamp` `createdAt` / `updatedAt` timestamps populated with `FieldValue.serverTimestamp()`.

### Collection Hierarchy

| Collection Path | Model Class | Description |
|---|---|---|
| `/users/{userId}/properties/{propertyId}` | `PropertyEntity` | Landlord's rental properties |
| `/users/{userId}/units/{unitId}` | `UnitEntity` | Individual rentable units linked to a property |
| `/users/{userId}/leases/{leaseId}` | `TenantLeaseEntity` | Active (`active = true`) and archived (`active = false`) tenant leases |
| `/users/{userId}/payments/{paymentId}` | `RentPaymentEntity` | Immutable rent payment receipts per billing month |

### Schema Details & Validation Bounds

<details>
<summary><strong>1. Property (<code>/users/{userId}/properties/{propertyId}</code>)</strong></summary>

| Field | Type | Constraints | Mutable on Update |
|---|---|---|---|
| `userId` | `string` | Must equal `{userId}` / `request.auth.uid` | No (immutable) |
| `name` | `string` | `1..120` chars | Yes |
| `address` | `string` | `0..240` chars | Yes |
| `propertyType` | `string` | Enum: `APARTMENT`, `HOUSE`, `DUPLEX`, `STUDIO`, `COMMERCIAL` | Yes |
| `notes` | `string` | `0..1000` chars | Yes |
| `createdAt` | `timestamp` | `FieldValue.serverTimestamp()` (`<= request.time`) | No (immutable) |
| `updatedAt` | `timestamp` | `FieldValue.serverTimestamp()` (`<= request.time`) | Yes |

</details>

<details>
<summary><strong>2. Unit (<code>/users/{userId}/units/{unitId}</code>)</strong></summary>

| Field | Type | Constraints | Mutable on Update |
|---|---|---|---|
| `userId` | `string` | Must equal `{userId}` | No |
| `propertyId` | `string` | Valid ID; parent property must `exists()` on create | No |
| `unitLabel` | `string` | `1..80` chars | Yes |
| `monthlyRentCents` | `int` (`Long`) | `1..1,000,000,000` (integer minor units) | Yes |
| `dueDayOfMonth` | `int` | `1..31` | Yes |
| `securityDepositCents` | `int` (`Long`) | `0..1,000,000,000` | Yes |
| `notes` | `string` | `0..1000` chars | Yes |
| `createdAt` | `timestamp` | `<= request.time` | No |
| `updatedAt` | `timestamp` | `<= request.time` | Yes |

</details>

<details>
<summary><strong>3. Tenant Lease (<code>/users/{userId}/leases/{leaseId}</code>)</strong></summary>

| Field | Type | Constraints | Mutable on Update |
|---|---|---|---|
| `userId` | `string` | Must equal `{userId}` | No |
| `propertyId` | `string` | Valid ID; parent property must `exists()` on create | No |
| `unitId` | `string` | Valid ID; parent unit must `exists()` on create | No |
| `tenantName` | `string` | `1..120` chars | Yes (while `active == true`) |
| `phone` | `string` | `0..40` chars | Yes (while `active == true`) |
| `email` | `string` | `0..160` chars | Yes (while `active == true`) |
| `leaseStartEpochDay` | `int` (`Long`) | `0..100,000` (UTC epoch day) | Yes (while `active == true`) |
| `leaseEndEpochDay` | `int` (`Long`) | Strictly `> leaseStartEpochDay` and `<= 100,000` | Yes (while `active == true`) |
| `active` | `boolean` | Must be `true` on create; transitions `true → false` once (terminal) | Terminal transition only |
| `notes` | `string` | `0..1000` chars | Yes (while `active == true`) |
| `createdAt` | `timestamp` | `<= request.time` | No |
| `updatedAt` | `timestamp` | `<= request.time` | Yes |

</details>

<details>
<summary><strong>4. Rent Payment (<code>/users/{userId}/payments/{paymentId}</code>)</strong></summary>

| Field | Type | Constraints | Mutable on Update |
|---|---|---|---|
| `userId` | `string` | Must equal `{userId}` | Immutable (`allow update: if false`) |
| `propertyId` | `string` | Valid ID; parent property must `exists()` on create | Immutable |
| `unitId` | `string` | Valid ID; parent unit must `exists()` on create | Immutable |
| `leaseId` | `string` | Valid ID; parent lease must `exists()` on create | Immutable |
| `billingYear` | `int` | `2000..2100` | Immutable |
| `billingMonth` | `int` | `1..12` | Immutable |
| `amountPaidCents` | `int` (`Long`) | `1..1,000,000,000` | Immutable |
| `paidDateEpochDay` | `int` (`Long`) | `0..100,000` | Immutable |
| `paymentMethod` | `string` | Enum: `BANK_TRANSFER`, `CASH`, `CHECK`, `CARD`, `MOBILE_PAY` | Immutable |
| `receiptNumber` | `string` | `3..40` chars (e.g. `RL-202612-0001`) | Immutable |
| `note` | `string` | `0..500` chars | Immutable |
| `createdAt` | `timestamp` | `<= request.time` | Immutable |
| `updatedAt` | `timestamp` | `<= request.time` | Immutable |

</details>

*Monetary amounts are stored as integer minor units (cents) to avoid floating-point rounding drift, and dates are stored as Gregorian UTC epoch days via `LedgerDate` for full API 24–37 compatibility.*

---

## Zero-Trust Security Rules (`firestore.rules`)

RentLedger ships with hardened **Rules v2** in `/firestore.rules`, enforcing defense-in-depth at the database layer so security never depends on client-side checks alone:

| Security Pillar | Enforcement in `firestore.rules` |
|---|---|
| **1. Default-Deny Safety Net** | Top-level `match /{document=**} { allow read, write: if false; }` and locked `/users/{userId}` root document block any unmatched path. |
| **2. Multi-Tenant Ownership** | Every `get`, `list`, `create`, `update`, and `delete` enforces `isOwner(userId)` (`request.auth != null && request.auth.uid == userId`) and checks `data.userId == userId` on writes. |
| **3. Document ID Poisoning Guard** | All single-document operations (`get`, `create`, `update`, `delete`) validate document IDs with `isValidId(id)` (`1..128` chars matching `^[a-zA-Z0-9_\-]+$`). |
| **4. Anti-Update-Gap Schema Blueprints** | Standalone `isValidProperty`, `isValidUnit`, `isValidLease`, and `isValidPayment` helpers run on **both `create` and `update`**, enforcing exact `hasAll` + `hasOnly` keysets (blocking ghost fields and `@DocumentId` `id` injection), enum allowlists, integer bounds, and string `.size()` limits. |
| **5. Action-Scoped Updates & Immutability** | Every `allow update` branches into explicit allowed actions with `incoming().diff(existing()).affectedKeys().hasOnly([...])` and locks immutable fields (`userId`, `propertyId`, `unitId`, `createdAt`). |
| **6. Relational Integrity (`exists()`)** | Creating a `unit` verifies the parent `property` exists; creating a `lease` verifies `property` + `unit` exist; creating a `payment` verifies `property` + `unit` + `lease` exist (ordered after auth & static checks to prevent cost attacks). |
| **7. Temporal Integrity** | All `createdAt` / `updatedAt` fields require `ts is timestamp && ts <= request.time`, paired with `FieldValue.serverTimestamp()` on the client (avoiding brittle `== request.time` clock-skew failures while blocking future-dated tampering). |
| **8. Terminal State Locking & Immutable Receipts** | Once a lease is vacated (`active: true → false`), `existing().active == true` permanently blocks subsequent edits or re-activation. Rent payments enforce `allow update: if false` so receipts cannot be altered after issue (only deleted if recorded in error). |

### Rules Verification Coverage (`firestore.test.js`)
The local emulator test suite verifies 5 comprehensive suites against `firestore.rules`:
1. **Unauthenticated Denial**: Confirms all reads, lists, and writes are rejected without auth.
2. **Kotlin-Mirrored Full Lifecycle**: Replays exact `RentLedgerRepository` queries (including empty collections, `where("active", "==", true)`, `where("billingYear", "==", ...)`, `where("unitId", "==", ...)`, `where("propertyId", "==", ...)`), creates, partial updates, batched lease renewals, vacate transitions, and deletions.
3. **Cross-User Isolation**: Verifies User B cannot read, list, update, or delete User A's records or spoof User A's `userId`.
4. **Red Team Payload Defense**: Confirms rejection of ghost fields (`isAdmin: true`), `@DocumentId` `id` field injection, future timestamps (`Date.now() + 60000`), invalid enums, oversized strings, immutable `createdAt` mutations, and malformed document IDs.
5. **Relational & State Integrity**: Confirms orphaned units are rejected, invalid lease date ranges (`end <= start`) and pre-inactive leases fail, payment updates are always denied, and vacated leases cannot be re-activated or edited.

---

## Complete Setup Guide

Follow these steps to run RentLedger with your own Firebase project from a fresh clone:

### Prerequisites
- **Android Studio** (Meerkat / Narwhal or newer supporting AGP `9.1.1`)
- **JDK 11+** and **Android SDK 37** (`compileSdk = 37`, `minSdk = 24`)
- **Firebase CLI** (`npm install -g firebase-tools`) and **Node.js 18+** (for local rules testing & rules deployment)
- A Google / Firebase account

### Step 1: Clone & Verify Application ID
The app's Gradle configuration in `app/build.gradle.kts` uses:
- `namespace = "com.example"`
- `applicationId = "com.aistudio.rentledger.mrxkqv"` (change this to your own unique package name if publishing to Google Play, and register the matching package name in Firebase)

### Step 2: Extract Debug Keystore Fingerprints (Required for Google Sign-In)
Google Sign-In via Jetpack Credential Manager requires both your **SHA-1** and **SHA-256** signing fingerprints registered on your Firebase Android app:

```bash
keytool -list -v \
  -keystore debug.keystore \
  -alias androiddebugkey \
  -storepass android \
  -keypass android
```

Copy the colon-separated `SHA1` and `SHA256` values from the `Certificate fingerprints:` section. *(For release builds, also add your Play App Signing / release keystore fingerprints in Firebase Console.)*

### Step 3: Create Firebase Project & Configure Auth + Firestore
1. Open the [Firebase Console](https://console.firebase.google.com/) and create or select a project.
2. **Add an Android App**:
   - Enter your Android package name (`com.aistudio.rentledger.mrxkqv` or your custom `applicationId`).
   - Add both the **SHA-1** and **SHA-256** fingerprints from Step 2.
   - Download `google-services.json` and place it at `app/google-services.json`.
   - Confirm that `app/google-services.json` contains both your Android OAuth client (`client_type: 1` with your lowercase SHA-1 `certificate_hash`) and a Web OAuth client (`client_type: 3`) — the Google Services Gradle plugin automatically generates `R.string.default_web_client_id` from this entry at build time.
3. **Enable Google Sign-In**:
   - Go to **Build → Authentication → Sign-in method**.
   - Enable the **Google** provider, set a project support email, and save.
4. **Create Cloud Firestore Database**:
   - Go to **Build → Firestore Database** and create a database (note its database ID, e.g. `my-rentledger-db`).
   - Create or update `app/src/main/res/values/firebase_applet_config.xml` with your database ID:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="firestore_database_id" translatable="false">YOUR_FIRESTORE_DATABASE_ID</string>
</resources>
```

> **Note:** `RentLedgerRepository` always initializes Firestore with `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`. Never replace this with parameterless `FirebaseFirestore.getInstance()` unless you explicitly target `(default)` and update `firebase_applet_config.xml` accordingly.

### Step 4: Configure `firebase.json` & Deploy Security Rules
1. Ensure `firebase.json` at the workspace root targets your **single** Firestore database ID:

```json
{
  "firestore": [
    {
      "database": "YOUR_FIRESTORE_DATABASE_ID",
      "rules": "firestore.rules"
    }
  ],
  "emulators": {
    "firestore": {
      "host": "127.0.0.1",
      "port": 8085
    },
    "ui": {
      "enabled": false
    }
  }
}
```

> **Important:** The local Cloud Firestore Emulator only supports a **single** database entry in `firebase.json`. Declaring multiple databases causes the emulator to fall back to open rules.

2. Deploy `firestore.rules` to your Firebase project:

```bash
firebase login
firebase use <YOUR_FIREBASE_PROJECT_ID>
firebase deploy --only firestore:rules
```

### Step 5: Build & Run the Android App

```bash
# Compile and assemble debug APK
./gradlew assembleDebug
```

Open the project in Android Studio and run on a physical device or emulator with **Google Play Services** installed (required for Jetpack Credential Manager Google Sign-In).

---

## Testing & Verification

### 1. Local JVM Unit, Integration & Robolectric Compose UI Tests (40 Tests)
Runs the entire local test suite—covering domain math (`LedgerDate`, `CurrencyFormat`, rent roll, alerts, analytics, `.txt`/`.csv` exports, adaptive breakpoints), real Jetpack DataStore preference persistence, `RentLedgerViewModel` CRUD/error-recovery integration, notification digests/channels/WorkManager scheduling, all screens & modal sheets, and full End-to-End Critical User Journeys (CUJs):

```bash
./gradlew :app:testDebugUnitTest
```

### 2. Local Firestore Security Rules Unit Tests
Uses Node's built-in test runner (`node:test`) and `@firebase/rules-unit-testing` against the local Firestore emulator on port `8085`:

```bash
# Terminal 1: Start the Firestore emulator
firebase emulators:start --only firestore --project demo-no-project

# Terminal 2: Run the Kotlin-mirrored security rules test suite
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

Or run in a single ephemeral command:

```bash
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

### 3. Kotlin Compilation Check
```bash
./gradlew :app:compileDebugKotlin
```

---

## GitHub Actions CI/CD

Two automated workflows are configured under `.github/workflows/` (with automatic Gradle `9.3.1` fallback if `gradle-wrapper.jar` is absent):

| Workflow | File | Triggers | What It Does |
|---|---|---|---|
| **Android CI - Tests** | `.github/workflows/ci-tests.yml` | Push & PRs to `main`/`master`/`develop`, manual dispatch | Runs all 40 local JVM Unit, DataStore/ViewModel Integration, Notification, and Robolectric Compose UI tests (`:app:testDebugUnitTest`), publishes a Markdown summary table, and uploads HTML + JUnit XML test reports. |
| **Android CI - Build APK** | `.github/workflows/build-apk.yml` | Push to `main`/`master`, version tags (`v*.*.*`), manual dispatch (`debug` / `release` / `both`) | Builds the Debug APK (`:app:assembleDebug`) out of the box with SHA-256 checksum and uploads it as a downloadable artifact. When signing secrets are set, also builds signed Release APK + Play Store AAB and attaches artifacts to GitHub Releases on `v*` tags. |

### Optional GitHub Repository Secrets (for Signed Release APK/AAB)

Debug APK builds and Tests run with **zero extra secrets** when `app/google-services.json` is in the repository (`debug.keystore.base64` is decoded automatically). To enable signed Release APK & AAB builds, add these secrets under **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64`: Base64-encoded upload keystore (`.jks`) containing key alias `upload` (`base64 -w 0 my-upload-key.jks`).
- `STORE_PASSWORD`: Keystore password.
- `KEY_PASSWORD`: Key password for the `upload` alias.
- `GOOGLE_SERVICES_JSON_BASE64` *(optional)*: Only needed if `app/google-services.json` is excluded from Git tracking.

---

## Tech Stack

- **Language**: Kotlin `2.4.21`
- **Build System**: Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Google Services `4.5.0`
- **SDK Targets**: `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`
- **UI**: Jetpack Compose BOM `2026.12.00`, Material 3 `1.5.0` (Expressive), Navigation Compose `2.8.9`, Coil `2.7.0`
- **Cloud & Auth**: Firebase BoM `35.1.0` (`firebase-firestore`, `firebase-auth`), Jetpack Credentials `1.5.0` (`credentials`, `credentials-play-services-auth`), Google Identity `1.1.1` (`googleid`)
- **Local Preferences & Background Jobs**: Jetpack DataStore Preferences `1.1.7`, Jetpack WorkManager `2.12.0`
- **Async & Lifecycle**: Kotlin Coroutines `1.10.2`, Lifecycle ViewModel & Runtime Compose `2.8.7`
- **Testing**: JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`, Jetpack Compose UI Test, `@firebase/rules-unit-testing` (`node:test`)

---

## Project Structure

```text
├── .github/workflows/
│   ├── ci-tests.yml                         # Automated JVM & Robolectric test suite CI
│   └── build-apk.yml                        # Automated Debug/Release APK & GitHub Release CD
├── firebase-blueprint.json                  # Firestore schema intermediate representation
├── firebase.json                            # Single-database Firestore rules & emulator config (port 8085)
├── firestore.rules                          # Zero-Trust per-user Firestore security rules
├── firestore.test.js                        # Local Firestore emulator security rules test suite
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml              # INTERNET & POST_NOTIFICATIONS permissions, singleTop MainActivity
    │   ├── res/
    │   │   ├── font/                        # Fraunces, Plus Jakarta Sans & JetBrains Mono (.ttf)
    │   │   ├── drawable/                    # Editorial illustrations, adaptive icon & ic_notification_ledger.xml
    │   │   └── values/
    │   │       ├── strings.xml              # User-facing copy, notifications & accessibility descriptions
    │   │       └── firebase_applet_config.xml # Named Firestore database ID
    │   └── java/com/example/
    │       ├── MainActivity.kt              # Edge-to-edge, theme/currency sync, WorkManager & deep-link routing
    │       ├── auth/
    │       │   └── AuthManager.kt           # Credential Manager Google Sign-In & NonCancellable sign-out
    │       ├── data/
    │       │   ├── AppPreferencesRepository.kt # DataStore preferences (theme, currency, alerts, notifications)
    │       │   ├── Entities.kt              # Firestore @Keep/@IgnoreExtraProperties models
    │       │   ├── FirestoreErrorHandler.kt # Structured JSON error logger for Firestore operations
    │       │   ├── RentLedgerDataSource.kt  # Testable data-source contract for repository & fakes
    │       │   └── RentLedgerRepository.kt  # Real-time Firestore flows, one-shot fetch, batches & calculators
    │       ├── domain/
    │       │   ├── AnalyticsModels.kt       # Financial analytics trend & occupancy models
    │       │   ├── CurrencyFormat.kt        # Multi-currency & custom currency formatting/parsing
    │       │   ├── LedgerDate.kt            # API-24-safe Gregorian date & YearMonthKey math
    │       │   ├── LedgerReportFormatter.kt # Formatted .txt and .csv ledger & analytics exporters
    │       │   └── RentModels.kt            # Domain models, enums & ReceiptTextFormatter
    │       ├── notifications/
    │       │   ├── LedgerNotificationHelper.kt # Notification channels, permission checks, digests & deep links
    │       │   └── RentReminderWorker.kt    # Daily WorkManager CoroutineWorker & schedule helper
    │       └── ui/
    │           ├── RentLedgerApp.kt         # Adaptive NavHost shell, FAB menu & modal coordinator
    │           ├── RentLedgerViewModel.kt   # Per-UID MVVM StateFlow / SharedFlow state holder
    │           ├── adaptive/
    │           │   └── AdaptiveLayout.kt    # Window size classes, nav types & Bento/List-Detail rules
    │           ├── components/
    │           │   ├── AccountSheet.kt      # Landlord profile, sync status, Settings shortcut & sign-out
    │           │   ├── ExportReportSheet.kt # Formatted .txt/.csv report preview, copy, share & SAF save
    │           │   ├── LedgerComponents.kt  # Reusable cards, status pills, loaders & native intents
    │           │   ├── PropertyUnitSheets.kt# Property, Unit & Tenant/Lease modal sheets + date picker
    │           │   └── PaymentLeaseSheets.kt# Payment, Lease Renewal, Receipt dialog & confirmations
    │           ├── screens/
    │           │   ├── AuthScreen.kt        # Material 3 Expressive Google Sign-In screen
    │           │   ├── OverviewScreen.kt    # Adaptive dashboard hero banner, account button & wavy progress
    │           │   ├── PropertiesScreen.kt  # Searchable property portfolio & tablet list-detail view
    │           │   ├── PropertyDetailScreen.kt # Property overview, unit/lease cards & floating toolbar
    │           │   ├── RentRollScreen.kt    # Monthly rent ledger, connected filters & split actions
    │           │   ├── AnalyticsScreen.kt   # Financial collection & occupancy bar charts dashboard
    │           │   ├── AlertsScreen.kt      # Overdue rent, lease expiry alerts & reminder setup banner
    │           │   ├── SettingsScreen.kt    # Adaptive Bento settings (theme, currency, alerts, legal, version)
    │           │   └── NotificationSettingsCard.kt # M3E daily reminders toggle, permission flow & test button
    │           └── theme/
    │               ├── Color.kt             # Warm Stone & Deep Emerald light/dark color tokens
    │               ├── Theme.kt             # MaterialExpressiveTheme, dynamic color & expressive shapes
    │               └── Type.kt              # Fraunces, Plus Jakarta Sans & tabular JetBrains Mono
    └── test/java/com/example/
        ├── testutil/                        # FakeRentLedgerDataSource, TestFixtures & MainDispatcherRule
        ├── RentLedgerDomainTest.kt          # Unit tests for dates, currency, alerts, analytics & exports
        ├── AppPreferencesIntegrationTest.kt # Real Jetpack DataStore integration tests
        ├── RentLedgerViewModelIntegrationTest.kt # ViewModel CRUD, preference & sync-retry integration tests
        ├── RentLedgerNotificationsTest.kt   # Notification digest, scheduler, channels & Settings UI tests
        ├── SettingsScreenUiTest.kt          # Settings screen & custom currency Compose UI tests
        ├── ScreensAndSheetsUiTest.kt        # All core screens & modal sheets Compose UI tests
        └── RentLedgerEndToEndCujTest.kt     # Full-app end-to-end CUJ & adaptive layout Robolectric tests
```

---

## Privacy & Permissions

- **Zero-Trust Multi-Tenant Isolation**: Every landlord's properties, units, tenant contacts, and payment receipts are scoped under `/users/{uid}/...` with server-enforced Firestore rules rejecting unauthenticated and cross-account requests.
- **No Anonymous or Weak Auth Fallbacks**: Sign-in uses verified Google Identity tokens exclusively via Jetpack Credential Manager.
- **Least-Privilege Permissions**:
  - `android.permission.INTERNET` for Firebase Authentication and Cloud Firestore sync.
  - `android.permission.POST_NOTIFICATIONS` *(optional, opt-in at runtime on Android 13+)* exclusively when the landlord enables Daily Reminder Notifications in Settings. Daily scheduling uses battery-friendly Jetpack `WorkManager` with **no** `SCHEDULE_EXACT_ALARM`, background location, or broad storage permissions.
  - Exporting reports (`CreateDocument`), sharing receipts (`ACTION_SEND`), calling tenants (`ACTION_DIAL`), and messaging tenants (`ACTION_SENDTO`) delegate to standard zero-permission Android system intents.

---

## Troubleshooting

- **Google Sign-In cancels immediately (`GetCredentialCancellationException`)**:
  - Verify the active `debug.keystore` SHA-1 and SHA-256 fingerprints are registered in Firebase Console for `com.aistudio.rentledger.mrxkqv` (or your `applicationId`), re-download `app/google-services.json`, and rebuild.
  - Ensure the device/emulator image includes **Google Play Services** and is signed into at least one Google account.
- **Missing `R.string.default_web_client_id` compile error**:
  - Ensure `app/google-services.json` is present and contains a Web OAuth client (`"client_type": 3`) generated when Google Sign-In is enabled in Firebase Authentication.
- **`PERMISSION_DENIED` on Firestore reads or writes**:
  - Confirm `firestore.rules` has been deployed to the exact database ID configured in `app/src/main/res/values/firebase_applet_config.xml`.
  - Check Logcat filtered by tag `FirestoreError` for the structured JSON diagnostic payload (`operationType`, `path`, and `authInfo`).

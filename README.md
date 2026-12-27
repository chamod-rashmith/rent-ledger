# RentLedger

<p>
  <img src="https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-0F5132?style=for-the-badge&logo=android&logoColor=FCFBF7" alt="Android API 24+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.4.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.12.00-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose BOM 2026.12.00" />
  <img src="https://img.shields.io/badge/Material%203-Expressive%201.5.0-0F5132?style=for-the-badge&logo=materialdesign&logoColor=FCFBF7" alt="Material 3 Expressive 1.5.0" />
  <img src="https://img.shields.io/badge/Room%20SQLite-2.7.0-2F5D62?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room SQLite 2.7.0" />
  <img src="https://img.shields.io/badge/Architecture-MVVM%20%2B%20UDF-A86418?style=for-the-badge" alt="Architecture MVVM + UDF" />
  <img src="https://img.shields.io/badge/AGP-9.1.1-1B211E?style=for-the-badge&logo=gradle&logoColor=white" alt="AGP 9.1.1" />
  <img src="https://img.shields.io/badge/Storage-100%25%20Offline--First-0F5132?style=for-the-badge" alt="100% Offline-First" />
</p>

**RentLedger** is an offline-first Android rent management application crafted for independent landlords. It provides a private, paper-inspired digital ledger to manage rental properties, units, tenant leases, monthly rent collections, shareable payment receipts, and overdue or lease-expiry alerts—stored entirely on-device with zero sign-in or internet dependency.

---

## Features

### Portfolio, Units & Tenant Leases
- **Property Management**: Create, search, edit, and organize rental properties across types (*Apartment, House, Duplex, Studio, Commercial*) with addresses, notes, occupancy counts, and expected monthly rent totals.
- **Unit Tracking**: Manage individual units inside each property with monthly rent amounts, rent due day (`1–31`), security deposit, and live **Occupied / Vacant** status.
- **Tenant & Lease Profiles**: Assign or edit active tenants with contact details (phone, email), lease start/end dates, quick `6 / 12 / 24 month` term presets, and a safe **Vacate Unit** flow that archives the lease while preserving historical payment receipts.

### Monthly Rent Roll & Payment Receipts
- **Dynamic Monthly Rent Roll**: Switch smoothly across any billing month (`< Month Year >`) with real-time computed statuses (*Paid, Partial, Overdue, Due Soon, Upcoming*) and connected status filter toggles.
- **Full & Partial Payments**: Record full or partial rent payments with a pre-filled remaining balance, payment date picker, payment method (*Bank Transfer, Cash, Check, Card, Mobile Pay*), and optional reference memo—plus a **50% partial** shortcut via split button menus.
- **Numbered Payment Receipts**: Automatically issues sequential receipt numbers (`RL-YYYYMM-XXXX`), supports viewing multiple partial payments within the same month, and exports a clean formatted receipt via Android's native Share Sheet (`ACTION_SEND`).

### Overdue Rent & Lease Expiry Alerts
- **Live Alert Center**: Badged navigation tab surfacing:
  - **Overdue & Due-Soon Rent**: Unpaid or partially paid balances past their due day (including prior-month arrears) and payments due within the next 5 days.
  - **Expiring Leases**: Active leases ending within 60 days, with urgent highlighting for leases expiring within 30 days or already expired.
- **One-Tap Resolution**: Log rent directly from an alert, extend leases with **Renew Lease** (`+6 / +12 / +24 months` or custom date + optional rent adjustment), or launch the native phone dialer / SMS composer pre-filled with a polite reminder.

---

## Design System (Material 3 Expressive)

Built with **Compose BOM `2026.12.00`** (Material 3 `1.5.0`) using `MaterialExpressiveTheme` and `MotionScheme.expressive()`:

- **Visual Theme**: Warm Stone & Deep Emerald architectural ledger aesthetic with full Light and Dark theme support (`#F6F3EC` alabaster stone canvas, `#FCFBF7` ivory paper cards, `#0F5132` deep ledger emerald primary, `#A86418` burnished amber warnings, and `#B33A32` muted terracotta clay overdue states).
- **Bundled Typography**: Locally bundled Google Fonts (`res/font/`):
  - **Fraunces** for editorial display and section titles
  - **Plus Jakarta Sans** for clean UI labels and body copy
  - **JetBrains Mono** with tabular numerals (`tnum`) for aligned currency figures, balances, and receipt IDs
- **Expressive M3 Components**:
  - `LinearWavyProgressIndicator` for animated monthly collection progress
  - `ContainedLoadingIndicator` for morphing loading states
  - Connected `ToggleButton` groups (`ButtonGroupDefaults`) for status filters, property types, payment methods, and lease term presets
  - `SplitButtonLayout` for primary payment logging paired with quick secondary actions
  - `HorizontalFloatingToolbar` (scroll-responsive) on Property Detail
  - `FloatingActionButtonMenu` + `ToggleFloatingActionButton` on Overview
  - Shape-morphing `ButtonDefaults.shapes()` and `IconButtonDefaults.shapes()`
- **Adaptive & Edge-to-Edge**: Full `enableEdgeToEdge()` safe-area inset handling, `48.dp` minimum touch targets, custom adaptive launcher icon, and responsive switching between bottom `NavigationBar` (phones) and side `NavigationRail` (tablets/foldables).

---

## Architecture

RentLedger follows **MVVM (Model–View–ViewModel)** with **Unidirectional Data Flow (UDF)**, the **Repository Pattern**, and manual dependency injection via `AppContainer`.

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                        Jetpack Compose UI Layer                         │
│   Adaptive Navigation Shell (NavigationBar / NavigationRail + NavHost)  │
│  Overview  •  Properties & PropertyDetail  •  Rent Roll  •  Alerts      │
│  Modal Sheets (Property / Unit / Lease / Payment / Renewal / Receipt)   │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ collects StateFlow / emits actions
┌───────────────────────────────────▼─────────────────────────────────────┐
│                          Presentation Layer                             │
│  RentLedgerViewModel                                                    │
│  • Combines repository Flows + month/filter/search -> RentLedgerUiState │
│  • Emits one-off snackbar & receipt events via SharedFlow               │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Flow streams & suspend calls
┌───────────────────────────────────▼─────────────────────────────────────┐
│                          Data & Domain Layer                            │
│  RentLedgerRepository  ───▶  RentLedgerDatabase (Room SQLite + KSP)     │
│  • Transactional CRUD & sequential RL-YYYYMM-XXXX receipt generation    │
│  • Pure-Kotlin LedgerDate (API 24+) & integer-cent CurrencyFormat       │
│  • Live monthly rent roll & 60-day lease / overdue alert calculator     │
└─────────────────────────────────────────────────────────────────────────┘
```

### Room Database Schema

Stored locally in `rent_ledger.db` with foreign-key cascades and indices:

| Table | Purpose | Key Relationships |
|---|---|---|
| `properties` | Landlord properties (name, address, type, notes) | Parent of `units` |
| `units` | Rentable units (label, `monthlyRentCents`, `dueDayOfMonth`, deposit) | `propertyId` → `properties.id` (`CASCADE`) |
| `tenant_leases` | Tenant details & lease date range (`isActive` flag for history) | `unitId` → `units.id` (`CASCADE`) |
| `rent_payments` | Recorded payments & receipt numbers (`billingYear`, `billingMonth`) | `leaseId`, `unitId`, `propertyId` (`CASCADE`) |

*Monetary amounts are stored as integer minor units (cents) to avoid floating-point rounding errors, and dates are stored as Gregorian epoch days via `LedgerDate` for full API 24–37 compatibility.*

---

## Tech Stack

- **Language**: Kotlin `2.4.21`
- **Build System**: Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, KSP `2.3.14`
- **SDK Targets**: `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`
- **UI**: Jetpack Compose BOM `2026.12.00`, Material 3 `1.5.0` (Expressive), Navigation Compose `2.8.9`, Coil `2.7.0`
- **Persistence**: AndroidX Room `2.7.0` (`room-runtime`, `room-ktx`, KSP `room-compiler`)
- **Async & Lifecycle**: Kotlin Coroutines `1.10.2`, Lifecycle ViewModel & Runtime Compose `2.8.7`
- **Testing**: JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge activity & ViewModel entry point
├── data/
│   ├── AppContainer.kt              # Manual DI container
│   ├── Entities.kt                  # Room entities (Property, Unit, TenantLease, RentPayment)
│   ├── RentLedgerDao.kt             # Reactive Flow queries & suspend mutations
│   ├── RentLedgerDatabase.kt        # Room database singleton
│   └── RentLedgerRepository.kt      # Repository, transactions, receipt numbering & calculators
├── domain/
│   ├── CurrencyFormat.kt            # Locale-aware integer-cent formatting & parsing
│   ├── LedgerDate.kt                # API-24-safe Gregorian date & YearMonthKey math
│   └── RentModels.kt                # Domain models, enums & ReceiptTextFormatter
└── ui/
    ├── RentLedgerApp.kt             # Adaptive NavHost shell, FAB menu & modal coordinator
    ├── RentLedgerViewModel.kt       # MVVM StateFlow / SharedFlow state holder
    ├── components/
    │   ├── LedgerComponents.kt      # Reusable cards, status pills, loaders & native intents
    │   ├── PropertyUnitSheets.kt    # Property, Unit & Tenant/Lease modal sheets + date picker
    │   └── PaymentLeaseSheets.kt    # Payment, Lease Renewal, Receipt dialog & confirmations
    ├── screens/
    │   ├── OverviewScreen.kt        # Dashboard hero banner, wavy collection bar & summaries
    │   ├── PropertiesScreen.kt      # Searchable property portfolio list
    │   ├── PropertyDetailScreen.kt  # Property overview, unit/lease cards & floating toolbar
    │   ├── RentRollScreen.kt        # Monthly rent ledger, connected filters & split actions
    │   └── AlertsScreen.kt          # Overdue rent & 60-day lease expiry alert center
    └── theme/
        ├── Color.kt                 # Warm Stone & Deep Emerald light/dark color tokens
        ├── Theme.kt                 # MaterialExpressiveTheme & expressive shapes
        └── Type.kt                  # Fraunces, Plus Jakarta Sans & tabular JetBrains Mono
```

---

## Privacy & Permissions

- **100% Offline & Private**: All landlord, tenant, lease, and payment records live strictly in the on-device Room SQLite database. No analytics, cloud sync, or user accounts are required.
- **Zero Runtime Permissions**: Receipt sharing (`ACTION_SEND`), calling tenants (`ACTION_DIAL`), and messaging tenants (`ACTION_SENDTO`) delegate cleanly to Android system intents without requesting intrusive permissions.

---

## Getting Started

### Prerequisites
- Android Studio with JDK 11+ and Android SDK 37 installed

### Build & Run
```bash
# Assemble debug APK
./gradlew assembleDebug

# Run JVM unit tests (date math, currency parsing, rent roll & alert classification)
./gradlew :app:testDebugUnitTest
```

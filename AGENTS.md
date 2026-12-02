# AGENTS.md — MoneyTracker Project Context & Coding Guidelines

This document defines architectural boundaries, money-integrity rules, and coding conventions for agents operating on MoneyTracker.

## 1. Project Overview & Architecture
- **Kotlin, Jetpack Compose, Material 3, Clean Architecture, Offline-First Room SSOT**.
- **UI Layer (`feature/*/ui/` & `ui/`)**:
  - Hosts screen composables, previews, and `@HiltViewModel` state holders.
  - Strict Unidirectional Data Flow (UDF): immutable `@Immutable` `UiState` flows down via `StateFlow`, `UiEvent` sealed interfaces bubble up.
  - Dual-Composable pattern: `[Name]Route` (Hilt injection + navigation/snackbar effects) and `@VisibleForTesting [Name]Screen` (raw `UiState`, `(UiEvent) -> Unit`, `Modifier`).
  - No Android framework classes (`Activity`, `Fragment`, `Context`, `Uri`) inside ViewModels or Domain classes.
- **Domain Layer (`domain/`)**:
  - Pure Kotlin calculators and single-responsibility Use Cases (`operator fun invoke()`).
- **Data Layer (`data/` & `core/datastore/`)**:
  - Repositories act as the Single Source of Truth backed by Room (`MoneyDatabase`) and DataStore (`MoneySettingsDataStore`).

## 2. Finance & Data Integrity Rules
- Store **all monetary values as integer minor units (`Long`, e.g., centavos)** to prevent floating-point drift.
- Never double-count internal `TRANSFER` or `ADJUSTMENT` entries in Income or Expense cashflow totals.
- Credit card purchases count as `EXPENSE` immediately; paying the credit card bill is a `TRANSFER` (`Bank -> Credit Card`).
- `REFUND` entries credit the receiving wallet and offset category/cycle expense rather than inflating Income.
- Split transactions must keep `sum(splits.amountMinor) == parent.amountMinor`.

## 3. UI & Layout Rules
- **Edge-to-edge** (`WindowInsets`, `statusBarsPadding()`, `navigationBarsPadding()`, `imePadding()`).
- **48dp minimum touch targets** on all interactive controls.
- **Flat containment**: zero `Card` inside `Card`; use tonal `Surface`, hairline dividers, or whitespace.
- **Tabular numerals (`tnum`)** on all currency amounts and numeric displays.
- **Zero dead ends**: every empty/error state provides an actionable `EmptyStatePanel` CTA.

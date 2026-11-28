<<<<<<< HEAD
# Expense Tracker – Android (Kotlin)

An offline-first personal finance application built with Kotlin, Jetpack Compose, Room and MVVM.

## Features
- Add, edit and delete income and expense transactions
- Categorize transactions
- Current-month income, expense and balance summary
- Weekly and monthly spending charts
- Search transactions and filter by income/expense
- Set a monthly budget and see an in-app budget warning
- Dark mode preference persisted locally
- Export transactions to CSV
- Create and restore a local JSON backup

## Tech stack
- Kotlin
- Jetpack Compose + Material 3
- Room Database
- MVVM + Repository pattern
- Kotlin Coroutines and Flow
- Android Storage Access Framework for export/import

## Run
1. Open this project in Android Studio.
2. Use JDK 17.
3. Allow Gradle sync to complete.
4. Run the `app` configuration on an Android device or emulator (Android 7.0 / API 24+).

## Data and privacy
All transaction data is stored locally in the app's Room database. No account, custom backend or network permission is required. CSV export and JSON backup use Android's document picker.

## Notes
- The budget warning is shown in the app when current-month expenses exceed the saved budget.
- Backup restore replaces the current local transaction list. Save a backup before restoring if you need to preserve existing data.
- Charts are lightweight in-app visualizations and can be upgraded with labels and accessibility descriptions.

## Suggested future improvements
- Add selectable transaction dates
- Add recurring transactions
- Add category-wise analytics and chart legends
- Add automated unit and UI tests
- Add optional encrypted backup
=======
# ExpenseTracker-Android
A modern Android expense tracker built with Kotlin and Jetpack Compose, featuring income and expense management, category-wise tracking, monthly summaries, budget alerts, interactive charts, and local data storage using Room.
>>>>>>> 4f087393e100d243a96fac495275f702e8d21ce1

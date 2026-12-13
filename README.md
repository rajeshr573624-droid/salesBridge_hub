# SalesBridge Hub

Native app for a distributor's own team (salespeople, managers, admins): today's route and shop visits with check-in/out location, new orders with stock, price levels, discount limits, GST and credit-limit rules, order status changes, collections and receipts, and a sales dashboard.

- `android/` — Kotlin + Jetpack Compose (min SDK 26)
- `iOS/` — Swift + SwiftUI (iOS 17)

No JavaScript or web views. Both apps sign in with Firebase Authentication (REST) and use the same SalesBridge REST API as the web app; the server enforces each role's access.

## Build

**Android:** `cd android && ./gradlew assembleDebug` (JDK 21). Point a build at local Firebase emulators with
`-PsalesbridgeApiBase=http://10.0.2.2:5055 -PsalesbridgeAuthEmulator=http://10.0.2.2:9099`.

**iOS:** open `iOS/SalesBridgeHub.xcodeproj` in Xcode and run. For local emulators set the build settings
`SALESBRIDGE_API_BASE=http://localhost:5055` and `SALESBRIDGE_AUTH_EMULATOR=http://localhost:9099`.

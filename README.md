# Cracker POS - Android app

- An android app developed to manage/bill crackers sale

### Run locally

1. Install JDK 21 and Android SDK Platform 34. The Gradle daemon uses JDK 21 even when Android Studio itself runs on a newer Java version.
2. Open this repository in Android Studio and let Gradle sync.
3. Select the `app` configuration and an emulator or device running Android 7.0 (API 24) or later, then click Run.

To build and run the local unit tests from a terminal, use `./gradlew :app:assembleDebug :app:testDebugUnitTest`.

### Adding activities

All app screens are portrait-only. When registering a new activity in `app/src/main/AndroidManifest.xml`, set `android:screenOrientation="portrait"` on its `<activity>` entry.

### Todo

**Dashboard**

- fetch/sort items sold by count
- sort items by bill amount

**Bill**

- reprint a bill [✅]
- view a bill [✅]
- delete a bill
- edit a bill amount (discount) [✅]
- Fix later: Starting checkout again while the first save is still running can save the same draft twice and print the wrong bill number. The window is narrow on a single device. Disable repeat checkout while saving and print the bill by its inserted ID.
- Fix later: Long receipts can cut off crackers and the total, and narrow paper can clip text. Wrap text to the printable width and paginate when the receipt exceeds the page height.
- Add a Paytm POS-inspired receipt animation: when the cashier chooses to print, show the bill feeding out of a printer slot on screen, revealing the receipt from top to bottom. Use the Crackers POS visual style.

**Security**

- totp style passport protection for inventory & dashboard [✅]
- tamp bl [✅]

** Inventory **

- Export CSV [✅]
- Import CSV [✅]

**Item**

- add item to inventory [✅]
- delete item from inventory [✅]

**Audit Log**

- add device name/unique id for each device [✅]
- audit log saving to a internal csv [✅]
- uninstall the app / prevent app uninstall / save the audit log to external memory when uninstalled

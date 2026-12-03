# Student Budget

Student Budget is a Kotlin and Jetpack Compose app for tracking student expenses in whole Kazakhstani tenge.

## Team

| Part | Owner |
| --- | --- |
| Android setup and expense list | Saken (`@SakenTechThrow`) |
| Expense data and ViewModel | Add name |
| Add Expense form | Add name |
| Expense Details and navigation | Aidyn Kerembek |
| Exchange rates and converter (Role C) | Shadiyar |

## Week 12 features

- The expense list shows the total, reusable expense cards, an empty state, and an Add expense action. The expense list starts empty after a fresh install.
- The Add expense form validates the title, positive whole-tenge amount, and category. Save returns to the list once the shared ViewModel accepts the entry. The form keeps entered values after a failed save and across rotation. Back returns without saving.
- Tapping a card opens details for that expense ID. Details shows the title, category, and formatted amount. Back returns to the previous list.
- Expenses are stored in Room and persist across app restarts.

## Run locally

1. Open this repository in Android Studio. Install Android SDK 37 and use a JDK compatible with the included Gradle 9.6 wrapper (for example, JDK 17).
2. Sync the project and run the `app` configuration on an Android 7.0 (API 24) or newer device or emulator.
3. To build at the command line, use `./gradlew :app:assembleDebug` (`gradlew.bat :app:assembleDebug` on Windows).

## How the screens connect

`MainActivity` owns one `BudgetViewModel`. `BudgetNavHost` observes its expense list and total, passes valid form input to `addExpense`, and looks up the selected expense by ID for the details screen. See [the data layer notes](PART2_INTEGRATION.md) for the Room and DataStore contracts.

## Verify navigation

1. On a fresh install, confirm that the list is empty and the total is 0 ₸.
2. Open **Add expense**. Enter **Lunch**, **0**, and **Food**, then tap **Save**. The amount error should appear and the form should remain open.
3. Change the amount to **1500** and tap **Save**. Confirm that the list shows **Lunch** and a total of **1 500 ₸**.
4. Open **Lunch** and verify **Food** and **1 500 ₸**. Force-stop and reopen the app, then confirm that the same item and total are still present.

Run the unit tests, build, and lint with `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`.

### Statistics and Profile

Statistics reads purchase dates from the same Room expense stream as Expenses.
Switch between This month and Last month to see the total, largest expense, and
category shares. The Expenses budget card uses the current-month total from the
same calculation.

Profile saves the display name, theme, and monthly limit to Preferences
DataStore. Clear the limit and select Save limit to disable it. The budget
card reports a warning at 80%, a reached state at 100%, and the overage above
100%. The limit persists as the calendar month changes.

### Week 14 — Exchange Rates and Converter (Role C)

The **Exchange rates** tab loads USD and EUR quotes in KZT independently from
Frankfurter v2. Each card shows the quote date and its update status. A partial
response refreshes the currency it contains and keeps the other currency's
saved quote available. The most recent valid quote for each currency is kept
in a dedicated Preferences DataStore.

The converter supports USD → KZT, EUR → KZT, KZT → USD and KZT → EUR. It accepts
a decimal point or comma and displays the result to two decimal places. Compose
sends refresh requests to the exchange ViewModel, which publishes the quotes and
status returned by the repository. The converter only displays the calculated
amount.

#### Role C demo

1. Open **Exchange rates** with an internet connection. Check that both quotes have dates and show **Updated**.
2. Enter a positive amount and switch directions. Check that the field label and result currency change. Try a decimal amount and then enter zero to see the validation message.
3. Disable internet access, force-stop the app and reopen **Exchange rates**. Both quotes should keep their dates and show **Saved rate**. Try a conversion using a saved quote.
4. Restore internet access and tap **Refresh rates**. Check that both quotes show **Updated** again.
5. Run the exchange tests with the command below. The fixed-rate tests cover 10 USD → 5,000 KZT and 5,000 KZT → 10 USD at 500 KZT per USD. The repository tests cover a USD-only response, invalid quotes, and retry after a connection failure.

```sh
./gradlew :app:testDebugUnitTest --tests '*exchange*'
```


### Week 14 — Expense Journal (Role B)

The Expenses screen lets the user search by part of an expense title without case sensitivity. The query is trimmed and can be combined with a purchase month and category filter. Sorting is applied after filtering. The **Clear filters** action resets the query, month, category and sort order.

The list displays the count and subtotal for visible rows. The monthly budget card continues to use the total for the current calendar month, not the filtered subtotal. An empty database and a search with no matches have different messages. The list position and selected filters remain available when the user opens an expense and returns.

From expense details, **Repeat expense** opens a pre-filled form using the original title, category and amount, with today's date. A new Room row is created only after the user presses **Save**.

Deleting an expense first requires confirmation. After deletion, the list shows an **Undo** snackbar. Restoring puts the original expense back with its original ID and purchase details. The same deletion can only be undone once.

#### Role B manual verification

1. Add a Food expense named Lunch for 1 500 ₸ and a Transport expense named Bus for 120 ₸, using different purchase months.
2. Search for lun and combine it with the Food category and the correct month. Confirm that only Lunch remains and that the visible subtotal is 1 500 ₸.
3. Press **Clear filters** and confirm that all records and the default sort return.
4. Open Lunch, press **Repeat expense**, and check that the form contains the same title, category and amount with today's date. Back out without saving; the list must still contain one Lunch row.
5. Repeat Lunch and save. Confirm that Room now contains two separate rows.
6. Delete one Lunch row, press **Undo**, and confirm that the original row is restored once. Wait for the snackbar to disappear and confirm that a second undo is not available.
7. Restart the application and confirm that the saved rows remain in Room.

Run the project checks from Windows PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

# Local persistence contracts

`MainActivity` creates the activity-scoped `BudgetViewModel` with a Room-backed `ExpenseRepository` and a Preferences DataStore `SettingsRepository`.

## Expenses

- Collect `BudgetViewModel.expenses` for the saved rows. It starts empty while the first query completes. The Room repository emits an updated list after an insert, update, or delete.
- `Expense.purchaseDate` is a `LocalDate`. Pass the selected date when creating or updating a record. Room stores it as an epoch day so it is independent of time zone offsets.
- `ExpenseRepository.addExpense` inserts and returns the created expense. `findById` returns the record or null.
- `ExpenseRepository.updateExpense(expense)` and `deleteExpense(id)` return whether a stored row was changed. The ViewModel for the edit/delete UI can call these suspend functions in its coroutine scope.
- The initial database is empty. Old app versions kept expenses only in memory, so there is no prior on-device database to migrate.

## Preferences

- Collect `BudgetViewModel.settingsRepository.settings` for `BudgetSettings`.
- Save a name, theme, sort order, or limit with the matching suspend setter. `setMonthlyLimit(null)` clears the limit. Amounts are whole tenge.
- The default settings are an empty profile name, system theme, newest-first sorting, and no monthly limit.

## Analytics and category budgets (block D)

- `BudgetSettings.categoryLimits` contains positive whole-tenge limits keyed by `ExpenseCategory`. `setCategoryLimit(category, value)` changes one category; `null` removes just that limit. Keys are `category_limit_<enum name in lowercase>`. Existing settings remain readable without migration.
- Current and previous summaries derive from the purchase month in the shared Room Flow, using Long totals. Overall and category limits are independent and recur each calendar month.
- Statistics sends `(YearMonth, ExpenseCategory)` to `BudgetNavHost`. The host sets the existing journal month/category, clears stale search text, preserves sorting, and navigates to Expenses with saved destination state. Returning from details keeps this selection.
- A must write imports through the shared Room DAO; it must not maintain a separate analytics total. C must use separate cache keys and never rewrite expense amounts.

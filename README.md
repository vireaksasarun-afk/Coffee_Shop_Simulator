# Group 6 – Java Coffee Shop Simulator (Final: File I/O Extension)

## How to run
1. Open this folder in VS Code / IntelliJ (the folder containing `Main.java`, `CoffeeShopGUI.java` and `data/`).
2. **Console version:** run `Main.java` (terminal: `javac *.java` then `java Main`).
3. **GUI version (optional):** run `CoffeeShopGUI.java` (terminal: `javac *.java` then `java CoffeeShopGUI`).
   The GUI needs `Main.java` in the same folder because it reuses Main's load/save methods.
   Both versions read and write the same CSV files, so an order taken in one shows up in the other.
3. The program reads and writes files in the `data/` folder. If a file is missing, it is recreated automatically.

> Make sure the IDE's working directory is this project folder, otherwise a new empty `data/` folder is created somewhere else.

## What's new for the final
| Requirement | Where in the code |
|---|---|
| Arrays (Ch. 7) | `drinkNames[]`, `basePrices[]` (menu), `memberNames[]`, `memberVisits[]`, `memberSpent[]` (loyalty), `soldToday[]`, per-order item arrays; searched with `findDrink()` / `findMember()`; passed to methods like `saveOrderItems()` and `printSalesReport()` |
| Writing files – `PrintWriter` | `saveTransaction()`, `saveOrderItems()`, `saveReceiptFile()`, `saveMembers()`, `saveMenu()`, `saveDailySummary()` |
| Reading files – `Scanner` + `File` | `loadMenu()`, `loadMembers()`, `findNextOrderId()`, `viewTransactionHistory()`, `viewAllTimeSalesReport()` |
| try/catch for file errors | Every load/save method (`FileNotFoundException`, `IOException`, plus `NumberFormatException` for bad CSV lines) |

## Data files (`data/`)
| File | Content | Read / Written |
|---|---|---|
| `menu.csv` | Drink code, name, Small price | Loaded at start; rewritten when manager changes a price |
| `loyalty_members.csv` | Name, visits, total spent | Loaded at start; rewritten after each member order |
| `transactions.csv` | One row per order (all drinks in the `items` column) | Appended after each order, then printed to the screen; read for history + next order number |
| `order_items.csv` | One row per drink line | Appended after each order; read for all-time report |
| `daily_summary.csv` | One row each time the shop closes | Appended at closing |
| `receipts/receipt_XXXX.txt` | Full receipt text | Written after each order |

## Suggested live-demo script (≈5 min)
1. Run the program – point out "Loaded 5 drinks, 5 loyalty members. Next order number: 8".
2. **Option 1** – take an order for a new customer (e.g. "Nita"), 3+ drinks, join loyalty, add a tip, pay.
3. Open `data/transactions.csv`, `order_items.csv` and `receipts/receipt_0008.txt` to show the saved data.
4. **Option 5** – change the price of Espresso, then open `menu.csv` to show it changed.
5. **Option 0** – close the shop, show `daily_summary.csv`.
6. **Run again** – Nita is now recognised automatically ("Loyalty member found"), the new Espresso price shows on the menu, order numbers continue from 9.
7. **Option 2** – search history for "Nita"; **Option 3** – all-time report; **Option 4** – members list.
8. (Bonus) Rename `menu.csv` and run – the program doesn't crash; it recreates the default menu (shows try/catch).

## GUI version (CoffeeShopGUI.java, Java Swing)
| Tab | What it does | Files |
|---|---|---|
| Take Order | Customer name (auto-detects loyalty members), add/remove drinks, live totals, tip, payment, receipt pop-up | Writes transactions.csv, order_items.csv, receipt file, loyalty_members.csv |
| Transactions (CSV) | Search by customer; shows transactions.csv as a table **and** exactly as saved in the file | Reads transactions.csv |
| Sales Report | Cups sold and revenue per drink, best seller, today's totals | Reads order_items.csv |
| Loyalty Members | Members, visits and total spent | loyalty_members.csv (loaded at start) |
| Menu & Prices | Double-click a price to edit it, then save | Writes menu.csv |
| Close Shop button | Shows the daily summary | Writes daily_summary.csv |

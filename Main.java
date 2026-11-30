import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/*
 * Java Coffee Shop Simulator - Final Project (File I/O Extension)
 * Group 6
 *
 * NEW for the final:
 *   - Menu is LOADED from data/menu.csv into arrays at startup (and saved back when a price changes)
 *   - Loyalty members are LOADED from data/loyalty_members.csv into arrays and SAVED after every order
 *   - Every order is WRITTEN to data/transactions.csv and data/order_items.csv
 *   - Every receipt is SAVED as a text file in data/receipts/
 *   - Each closing day is WRITTEN to data/daily_summary.csv
 *   - Transaction history and an all-time sales report are shown by READING the CSV files back
 *   - All file work uses try/catch so a missing or broken file never crashes the program
 */
public class Main {

    static Scanner input = new Scanner(System.in);

    // ---------------- File locations ----------------
    static final String DATA_FOLDER = "data";
    static final String RECEIPT_FOLDER = DATA_FOLDER + "/receipts";
    static final String MENU_FILE = DATA_FOLDER + "/menu.csv";
    static final String MEMBERS_FILE = DATA_FOLDER + "/loyalty_members.csv";
    static final String TRANSACTIONS_FILE = DATA_FOLDER + "/transactions.csv";
    static final String ORDER_ITEMS_FILE = DATA_FOLDER + "/order_items.csv";
    static final String DAILY_SUMMARY_FILE = DATA_FOLDER + "/daily_summary.csv";

    static final String MENU_HEADER = "code,drink_name,small_price";
    static final String MEMBERS_HEADER = "customer_name,visits,total_spent";
    static final String TRANSACTIONS_HEADER =
            "order_id,date_time,customer_name,items,total_items,subtotal,discount,total,tip,amount_paid,change";
    static final String ORDER_ITEMS_HEADER = "order_id,drink_name,size,quantity,line_total";
    static final String DAILY_SUMMARY_HEADER =
            "closed_at,customers_served,total_sales,discounts_given,best_seller";

    // ---------------- Shop rules ----------------
    static final int MAX_DRINKS = 20;
    static final int MAX_MEMBERS = 100;
    static final int MAX_ITEMS_PER_ORDER = 20;
    static final int MAX_QUANTITY = 20;
    static final double MEDIUM_MULTIPLIER = 1.25;
    static final double LARGE_MULTIPLIER = 1.5;
    static final int LARGE_ORDER_MINIMUM = 3;
    static final double LARGE_ORDER_DISCOUNT = 0.10;
    static final double LOYALTY_DISCOUNT = 0.05;

    // ---------------- Menu (arrays, loaded from menu.csv) ----------------
    static String[] drinkNames = new String[MAX_DRINKS];
    static double[] basePrices = new double[MAX_DRINKS];
    static int drinkCount = 0;

    // ---------------- Loyalty members (arrays, loaded from loyalty_members.csv) ----------------
    static String[] memberNames = new String[MAX_MEMBERS];
    static int[] memberVisits = new int[MAX_MEMBERS];
    static double[] memberSpent = new double[MAX_MEMBERS];
    static int memberCount = 0;

    static int nextOrderId = 1;

    // =====================================================================
    //  MAIN
    // =====================================================================
    public static void main(String[] args) {

        System.out.println("=== Welcome to Java Coffee Shop ===");
        System.out.println("Loading saved data...");

        createDataFolders();
        loadMenu();
        loadMembers();
        nextOrderId = findNextOrderId();
        createFileIfMissing(TRANSACTIONS_FILE, TRANSACTIONS_HEADER);
        createFileIfMissing(ORDER_ITEMS_FILE, ORDER_ITEMS_HEADER);
        createFileIfMissing(DAILY_SUMMARY_FILE, DAILY_SUMMARY_HEADER);

        System.out.println("Loaded " + drinkCount + " drinks, " + memberCount
                + " loyalty members. Next order number: " + nextOrderId);

        // Today's totals
        int totalCustomers = 0;
        double totalSales = 0.0;
        double totalDiscountGiven = 0.0;
        int[] soldToday = new int[MAX_DRINKS];   // soldToday[i] = cups of drinkNames[i] sold today

        boolean shopOpen = true;
        while (shopOpen) {
            displayMainMenu();
            int action = readNumber("Choose an option (0-5): ", 0, 5);

            switch (action) {
                case 0:
                    shopOpen = false;
                    break;
                case 1:
                    double[] result = takeOrder(soldToday);
                    if (result != null) {
                        totalCustomers++;
                        totalSales += result[0];
                        totalDiscountGiven += result[1];
                    }
                    break;
                case 2:
                    viewTransactionHistory();
                    break;
                case 3:
                    viewAllTimeSalesReport();
                    break;
                case 4:
                    viewLoyaltyMembers();
                    break;
                case 5:
                    updateMenuPrice();
                    break;
            }
        }

        printDailySummary(totalCustomers, totalSales);
        if (totalCustomers > 0) {
            String bestSeller = printSalesReport(soldToday, totalDiscountGiven);
            saveDailySummary(totalCustomers, totalSales, totalDiscountGiven, bestSeller);
        }
        System.out.println("All data saved in the '" + DATA_FOLDER + "' folder. Goodbye!");
    }

    public static void displayMainMenu() {
        System.out.println();
        printLine('=', 36);
        System.out.println("            MAIN MENU");
        printLine('=', 36);
        System.out.println("1. Take an order");
        System.out.println("2. View transaction history");
        System.out.println("3. View all-time sales report");
        System.out.println("4. View loyalty members");
        System.out.println("5. Update a drink price (manager)");
        System.out.println("0. Close the shop");
    }

    // =====================================================================
    //  TAKING AN ORDER
    //  Returns {amount collected, discount given}, or null if cancelled.
    // =====================================================================
    public static double[] takeOrder(int[] soldToday) {
        String customerName = readText("Enter customer name: ");
        if (customerName.length() == 0) {
            customerName = "Guest";
        }
        // Use the saved spelling if this is a returning loyalty member (e.g. "dara" -> "Dara")
        int savedIndex = findMember(customerName);
        if (savedIndex != -1) {
            customerName = memberNames[savedIndex];
        }

        // Arrays that hold every line of this order
        int[] itemCodes = new int[MAX_ITEMS_PER_ORDER];
        int[] itemSizes = new int[MAX_ITEMS_PER_ORDER];
        int[] itemQuantities = new int[MAX_ITEMS_PER_ORDER];
        double[] itemTotals = new double[MAX_ITEMS_PER_ORDER];
        int itemCount = 0;

        double subtotal = 0.0;
        int totalQuantity = 0;

        boolean addMore = true;
        while (addMore) {
            displayMenu();
            int drinkCode = readNumber("Enter drink code (1-" + drinkCount + ", 0 to cancel order): ",
                    0, drinkCount);

            if (drinkCode == 0) {
                System.out.println("Order cancelled. Nothing was saved.");
                return null;
            }

            int size = readNumber("Enter size (1 = Small, 2 = Medium, 3 = Large): ", 1, 3);
            int quantity = readNumber("Enter quantity (1-" + MAX_QUANTITY + "): ", 1, MAX_QUANTITY);

            double lineTotal = roundToCents(calculatePrice(drinkCode, size) * quantity);

            itemCodes[itemCount] = drinkCode;
            itemSizes[itemCount] = size;
            itemQuantities[itemCount] = quantity;
            itemTotals[itemCount] = lineTotal;
            itemCount++;

            subtotal += lineTotal;
            totalQuantity += quantity;

            if (itemCount == MAX_ITEMS_PER_ORDER) {
                System.out.println("Maximum of " + MAX_ITEMS_PER_ORDER + " lines per order reached.");
                addMore = false;
            } else {
                int more = readNumber("Add another drink? (1 = yes, 0 = no): ", 0, 1);
                if (more == 0) {
                    addMore = false;
                }
            }
        }

        // Loyalty: search the members array instead of just asking
        boolean isMember = checkLoyalty(customerName);

        double discount = roundToCents(subtotal * getDiscountRate(totalQuantity, isMember));
        double finalTotal = roundToCents(subtotal - discount);
        double tip = readTip(finalTotal);
        double amountDue = roundToCents(finalTotal + tip);
        double paid = readPayment(amountDue);
        double change = roundToCents(paid - amountDue);

        int orderId = nextOrderId;
        nextOrderId++;

        String receipt = buildReceipt(orderId, customerName, itemCodes, itemSizes, itemQuantities,
                itemTotals, itemCount, totalQuantity, subtotal, discount, finalTotal, tip, paid, change);
        System.out.print(receipt);

        // ---- Save everything to files ----
        // All drinks of this order in one CSV column, e.g. Latte(Medium)x2;Espresso(Small)x1
        String itemSummary = "";
        for (int i = 0; i < itemCount; i++) {
            if (i > 0) {
                itemSummary += ";";
            }
            itemSummary += getDrinkName(itemCodes[i]) + "(" + getSizeName(itemSizes[i]) + ")x" + itemQuantities[i];
        }

        saveTransaction(orderId, customerName, itemSummary, totalQuantity, subtotal, discount,
                finalTotal, tip, paid, change);
        saveOrderItems(orderId, itemCodes, itemSizes, itemQuantities, itemTotals, itemCount);
        saveReceiptFile(orderId, receipt);

        // Read transactions.csv back and print it exactly as it is stored
        printCsvFile(TRANSACTIONS_FILE);

        int memberIndex = findMember(customerName);
        if (memberIndex != -1) {
            memberVisits[memberIndex]++;
            memberSpent[memberIndex] += amountDue;
            saveMembers();
        }

        // Update today's count for each drink
        for (int i = 0; i < itemCount; i++) {
            soldToday[itemCodes[i] - 1] += itemQuantities[i];
        }

        double[] result = {amountDue, discount};
        return result;
    }

    // Looks the customer up in the members array. Offers to join if not found.
    public static boolean checkLoyalty(String customerName) {
        int index = findMember(customerName);

        if (index != -1) {
            System.out.println("Loyalty member found: " + memberNames[index]
                    + " (" + memberVisits[index] + " previous visits). 5% discount applied!");
            return true;
        }

        if (customerName.equalsIgnoreCase("Guest")) {
            return false;
        }

        int join = readNumber(customerName + " is not a loyalty member. Join now for 5% off? (1 = yes, 0 = no): ",
                0, 1);
        if (join == 1) {
            if (addMember(customerName)) {
                System.out.println("Welcome to the loyalty program, " + customerName + "! Discount applied.");
                return true;
            }
        }
        return false;
    }

    // =====================================================================
    //  INPUT HELPERS
    // =====================================================================
    public static int readNumber(String message, int min, int max) {
        while (true) {
            System.out.print(message);

            if (input.hasNextInt()) {
                int number = input.nextInt();
                input.nextLine();

                if (number >= min && number <= max) {
                    return number;
                }
            } else {
                input.nextLine();
            }

            System.out.println("Invalid input. Please enter a number from " + min + " to " + max + ".");
        }
    }

    public static double readDouble(String message, double min, double max) {
        while (true) {
            System.out.print(message);

            if (input.hasNextDouble()) {
                double number = input.nextDouble();
                input.nextLine();

                if (number >= min && number <= max) {
                    return number;
                }
            } else {
                input.nextLine();
            }

            System.out.println("Invalid input. Please enter an amount from "
                    + money(min) + " to " + money(max) + ".");
        }
    }

    // Reads a line of text. Commas are removed so the text is safe to store in a CSV file.
    public static String readText(String message) {
        System.out.print(message);
        String text = input.nextLine().trim();
        return text.replace(",", " ");
    }

    public static double readTip(double total) {
        System.out.println("\nWould you like to add a tip?");
        System.out.println("  1. 10% (" + money(total * 0.10) + ")");
        System.out.println("  2. 15% (" + money(total * 0.15) + ")");
        System.out.println("  3. 20% (" + money(total * 0.20) + ")");
        System.out.println("  0. No tip");

        int choice = readNumber("Enter tip choice (0-3): ", 0, 3);

        if (choice == 1) {
            return roundToCents(total * 0.10);
        } else if (choice == 2) {
            return roundToCents(total * 0.15);
        } else if (choice == 3) {
            return roundToCents(total * 0.20);
        } else {
            return 0.0;
        }
    }

    public static double readPayment(double amountDue) {
        double paid = 0.0;

        // the small 0.001 allowance avoids rounding problems with doubles
        while (paid + 0.001 < amountDue) {
            System.out.println("Amount due: " + money(amountDue));
            System.out.print("Enter amount paid: ");

            if (input.hasNextDouble()) {
                paid = input.nextDouble();
                input.nextLine();

                if (paid + 0.001 < amountDue) {
                    System.out.println("Insufficient payment. You still owe "
                            + money(amountDue - paid) + ".");
                }
            } else {
                input.nextLine();
                System.out.println("Invalid input. Please enter a valid amount.");
            }
        }

        return paid;
    }

    // =====================================================================
    //  MENU & PRICES
    // =====================================================================
    public static void displayMenu() {
        System.out.println("\n---------------- MENU ----------------");
        System.out.println("   (prices shown are for Small size)");

        for (int i = 0; i < drinkCount; i++) {
            System.out.println((i + 1) + ". " + drinkNames[i] + " - " + money(basePrices[i]));
        }

        System.out.println("--------------------------------------");
        System.out.println("Sizes: Small (x1.0), Medium (x1.25), Large (x1.5)");
    }

    public static String getDrinkName(int drinkCode) {
        if (drinkCode >= 1 && drinkCode <= drinkCount) {
            return drinkNames[drinkCode - 1];
        }
        return "Invalid";
    }

    public static double getBasePrice(int drinkCode) {
        if (drinkCode >= 1 && drinkCode <= drinkCount) {
            return basePrices[drinkCode - 1];
        }
        return 0.0;
    }

    // Searches the menu array for a drink name. Returns its index, or -1.
    public static int findDrink(String name) {
        for (int i = 0; i < drinkCount; i++) {
            if (drinkNames[i].equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    public static double calculatePrice(int drinkCode, int size) {
        double basePrice = getBasePrice(drinkCode);

        if (size == 1) {
            return basePrice;
        } else if (size == 2) {
            return basePrice * MEDIUM_MULTIPLIER;
        } else if (size == 3) {
            return basePrice * LARGE_MULTIPLIER;
        } else {
            return 0.0;
        }
    }

    public static double getDiscountRate(int quantity, boolean hasLoyaltyCard) {
        double discountRate = 0.0;

        if (quantity >= LARGE_ORDER_MINIMUM) {
            discountRate += LARGE_ORDER_DISCOUNT;
        }
        if (hasLoyaltyCard) {
            discountRate += LOYALTY_DISCOUNT;
        }

        return discountRate;
    }

    public static String getSizeName(int size) {
        if (size == 1) {
            return "Small";
        } else if (size == 2) {
            return "Medium";
        } else if (size == 3) {
            return "Large";
        } else {
            return "Unknown";
        }
    }

    // Manager feature: change a price in the array, then rewrite menu.csv
    public static void updateMenuPrice() {
        displayMenu();
        int code = readNumber("Enter drink code to update (1-" + drinkCount + ", 0 to go back): ",
                0, drinkCount);
        if (code == 0) {
            return;
        }

        double oldPrice = basePrices[code - 1];
        double newPrice = readDouble("New Small price for " + drinkNames[code - 1] + ": ", 0.50, 20.00);
        basePrices[code - 1] = roundToCents(newPrice);

        if (saveMenu()) {
            System.out.println(drinkNames[code - 1] + " updated: " + money(oldPrice)
                    + " -> " + money(basePrices[code - 1]) + " (saved to " + MENU_FILE + ")");
        }
    }

    // =====================================================================
    //  LOYALTY MEMBER ARRAY HELPERS
    // =====================================================================
    public static int findMember(String name) {
        for (int i = 0; i < memberCount; i++) {
            if (memberNames[i].equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    public static boolean addMember(String name) {
        if (memberCount == MAX_MEMBERS) {
            System.out.println("Sorry, the loyalty program is full.");
            return false;
        }
        memberNames[memberCount] = name;
        memberVisits[memberCount] = 0;
        memberSpent[memberCount] = 0.0;
        memberCount++;
        saveMembers();
        return true;
    }

    public static void viewLoyaltyMembers() {
        System.out.println();
        printLine('=', 44);
        System.out.println("            LOYALTY MEMBERS");
        printLine('=', 44);

        if (memberCount == 0) {
            System.out.println("No loyalty members yet.");
        } else {
            System.out.println(padRight("Name", 18) + padRight("Visits", 10) + "Total spent");
            printLine('-', 44);
            int topIndex = 0;
            for (int i = 0; i < memberCount; i++) {
                System.out.println(padRight(memberNames[i], 18)
                        + padRight("" + memberVisits[i], 10) + money(memberSpent[i]));
                if (memberSpent[i] > memberSpent[topIndex]) {
                    topIndex = i;
                }
            }
            printLine('-', 44);
            System.out.println("Top customer: " + memberNames[topIndex]
                    + " (" + money(memberSpent[topIndex]) + ")");
        }
        printLine('=', 44);
    }

    // =====================================================================
    //  FILE I/O - READING (Scanner with a File)
    // =====================================================================
    public static void createDataFolders() {
        File receipts = new File(RECEIPT_FOLDER);
        if (!receipts.exists()) {
            receipts.mkdirs();   // also creates the data folder
        }
    }

    // Loads menu.csv into drinkNames[] and basePrices[]
    public static void loadMenu() {
        drinkCount = 0;
        try (Scanner fileReader = new Scanner(new File(MENU_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }

            while (fileReader.hasNextLine() && drinkCount < MAX_DRINKS) {
                String line = fileReader.nextLine().trim();
                if (line.length() == 0) {
                    continue;
                }
                String[] parts = line.split(",");
                try {
                    drinkNames[drinkCount] = parts[1].trim();
                    basePrices[drinkCount] = Double.parseDouble(parts[2].trim());
                    drinkCount++;
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.out.println("Warning: skipped a bad line in " + MENU_FILE + ": " + line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println(MENU_FILE + " not found. Creating it with the default menu.");
        }

        if (drinkCount == 0) {
            loadDefaultMenu();
            saveMenu();
        }
    }

    public static void loadDefaultMenu() {
        String[] defaultNames = {"Espresso", "Americano", "Latte", "Cappuccino", "Tea"};
        double[] defaultPrices = {1.50, 2.00, 3.00, 3.00, 1.50};

        for (int i = 0; i < defaultNames.length; i++) {
            drinkNames[i] = defaultNames[i];
            basePrices[i] = defaultPrices[i];
        }
        drinkCount = defaultNames.length;
    }

    // Loads loyalty_members.csv into the three member arrays
    public static void loadMembers() {
        memberCount = 0;
        try (Scanner fileReader = new Scanner(new File(MEMBERS_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }

            while (fileReader.hasNextLine() && memberCount < MAX_MEMBERS) {
                String line = fileReader.nextLine().trim();
                if (line.length() == 0) {
                    continue;
                }
                String[] parts = line.split(",");
                try {
                    memberNames[memberCount] = parts[0].trim();
                    memberVisits[memberCount] = Integer.parseInt(parts[1].trim());
                    memberSpent[memberCount] = Double.parseDouble(parts[2].trim());
                    memberCount++;
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.out.println("Warning: skipped a bad line in " + MEMBERS_FILE + ": " + line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println(MEMBERS_FILE + " not found. Starting with no members.");
            saveMembers();
        }
    }

    // Reads transactions.csv to find the highest order id so numbering continues after a restart
    public static int findNextOrderId() {
        int highestId = 0;
        try (Scanner fileReader = new Scanner(new File(TRANSACTIONS_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }
            while (fileReader.hasNextLine()) {
                String line = fileReader.nextLine().trim();
                if (line.length() == 0) {
                    continue;
                }
                try {
                    int id = Integer.parseInt(line.split(",")[0].trim());
                    if (id > highestId) {
                        highestId = id;
                    }
                } catch (NumberFormatException e) {
                    // ignore a bad line
                }
            }
        } catch (FileNotFoundException e) {
            // no transactions yet - start from order 1
        }
        return highestId + 1;
    }

    // Option 2: reads transactions.csv and shows past orders (optionally for one customer)
    public static void viewTransactionHistory() {
        String search = readText("Enter a customer name to search (or press Enter to show all): ");

        System.out.println();
        printLine('=', 62);
        System.out.println("                    TRANSACTION HISTORY");
        printLine('=', 62);
        System.out.println(padRight("Order", 7) + padRight("Date & time", 18) + padRight("Customer", 14)
                + padRight("Items", 7) + padRight("Discount", 10) + "Paid total");
        printLine('-', 62);

        int found = 0;
        double grandTotal = 0.0;

        try (Scanner fileReader = new Scanner(new File(TRANSACTIONS_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }
            while (fileReader.hasNextLine()) {
                String line = fileReader.nextLine().trim();
                if (line.length() == 0) {
                    continue;
                }
                String[] p = line.split(",");
                try {
                    String customer = p[2];
                    if (search.length() == 0 || customer.equalsIgnoreCase(search)) {
                        double total = Double.parseDouble(p[7]);
                        double tip = Double.parseDouble(p[8]);
                        System.out.println(padRight("#" + p[0], 7) + padRight(p[1], 18)
                                + padRight(customer, 14) + padRight(p[4], 7)
                                + padRight(money(Double.parseDouble(p[6])), 10) + money(total + tip));
                        System.out.println("       " + p[3].replace(";", ", "));
                        found++;
                        grandTotal += total + tip;
                    }
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.out.println("(skipped a bad line)");
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("No transaction file found yet.");
        }

        printLine('-', 62);
        if (found == 0) {
            System.out.println("No matching orders.");
        } else {
            System.out.println(found + " order(s), total collected: " + money(grandTotal));
        }
        printLine('=', 62);
    }

    // Reads a CSV file line by line and prints it exactly as it is saved
    public static void printCsvFile(String fileName) {
        System.out.println();
        System.out.println("===== " + fileName + " =====");

        try (Scanner fileReader = new Scanner(new File(fileName))) {
            while (fileReader.hasNextLine()) {
                String line = fileReader.nextLine();
                if (line.trim().length() > 0) {
                    System.out.println(line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("Could not open " + fileName + " to display it.");
        }

        printLine('=', 36);
    }

    // Option 3: reads order_items.csv and totals every drink ever sold
    public static void viewAllTimeSalesReport() {
        int[] cupsSold = new int[MAX_DRINKS];
        double[] revenue = new double[MAX_DRINKS];
        int otherCups = 0;

        try (Scanner fileReader = new Scanner(new File(ORDER_ITEMS_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }
            while (fileReader.hasNextLine()) {
                String line = fileReader.nextLine().trim();
                if (line.length() == 0) {
                    continue;
                }
                String[] p = line.split(",");
                try {
                    int qty = Integer.parseInt(p[3]);
                    double lineTotal = Double.parseDouble(p[4]);
                    int index = findDrink(p[1]);
                    if (index != -1) {
                        cupsSold[index] += qty;
                        revenue[index] += lineTotal;
                    } else {
                        otherCups += qty;   // a drink no longer on the menu
                    }
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.out.println("(skipped a bad line)");
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("No sales file found yet.");
            return;
        }

        System.out.println();
        printLine('=', 44);
        System.out.println("         ALL-TIME SALES REPORT");
        System.out.println("      (read from " + ORDER_ITEMS_FILE + ")");
        printLine('=', 44);
        System.out.println(padRight("Drink", 16) + padRight("Cups sold", 12) + "Revenue");
        printLine('-', 44);

        int bestIndex = 0;
        int totalCups = 0;
        double totalRevenue = 0.0;
        for (int i = 0; i < drinkCount; i++) {
            System.out.println(padRight(drinkNames[i], 16) + padRight("" + cupsSold[i], 12)
                    + money(revenue[i]));
            totalCups += cupsSold[i];
            totalRevenue += revenue[i];
            if (cupsSold[i] > cupsSold[bestIndex]) {
                bestIndex = i;
            }
        }
        if (otherCups > 0) {
            System.out.println(padRight("(old items)", 16) + otherCups);
        }

        printLine('-', 44);
        System.out.println("Total cups   : " + (totalCups + otherCups));
        System.out.println("Revenue      : " + money(totalRevenue) + " (before discounts)");
        if (totalCups > 0) {
            System.out.println("Best seller  : " + drinkNames[bestIndex]
                    + " (" + cupsSold[bestIndex] + " cups)");
        }
        printLine('=', 44);
    }

    // =====================================================================
    //  FILE I/O - WRITING (PrintWriter)
    // =====================================================================

    // Writes the header line only if the file does not exist yet
    public static void createFileIfMissing(String fileName, String header) {
        File file = new File(fileName);
        if (file.exists()) {
            return;
        }
        try (PrintWriter writer = new PrintWriter(file)) {
            writer.println(header);
        } catch (FileNotFoundException e) {
            System.out.println("Error: could not create " + fileName);
        }
    }

    // Overwrites menu.csv with the current menu arrays
    public static boolean saveMenu() {
        try (PrintWriter writer = new PrintWriter(new File(MENU_FILE))) {
            writer.println(MENU_HEADER);
            for (int i = 0; i < drinkCount; i++) {
                writer.println((i + 1) + "," + drinkNames[i] + "," + csvAmount(basePrices[i]));
            }
            return true;
        } catch (FileNotFoundException e) {
            System.out.println("Error: could not save " + MENU_FILE);
            return false;
        }
    }

    // Overwrites loyalty_members.csv with the current member arrays
    public static void saveMembers() {
        try (PrintWriter writer = new PrintWriter(new File(MEMBERS_FILE))) {
            writer.println(MEMBERS_HEADER);
            for (int i = 0; i < memberCount; i++) {
                writer.println(memberNames[i] + "," + memberVisits[i] + "," + csvAmount(memberSpent[i]));
            }
        } catch (FileNotFoundException e) {
            System.out.println("Error: could not save " + MEMBERS_FILE);
        }
    }

    // Adds one line to transactions.csv (FileWriter with true = append mode)
    public static void saveTransaction(int orderId, String customerName, String itemSummary,
                                       int totalQuantity,
                                       double subtotal, double discount, double finalTotal,
                                       double tip, double paid, double change) {
        createFileIfMissing(TRANSACTIONS_FILE, TRANSACTIONS_HEADER);
        try (PrintWriter writer = new PrintWriter(new FileWriter(TRANSACTIONS_FILE, true))) {
            writer.println(orderId + "," + currentDateTime() + "," + customerName + ","
                    + itemSummary + "," + totalQuantity + "," + csvAmount(subtotal) + "," + csvAmount(discount) + ","
                    + csvAmount(finalTotal) + "," + csvAmount(tip) + ","
                    + csvAmount(paid) + "," + csvAmount(change));
        } catch (IOException e) {
            System.out.println("Error: could not save the transaction - " + e.getMessage());
        }
    }

    // Adds one line per drink to order_items.csv
    public static void saveOrderItems(int orderId, int[] codes, int[] sizes, int[] quantities,
                                      double[] totals, int itemCount) {
        createFileIfMissing(ORDER_ITEMS_FILE, ORDER_ITEMS_HEADER);
        try (PrintWriter writer = new PrintWriter(new FileWriter(ORDER_ITEMS_FILE, true))) {
            for (int i = 0; i < itemCount; i++) {
                writer.println(orderId + "," + getDrinkName(codes[i]) + "," + getSizeName(sizes[i])
                        + "," + quantities[i] + "," + csvAmount(totals[i]));
            }
        } catch (IOException e) {
            System.out.println("Error: could not save the order items - " + e.getMessage());
        }
    }

    // Saves the receipt text to data/receipts/receipt_0001.txt
    public static void saveReceiptFile(int orderId, String receipt) {
        String fileName = RECEIPT_FOLDER + "/receipt_" + fourDigits(orderId) + ".txt";
        try (PrintWriter writer = new PrintWriter(new File(fileName))) {
            writer.print(receipt);
            System.out.println("Receipt saved to " + fileName);
        } catch (FileNotFoundException e) {
            System.out.println("Error: could not save the receipt file.");
        }
    }

    // Adds one line for today to daily_summary.csv
    public static void saveDailySummary(int customers, double sales, double discounts, String bestSeller) {
        createFileIfMissing(DAILY_SUMMARY_FILE, DAILY_SUMMARY_HEADER);
        try (PrintWriter writer = new PrintWriter(new FileWriter(DAILY_SUMMARY_FILE, true))) {
            writer.println(currentDateTime() + "," + customers + "," + csvAmount(sales) + ","
                    + csvAmount(discounts) + "," + bestSeller);
            System.out.println("Daily summary saved to " + DAILY_SUMMARY_FILE);
        } catch (IOException e) {
            System.out.println("Error: could not save the daily summary - " + e.getMessage());
        }
    }

    // =====================================================================
    //  RECEIPT & REPORTS
    // =====================================================================
    public static String buildReceipt(int orderId, String customerName, int[] codes, int[] sizes,
                                      int[] quantities, double[] totals, int itemCount,
                                      int totalQuantity, double subtotal, double discount,
                                      double finalTotal, double tip, double paid, double change) {
        String r = "\n";
        r += repeat('=', 36) + "\n";
        r += "          JAVA COFFEE SHOP\n";
        r += repeat('=', 36) + "\n";
        r += "Order #" + fourDigits(orderId) + "   " + currentDateTime() + "\n";
        r += "Receipt for " + customerName + "\n";
        r += repeat('-', 36) + "\n";

        for (int i = 0; i < itemCount; i++) {
            r += "  " + getDrinkName(codes[i]) + " (" + getSizeName(sizes[i]) + ") x"
                    + quantities[i] + " - " + money(totals[i]) + "\n";
        }

        r += repeat('-', 36) + "\n";
        r += "Total items: " + totalQuantity + "\n";
        r += "Subtotal   : " + money(subtotal) + "\n";
        if (discount > 0) {
            r += "Discount   : -" + money(discount) + "\n";
        } else {
            r += "Discount   : none\n";
        }
        r += "TOTAL      : " + money(finalTotal) + "\n";
        if (tip > 0) {
            r += "Tip        : " + money(tip) + "\n";
        }
        r += "Amount due : " + money(finalTotal + tip) + "\n";
        r += "Paid       : " + money(paid) + "\n";
        r += "Change     : " + money(change) + "\n";
        r += repeat('=', 36) + "\n";
        r += "      Thank you! Come again!\n";
        r += repeat('=', 36) + "\n";
        return r;
    }

    public static void printDailySummary(int totalCustomers, double totalSales) {
        System.out.println();
        printLine('=', 36);
        System.out.println("Shop closed.");
        System.out.println("          DAILY SUMMARY");
        printLine('-', 36);

        if (totalCustomers == 0) {
            System.out.println("No customers today.");
        } else {
            System.out.println("Customers served : " + totalCustomers);
            System.out.println("Total sales      : " + money(totalSales));
            System.out.println("Average per order: " + money(totalSales / totalCustomers));
        }

        printLine('=', 36);
    }

    // Prints today's sales from the soldToday array and returns the best seller's name
    public static String printSalesReport(int[] soldToday, double totalDiscountGiven) {
        System.out.println();
        printLine('=', 36);
        System.out.println("        TODAY'S SALES REPORT");
        printLine('-', 36);

        int bestIndex = 0;
        for (int i = 0; i < drinkCount; i++) {
            System.out.println(padRight(drinkNames[i], 13) + ": " + soldToday[i] + " sold");
            if (soldToday[i] > soldToday[bestIndex]) {
                bestIndex = i;
            }
        }

        printLine('-', 36);
        System.out.println("Best seller      : " + drinkNames[bestIndex]
                + " (" + soldToday[bestIndex] + " sold)");
        System.out.println("Discounts given  : " + money(totalDiscountGiven));
        printLine('=', 36);
        return drinkNames[bestIndex];
    }

    // =====================================================================
    //  SMALL FORMATTING HELPERS
    // =====================================================================
    public static String money(double amount) {
        long cents = (long) (amount * 100 + 0.5);
        long dollars = cents / 100;
        long remainingCents = cents % 100;

        String centPart = "" + remainingCents;
        if (remainingCents < 10) {
            centPart = "0" + centPart;
        }
        return "$" + dollars + "." + centPart;
    }

    // Same as money() but without the $ sign, for CSV files (e.g. 4.50)
    public static String csvAmount(double amount) {
        return money(amount).substring(1);
    }

    public static double roundToCents(double amount) {
        return Math.round(amount * 100) / 100.0;
    }

    public static String currentDateTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    public static String fourDigits(int number) {
        String text = "" + number;
        while (text.length() < 4) {
            text = "0" + text;
        }
        return text;
    }

    public static String padRight(String text, int width) {
        String result = text;
        while (result.length() < width) {
            result += " ";
        }
        return result;
    }

    public static String repeat(char symbol, int length) {
        String result = "";
        for (int i = 0; i < length; i++) {
            result += symbol;
        }
        return result;
    }

    public static void printLine(char symbol, int length) {
        System.out.println(repeat(symbol, length));
    }
}

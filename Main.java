import java.util.Scanner;


public class Main {

    static Scanner input = new Scanner(System.in);

    static final int TOTAL_DRINKS = 5;
    static final int MAX_QUANTITY = 20;
    static final double MEDIUM_MULTIPLIER = 1.25;
    static final double LARGE_MULTIPLIER = 1.5;
    static final int LARGE_ORDER_MINIMUM = 3;
    static final double LARGE_ORDER_DISCOUNT = 0.10;
    static final double LOYALTY_DISCOUNT = 0.05;

    public static String money(double amount) {
        long cents = (long)(amount * 100 + 0.5);
        long dollars = cents / 100;
        long remainingCents = cents % 100;

        String centPart = "" + remainingCents;
        if (remainingCents < 10) {
            centPart = "0" + centPart;
        }
        return "$" + dollars + "." + centPart;
    }

    public static void main(String[] args) {

        int totalCustomers = 0;
        double totalSales = 0.0;
        boolean shopOpen = true;
        double totalDiscountGiven = 0.0;


        int espressoSold = 0;
        int americanoSold = 0;
        int latteSold = 0;
        int cappuccinoSold = 0;
        int teaSold = 0;

        System.out.println("=== Welcome to Java Coffee Shop ===");

        while (shopOpen) {
            int action = readNumber("Enter 1 to take an order, 0 to close the shop: ", 0, 1);

            if (action == 0) {
                shopOpen = false;
            } else {
                System.out.print("Enter customer name: ");
                String customerName = input.nextLine();

                double subtotal = 0.0;
                int totalQuantity = 0;
                String receiptBody = "";

                int orderEspresso = 0;
                int orderAmericano = 0;
                int orderLatte = 0;
                int orderCappuccino = 0;
                int orderTea = 0;

                boolean cancelled = false;

                boolean addMore = true;
                while (addMore) {
                    displayMenu();

                    int drinkCode = readNumber(
                            "Enter drink code (1-" + TOTAL_DRINKS + ", 0 to cancel order): ",
                            0, TOTAL_DRINKS);

                    if (drinkCode == 0) {
                        cancelled = true;
                        addMore = false;
                    } else {
                        int size = readNumber("Enter size (1 = Small, 2 = Medium, 3 = Large): ", 1, 3);
                        int quantity = readNumber("Enter quantity (1-" + MAX_QUANTITY + "): ", 1, MAX_QUANTITY);

                        double pricePerDrink = calculatePrice(drinkCode, size);
                        double lineTotal = pricePerDrink * quantity;

                        subtotal += lineTotal;
                        totalQuantity += quantity;

                        receiptBody = receiptBody
                                + "  " + getDrinkName(drinkCode)
                                + " (" + getSizeName(size) + ") x" + quantity
                                + " - " + money(lineTotal) + "\n";

                        switch (drinkCode) {
                            case 1: orderEspresso += quantity; break;
                            case 2: orderAmericano += quantity; break;
                            case 3: orderLatte += quantity; break;
                            case 4: orderCappuccino += quantity; break;
                            case 5: orderTea += quantity; break;
                        }

                        int more = readNumber("Add another drink? (1 = yes, 0 = no): ", 0, 1);
                        if (more == 0) {
                            addMore = false;
                        }
                    }
                }

                if (cancelled) {
                    System.out.println("Order cancelled. Ready for the next customer.");
                    continue;
                }

                boolean hasLoyaltyCard = readLoyaltyCard();
                double finalTotal = applyDiscount(subtotal, totalQuantity, hasLoyaltyCard);
                double tip = readTip(finalTotal);

                double amountDue = finalTotal + tip;
                double paid = readPayment(amountDue);
                double change = paid - amountDue;

                printReceipt(customerName, receiptBody, totalQuantity,
                        subtotal, finalTotal, tip, paid, change);

                totalCustomers++;
                totalSales += finalTotal + tip;
                totalDiscountGiven += subtotal - finalTotal;

                espressoSold += orderEspresso;
                americanoSold += orderAmericano;
                latteSold += orderLatte;
                cappuccinoSold += orderCappuccino;
                teaSold += orderTea;
            }
        }

        printDailySummary(totalCustomers, totalSales);
        if (totalCustomers > 0) {
            printSalesReport(espressoSold, americanoSold, latteSold,
                    cappuccinoSold, teaSold, totalDiscountGiven);
        }
    }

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
                input.next();
                input.nextLine();
            }

            System.out.println("Invalid input. Please enter a number from "
                    + min + " to " + max + ".");
        }
    }

    public static boolean readLoyaltyCard() {
        while (true) {
            System.out.print("Does the customer have a loyalty card? (1 = yes, 0 = no): ");

            if (input.hasNextInt()) {
                int answer = input.nextInt();
                input.nextLine();

                if (answer == 1) {
                    return true;
                } else if (answer == 0) {
                    return false;
                }
            } else {
                input.next();
                input.nextLine();
            }

            System.out.println("Please enter 1 for yes or 0 for no.");
        }
    }

    // Tip option
    public static double readTip(double total) {
        System.out.println("\nWould you like to add a tip?");
        System.out.println("  1. 10% (" + money(total * 0.10) + ")");
        System.out.println("  2. 15% (" + money(total * 0.15) + ")");
        System.out.println("  3. 20% (" + money(total * 0.20) + ")");
        System.out.println("  0. No tip");

        int choice = readNumber("Enter tip choice (0-3): ", 0, 3);

        if (choice == 1) {
            return total * 0.10;
        } else if (choice == 2) {
            return total * 0.15;
        } else if (choice == 3) {
            return total * 0.20;
        } else {
            return 0.0;
        }
    }

    // Payment & change
    public static double readPayment(double amountDue) {
        double paid = 0.0;

        while (paid < amountDue) {
            System.out.println("Amount due: " + money(amountDue));
            System.out.print("Enter amount paid: ");

            if (input.hasNextDouble()) {
                paid = input.nextDouble();
                input.nextLine();

                if (paid < amountDue) {
                    System.out.println("Insufficient payment. You still owe "
                            + money(amountDue - paid) + ".");
                }
            } else {
                input.next();
                input.nextLine();
                System.out.println("Invalid input. Please enter a valid amount.");
            }
        }

        return paid;
    }

    public static void displayMenu() {
        System.out.println("\n---------------- MENU ----------------");
        System.out.println("   (prices shown are for Small size)");

        for (int code = 1; code <= TOTAL_DRINKS; code++) {
            System.out.println(code + ". " + getDrinkName(code)
                    + " - " + money(getBasePrice(code)));
        }

        System.out.println("--------------------------------------");
        System.out.println("Sizes: Small (x1.0), Medium (x1.25), Large (x1.5)");
    }

    public static String getDrinkName(int drinkCode) {
        switch (drinkCode) {
            case 1: return "Espresso";
            case 2: return "Americano";
            case 3: return "Latte";
            case 4: return "Cappuccino";
            case 5: return "Tea";
            default: return "Invalid";
        }
    }

    public static double getBasePrice(int drinkCode) {
        switch (drinkCode) {
            case 1: return 1.50;
            case 2: return 2.00;
            case 3: return 3.00;
            case 4: return 3.00;
            case 5: return 1.50;
            default: return 0.0;
        }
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

    public static double applyDiscount(double total, int quantity, boolean hasLoyaltyCard) {
        double discountRate = getDiscountRate(quantity, hasLoyaltyCard);
        double discountAmount = total * discountRate;
        return total - discountAmount;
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
    public static void printLine(char symbol, int length) {
        for (int i = 0; i < length; i++) {
            System.out.print(symbol);
        }
        System.out.println();
    }

    public static void printReceipt(String customerName, String receiptBody,
                                    int totalQuantity, double subtotal,
                                    double finalTotal, double tip,
                                    double paid, double change) {
        double discountAmount = subtotal - finalTotal;
        double amountDue = finalTotal + tip;

        System.out.println();
        printLine('=', 36);
        System.out.println("          JAVA COFFEE SHOP");
        printLine('=', 36);
        System.out.println("Receipt for " + customerName);
        printLine('-', 36);

        // Print every drink line built up in main()
        System.out.print(receiptBody);

        printLine('-', 36);
        System.out.println("Total items: " + totalQuantity);
        System.out.println("Subtotal   : " + money(subtotal));

        if (discountAmount > 0) {
            System.out.println("Discount   : -" + money(discountAmount));
        } else {
            System.out.println("Discount   : none");
        }

        System.out.println("TOTAL      : " + money(finalTotal));

        if (tip > 0) {
            System.out.println("Tip        : " + money(tip));
        }

        System.out.println("Amount due : " + money(amountDue));
        System.out.println("Paid       : " + money(paid));
        System.out.println("Change     : " + money(change));

        printLine('=', 36);
        System.out.println("      Thank you! Come again!");
        printLine('=', 36);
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
            double averageSale = totalSales / totalCustomers;
            System.out.println("Customers served : " + totalCustomers);
            System.out.println("Total sales      : " + money(totalSales));
            System.out.println("Average per order: " + money(averageSale));
        }

        printLine('=', 36);
    }

    public static void printSalesReport(int espressoSold, int americanoSold,
                                        int latteSold, int cappuccinoSold,
                                        int teaSold, double totalDiscountGiven) {
        System.out.println();
        printLine('=', 36);
        System.out.println("           SALES REPORT");
        printLine('-', 36);

        System.out.println("Espresso     : " + espressoSold + " sold");
        System.out.println("Americano    : " + americanoSold + " sold");
        System.out.println("Latte        : " + latteSold + " sold");
        System.out.println("Cappuccino   : " + cappuccinoSold + " sold");
        System.out.println("Tea          : " + teaSold + " sold");

        // Find best seller manually
        int bestCount = espressoSold;
        String bestName = "Espresso";

        if (americanoSold > bestCount) {
            bestCount = americanoSold;
            bestName = "Americano";
        }
        if (latteSold > bestCount) {
            bestCount = latteSold;
            bestName = "Latte";
        }
        if (cappuccinoSold > bestCount) {
            bestCount = cappuccinoSold;
            bestName = "Cappuccino";
        }
        if (teaSold > bestCount) {
            bestCount = teaSold;
            bestName = "Tea";
        }

        printLine('-', 36);
        System.out.println("Best seller      : " + bestName + " (" + bestCount + " sold)");
        System.out.println("Discounts given  : " + money(totalDiscountGiven));
        printLine('=', 36);
    }

}
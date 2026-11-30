import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.Scanner;

/*
 * Java Coffee Shop - GUI version (Swing)
 * Group 6
 *
 * This window uses the SAME data files as the console version (Main.java):
 *   menu.csv, loyalty_members.csv, transactions.csv, order_items.csv,
 *   daily_summary.csv and the receipts folder.
 * It also reuses Main's methods for loading, saving, prices, discounts and receipts,
 * so both versions always calculate and save orders the same way.
 *
 * Run this file (CoffeeShopGUI) for the GUI, or Main for the console version.
 */
public class CoffeeShopGUI extends JFrame {

    // ---------------- Colours ----------------
    static final Color COFFEE = new Color(92, 58, 33);
    static final Color CREAM = new Color(250, 244, 235);
    static final Color LIGHT = new Color(237, 224, 207);
    static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 13);

    static final String[] SIZE_NAMES = {"Small (x1.0)", "Medium (x1.25)", "Large (x1.5)"};
    static final String[] TIP_NAMES = {"No tip", "10%", "15%", "20%"};
    static final double[] TIP_RATES = {0.0, 0.10, 0.15, 0.20};

    // ---------------- Current order (arrays, like the console version) ----------------
    int[] itemCodes = new int[Main.MAX_ITEMS_PER_ORDER];
    int[] itemSizes = new int[Main.MAX_ITEMS_PER_ORDER];
    int[] itemQuantities = new int[Main.MAX_ITEMS_PER_ORDER];
    double[] itemTotals = new double[Main.MAX_ITEMS_PER_ORDER];
    int itemCount = 0;

    double subtotal, discount, finalTotal, tip, amountDue;
    int totalQuantity;

    // ---------------- Today's totals ----------------
    int customersToday = 0;
    double salesToday = 0.0;
    double discountsToday = 0.0;
    int[] soldToday = new int[Main.MAX_DRINKS];

    // ---------------- Components ----------------
    JTabbedPane tabs = new JTabbedPane();

    // Order tab
    JTextField nameField = new JTextField(15);
    JLabel memberLabel = new JLabel(" ");
    JCheckBox joinBox = new JCheckBox("Join loyalty program (5% off)");
    JComboBox<String> drinkBox = new JComboBox<>();
    JComboBox<String> sizeBox = new JComboBox<>(SIZE_NAMES);
    JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, Main.MAX_QUANTITY, 1));
    DefaultTableModel orderModel = new DefaultTableModel(
            new String[]{"Drink", "Size", "Qty", "Line total"}, 0) {
        public boolean isCellEditable(int row, int col) { return false; }
    };
    JTable orderTable = new JTable(orderModel);
    JComboBox<String> tipBox = new JComboBox<>(TIP_NAMES);
    JLabel subtotalValue = new JLabel("$0.00");
    JLabel discountValue = new JLabel("none");
    JLabel totalValue = new JLabel("$0.00");
    JLabel tipValue = new JLabel("$0.00");
    JLabel dueValue = new JLabel("$0.00");
    JTextField paidField = new JTextField(8);
    JLabel orderNumberLabel = new JLabel();

    // Transactions tab
    JTextField searchField = new JTextField(12);
    DefaultTableModel transModel = readOnlyModel();
    JTable transTable = new JTable(transModel);
    JTextArea rawCsvArea = new JTextArea();

    // Other tabs
    DefaultTableModel reportModel = readOnlyModel();
    JLabel bestSellerLabel = new JLabel(" ");
    DefaultTableModel membersModel = readOnlyModel();
    DefaultTableModel menuModel = new DefaultTableModel(new String[]{"Code", "Drink", "Small price"}, 0) {
        public boolean isCellEditable(int row, int col) { return col == 2; }   // only price can be edited
    };

    JLabel statusBar = new JLabel(" ");

    // =====================================================================
    public static void main(String[] args) {
        // Load all saved data using the methods from Main.java
        Main.createDataFolders();
        Main.loadMenu();
        Main.loadMembers();
        Main.nextOrderId = Main.findNextOrderId();
        Main.createFileIfMissing(Main.TRANSACTIONS_FILE, Main.TRANSACTIONS_HEADER);
        Main.createFileIfMissing(Main.ORDER_ITEMS_FILE, Main.ORDER_ITEMS_HEADER);
        Main.createFileIfMissing(Main.DAILY_SUMMARY_FILE, Main.DAILY_SUMMARY_HEADER);

        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new CoffeeShopGUI().setVisible(true);
            }
        });
    }

    public CoffeeShopGUI() {
        super("Java Coffee Shop - Group 6");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1000, 640);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CREAM);
        root.add(buildHeader(), BorderLayout.NORTH);

        tabs.addTab("Take Order", buildOrderTab());
        tabs.addTab("Transactions (CSV)", buildTransactionsTab());
        tabs.addTab("Sales Report", buildReportTab());
        tabs.addTab("Loyalty Members", buildMembersTab());
        tabs.addTab("Menu & Prices", buildMenuTab());
        root.add(tabs, BorderLayout.CENTER);

        statusBar.setBorder(new EmptyBorder(4, 10, 4, 10));
        root.add(statusBar, BorderLayout.SOUTH);
        setContentPane(root);

        // Ask before closing so the daily summary is saved
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                closeShop();
            }
        });

        refreshAll();
        resetOrder();
        setStatus("Loaded " + Main.drinkCount + " drinks and " + Main.memberCount
                + " loyalty members from the data folder.");
    }

    // =====================================================================
    //  LAYOUT
    // =====================================================================
    JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(COFFEE);
        header.setBorder(new EmptyBorder(10, 16, 10, 16));

        JLabel title = new JLabel("JAVA COFFEE SHOP");
        title.setForeground(Color.WHITE);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        header.add(title, BorderLayout.WEST);

        JButton closeButton = new JButton("Close Shop");
        closeButton.addActionListener(e -> closeShop());
        header.add(closeButton, BorderLayout.EAST);
        return header;
    }

    JPanel buildOrderTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // ----- Left: customer + add drink -----
        JPanel left = new JPanel(new GridBagLayout());
        left.setBorder(titled("New Order"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 6, 5, 6);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        orderNumberLabel.setFont(orderNumberLabel.getFont().deriveFont(Font.BOLD));
        addRow(left, g, 0, "Order:", orderNumberLabel);
        addRow(left, g, 1, "Customer name:", nameField);
        addRow(left, g, 2, "", memberLabel);
        addRow(left, g, 3, "", joinBox);
        addRow(left, g, 4, " ", new JLabel(" "));
        addRow(left, g, 5, "Drink:", drinkBox);
        addRow(left, g, 6, "Size:", sizeBox);
        addRow(left, g, 7, "Quantity:", qtySpinner);

        JButton addButton = new JButton("Add to order");
        addButton.addActionListener(e -> addDrink());
        g.gridx = 1; g.gridy = 8;
        left.add(addButton, g);

        // push everything to the top
        g.gridy = 9; g.weighty = 1;
        left.add(new JLabel(), g);

        // ----- Centre: items in this order -----
        JPanel centre = new JPanel(new BorderLayout(5, 5));
        centre.setBorder(titled("Items in this order"));
        orderTable.setRowHeight(24);
        centre.add(new JScrollPane(orderTable), BorderLayout.CENTER);

        JPanel itemButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton removeButton = new JButton("Remove selected");
        removeButton.addActionListener(e -> removeSelectedDrink());
        JButton cancelButton = new JButton("Cancel order");
        cancelButton.addActionListener(e -> {
            resetOrder();
            setStatus("Order cancelled. Nothing was saved.");
        });
        itemButtons.add(removeButton);
        itemButtons.add(cancelButton);
        centre.add(itemButtons, BorderLayout.SOUTH);

        // ----- Right: totals and payment -----
        JPanel right = new JPanel(new GridBagLayout());
        right.setBorder(titled("Payment"));
        GridBagConstraints r = new GridBagConstraints();
        r.insets = new Insets(5, 6, 5, 6);
        r.anchor = GridBagConstraints.WEST;
        r.fill = GridBagConstraints.HORIZONTAL;

        addRow(right, r, 0, "Subtotal:", subtotalValue);
        addRow(right, r, 1, "Discount:", discountValue);
        addRow(right, r, 2, "TOTAL:", totalValue);
        addRow(right, r, 3, "Tip:", tipBox);
        addRow(right, r, 4, "Tip amount:", tipValue);
        dueValue.setFont(dueValue.getFont().deriveFont(Font.BOLD, 18f));
        dueValue.setForeground(COFFEE);
        addRow(right, r, 5, "Amount due:", dueValue);
        addRow(right, r, 6, "Amount paid ($):", paidField);

        JButton payButton = new JButton("Pay & Save Order");
        payButton.setFont(payButton.getFont().deriveFont(Font.BOLD, 14f));
        payButton.addActionListener(e -> payAndSave());
        r.gridx = 0; r.gridy = 7; r.gridwidth = 2;
        right.add(payButton, r);

        r.gridy = 8; r.weighty = 1;
        right.add(new JLabel(), r);

        // Recalculate whenever something changes
        tipBox.addActionListener(e -> recalculate());
        joinBox.addActionListener(e -> recalculate());
        nameField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateMemberStatus(); }
            public void removeUpdate(DocumentEvent e) { updateMemberStatus(); }
            public void changedUpdate(DocumentEvent e) { updateMemberStatus(); }
        });

        panel.add(left, BorderLayout.WEST);
        panel.add(centre, BorderLayout.CENTER);
        panel.add(right, BorderLayout.EAST);
        return panel;
    }

    JPanel buildTransactionsTab() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search customer:"));
        top.add(searchField);
        JButton searchButton = new JButton("Search");
        searchButton.addActionListener(e -> loadTransactions());
        JButton showAllButton = new JButton("Show all");
        showAllButton.addActionListener(e -> {
            searchField.setText("");
            loadTransactions();
        });
        top.add(searchButton);
        top.add(showAllButton);
        panel.add(top, BorderLayout.NORTH);

        transTable.setRowHeight(22);
        transTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        JScrollPane tableScroll = new JScrollPane(transTable);
        tableScroll.setBorder(titled("transactions.csv as a table"));

        rawCsvArea.setFont(MONO);
        rawCsvArea.setEditable(false);
        JScrollPane rawScroll = new JScrollPane(rawCsvArea);
        rawScroll.setBorder(titled("transactions.csv exactly as saved in the file"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, rawScroll);
        split.setResizeWeight(0.5);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    JPanel buildReportTab() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JTable table = new JTable(reportModel);
        table.setRowHeight(24);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(titled("All-time sales (read from order_items.csv)"));
        panel.add(scroll, BorderLayout.CENTER);

        bestSellerLabel.setFont(bestSellerLabel.getFont().deriveFont(Font.BOLD, 15f));
        bestSellerLabel.setBorder(new EmptyBorder(6, 4, 6, 4));
        panel.add(bestSellerLabel, BorderLayout.SOUTH);
        return panel;
    }

    JPanel buildMembersTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        JTable table = new JTable(membersModel);
        table.setRowHeight(24);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(titled("Loyalty members (loyalty_members.csv)"));
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    JPanel buildMenuTab() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        JTable table = new JTable(menuModel);
        table.setRowHeight(24);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(titled("Menu (menu.csv) - double-click a price to change it"));
        panel.add(scroll, BorderLayout.CENTER);

        JButton saveButton = new JButton("Save prices to menu.csv");
        saveButton.addActionListener(e -> {
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            savePrices();
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(saveButton);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    // =====================================================================
    //  ORDER LOGIC
    // =====================================================================
    void addDrink() {
        if (itemCount == Main.MAX_ITEMS_PER_ORDER) {
            showError("Maximum of " + Main.MAX_ITEMS_PER_ORDER + " lines per order.");
            return;
        }
        int code = drinkBox.getSelectedIndex() + 1;      // drink codes start at 1
        int size = sizeBox.getSelectedIndex() + 1;       // 1 = Small, 2 = Medium, 3 = Large
        int quantity = (Integer) qtySpinner.getValue();

        double lineTotal = Main.roundToCents(Main.calculatePrice(code, size) * quantity);

        itemCodes[itemCount] = code;
        itemSizes[itemCount] = size;
        itemQuantities[itemCount] = quantity;
        itemTotals[itemCount] = lineTotal;
        itemCount++;

        refreshOrderTable();
        recalculate();
        qtySpinner.setValue(1);
    }

    void removeSelectedDrink() {
        int row = orderTable.getSelectedRow();
        if (row == -1) {
            showError("Select a drink in the table first.");
            return;
        }
        // shift the later items one place to the left in every array
        for (int i = row; i < itemCount - 1; i++) {
            itemCodes[i] = itemCodes[i + 1];
            itemSizes[i] = itemSizes[i + 1];
            itemQuantities[i] = itemQuantities[i + 1];
            itemTotals[i] = itemTotals[i + 1];
        }
        itemCount--;
        refreshOrderTable();
        recalculate();
    }

    void refreshOrderTable() {
        orderModel.setRowCount(0);
        for (int i = 0; i < itemCount; i++) {
            orderModel.addRow(new Object[]{
                    Main.getDrinkName(itemCodes[i]), Main.getSizeName(itemSizes[i]),
                    itemQuantities[i], Main.money(itemTotals[i])});
        }
    }

    String getCustomerName() {
        String name = nameField.getText().trim().replace(",", " ");
        if (name.length() == 0) {
            name = "Guest";
        }
        return name;
    }

    void updateMemberStatus() {
        String name = getCustomerName();
        int index = Main.findMember(name);

        if (index != -1) {
            memberLabel.setText("Loyalty member (" + Main.memberVisits[index] + " visits) - 5% off");
            memberLabel.setForeground(new Color(30, 120, 50));
            joinBox.setSelected(false);
            joinBox.setEnabled(false);
        } else if (name.equalsIgnoreCase("Guest")) {
            memberLabel.setText("Guest - no loyalty discount");
            memberLabel.setForeground(Color.GRAY);
            joinBox.setSelected(false);
            joinBox.setEnabled(false);
        } else {
            memberLabel.setText("Not a loyalty member");
            memberLabel.setForeground(Color.GRAY);
            joinBox.setEnabled(true);
        }
        recalculate();
    }

    boolean isMemberForThisOrder() {
        return Main.findMember(getCustomerName()) != -1 || joinBox.isSelected();
    }

    // Same rules as the console version (Main.getDiscountRate)
    void recalculate() {
        subtotal = 0.0;
        totalQuantity = 0;
        for (int i = 0; i < itemCount; i++) {
            subtotal += itemTotals[i];
            totalQuantity += itemQuantities[i];
        }

        double rate = Main.getDiscountRate(totalQuantity, isMemberForThisOrder());
        discount = Main.roundToCents(subtotal * rate);
        finalTotal = Main.roundToCents(subtotal - discount);
        tip = Main.roundToCents(finalTotal * TIP_RATES[tipBox.getSelectedIndex()]);
        amountDue = Main.roundToCents(finalTotal + tip);

        subtotalValue.setText(Main.money(subtotal) + "  (" + totalQuantity + " items)");
        if (discount > 0) {
            discountValue.setText("-" + Main.money(discount) + "  (" + Math.round(rate * 100) + "%)");
        } else {
            discountValue.setText("none");
        }
        totalValue.setText(Main.money(finalTotal));
        tipValue.setText(Main.money(tip));
        dueValue.setText(Main.money(amountDue));
    }

    void payAndSave() {
        if (itemCount == 0) {
            showError("Add at least one drink to the order.");
            return;
        }

        double paid;
        try {
            paid = Double.parseDouble(paidField.getText().trim());
        } catch (NumberFormatException e) {
            showError("Please enter a valid amount paid.");
            return;
        }
        if (paid + 0.001 < amountDue) {
            showError("Insufficient payment. You still owe " + Main.money(amountDue - paid) + ".");
            return;
        }

        String customerName = getCustomerName();
        int memberIndex = Main.findMember(customerName);
        if (memberIndex != -1) {
            customerName = Main.memberNames[memberIndex];   // use the saved spelling
        } else if (joinBox.isSelected()) {
            Main.addMember(customerName);                  // saves loyalty_members.csv
            memberIndex = Main.findMember(customerName);
        }

        double change = Main.roundToCents(paid - amountDue);
        int orderId = Main.nextOrderId;
        Main.nextOrderId++;

        String receipt = Main.buildReceipt(orderId, customerName, itemCodes, itemSizes, itemQuantities,
                itemTotals, itemCount, totalQuantity, subtotal, discount, finalTotal, tip, paid, change);

        // Items in one CSV column, e.g. Latte(Medium)x2;Espresso(Small)x1
        String itemSummary = "";
        for (int i = 0; i < itemCount; i++) {
            if (i > 0) {
                itemSummary += ";";
            }
            itemSummary += Main.getDrinkName(itemCodes[i]) + "(" + Main.getSizeName(itemSizes[i])
                    + ")x" + itemQuantities[i];
        }

        // ---- Save to files (same methods as the console version) ----
        Main.saveTransaction(orderId, customerName, itemSummary, totalQuantity, subtotal, discount,
                finalTotal, tip, paid, change);
        Main.saveOrderItems(orderId, itemCodes, itemSizes, itemQuantities, itemTotals, itemCount);
        Main.saveReceiptFile(orderId, receipt);

        if (memberIndex != -1) {
            Main.memberVisits[memberIndex]++;
            Main.memberSpent[memberIndex] += amountDue;
            Main.saveMembers();
        }

        // ---- Today's totals ----
        customersToday++;
        salesToday += amountDue;
        discountsToday += discount;
        for (int i = 0; i < itemCount; i++) {
            soldToday[itemCodes[i] - 1] += itemQuantities[i];
        }

        showReceipt(receipt, orderId);

        resetOrder();
        refreshAll();
        tabs.setSelectedIndex(1);    // show transactions.csv with the new order
        setStatus("Order #" + Main.fourDigits(orderId) + " saved to " + Main.TRANSACTIONS_FILE
                + ", " + Main.ORDER_ITEMS_FILE + " and the receipts folder.");
    }

    void resetOrder() {
        itemCount = 0;
        refreshOrderTable();
        nameField.setText("");
        paidField.setText("");
        tipBox.setSelectedIndex(0);
        joinBox.setSelected(false);
        if (Main.drinkCount > 0) {
            drinkBox.setSelectedIndex(0);
        }
        sizeBox.setSelectedIndex(0);
        qtySpinner.setValue(1);
        orderNumberLabel.setText("#" + Main.fourDigits(Main.nextOrderId));
        updateMemberStatus();
    }

    void showReceipt(String receipt, int orderId) {
        JTextArea area = new JTextArea(receipt.trim());
        area.setFont(MONO);
        area.setEditable(false);
        area.setBackground(Color.WHITE);
        area.setBorder(new EmptyBorder(8, 12, 8, 12));
        JOptionPane.showMessageDialog(this, area, "Receipt #" + Main.fourDigits(orderId),
                JOptionPane.PLAIN_MESSAGE);
    }

    // =====================================================================
    //  READING FILES INTO THE TABLES
    // =====================================================================
    void refreshAll() {
        loadMenuIntoCombo();
        loadMenuTable();
        loadTransactions();
        loadSalesReport();
        loadMembersTable();
        orderNumberLabel.setText("#" + Main.fourDigits(Main.nextOrderId));
    }

    void loadMenuIntoCombo() {
        int selected = drinkBox.getSelectedIndex();
        drinkBox.removeAllItems();
        for (int i = 0; i < Main.drinkCount; i++) {
            drinkBox.addItem(Main.drinkNames[i] + "  -  " + Main.money(Main.basePrices[i]));
        }
        if (selected >= 0 && selected < Main.drinkCount) {
            drinkBox.setSelectedIndex(selected);
        }
    }

    void loadMenuTable() {
        menuModel.setRowCount(0);
        for (int i = 0; i < Main.drinkCount; i++) {
            menuModel.addRow(new Object[]{i + 1, Main.drinkNames[i], Main.csvAmount(Main.basePrices[i])});
        }
    }

    // Reads transactions.csv with a Scanner: fills the table and the raw text box
    void loadTransactions() {
        String search = searchField.getText().trim();
        transModel.setRowCount(0);
        transModel.setColumnCount(0);
        String rawText = "";

        try (Scanner fileReader = new Scanner(new File(Main.TRANSACTIONS_FILE))) {
            boolean header = true;
            while (fileReader.hasNextLine()) {
                String line = fileReader.nextLine();
                if (line.trim().length() == 0) {
                    continue;
                }
                rawText += line + "\n";
                String[] cells = line.split(",");

                if (header) {
                    for (int i = 0; i < cells.length; i++) {
                        transModel.addColumn(cells[i]);
                    }
                    header = false;
                } else if (search.length() == 0
                        || (cells.length > 2 && cells[2].equalsIgnoreCase(search))) {
                    transModel.addRow(cells);
                }
            }
        } catch (FileNotFoundException e) {
            rawText = "Could not open " + Main.TRANSACTIONS_FILE;
        }

        // Make each column wide enough for its longest value
        for (int c = 0; c < transModel.getColumnCount(); c++) {
            int longest = transModel.getColumnName(c).length();
            for (int r = 0; r < transModel.getRowCount(); r++) {
                Object value = transModel.getValueAt(r, c);
                if (value != null && value.toString().length() > longest) {
                    longest = value.toString().length();
                }
            }
            transTable.getColumnModel().getColumn(c).setPreferredWidth(longest * 7 + 16);
        }

        rawCsvArea.setText(rawText);
        rawCsvArea.setCaretPosition(rawCsvArea.getDocument().getLength());   // scroll to newest order
    }

    // Reads order_items.csv and totals the cups and revenue for each drink
    void loadSalesReport() {
        int[] cups = new int[Main.MAX_DRINKS];
        double[] revenue = new double[Main.MAX_DRINKS];

        try (Scanner fileReader = new Scanner(new File(Main.ORDER_ITEMS_FILE))) {
            if (fileReader.hasNextLine()) {
                fileReader.nextLine();   // skip header
            }
            while (fileReader.hasNextLine()) {
                String[] p = fileReader.nextLine().split(",");
                try {
                    int index = Main.findDrink(p[1]);
                    if (index != -1) {
                        cups[index] += Integer.parseInt(p[3]);
                        revenue[index] += Double.parseDouble(p[4]);
                    }
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    // skip a bad line
                }
            }
        } catch (FileNotFoundException e) {
            bestSellerLabel.setText("Could not open " + Main.ORDER_ITEMS_FILE);
            return;
        }

        reportModel.setRowCount(0);
        reportModel.setColumnIdentifiers(new String[]{"Drink", "Cups sold (all time)", "Revenue", "Sold today"});
        int best = 0;
        int totalCups = 0;
        double totalRevenue = 0.0;
        for (int i = 0; i < Main.drinkCount; i++) {
            reportModel.addRow(new Object[]{Main.drinkNames[i], cups[i], Main.money(revenue[i]), soldToday[i]});
            totalCups += cups[i];
            totalRevenue += revenue[i];
            if (cups[i] > cups[best]) {
                best = i;
            }
        }
        reportModel.addRow(new Object[]{"TOTAL", totalCups, Main.money(totalRevenue), ""});
        bestSellerLabel.setText("Best seller: " + Main.drinkNames[best] + " (" + cups[best] + " cups)"
                + "      |      Today: " + customersToday + " customer(s), " + Main.money(salesToday));
    }

    void loadMembersTable() {
        membersModel.setRowCount(0);
        membersModel.setColumnIdentifiers(new String[]{"Name", "Visits", "Total spent"});
        for (int i = 0; i < Main.memberCount; i++) {
            membersModel.addRow(new Object[]{Main.memberNames[i], Main.memberVisits[i],
                    Main.money(Main.memberSpent[i])});
        }
    }

    // Copies the edited prices from the table into Main.basePrices[] and rewrites menu.csv
    void savePrices() {
        for (int i = 0; i < Main.drinkCount; i++) {
            String text = menuModel.getValueAt(i, 2).toString().replace("$", "").trim();
            try {
                double price = Double.parseDouble(text);
                if (price < 0.50 || price > 20.00) {
                    showError("Price for " + Main.drinkNames[i] + " must be between $0.50 and $20.00.");
                    return;
                }
                Main.basePrices[i] = Main.roundToCents(price);
            } catch (NumberFormatException e) {
                showError("\"" + text + "\" is not a valid price for " + Main.drinkNames[i] + ".");
                return;
            }
        }
        if (Main.saveMenu()) {
            refreshAll();
            setStatus("Prices saved to " + Main.MENU_FILE + ".");
            JOptionPane.showMessageDialog(this, "Prices saved to " + Main.MENU_FILE + ".");
        }
    }

    // =====================================================================
    //  CLOSING THE SHOP
    // =====================================================================
    void closeShop() {
        int answer = JOptionPane.showConfirmDialog(this, "Close the shop for today?",
                "Close Shop", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }

        String summary;
        if (customersToday == 0) {
            summary = "No customers today.";
        } else {
            int best = 0;
            for (int i = 0; i < Main.drinkCount; i++) {
                if (soldToday[i] > soldToday[best]) {
                    best = i;
                }
            }
            Main.saveDailySummary(customersToday, salesToday, discountsToday, Main.drinkNames[best]);

            summary = "Customers served : " + customersToday + "\n"
                    + "Total sales      : " + Main.money(salesToday) + "\n"
                    + "Average per order: " + Main.money(salesToday / customersToday) + "\n"
                    + "Discounts given  : " + Main.money(discountsToday) + "\n"
                    + "Best seller      : " + Main.drinkNames[best] + " (" + soldToday[best] + " sold)\n\n"
                    + "Saved to " + Main.DAILY_SUMMARY_FILE;
        }

        JTextArea area = new JTextArea(summary);
        area.setFont(MONO);
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, area, "Daily Summary", JOptionPane.PLAIN_MESSAGE);
        dispose();
        System.exit(0);
    }

    // =====================================================================
    //  SMALL HELPERS
    // =====================================================================
    static DefaultTableModel readOnlyModel() {
        return new DefaultTableModel() {
            public boolean isCellEditable(int row, int col) { return false; }
        };
    }

    static TitledBorder titled(String text) {
        TitledBorder border = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(LIGHT, 2), text);
        border.setTitleColor(COFFEE);
        border.setTitleFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        return border;
    }

    static void addRow(JPanel panel, GridBagConstraints g, int row, String label, JComponent field) {
        g.gridx = 0; g.gridy = row; g.weightx = 0; g.gridwidth = 1;
        panel.add(new JLabel(label), g);
        g.gridx = 1; g.weightx = 1;
        panel.add(field, g);
    }

    void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    void setStatus(String message) {
        statusBar.setText(message);
    }
}

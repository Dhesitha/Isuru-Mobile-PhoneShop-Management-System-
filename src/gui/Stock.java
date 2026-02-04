package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Vector;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import java.awt.Component;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import modle.MySQL2;

public class Stock extends javax.swing.JFrame {

    private final StringBuilder barcodeBuffer = new StringBuilder();
    private long lastKeyTime = 0;
    private static final int SCANNER_THRESHOLD_MS = 50;
    private javax.swing.Timer scanEndTimer;
    private KeyEventDispatcher scannerDispatcher;

    HashMap<String, String> brandMap = new HashMap<>();
    HashMap<String, String> categoryMap = new HashMap<>();
    HashMap<String, String> modelMap = new HashMap<>();
    private final StringBuilder stockChangesLog = new StringBuilder();
    private Invoice invoice;

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    private Repair_Bill RepairBill;

    public void setRepair_Bill(Repair_Bill RepairBill) {
        this.RepairBill = RepairBill;
    }

    public Stock() {
        initComponents();
        showDate();
        showTime();
        loadcategory();
        loadBrand();
        loadmodels();
        loadProducts();

        scannerDispatcher = new KeyEventDispatcher() {
            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                // Key Typed event එක පමණක් ගමු
                if (e.getID() == KeyEvent.KEY_TYPED) {
                    char c = e.getKeyChar();
                    long now = System.currentTimeMillis();

                    // කාල පරතරය බලන්න
                    if (lastKeyTime == 0) {
                        lastKeyTime = now;
                    }
                    long diff = now - lastKeyTime;
                    lastKeyTime = now;

                    // 1. වේගය පරීක්ෂා කිරීම (Scanner Detection)
                    // අකුරු අතර පරතරය ඉතා අඩු නම් (50ms), ඒ කියන්නේ මේක ස්කෑනර් එකක්.
                    if (diff < SCANNER_THRESHOLD_MS) {

                        // පළමු අකුර ඩිටෙක්ට් වුන ගමන් කර්සරය Barcode Field එකට ගේනවා
                        if (barcodeBuffer.length() == 0) {
                            // Focus එක මාරු කරන්න කලින් දැනට තියෙන Field එකෙන් අයින් වෙන්න ඕනේ
                            if (!jTextField3.isFocusOwner()) {
                                jTextField3.requestFocusInWindow();
                            }
                        }

                        // බෆර් එකට එකතු කරනවා
                        if (c != '\n' && c != '\r') {
                            barcodeBuffer.append(c);
                        }

                        // ස්කෑනර් ඉන්පුට් එකක් නිසා වෙන තැන්වල ටයිප් වෙන්න දෙන්නේ නෑ (Consume)
                        // හැබැයි Barcode field එකේ නම් ටයිප් වෙන්න දෙනවා (Visual feedback එකට)
                        // නමුත් අපි බෆර් එකෙන් ගන්න නිසා Event එක consume කළත් කමක් නෑ.
                        // Safe side එකට: Barcode field එකේ Focus තියෙන නිසා එතන පෙන්නයි.
                    } else {
                        // වේගය වැඩිනම් (Manual Typing), බෆර් එක ක්ලියර් කරනවා.
                        // එතකොට අතින් ටයිප් කරන අයට බාධාවක් වෙන්නේ නෑ.
                        if (barcodeBuffer.length() > 0 && diff > 200) {
                            barcodeBuffer.setLength(0);
                        }
                    }
                }

                // 2. ENTER Key Detection (ස්කෑනර් එක ඉවර වුනාම Enter ගහනවා)
                if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ENTER) {

                    if (barcodeBuffer.length() > 0) {
                        // බෆර් එකේ ඩේටා තියෙනවා නම්, ඒක ස්කෑන් එකක්
                        String scannedCode = barcodeBuffer.toString().trim();

                        // UI එකට දාන්න
                        jTextField3.setText(scannedCode);

                        // Process කරන්න
                        handleScannedInventoryItem(scannedCode);

                        // Clear Buffer
                        barcodeBuffer.setLength(0);
                        lastKeyTime = 0;

                        // Event එක නවත්තනවා (වෙන තැන්වල Enter නොවදින්න)
                        e.consume();
                        return true;
                    }
                }

                return false; // අනෙක් සියලුම Events සාමාන්‍ය පරිදි යන්න දෙනවා
            }
        };

        // Dispatcher එක Register කරන්න
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(scannerDispatcher);

        // Search Listener
        jTextField8.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                advancedSearch();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                advancedSearch();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                advancedSearch();
            }
        });
        this.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (scannerDispatcher != null) {
                    KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(scannerDispatcher);
                    System.out.println("Scanner Dispatcher Removed on Close!");
                }
            }
        });
    }

    private void handleScannedInventoryItem(String scannedCode) {
        if (scannedCode == null || scannedCode.trim().length() < 2) {
            return; // තනි අකුරක් නම් ගණන් ගන්න එපා
        }

        String finalCode = scannedCode.trim();
        System.out.println("Processing: " + finalCode);

        // Background Thread for DB Operation
        new Thread(() -> {
            try {
                String query = "SELECT stock.product_id, stock.productname, stock.selling_price, stock.qty, stock.barcode_no, "
                        + "category.category_name, brand.brandname, brand.model "
                        + "FROM stock "
                        + "LEFT JOIN brand ON stock.brand_brand_id = brand.brand_id "
                        + "LEFT JOIN category ON stock.category_category_id = category.category_id "
                        + "WHERE stock.barcode_no = '" + finalCode + "' "
                        + "OR stock.product_id = '" + finalCode + "'";

                ResultSet rs = MySQL2.executesearch(query);

                if (rs.next()) {
                    // Data Found
                    String id = rs.getString("stock.product_id");
                    String name = rs.getString("stock.productname");
                    String price = rs.getString("stock.selling_price");
                    String qty = rs.getString("stock.qty");
                    String bar = rs.getString("stock.barcode_no");
                    String cat = rs.getString("category.category_name");
                    String br = rs.getString("brand.brandname");
                    String mod = rs.getString("brand.model");

                    // UI Updates (Must be in EDT)
                    SwingUtilities.invokeLater(() -> {

                        // 1. Text Fields Fill
                        jTextField1.setText(id);
                        jTextField2.setText(name);
                        jTextField7.setText(price);
                        jTextField5.setText(qty);
                        jTextField3.setText(bar);

                        // 2. Dropdowns
                        if (cat != null) {
                            jComboBox1.setSelectedItem(cat);
                        }
                        if (br != null) {
                            jComboBox2.setSelectedItem(br);
                        }
                        if (mod != null) {
                            jComboBox3.setSelectedItem(mod);
                        }

                        // 3. Color & Lock Settings (For Dark Theme)
                        java.awt.Color white = java.awt.Color.WHITE;
                        jTextField1.setDisabledTextColor(white);
                        jTextField1.setForeground(white);
                        jTextField1.setEditable(false);

                        jTextField3.setDisabledTextColor(white);
                        jTextField3.setForeground(white);
                        jTextField3.setEditable(false);

                        // Ensure visibility
                        jTextField2.setForeground(white);
                        jTextField7.setForeground(white);
                        jTextField5.setForeground(white);

                        // 4. Buttons
                        jButton2.setEnabled(false); // Add disabled
                        jButton3.setEnabled(true);  // Update enabled
                        jButton5.setEnabled(true);  // Delete enabled

                        DefaultTableModel dtm = (DefaultTableModel) jTable2.getModel();

                        System.out.println("Trying to add row to jTable2...");

                        Vector<String> v = new Vector<>();
                        v.add(id);
                        v.add(name);
                        v.add(cat);
                        v.add(br);
                        v.add(mod);
                        v.add(bar);
                        v.add(qty);
                        v.add(price);

                        dtm.insertRow(0, v);
                        jTable2.setModel(dtm);
                        System.out.println("Row Added Successfully! Total Rows: " + dtm.getRowCount());
                        // 6. Refresh & Focus
                        jTextField1.updateUI(); // Force refresh
                        jTextField5.grabFocus();
                        jTextField5.selectAll();
                    });

                } else {
                    // Not Found (Add New)
                    SwingUtilities.invokeLater(() -> {
                        Toolkit.getDefaultToolkit().beep();
                        int option = JOptionPane.showConfirmDialog(Stock.this,
                                "Product not found: " + finalCode + "\nDo you want to add NEW?",
                                "Not Found", JOptionPane.YES_NO_OPTION);

                        if (option == JOptionPane.YES_OPTION) {
                            resetProductUI();
                            jTextField3.setText(finalCode);

                            // අලුත් නිසා Unlock කරනවා
                            jTextField1.setEditable(true);
                            jTextField1.setDisabledTextColor(java.awt.Color.WHITE); // Just in case
                            jTextField1.grabFocus();

                            jButton2.setEnabled(true);
                            jButton3.setEnabled(false);
                        }
                    });
                }
                rs.close();

            } catch (Exception ex) {
                ex.printStackTrace();
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(Stock.this, "Error: " + ex.getMessage());
                });
            }
        }).start();
    }

    private void removeLeakedInput(String barcode) {

        // Scanner barcodes are usually longer than 4 chars
        if (barcode == null || barcode.length() < 4) {
            return;
        }

        Component focusOwner
                = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

        if (focusOwner instanceof JTextComponent) {
            JTextComponent field = (JTextComponent) focusOwner;
            String text = field.getText();

            if (text != null && text.length() > 0) {
                String firstChar = barcode.substring(0, 1);
                if (text.endsWith(firstChar)) {
                    field.setText(text.substring(0, text.length() - 1));
                }
            }
        }
    }

    // === 📦 PRODUCT BARCODE GENERATOR (WITH MODEL) ===
    private void generateProductBarcode(String productId, String productName, String category, String brandName, String modelName, String sellingPrice, String quantity) {
        try {
            // 1. Path Setup (වෙනස් කලේ නෑ)
            String safeCategory = category.replaceAll("[^a-zA-Z0-9]", "_");
            String safeBrand = brandName.replaceAll("[^a-zA-Z0-9]", "_");
            String folderPath = "C:\\IsuruMobile_ProductBarcodes\\" + safeCategory + "\\" + safeBrand + "\\";

            File directory = new File(folderPath);
            if (!directory.exists()) {
                directory.mkdirs();
            }

            // 2. File Name (වෙනස් කලේ නෑ)
            String safeName = productName.replaceAll("[^a-zA-Z0-9]", "_");
            String safeId = productId.replaceAll("[^a-zA-Z0-9]", "_");
            String safeModel = modelName.replaceAll("[^a-zA-Z0-9]", "_");
            String filePath = folderPath + safeId + "_" + safeName + "_" + safeModel + ".png";

            // 3. BARCODE DATA (Professional Change)
            // කලින්: productId + "|" + productName + ...
            // දැන්: productId එක විතරයි. (ID කාඩ් නම්බර් එක වගේ)
            String barcodeData = productId;

            // Code 128 එකට ID එක විතරක් යවන නිසා Barcode එක කොටයි, ලස්සනයි, කියවන්න ලේසියි.
            int width = 400;  // දිග ගොඩක් අඩු කළා (ID එක විතරක් නිසා)
            int height = 150;

            MultiFormatWriter writer = new MultiFormatWriter();
            BitMatrix bitMatrix = writer.encode(barcodeData, BarcodeFormat.CODE_128, width, height);

            File file = new File(filePath);
            MatrixToImageWriter.writeToFile(bitMatrix, "PNG", file);

            JOptionPane.showMessageDialog(this, "Short Barcode Generated!\nPath: " + filePath);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void loadStockData(String query) {
        try {
            DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
            model.setRowCount(0); // clear table

            ResultSet resultset = MySQL2.executesearch(query);

            while (resultset.next()) {
                Vector<String> vector = new Vector<>();
                vector.add(resultset.getString("stock.product_id"));
                vector.add(resultset.getString("stock.productname"));
                vector.add(resultset.getString("category.category_name"));
                vector.add(resultset.getString("brand.brandname"));
                vector.add(resultset.getString("stock.barcode_no"));
                vector.add(resultset.getString("brand.model"));
                vector.add(resultset.getString("stock.qty"));
                vector.add(resultset.getString("stock.selling_price"));
                model.addRow(vector);
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error loading stock data: " + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadBrand() {
        try {

            Vector<String> vector = new Vector<>();
            vector.add("Select");

            // Use a Set to store unique brand names
            Set<String> uniqueBrands = new HashSet<>();

            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `brand`");

            while (resultset.next()) {
                String brandName = resultset.getString("brandname");
                String brandId = resultset.getString("brand_id");

                // Only add if not already added
                if (uniqueBrands.add(brandName)) {
                    vector.add(brandName);
                    brandMap.put(brandName, brandId);
                }
            }

            jComboBox2.setModel(new DefaultComboBoxModel<>(vector));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadcategory() {
        try {

            Vector<String> vector = new Vector<>();
            vector.add("Select");

            // Use a Set to store unique category names
            Set<String> uniqueCategories = new HashSet<>();

            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `category`");

            while (resultset.next()) {
                String categoryName = resultset.getString("category_name");
                String categoryId = resultset.getString("category_id");

                // Only add if not already added
                if (uniqueCategories.add(categoryName)) {
                    vector.add(categoryName);
                    categoryMap.put(categoryName, categoryId);
                }
            }

            jComboBox1.setModel(new DefaultComboBoxModel<>(vector));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadmodels() {
        try {
            Vector<String> vector = new Vector<>();
            vector.add("Select");

            // Use a Set to store unique model names
            Set<String> uniqueModels = new HashSet<>();

            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `brand`");

            while (resultset.next()) {
                String modelName = resultset.getString("model");
                String brandId = resultset.getString("brand_id");

                // Only add if not already added
                if (uniqueModels.add(modelName)) {
                    vector.add(modelName);
                    modelMap.put(modelName, brandId);
                }
            }

            jComboBox3.setModel(new DefaultComboBoxModel<>(vector));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadProducts() {

        try {

            String status = "1";

            if (jCheckBox1.isSelected()) {
                status = "0";
            }
            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `stock` INNER JOIN `brand` ON "
                    + "`stock`.`brand_brand_id` = `brand`.`brand_id` INNER JOIN `category` ON "
                    + "`stock`.`category_category_id` = `category`.`category_id` "
                    + "WHERE `stock`.`status` = '" + status + "' ORDER BY `stock`.`product_id` ASC");

            DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
            model.setRowCount(0);

            while (resultset.next()) {
                Vector<String> vector = new Vector<>();
                vector.add(resultset.getString("stock.product_id"));
                vector.add(resultset.getString("stock.productname"));
                vector.add(resultset.getString("category.category_name"));
                vector.add(resultset.getString("brand.brandname"));
                vector.add(resultset.getString("stock.barcode_no"));
                vector.add(resultset.getString("brand.model"));
                vector.add(resultset.getString("stock.qty"));
                vector.add(resultset.getString("stock.selling_price"));
                model.addRow(vector);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

    }

    void showDate() {
        Date d = new Date();
        SimpleDateFormat s = new SimpleDateFormat("dd/MM/yyyy");
        jLabel12.setText(s.format(d));

    }

    void showTime() {

        new Timer(0, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                jLabel11.setText(s.format(d));

            }

        }
        ).start();

    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        jTextField3 = new javax.swing.JTextField();
        jLabel5 = new javax.swing.JLabel();
        jComboBox1 = new javax.swing.JComboBox<>();
        jLabel6 = new javax.swing.JLabel();
        jComboBox2 = new javax.swing.JComboBox<>();
        jLabel7 = new javax.swing.JLabel();
        jTextField4 = new javax.swing.JTextField();
        jLabel8 = new javax.swing.JLabel();
        jTextField5 = new javax.swing.JTextField();
        jLabel10 = new javax.swing.JLabel();
        jTextField7 = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jLabel11 = new javax.swing.JLabel();
        jLabel12 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jComboBox3 = new javax.swing.JComboBox<>();
        jTextField8 = new javax.swing.JTextField();
        jButton4 = new javax.swing.JButton();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jButton6 = new javax.swing.JButton();
        jLabel16 = new javax.swing.JLabel();
        jTextField9 = new javax.swing.JTextField();
        jButton7 = new javax.swing.JButton();
        jLabel17 = new javax.swing.JLabel();
        jTextField10 = new javax.swing.JTextField();
        jButton8 = new javax.swing.JButton();
        jLabel3 = new javax.swing.JLabel();
        jTextField2 = new javax.swing.JTextField();
        jButton5 = new javax.swing.JButton();
        jButton9 = new javax.swing.JButton();
        jScrollPane3 = new javax.swing.JScrollPane();
        jTable2 = new javax.swing.JTable();
        jCheckBox1 = new javax.swing.JCheckBox();
        jButton10 = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Inventory");
        setResizable(false);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-inventory-64.png"))); // NOI18N
        jLabel1.setText("Inventory");

        jLabel2.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel2.setText("Product ID");

        jTextField1.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel4.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel4.setText("Barcode");

        jTextField3.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jTextField3.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField3KeyReleased(evt);
            }
        });

        jLabel5.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel5.setText("Category");

        jComboBox1.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        jLabel6.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel6.setText("Brands");

        jComboBox2.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jComboBox2.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        jLabel7.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel7.setText("Model");

        jTextField4.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel8.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel8.setText("Quantity");

        jTextField5.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel10.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel10.setText("Selling Price");

        jTextField7.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jButton1.setFont(new java.awt.Font("Microsoft New Tai Lue", 1, 24)); // NOI18N
        jButton1.setForeground(new java.awt.Color(255, 0, 0));
        jButton1.setText("Clear All");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jButton2.setFont(new java.awt.Font("Microsoft New Tai Lue", 1, 24)); // NOI18N
        jButton2.setForeground(new java.awt.Color(0, 0, 255));
        jButton2.setText("Add Product And Generate Barcode");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jButton3.setFont(new java.awt.Font("Microsoft New Tai Lue", 1, 24)); // NOI18N
        jButton3.setForeground(new java.awt.Color(51, 255, 0));
        jButton3.setText("Update Product");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jLabel11.setBackground(new java.awt.Color(255, 255, 255));
        jLabel11.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel11.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-clock-50.png"))); // NOI18N

        jLabel12.setBackground(new java.awt.Color(255, 255, 0));
        jLabel12.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel12.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-date-64.png"))); // NOI18N

        jLabel13.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel13.setText("Models");

        jComboBox3.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jComboBox3.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        jTextField8.setFont(new java.awt.Font("Tahoma", 3, 18)); // NOI18N

        jButton4.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jButton4.setForeground(new java.awt.Color(204, 0, 0));
        jButton4.setText("Search");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        jTable1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Product ID", "Product Name", "Category", "Brand", "Barcode", "Model", "Quantity", "Selling Price"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jTable1.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                jTable1MouseClicked(evt);
            }
        });
        jScrollPane1.setViewportView(jTable1);

        jButton6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton6.setForeground(new java.awt.Color(255, 0, 0));
        jButton6.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-go-back (1).gif"))); // NOI18N
        jButton6.setText("Back");
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        jLabel16.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel16.setText("Brand");

        jTextField9.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jButton7.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jButton7.setText("New Brand and Model Add");
        jButton7.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton7ActionPerformed(evt);
            }
        });

        jLabel17.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel17.setText("Category");

        jTextField10.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jButton8.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jButton8.setText("New Category Add");
        jButton8.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton8ActionPerformed(evt);
            }
        });

        jLabel3.setFont(new java.awt.Font("Times New Roman", 1, 24)); // NOI18N
        jLabel3.setText("Product Name");

        jTextField2.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jTextField2.setForeground(new java.awt.Color(255, 255, 255));

        jButton5.setFont(new java.awt.Font("Microsoft New Tai Lue", 1, 24)); // NOI18N
        jButton5.setForeground(new java.awt.Color(255, 0, 0));
        jButton5.setText("Delete Product");
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        jButton9.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton9.setText("Clear All");
        jButton9.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton9ActionPerformed(evt);
            }
        });

        jTable2.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null}
            },
            new String [] {
                "product_id", "productname", "category_name", "brandname", "model", "barcode_no", "qty", "selling_price"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jTable2.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                jTable2MouseClicked(evt);
            }
        });
        jScrollPane3.setViewportView(jTable2);

        jCheckBox1.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jCheckBox1.setText("Show Deleted Items");
        jCheckBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox1ActionPerformed(evt);
            }
        });

        jButton10.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jButton10.setText("Restore Product");
        jButton10.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton10ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 265, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(314, 314, 314)
                        .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 297, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 12, Short.MAX_VALUE)
                        .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(52, 52, 52))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(25, 25, 25)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel5)
                                    .addComponent(jLabel6)
                                    .addComponent(jLabel2)
                                    .addComponent(jLabel10)
                                    .addComponent(jLabel13))
                                .addGap(29, 29, 29)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addComponent(jComboBox3, javax.swing.GroupLayout.Alignment.LEADING, 0, 261, Short.MAX_VALUE)
                                    .addComponent(jComboBox1, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(jTextField1, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jComboBox2, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(jTextField7)))
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jLabel3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jTextField2)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel7)
                                    .addComponent(jLabel4)
                                    .addComponent(jLabel8)
                                    .addComponent(jLabel17))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addComponent(jTextField4, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                                    .addComponent(jTextField5, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                                    .addComponent(jTextField3, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                                    .addComponent(jTextField10, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jButton8, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(jTextField9, javax.swing.GroupLayout.Alignment.LEADING)))
                            .addComponent(jLabel16))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jCheckBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 203, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(26, 26, 26)
                                .addComponent(jButton10, javax.swing.GroupLayout.PREFERRED_SIZE, 194, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addComponent(jButton3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jButton2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jButton1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jButton5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addComponent(jButton7, javax.swing.GroupLayout.PREFERRED_SIZE, 324, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 1209, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
            .addGroup(layout.createSequentialGroup()
                .addGap(33, 33, 33)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, 769, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(34, 34, 34)
                        .addComponent(jButton4, javax.swing.GroupLayout.PREFERRED_SIZE, 242, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(35, 35, 35)
                        .addComponent(jButton9))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jButton6)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 1028, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel1)
                            .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(32, 32, 32)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel2)
                            .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel4)
                            .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton2))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(27, 27, 27)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jTextField4, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel7)
                                    .addComponent(jButton3)))
                            .addGroup(layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel3)
                                    .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(27, 27, 27)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jLabel8)
                                            .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGap(39, 39, 39)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jLabel17)
                                            .addComponent(jTextField10, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(18, 18, 18)
                                        .addComponent(jButton1)
                                        .addGap(18, 18, 18)
                                        .addComponent(jButton5)
                                        .addGap(31, 31, 31)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jButton8)
                                            .addComponent(jCheckBox1)
                                            .addComponent(jButton10))))
                                .addGap(18, 18, 18)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jTextField9, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jButton7)))
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jLabel10)
                                            .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, 29, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGap(29, 29, 29)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                    .addGroup(layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jLabel6)
                                            .addComponent(jComboBox2, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGap(23, 23, 23)))
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel13)
                                    .addComponent(jComboBox3, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel16))))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 108, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton9)))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(jButton4, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(40, 40, 40)
                        .addComponent(jButton6))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 107, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(28, 28, 28))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents
//back button
    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        if (scannerDispatcher != null) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(scannerDispatcher);
            System.out.println("Scanner Dispatcher Removed on Back!");
        }

        // 2. Stop Timer
        if (scanEndTimer != null && scanEndTimer.isRunning()) {
            scanEndTimer.stop();
        }
        sendSummaryEmail();
        this.dispose();

        // --- Check session validity ---
        if (SessionData.userType == null || SessionData.userType.trim().isEmpty()) {
            javax.swing.JOptionPane.showMessageDialog(this,
                    "Session expired or user type not set! Please log in again.");
            new signin().setVisible(true);
            return;
        }

        // --- Redirect based on user type ---
        switch (SessionData.userType.trim().toLowerCase()) {
            case "admin":
                new Dashboard().setVisible(true);
                break;
            case "cashier":
            case "technician":
                new Home(SessionData.userEmail, SessionData.firstName, SessionData.lastName).setVisible(true);
                break;
            default:
                javax.swing.JOptionPane.showMessageDialog(this,
                        "Unknown user type! Please log in again.");
                new signin().setVisible(true);
                break;
        }
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton8ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton8ActionPerformed
        String category = jTextField10.getText().trim();

        if (category.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please Enter Category Name", "warning", JOptionPane.WARNING_MESSAGE);
            jTextField10.grabFocus();
        } else {
            try {

                ResultSet resultset = MySQL2.executesearch("SELECT * FROM `category` WHERE `category_name`='" + category + "'");

                if (resultset.next()) {
                    JOptionPane.showMessageDialog(this, "Category Already Added", "warning", JOptionPane.WARNING_MESSAGE);
                } else {

                    if (jComboBox1.getSelectedIndex() == 0) {
                        //select
                        MySQL2.executeIUD("INSERT INTO `category`(`category_name`) VALUES ('" + category + "')");
                        JOptionPane.showMessageDialog(this, "New Category Added", "warning", JOptionPane.WARNING_MESSAGE);
                    } else {
                        int showConfirm = JOptionPane.showConfirmDialog(this, "Do you want to Update Category", "Update", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);

                        if (showConfirm == JOptionPane.YES_OPTION) {
                            MySQL2.executeIUD("UPDATE `category` SET `category_name`='" + category + "' WHERE `category_name`='" + String.valueOf(jComboBox1.getSelectedItem()) + "'");
                            JOptionPane.showMessageDialog(this, "Category Update", "Success", JOptionPane.INFORMATION_MESSAGE);
                        }

                    }

                    loadBrand();
                    loadcategory();
                    jTextField2.setText("");
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        //resetProductUI();
        jTextField10.setText(" ");
    }//GEN-LAST:event_jButton8ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        String brand = jTextField9.getText().trim();
        String model = jTextField4.getText().trim();

        if (brand.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a Brand Name", "Warning", JOptionPane.WARNING_MESSAGE);
            jTextField9.grabFocus();
        } else if (model.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a Model Name", "Warning", JOptionPane.WARNING_MESSAGE);
            jTextField4.grabFocus();
        } else {
            try {
                // Check for duplicates
                ResultSet resultset = MySQL2.executesearch(
                        "SELECT * FROM `brand` WHERE `brandname`='" + brand + "' AND `model`='" + model + "'"
                );

                if (resultset.next()) {
                    JOptionPane.showMessageDialog(this, "This Brand and Model already exist.", "Warning", JOptionPane.WARNING_MESSAGE);
                } else {
                    if (jComboBox2.getSelectedIndex() == 0) {
                        // Add new brand
                        MySQL2.executeIUD("INSERT INTO `brand`(`brandname`, `model`) VALUES ('" + brand + "', '" + model + "')");
                        JOptionPane.showMessageDialog(this, "New Brand Added Successfully", "Success", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        // Update selected brand
                        int showConfirm = JOptionPane.showConfirmDialog(this, "Do you want to update this Brand?", "Update", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
                        if (showConfirm == JOptionPane.YES_OPTION) {
                            MySQL2.executeIUD("UPDATE `brand` SET `brandname`='" + brand + "', `model`='" + model + "' WHERE `brandname`='" + String.valueOf(jComboBox2.getSelectedItem()) + "'");
                            JOptionPane.showMessageDialog(this, "Brand Updated Successfully", "Success", JOptionPane.INFORMATION_MESSAGE);
                        }
                    }

                    loadBrand();
                    loadmodels();
                    jTextField2.setText("");

                }

            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error occurred while saving brand data:\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
        jTextField4.setText("");
        jTextField9.setText("");

    }//GEN-LAST:event_jButton7ActionPerformed


    private void jTable1MouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jTable1MouseClicked
        int row = jTable1.getSelectedRow();

        if (evt.getClickCount() == 1) {

            jTextField1.setText(String.valueOf(jTable1.getValueAt(row, 0)));
            jTextField1.setEditable(false);
            jTextField2.setText(String.valueOf(jTable1.getValueAt(row, 1)));
            jTextField7.setText(String.valueOf(jTable1.getValueAt(row, 7)));
            jComboBox1.setSelectedItem(String.valueOf(jTable1.getValueAt(row, 2)));
            jComboBox2.setSelectedItem(String.valueOf(jTable1.getValueAt(row, 3)));
            jComboBox3.setSelectedItem(String.valueOf(jTable1.getValueAt(row, 5)));
            jTextField3.setText(String.valueOf(jTable1.getValueAt(row, 4)));
            jTextField3.setEditable(false);
            jTextField4.setEditable(false);
            jTextField5.setText(String.valueOf(jTable1.getValueAt(row, 6)));
            jButton2.setEnabled(false);
            jTextField10.setEnabled(false);
            jTextField9.setEnabled(false);
            jButton7.setEnabled(false);
            jButton8.setEnabled(false);
        }
        //loadProducts();

        if (evt.getClickCount() == 2) {
            if (invoice != null && row != -1) {

                invoice.getjTextField6().setText(String.valueOf(jTable1.getValueAt(row, 0)));
                invoice.getjLabel14().setText(String.valueOf(jTable1.getValueAt(row, 3)));
                invoice.getjLabel15().setText(String.valueOf(jTable1.getValueAt(row, 1)));
                invoice.getjTextField5().setText(String.valueOf(jTable1.getValueAt(row, 7)));
                invoice.getjtextfield1().setText(String.valueOf(jTable1.getValueAt(row, 6)));
                invoice.getjFormattedTextField1().grabFocus();
                this.dispose();
            }
        }

        if (evt.getClickCount() == 2) {
            if (RepairBill != null && row != -1) {

                RepairBill.getjTextField6().setText(String.valueOf(jTable1.getValueAt(row, 0)));
                RepairBill.gejJTextField5().setText(String.valueOf(jTable1.getValueAt(row, 7)));
                RepairBill.getjLabel29().setText(String.valueOf(jTable1.getValueAt(row, 3)));
                RepairBill.getjLabel15().setText(String.valueOf(jTable1.getValueAt(row, 1)));
                RepairBill.getjtextfield1().setText(String.valueOf(jTable1.getValueAt(row, 6)));
                RepairBill.getjFormattedTextField1().grabFocus();
                this.dispose();
            }
        }


    }//GEN-LAST:event_jTable1MouseClicked

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        String id = jTextField1.getText().trim();
        String brand = String.valueOf(jComboBox2.getSelectedItem());
        String category = String.valueOf(jComboBox1.getSelectedItem());
        String model = String.valueOf(jComboBox3.getSelectedItem());
        String name = jTextField2.getText().trim();
        String barcode = jTextField3.getText().trim();
        String qty = jTextField5.getText().trim();
        String sellingprice = jTextField7.getText().trim();
        if (barcode.isEmpty()) {
            barcode = String.valueOf(System.currentTimeMillis());
            jTextField3.setText(barcode);
        }
        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please Enter Product ID.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (brand.equals("Select")) {
            JOptionPane.showMessageDialog(this, "Please Select a Brand.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (category.equals("Select")) {
            JOptionPane.showMessageDialog(this, "Please Select a Category.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (model.equals("Select")) {
            JOptionPane.showMessageDialog(this, "Please Select a Model.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (qty.isEmpty() || !qty.matches("\\d+")) {
            JOptionPane.showMessageDialog(this, "Please Enter Quantity.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (sellingprice.isEmpty() || !sellingprice.matches("\\d+(\\.\\d+)?")) {
            JOptionPane.showMessageDialog(this, "Please Enter valid Selling Price.", "warning", JOptionPane.WARNING_MESSAGE);
        } else if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please Enter Product Name.", "warning", JOptionPane.WARNING_MESSAGE);
        } else {

            try {

                ResultSet resultset = MySQL2.executesearch("SELECT * FROM `stock` WHERE `product_id`='" + id + "' OR (`productname`='" + name + "' AND `barcode_no`='" + barcode + "')");

                if (resultset.next()) {
                    JOptionPane.showMessageDialog(this, "Product ID or Barcode already exists!", "warning", JOptionPane.WARNING_MESSAGE);
                } else {
                    MySQL2.executeIUD("INSERT INTO `stock`(`product_id`,`qty`,`barcode_no`,`selling_price`,`category_category_id`,`brand_brand_id`,`productname`) "
                            + "VALUES ('" + id + "','" + qty + "','" + barcode + "','" + sellingprice + "','" + categoryMap.get(category) + "','" + brandMap.get(brand) + "','" + name + "') ");

                    generateProductBarcode(id, name, category, brand, model, sellingprice, qty);

                    JOptionPane.showMessageDialog(this, "New Product Added Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

                    logChange("ADDED", "ID: " + id + "\nName: " + name + "\nQty: " + qty + "\nPrice: " + sellingprice);
                    loadProducts();
                    resetProductUI();
                }

            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error adding product: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);

            }

        }
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed

        resetProductUI();

    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        String id = jTextField1.getText().trim();
        String brand = String.valueOf(jComboBox2.getSelectedItem());
        String category = String.valueOf(jComboBox1.getSelectedItem());
        String model = String.valueOf(jComboBox3.getSelectedItem());
        String name = jTextField2.getText().trim();
        String barcode = jTextField3.getText().trim();
        String qty = jTextField5.getText().trim();
        String sellingprice = jTextField7.getText().trim();

        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select a product from table to update!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter Product Name!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else if (qty.isEmpty() || !qty.matches("\\d+")) {
            JOptionPane.showMessageDialog(this, "Please enter valid Quantity!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else if (sellingprice.isEmpty() || !sellingprice.matches("\\d+(\\.\\d+)?")) {
            JOptionPane.showMessageDialog(this, "Please enter valid Selling Price!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else {
            try {
                MySQL2.executeIUD("UPDATE stock SET productname='" + name + "', qty='" + qty + "', selling_price='" + sellingprice
                        + "', category_category_id='" + categoryMap.get(category) + "', brand_brand_id='" + brandMap.get(brand)
                        + "' WHERE product_id='" + id + "'");
                JOptionPane.showMessageDialog(this, "Product Updated Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

                logChange("UPDATED", "ID: " + id + "\nName: " + name + "\nNew Qty: " + qty + "\nNew Price: " + sellingprice);
                loadProducts();
                resetProductUI();
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error updating product: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

    }//GEN-LAST:event_jButton3ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed

        String id = jTextField1.getText().trim();

        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select a product from table to delete!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else {
            int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to delete this product?", "Confirm Delete", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                try {

                    MySQL2.executeIUD("UPDATE `stock` SET `status`='0' WHERE `product_id`='" + id + "'");
                    JOptionPane.showMessageDialog(this, "Product Deleted Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
                    logChange("DELETED", "Product ID: " + id);
                    loadProducts();
                    resetProductUI();
                } catch (Exception e) {
                    e.printStackTrace();
                    JOptionPane.showMessageDialog(this, "Error deleting product: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }//GEN-LAST:event_jButton5ActionPerformed


    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        advancedSearch();
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton9ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton9ActionPerformed
        jTextField8.setText(" ");
        resetProductUI();
        DefaultTableModel model1 = (DefaultTableModel) jTable2.getModel();
        model1.setRowCount(0);

    }//GEN-LAST:event_jButton9ActionPerformed

    private void jTable2MouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jTable2MouseClicked
        if (evt.getClickCount() == 2) {
            int row = jTable2.getSelectedRow();

            if (row != -1) {

                jTextField1.setText(String.valueOf(jTable2.getValueAt(row, 0)));
                jTextField2.setText(String.valueOf(jTable2.getValueAt(row, 1)));
                jComboBox1.setSelectedItem(String.valueOf(jTable2.getValueAt(row, 2)));
                jComboBox2.setSelectedItem(String.valueOf(jTable2.getValueAt(row, 3)));
                jComboBox3.setSelectedItem(String.valueOf(jTable2.getValueAt(row, 4)));
                jTextField3.setText(String.valueOf(jTable2.getValueAt(row, 5)));
                jTextField5.setText(String.valueOf(jTable2.getValueAt(row, 6)));
                jTextField7.setText(String.valueOf(jTable2.getValueAt(row, 7)));

                jTextField1.setEditable(false);
                jTextField3.setEditable(false);

                jButton2.setEnabled(false);

                jTextField10.setEnabled(false);
                jTextField9.setEnabled(false);
                jButton7.setEnabled(false);
                jButton8.setEnabled(false);
            }
        }
    }//GEN-LAST:event_jTable2MouseClicked

    private void jCheckBox1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox1ActionPerformed
        loadProducts();
    }//GEN-LAST:event_jCheckBox1ActionPerformed

    private void jButton10ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton10ActionPerformed
        String id = jTextField1.getText().trim();

        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select a product to restore!", "Warning", JOptionPane.WARNING_MESSAGE);
        } else {
            int confirm = JOptionPane.showConfirmDialog(this, "Do you want to restore this product?", "Confirm Restore", JOptionPane.YES_NO_OPTION);

            if (confirm == JOptionPane.YES_OPTION) {
                try {

                    MySQL2.executeIUD("UPDATE `stock` SET `status`='1' WHERE `product_id`='" + id + "'");

                    JOptionPane.showMessageDialog(this, "Product Restored Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
                    jCheckBox1.setSelected(false);
                    loadProducts();

                    resetProductUI();

                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }//GEN-LAST:event_jButton10ActionPerformed

    private void jTextField3KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_jTextField3KeyReleased
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            String barcode = jTextField3.getText().trim();
            handleScannedInventoryItem(barcode);
        }
    }//GEN-LAST:event_jTextField3KeyReleased

    private void advancedSearch() {

        String category = String.valueOf(jComboBox1.getSelectedItem());
        String brand = String.valueOf(jComboBox2.getSelectedItem());
        String model = String.valueOf(jComboBox3.getSelectedItem());
        String keyword = jTextField8.getText().trim();

        StringBuilder query = new StringBuilder("SELECT stock.product_id, stock.productname, "
                + "category.category_name, brand.brandname, brand.model, "
                + "stock.barcode_no, stock.qty, stock.selling_price "
                + "FROM stock "
                + "INNER JOIN brand ON stock.brand_brand_id = brand.brand_id "
                + "INNER JOIN category ON stock.category_category_id = category.category_id "
                + "WHERE stock.status = '1' ");

        // Apply filters
        if (!category.equals("Select")) {
            query.append("AND category.category_name='").append(category).append("' ");
        }
        if (!brand.equals("Select")) {
            query.append("AND brand.brandname='").append(brand).append("' ");
        }
        if (!model.equals("Select")) {
            query.append("AND brand.model='").append(model).append("' ");
        }

        // Keyword search
        if (!keyword.isEmpty()) {
            query.append("AND (LOWER(stock.product_id) LIKE LOWER('%").append(keyword).append("%') ")
                    .append("OR LOWER(stock.productname) LIKE LOWER('%").append(keyword).append("%') ")
                    .append("OR LOWER(stock.barcode_no) LIKE LOWER('%").append(keyword).append("%') ")
                    .append("OR CAST(stock.qty AS CHAR) LIKE '%").append(keyword).append("%' ")
                    .append("OR CAST(stock.selling_price AS CHAR) LIKE '%").append(keyword).append("%' ")
                    .append("OR LOWER(brand.brandname) LIKE LOWER('%").append(keyword).append("%') ")
                    .append("OR LOWER(brand.model) LIKE LOWER('%").append(keyword).append("%') ")
                    .append("OR LOWER(category.category_name) LIKE LOWER('%").append(keyword).append("%')) ");
        }

        try {
            ResultSet rs = MySQL2.executesearch(query.toString());
            DefaultTableModel modelTable = (DefaultTableModel) jTable2.getModel();
            modelTable.setRowCount(0); // clear existing rows

            boolean found = false;
            while (rs.next()) {
                Vector<Object> row = new Vector<>();
                row.add(rs.getString("product_id"));
                row.add(rs.getString("productname"));
                row.add(rs.getString("category_name"));
                row.add(rs.getString("brandname"));
                row.add(rs.getString("model"));
                row.add(rs.getString("barcode_no"));
                row.add(rs.getString("qty"));
                row.add(rs.getString("selling_price"));

                modelTable.addRow(row);
                found = true;
            }

            if (!found) {
                JOptionPane.showMessageDialog(this, "No results found.", "Search Result", JOptionPane.INFORMATION_MESSAGE);
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error in advanced search: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void logChange(String action, String details) {
        String time = new java.text.SimpleDateFormat("HH:mm:ss").format(new Date());
        stockChangesLog.append("⏰ ").append(time).append(" - [").append(action).append("] \n")
                .append(details).append("\n--------------------------------\n");
    }

    private void sendSummaryEmail() {

        if (stockChangesLog.length() == 0) {
            return;
        }

        new Thread(() -> {
            try {

                String adminEmail = "";
                ResultSet rs = MySQL2.executesearch("SELECT email FROM employee INNER JOIN employee_type ON employee.employee_type_id = employee_type.id WHERE employee_type.name = 'Admin' LIMIT 1");
                if (rs.next()) {
                    adminEmail = rs.getString("email");
                } else {
                    return;
                }

                final String toEmail = adminEmail;
                final String from = "your@gmail.com";
                final String appPassword = "app password";

                String subject = "📦 Stock Activity Summary Report";
                String body = "Dear Admin,\n\nThe following changes were made to the Inventory recently:\n\n"
                        + stockChangesLog.toString()
                        + "\n- Isuru Mobile Inventory System";

                java.util.Properties props = new java.util.Properties();
                props.put("mail.smtp.auth", "true");
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.host", "smtp.gmail.com");
                props.put("mail.smtp.port", "587");
                props.put("mail.smtp.ssl.trust", "smtp.gmail.com");
                props.put("mail.smtp.ssl.protocols", "TLSv1.2");

                jakarta.mail.Session session = jakarta.mail.Session.getInstance(props, new jakarta.mail.Authenticator() {
                    @Override
                    protected jakarta.mail.PasswordAuthentication getPasswordAuthentication() {
                        return new jakarta.mail.PasswordAuthentication(from, appPassword);
                    }
                });

                jakarta.mail.Message message = new jakarta.mail.internet.MimeMessage(session);
                message.setFrom(new jakarta.mail.internet.InternetAddress(from));
                message.setRecipients(jakarta.mail.Message.RecipientType.TO, jakarta.mail.internet.InternetAddress.parse(toEmail));
                message.setSubject(subject);
                message.setText(body);

                jakarta.mail.Transport.send(message);
                System.out.println("✅ Summary Stock Email sent to Admin");

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    public static void main(String args[]) {
        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton10;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private javax.swing.JButton jButton8;
    private javax.swing.JButton jButton9;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JComboBox<String> jComboBox1;
    private javax.swing.JComboBox<String> jComboBox2;
    private javax.swing.JComboBox<String> jComboBox3;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel16;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JTable jTable1;
    private javax.swing.JTable jTable2;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField10;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField4;
    private javax.swing.JTextField jTextField5;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    private javax.swing.JTextField jTextField9;
    // End of variables declaration//GEN-END:variables

    private void resetProductUI() {
        jTextField1.setText("");
        jTextField2.setText("");
        jTextField3.setText("");
        jTextField4.setText("");
        jTextField5.setText("");
        jTextField10.setText("");
        jTextField7.setText("");
        jTextField9.setText("");
        jTextField8.setText("");
        jTable1.clearSelection();
        jTable2.clearSelection();
        jTextField1.grabFocus();
        jComboBox1.setSelectedIndex(0);
        jComboBox2.setSelectedIndex(0);
        jComboBox3.setSelectedIndex(0);

        DefaultTableModel model = (DefaultTableModel) jTable2.getModel();
        model.setRowCount(0);
        jTextField1.setEditable(true);
        jTextField3.setEditable(true);
        jTextField4.setEditable(true);
        jTextField10.setEnabled(true);
        jTextField9.setEnabled(true);

        jButton7.setEnabled(true);
        jButton8.setEnabled(true);
        jButton2.setEnabled(true);
        jButton3.setEnabled(true);
    }

}

package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.draw.LineSeparator;
import java.awt.Desktop;
import java.awt.KeyEventDispatcher;
import java.awt.print.PrinterJob;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import modle.MySQL2;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;

public class Repair_Bill extends javax.swing.JFrame {

    HashMap<String, String> repairstatusMap = new HashMap<>();
    HashMap<String, RepairItem> repairItemMap = new HashMap<>();
    StringBuilder repairBarcodeBuffer = new StringBuilder();
    long lastKeyTime = 0;
    javax.swing.Timer globalScanTimer;
    boolean isScannerInput = false;
    private KeyEventDispatcher scannerDispatcher;

    private String employeeEmail;
    private String employeeFname;
    private String repairstatus;

    private void currentDateTime() {
        java.util.Date d = new java.util.Date();
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
        jTextField7.setText(df.format(d));

        SimpleDateFormat tf = new SimpleDateFormat("HH:mm:ss");
        jTextField8.setText(tf.format(d));
    }

    private void generateRepairID() {
        Long id = System.currentTimeMillis();
        repairNumberField.setText(String.valueOf(id));
    }

    public Repair_Bill(String empEmail, String fname) {
        initComponents();

        globalScanTimer = new javax.swing.Timer(200, new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                globalScanTimer.stop();
                String scannedBarcode = repairBarcodeBuffer.toString().trim();

                if (isScannerInput && scannedBarcode.length() > 0) {
                    System.out.println("Processing (Timer): " + scannedBarcode);
                    removeLeakedInput(scannedBarcode);
                    loadRepairProductByBarcode(scannedBarcode);
                }

                repairBarcodeBuffer.setLength(0);
                isScannerInput = false;
            }
        });
        globalScanTimer.setRepeats(false);

        // --- GLOBAL KEY LISTENER (FIXED) ---
        // 1. Remove old listener if exists (safety check)
        if (this.scannerDispatcher != null) {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this.scannerDispatcher);
        }

        // 2. Create new Listener
        this.scannerDispatcher = new java.awt.KeyEventDispatcher() {
            @Override
            public boolean dispatchKeyEvent(java.awt.event.KeyEvent e) {

                if (e.getID() == java.awt.event.KeyEvent.KEY_TYPED) {
                    char c = e.getKeyChar();
                    long currentTime = System.currentTimeMillis();
                    long timeDiff = currentTime - lastKeyTime;
                    lastKeyTime = currentTime;

                    globalScanTimer.restart();

                    if (timeDiff > 75) {
                        // Manual Typing
                        repairBarcodeBuffer.setLength(0);
                        isScannerInput = false;
                        repairBarcodeBuffer.append(c);
                        return false;
                    } else {
                        // Scanner
                        isScannerInput = true;
                        repairBarcodeBuffer.append(c);
                        e.consume();
                        return true;
                    }
                }

                // Enter Key Logic
                if (e.getID() == java.awt.event.KeyEvent.KEY_RELEASED
                        && (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER)) {

                    if (repairBarcodeBuffer.length() > 0 && isScannerInput) {
                        globalScanTimer.stop();
                        String scannedBarcode = repairBarcodeBuffer.toString().trim();

                        System.out.println("Processing (Enter): " + scannedBarcode);

                        removeLeakedInput(scannedBarcode);
                        loadRepairProductByBarcode(scannedBarcode);

                        repairBarcodeBuffer.setLength(0);
                        e.consume();
                        return true;
                    }
                }
                return false;
            }
        };

        // 3. Add Listener
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this.scannerDispatcher);

        // 4. Cleanup on Window Close (X button)
        this.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (scannerDispatcher != null) {
                    java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(scannerDispatcher);
                }
            }
        });

        generateRepairID();
        currentDateTime();
        loadRepairstatus();
        autoDeleteOldrepairbills();
        startAutoDeleteTimer();

        this.employeeEmail = empEmail;
        this.employeeFname = fname;

        tecLable.setEnabled(false);
        jTextField3.setEditable(false);
        repairNumberField.setEditable(false);

        if (empEmail != null) {
            tecLable.setText(empEmail);
        } else {
            tecLable.setText(signin.getEmployeeEmail());
        }

        if (fname != null) {
            jTextField3.setText(fname);
        } else {
            jTextField3.setText(signin.getEmployeefname());
        }

        totalField.setValue(0);
        discountField.setValue(0);
        paymentField.setValue(0);
        balanceField.setValue(0);
        totalField.setText("0");
        discountField.setText("0");
        paymentField.setText("0");
        balanceField.setText("0");
        netTotalField.setText(" ");

    }

    private void loadRepairProductByBarcode(String barcode) {
        barcode = barcode.trim();
        if (barcode.isEmpty()) {
            return;
        }

        try {
            // LEFT JOIN use කරලා Query එක ගහනවා (Brand නැති වුනත් Product එන්න)
            String query = "SELECT stock.product_id, stock.productname, brand.brandname, stock.selling_price, stock.qty "
                    + "FROM stock "
                    + "LEFT JOIN brand ON stock.brand_brand_id = brand.brand_id "
                    + "WHERE (stock.barcode_no = '" + barcode + "' OR stock.product_id = '" + barcode + "') "
                    + "AND stock.status = '1'";

            ResultSet rs = MySQL2.executesearch(query);

            if (rs.next()) {
                // කලින් තිබුණ දේවල් Clear කරනවා
                jTextField6.setText("");

                // 1. Stock ID
                jTextField6.setText(rs.getString("product_id"));

                // 2. Brand Name
                String brand = rs.getString("brandname");
                jLabel29.setText(brand != null ? brand : "Unknown Brand");

                // 3. Product Name
                jLabel15.setText(rs.getString("productname"));

                // 4. Selling Price
                jTextField5.setText(rs.getString("selling_price"));

                // 5. Quantity In Stock
                jTextField1.setText(rs.getString("qty"));

                // === Focus to Quantity ===
                jFormattedTextField1.setValue(1);
                jFormattedTextField1.grabFocus();
                jFormattedTextField1.selectAll();

                System.out.println("Repair Product Loaded: " + rs.getString("productname"));

            } else {
                java.awt.Toolkit.getDefaultToolkit().beep();
                JOptionPane.showMessageDialog(this, "Product not found or out of stock!", "Not Found", JOptionPane.WARNING_MESSAGE);
                jTextField6.setText("");
                jTextField6.grabFocus();
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading product: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void removeLeakedInput(String barcode) {
        java.awt.Component focusOwner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

        if (focusOwner instanceof javax.swing.text.JTextComponent) {
            javax.swing.text.JTextComponent field = (javax.swing.text.JTextComponent) focusOwner;
            String text = field.getText();

            if (barcode.length() > 0 && text.length() > 0) {
                String firstChar = barcode.substring(0, 1);
                // බාර්කෝඩ් එකේ මුල් අකුර Text Field එකේ අන්තිමට තියෙනවා නම් මකනවා
                if (text.endsWith(firstChar)) {
                    field.setText(text.substring(0, text.length() - 1));
                }
            }
        }
    }

    private boolean isNumeric(String text) {
        return Pattern.matches("\\d+(\\.\\d+)?", text);
    }

    private boolean isValidMobile(String mobile) {
        return Pattern.matches("^0\\d{9}$", mobile); // Sri Lanka mobile validation (10 digits)
    }

    private boolean isPositive(String number) {
        try {
            return Double.parseDouble(number) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isQtyAvailable(String stockId, String qty) {
        try {
            ResultSet rs = MySQL2.executesearch("SELECT qty FROM stock WHERE product_id='" + stockId + "'");
            if (rs.next()) {
                double available = rs.getDouble("qty");
                return Double.parseDouble(qty) <= available;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    private void loadRepairstatus() {
        try {
            Vector<String> vector = new Vector<>();
            vector.add("Select");

            Set<String> uniqueProducts = new HashSet<>();

            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `repair_status`");

            while (resultset.next()) {
                String type = resultset.getString("status_type");
                String Id = resultset.getString("id");

                if (uniqueProducts.add(type)) {
                    vector.add(type);
                    repairstatusMap.put(type, Id);
                }
            }

            jComboBox1.setModel(new DefaultComboBoxModel<>(vector));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadrepairItem() {
        DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
        model.setRowCount(0);

        total = 0;

        for (RepairItem repairiIem : repairItemMap.values()) {
            Vector<String> vector = new Vector<>();
            vector.add(repairiIem.getRepairIDNumber());
            vector.add(repairiIem.getCustomername());
            vector.add(repairiIem.getCustomermobile());
            vector.add(repairiIem.getIminumber());
            vector.add(repairiIem.getDevicedetails());
            vector.add(repairiIem.getReceivedate());
            vector.add(repairiIem.getStockId());
            vector.add(repairiIem.getName());
            vector.add(repairiIem.getBrand());
            vector.add(repairiIem.getQty());
            vector.add(repairiIem.getSellingPrice());
            vector.add(repairiIem.getRepairdetails());
            vector.add(repairiIem.getWarrantyperiod());
            vector.add(repairiIem.getReturndate());

            double itemTotal = Double.parseDouble(repairiIem.getQty()) * Double.parseDouble(repairiIem.getSellingPrice());
            total += itemTotal;
            vector.add(String.valueOf(itemTotal));
            model.addRow(vector);
        }
        totalField.setText(String.valueOf(total));
        calculate();
    }

    //stockid
    public JTextField getjTextField6() {
        return jTextField6;
    }

    //brand name
    public JLabel getjLabel29() {
        return jLabel29;
    }

    //product name
    public JLabel getjLabel15() {
        return jLabel15;
    }

    public JTextField getjtextfield1() {
        return jTextField1;
    }

    public JFormattedTextField getjFormattedTextField1() {
        return jFormattedTextField1;
    }

    public JTextField getrepairNumberField() {
        return repairNumberField;
    }

    public JTextField getfn() {
        return fn;
    }

    public JTextField getCustomermobile() {
        return customerMobileField;
    }

    public JTextField gejJTextField5() {
        return jTextField5;
    }

    public JTextArea getjTextArea1() {
        return jTextArea1;
    }

    public JTextField getjTextField4() {
        return jTextField4;
    }

    public JTextArea getjTextArea2() {
        return jTextArea2;
    }

    public JTextField getln1() {
        return ln1;
    }

    public JComboBox getjComboBox1() {
        return jComboBox1;
    }

    private double total = 0;
    private double discount = 0;
    private double payment = 0;
    private double balance = 0;

    private void calculate() {

        try {
            total = Double.parseDouble(totalField.getText());
            discount = discountField.getText().isEmpty() ? 0 : Double.parseDouble(discountField.getText());
            payment = paymentField.getText().isEmpty() ? 0 : Double.parseDouble(paymentField.getText());

            if (discount < 0 || discount > total) {
                JOptionPane.showMessageDialog(this, "Discount cannot be negative or exceed total.", "Invalid Discount", JOptionPane.WARNING_MESSAGE);
                discount = 0;
                discountField.setText("0");
            }

            double netTotal = total - discount;
            balance = payment - netTotal;

            printInvoiceButton1.setEnabled(balance >= 0);
            balanceField.setText(String.format("%.2f", balance));

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Invalid numeric input detected.", "Error", JOptionPane.ERROR_MESSAGE);
        }

        if (discountField.getText().isEmpty()) {
            discount = 0;
        } else {
            discount = Double.parseDouble(discountField.getText());
        }

        if (paymentField.getText().isEmpty()) {
            payment = 0;
        } else {
            payment = Double.parseDouble(paymentField.getText());
        }

        total = Double.parseDouble(totalField.getText());

        total -= discount;

        if (total < 0) {
            //error
        } else {
            //discount ok
        }

        balance = payment - total;

        if (balance < 0) {
            printInvoiceButton1.setEnabled(false);
        } else {
            printInvoiceButton1.setEnabled(true);
        }

        balanceField.setText(String.valueOf(balance));

    }

    private void calculateNetTotal() {
        try {
            double total = 0.0;
            double discount = 0.0;

            if (!totalField.getText().trim().isEmpty()) {
                total = Double.parseDouble(totalField.getText().trim());
            }

            if (!discountField.getText().trim().isEmpty()) {
                discount = Double.parseDouble(discountField.getText().trim());
            }

            double netTotal = total - discount;
            netTotalField.setText(String.format("%.2f", netTotal));

        } catch (NumberFormatException e) {
            netTotalField.setText("0.00");
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        tecLable = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        repairNumberField = new javax.swing.JTextField();
        jLabel5 = new javax.swing.JLabel();
        customerMobileField = new javax.swing.JTextField();
        jTextField3 = new javax.swing.JTextField();
        jButton2 = new javax.swing.JButton();
        jLabel26 = new javax.swing.JLabel();
        fn = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jTextField7 = new javax.swing.JTextField();
        jTextField8 = new javax.swing.JTextField();
        jLabel16 = new javax.swing.JLabel();
        jScrollPane2 = new javax.swing.JScrollPane();
        jTextArea1 = new javax.swing.JTextArea();
        jButton3 = new javax.swing.JButton();
        jLabel6 = new javax.swing.JLabel();
        jScrollPane3 = new javax.swing.JScrollPane();
        jTextArea2 = new javax.swing.JTextArea();
        jLabel23 = new javax.swing.JLabel();
        ln1 = new javax.swing.JTextField();
        jLabel25 = new javax.swing.JLabel();
        jLabel28 = new javax.swing.JLabel();
        jLabel12 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jFormattedTextField1 = new javax.swing.JFormattedTextField();
        jLabel20 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jLabel7 = new javax.swing.JLabel();
        jTextField4 = new javax.swing.JTextField();
        jLabel9 = new javax.swing.JLabel();
        jComboBox1 = new javax.swing.JComboBox<>();
        jLabel13 = new javax.swing.JLabel();
        jTextField5 = new javax.swing.JTextField();
        jLabel15 = new javax.swing.JLabel();
        jButton4 = new javax.swing.JButton();
        jLabel17 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        jLabel29 = new javax.swing.JLabel();
        jTextField6 = new javax.swing.JTextField();
        jDateChooser1 = new com.toedter.calendar.JDateChooser();
        jDateChooser2 = new com.toedter.calendar.JDateChooser();
        jPanel2 = new javax.swing.JPanel();
        jPanel3 = new javax.swing.JPanel();
        jLabel18 = new javax.swing.JLabel();
        jLabel19 = new javax.swing.JLabel();
        totalField = new javax.swing.JFormattedTextField();
        discountField = new javax.swing.JFormattedTextField();
        paymentField = new javax.swing.JFormattedTextField();
        balanceField = new javax.swing.JFormattedTextField();
        jLabel21 = new javax.swing.JLabel();
        jLabel22 = new javax.swing.JLabel();
        printInvoiceButton1 = new javax.swing.JButton();
        jLabel24 = new javax.swing.JLabel();
        werrantystart = new javax.swing.JFormattedTextField();
        jLabel27 = new javax.swing.JLabel();
        netTotalField = new javax.swing.JFormattedTextField();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jButton1 = new javax.swing.JButton();
        jTextField2 = new javax.swing.JTextField();
        jButton5 = new javax.swing.JButton();
        jButton6 = new javax.swing.JButton();
        jDateChooserFrom = new com.toedter.calendar.JDateChooser();
        jDateChooserTo = new com.toedter.calendar.JDateChooser();
        jButton7 = new javax.swing.JButton();
        jScrollPane4 = new javax.swing.JScrollPane();
        repairSearchTable = new javax.swing.JTable();
        jButton8 = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Repaie Bill");
        setResizable(false);

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));
        jPanel1.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jLabel1.setFont(new java.awt.Font("Gadugi", 1, 30)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-broken-phone-64.png"))); // NOI18N
        jLabel1.setText("Repair Bill");
        jPanel1.add(jLabel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 230, -1));

        jLabel3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel3.setText("Technician");
        jPanel1.add(jLabel3, new org.netbeans.lib.awtextra.AbsoluteConstraints(220, 10, -1, 35));

        tecLable.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        tecLable.setText("TECHNICIAN EMAIL");
        jPanel1.add(tecLable, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 10, 180, 35));

        jLabel2.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel2.setText("Repair ID");
        jPanel1.add(jLabel2, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 70, -1, -1));

        repairNumberField.setEditable(false);
        repairNumberField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(repairNumberField, new org.netbeans.lib.awtextra.AbsoluteConstraints(100, 70, 290, 25));

        jLabel5.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel5.setText("Customer Name");
        jPanel1.add(jLabel5, new org.netbeans.lib.awtextra.AbsoluteConstraints(9, 102, -1, 35));

        customerMobileField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(customerMobileField, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 150, 232, 30));

        jTextField3.setEditable(false);
        jTextField3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jTextField3, new org.netbeans.lib.awtextra.AbsoluteConstraints(660, 10, 176, 35));

        jButton2.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton2.setForeground(new java.awt.Color(255, 0, 51));
        jButton2.setText("Clear All");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });
        jPanel1.add(jButton2, new org.netbeans.lib.awtextra.AbsoluteConstraints(950, 310, 266, 40));

        jLabel26.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel26.setText("Customer Mobile");
        jPanel1.add(jLabel26, new org.netbeans.lib.awtextra.AbsoluteConstraints(9, 143, -1, 35));

        fn.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(fn, new org.netbeans.lib.awtextra.AbsoluteConstraints(159, 102, 232, 40));

        jLabel4.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel4.setText("Technician  Name");
        jPanel1.add(jLabel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(500, 10, -1, 35));

        jLabel11.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel11.setText("Date");
        jPanel1.add(jLabel11, new org.netbeans.lib.awtextra.AbsoluteConstraints(850, 10, -1, 35));

        jTextField7.setEditable(false);
        jTextField7.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jTextField7, new org.netbeans.lib.awtextra.AbsoluteConstraints(900, 10, 179, 35));

        jTextField8.setEditable(false);
        jTextField8.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jTextField8, new org.netbeans.lib.awtextra.AbsoluteConstraints(1140, 10, 178, 35));

        jLabel16.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel16.setText("Repair Details");
        jPanel1.add(jLabel16, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 260, -1, 35));

        jTextArea1.setColumns(20);
        jTextArea1.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jTextArea1.setRows(5);
        jScrollPane2.setViewportView(jTextArea1);

        jPanel1.add(jScrollPane2, new org.netbeans.lib.awtextra.AbsoluteConstraints(470, 290, 447, 60));

        jButton3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton3.setForeground(new java.awt.Color(51, 255, 0));
        jButton3.setText("Add to Repair Bill");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });
        jPanel1.add(jButton3, new org.netbeans.lib.awtextra.AbsoluteConstraints(950, 260, 266, 40));

        jLabel6.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel6.setText("Device Details");
        jPanel1.add(jLabel6, new org.netbeans.lib.awtextra.AbsoluteConstraints(470, 260, -1, 35));

        jTextArea2.setColumns(20);
        jTextArea2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jTextArea2.setRows(5);
        jScrollPane3.setViewportView(jTextArea2);

        jPanel1.add(jScrollPane3, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 290, 450, 60));

        jLabel23.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel23.setText("Warrenty Period");
        jPanel1.add(jLabel23, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 230, -1, 35));

        ln1.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(ln1, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 230, 230, -1));

        jLabel25.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel25.setText("Return Date");
        jPanel1.add(jLabel25, new org.netbeans.lib.awtextra.AbsoluteConstraints(1020, 200, -1, 35));

        jLabel28.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel28.setText("Recived Date");
        jPanel1.add(jLabel28, new org.netbeans.lib.awtextra.AbsoluteConstraints(1020, 150, -1, 35));

        jLabel12.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel12.setText("Time");
        jPanel1.add(jLabel12, new org.netbeans.lib.awtextra.AbsoluteConstraints(1090, 10, -1, 35));

        jLabel8.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel8.setText("Quantity");
        jPanel1.add(jLabel8, new org.netbeans.lib.awtextra.AbsoluteConstraints(420, 170, 114, 35));

        jFormattedTextField1.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        jFormattedTextField1.setHorizontalAlignment(javax.swing.JTextField.CENTER);
        jFormattedTextField1.setText("0");
        jFormattedTextField1.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jFormattedTextField1, new org.netbeans.lib.awtextra.AbsoluteConstraints(530, 180, 162, -1));

        jLabel20.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel20.setText("Quantity in Stock");
        jPanel1.add(jLabel20, new org.netbeans.lib.awtextra.AbsoluteConstraints(1020, 80, -1, 35));

        jTextField1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jPanel1.add(jTextField1, new org.netbeans.lib.awtextra.AbsoluteConstraints(1190, 80, 130, -1));

        jLabel7.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel7.setText("IMI Number");
        jPanel1.add(jLabel7, new org.netbeans.lib.awtextra.AbsoluteConstraints(9, 189, 115, -1));

        jTextField4.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jTextField4, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 190, 232, -1));

        jLabel9.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel9.setText("Repair Status");
        jPanel1.add(jLabel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(420, 230, -1, -1));

        jComboBox1.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));
        jPanel1.add(jComboBox1, new org.netbeans.lib.awtextra.AbsoluteConstraints(550, 220, 270, 35));

        jLabel13.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel13.setText("Selling Price");
        jPanel1.add(jLabel13, new org.netbeans.lib.awtextra.AbsoluteConstraints(720, 80, -1, 35));

        jTextField5.setEditable(false);
        jTextField5.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jPanel1.add(jTextField5, new org.netbeans.lib.awtextra.AbsoluteConstraints(840, 80, 160, 35));

        jLabel15.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel15.setText("PRODUCT NAME HERE");
        jPanel1.add(jLabel15, new org.netbeans.lib.awtextra.AbsoluteConstraints(789, 184, 207, 35));

        jButton4.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton4.setForeground(new java.awt.Color(51, 51, 255));
        jButton4.setText("Select");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });
        jPanel1.add(jButton4, new org.netbeans.lib.awtextra.AbsoluteConstraints(480, 130, 217, 35));

        jLabel17.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel17.setText("Brand");
        jPanel1.add(jLabel17, new org.netbeans.lib.awtextra.AbsoluteConstraints(726, 143, -1, 35));

        jLabel14.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel14.setText("Name");
        jPanel1.add(jLabel14, new org.netbeans.lib.awtextra.AbsoluteConstraints(727, 184, -1, 35));

        jLabel10.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel10.setText("Stock");
        jPanel1.add(jLabel10, new org.netbeans.lib.awtextra.AbsoluteConstraints(420, 80, -1, 35));

        jLabel29.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel29.setText("PRODUCT BRAND HERE");
        jPanel1.add(jLabel29, new org.netbeans.lib.awtextra.AbsoluteConstraints(789, 143, 220, 35));

        jTextField6.setEditable(false);
        jTextField6.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jTextField6.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField6KeyReleased(evt);
            }
        });
        jPanel1.add(jTextField6, new org.netbeans.lib.awtextra.AbsoluteConstraints(480, 80, 217, 35));

        jDateChooser1.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jPanel1.add(jDateChooser1, new org.netbeans.lib.awtextra.AbsoluteConstraints(1160, 160, 170, -1));

        jDateChooser2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jPanel1.add(jDateChooser2, new org.netbeans.lib.awtextra.AbsoluteConstraints(1160, 210, 170, -1));

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 11, Short.MAX_VALUE)
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 106, Short.MAX_VALUE)
        );

        jPanel3.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel18.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel18.setText("Discount");

        jLabel19.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel19.setText("Subtotal Amount");

        totalField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        totalField.setText("0");
        totalField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        discountField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        discountField.setText("0");
        discountField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        discountField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                discountFieldKeyReleased(evt);
            }
        });

        paymentField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        paymentField.setText("0");
        paymentField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        paymentField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                paymentFieldKeyReleased(evt);
            }
        });

        balanceField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        balanceField.setText("0");
        balanceField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel21.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel21.setText("Pay Amount");

        jLabel22.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel22.setText("Balance");

        printInvoiceButton1.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        printInvoiceButton1.setText("Save Repair Bill And Print");
        printInvoiceButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                printInvoiceButton1ActionPerformed(evt);
            }
        });

        jLabel24.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel24.setText("Warrenty Start Date");

        werrantystart.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        werrantystart.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel27.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel27.setText("Total Amount");

        netTotalField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        netTotalField.setText("0");
        netTotalField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(printInvoiceButton1, javax.swing.GroupLayout.DEFAULT_SIZE, 443, Short.MAX_VALUE)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel18)
                            .addComponent(jLabel21)
                            .addComponent(jLabel22)
                            .addComponent(jLabel19)
                            .addComponent(jLabel27)
                            .addComponent(jLabel24))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(discountField, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 212, Short.MAX_VALUE)
                            .addComponent(paymentField, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(balanceField, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(werrantystart, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(totalField, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(netTotalField))))
                .addContainerGap())
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel19)
                    .addComponent(totalField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(discountField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel18))
                .addGap(5, 5, 5)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(paymentField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel21))
                .addGap(5, 5, 5)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel22)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(balanceField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGap(8, 8, 8)
                                .addComponent(jLabel24))
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGap(9, 9, 9)
                                .addComponent(werrantystart, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(netTotalField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel27))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(printInvoiceButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jTable1.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Repair ID", "Customer Name ", "Mobile Number", "IMI Number", "Device Details", "Recived Date", "StockID", "Product name", "Brand Name", "Quantity", "Selling price", "Repair Details", "Warrenty Period", "Return Date", "Total"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(jTable1);
        if (jTable1.getColumnModel().getColumnCount() > 0) {
            jTable1.getColumnModel().getColumn(3).setHeaderValue("IMI Number");
            jTable1.getColumnModel().getColumn(4).setHeaderValue("Device Details");
            jTable1.getColumnModel().getColumn(5).setHeaderValue("Recived Date");
            jTable1.getColumnModel().getColumn(6).setHeaderValue("StockID");
            jTable1.getColumnModel().getColumn(7).setHeaderValue("Product name");
            jTable1.getColumnModel().getColumn(8).setHeaderValue("Brand Name");
            jTable1.getColumnModel().getColumn(9).setHeaderValue("Quantity");
            jTable1.getColumnModel().getColumn(10).setHeaderValue("Selling price");
            jTable1.getColumnModel().getColumn(11).setHeaderValue("Repair Details");
            jTable1.getColumnModel().getColumn(13).setHeaderValue("Return Date");
        }

        jButton1.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton1.setForeground(new java.awt.Color(255, 0, 0));
        jButton1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-go-back (1).gif"))); // NOI18N
        jButton1.setText("Back");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jTextField2.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N

        jButton5.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton5.setText("Search");
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        jButton6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton6.setText("Clear All");
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        jDateChooserFrom.setFont(new java.awt.Font("Segoe UI", 0, 16)); // NOI18N

        jDateChooserTo.setFont(new java.awt.Font("Segoe UI", 0, 16)); // NOI18N

        jButton7.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton7.setText("Update Details");
        jButton7.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton7ActionPerformed(evt);
            }
        });

        repairSearchTable.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        repairSearchTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Repair ID", "Customer Name ", "Mobile Number", "Warrenty Period", "Total", "repair status"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane4.setViewportView(repairSearchTable);

        jButton8.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton8.setText("View");
        jButton8.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton8ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jScrollPane1)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jButton1)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(29, 29, 29)
                                        .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 306, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(jDateChooserFrom, javax.swing.GroupLayout.PREFERRED_SIZE, 207, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(jDateChooserTo, javax.swing.GroupLayout.PREFERRED_SIZE, 207, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jButton8, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(jButton7, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE))))
                            .addComponent(jScrollPane4))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 29, Short.MAX_VALUE)
                        .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(434, 434, 434)
                        .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 359, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(5, 5, 5)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 97, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, 183, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(0, 0, Short.MAX_VALUE)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(jDateChooserTo, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jDateChooserFrom, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jTextField2, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                            .addComponent(jButton7, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jButton8, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(jButton1)
                                        .addGap(5, 5, 5)))))))
                .addContainerGap(40, Short.MAX_VALUE))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        if (this.scannerDispatcher != null) {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this.scannerDispatcher);
            this.scannerDispatcher = null;
        }

        // 2. Stop Timer
        if (globalScanTimer != null && globalScanTimer.isRunning()) {
            globalScanTimer.stop();
        }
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
    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
//        Stock stock = new Stock();
//        stock.setVisible(true);
//        stock.setRepair_Bill(this);

        try {
            // Open Stock window
            Stock stock = new Stock();
            stock.setVisible(true);

            // Pass Repair_Bill reference
            stock.setRepair_Bill(this);

            // Correct SQL query
            String query = "SELECT * FROM `stock` "
                    + "INNER JOIN `brand` ON `stock`.`brand_brand_id` = `brand`.`brand_id` "
                    + "INNER JOIN `category` ON `stock`.`category_category_id` = `category`.`category_id` "
                    + "WHERE LOWER(TRIM(`category`.`category_name`)) = 'Repair parts' "
                    + "ORDER BY `stock`.`product_id` ASC";

            // Load filtered data into Stock table
            stock.loadStockData(query);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error opening Stock interface for Repair Parts: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }


    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        try {
            double quantity = 0;
            String repairumber = repairNumberField.getText().trim();
            String customername = fn.getText().trim();
            String customermobile = customerMobileField.getText().trim();
            String iminumber = jTextField4.getText().trim();
            String devicedetails = jTextArea1.getText().trim();
            Date date = jDateChooser1.getDate(); // get the Date object
            String receivedate = null;

            if (date != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                receivedate = sdf.format(date);
            } else {
                JOptionPane.showMessageDialog(this, "Please select a receive date!", "Warning", JOptionPane.WARNING_MESSAGE);
            }
            String stockId = jTextField6.getText().trim();
            String productName = jLabel15.getText().trim();
            String brand = jLabel29.getText().trim();
            String qty = jFormattedTextField1.getText().trim();
            String sellingPrice = jTextField5.getText().trim();
            String repairdetails = jTextArea2.getText().trim();
            String warrantyperiod = ln1.getText().trim();

            Date date1 = jDateChooser2.getDate(); // get the Date object
            String returndate = null;

            if (date1 != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                returndate = sdf.format(date1);
            } else {
                returndate = "No Return Date";
            }

            if (!customermobile.matches("^(?:0|94|\\+94|0094)?(?:(11|21|23|24|25|26|27|31|32|33|34|35|36|37|38|41|45|47|51|52|54|55|57|63|65|66|67|81|91)(0|2|3|4|5|7|9)|7(0|1|2|4|5|6|7|8)\\d)\\d{6}$")) {
                JOptionPane.showMessageDialog(this, "Please enter a valid Mobile Number", "warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (iminumber.isEmpty()) {
                iminumber = "No IMEI Number";

            }

            if (repairdetails.isEmpty()) {
                repairdetails = "No RepairDetails";

            }

            if (receivedate == null || receivedate.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter recive details.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (devicedetails == null || devicedetails.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter device details.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (stockId == null || stockId.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter/select a product (stock id).", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (qty == null || qty.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter quantity.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (brand.isEmpty() || productName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Product details (brand/name) are missing. Please select again.", "Invalid Product", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (customermobile.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter customer mobile number.", "Missing Mobile", JOptionPane.WARNING_MESSAGE);
                customerMobileField.requestFocus();
                return;
            }

            quantity = Double.parseDouble(jFormattedTextField1.getText().trim());
            if (quantity <= 0) {
                JOptionPane.showMessageDialog(this, "Quantity must be greater than zero.", "Invalid Quantity", JOptionPane.WARNING_MESSAGE);
                jFormattedTextField1.requestFocus();
                return;
            }

            if (customername.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Customer name cannot be empty.", "Missing Customer Name", JOptionPane.WARNING_MESSAGE);
                fn.requestFocus();
                return;
            }

            if (!isNumeric(qty) || !isPositive(qty)) {
                JOptionPane.showMessageDialog(this, "Quantity must be a positive number.", "Invalid Quantity", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (!isQtyAvailable(stockId, qty)) {
                JOptionPane.showMessageDialog(this, "Not enough stock available for this product.", "Stock Error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (!isNumeric(sellingPrice) || !isPositive(sellingPrice)) {
                JOptionPane.showMessageDialog(this, "Selling price must be a positive numeric value.", "Invalid Price", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (sellingPrice.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Selling price is required.", "Missing Price", JOptionPane.WARNING_MESSAGE);
                jTextField5.requestFocus();
                return;
            }

            if (!sellingPrice.matches("\\d+(\\.\\d+)?")) {
                JOptionPane.showMessageDialog(this, "Selling price must be numeric (e.g., 1500.00).", "Invalid Price", JOptionPane.WARNING_MESSAGE);
                jTextField5.requestFocus();
                return;
            }

            ResultSet rsStock = null;
            try {

                rsStock = MySQL2.executesearch("SELECT qty FROM stock WHERE product_id='" + stockId + "'");
                if (rsStock.next()) {
                    double available = rsStock.getDouble("qty");
                    if (quantity > available) {
                        JOptionPane.showMessageDialog(this, "Not enough stock available.\nAvailable quantity: " + available, "Stock Limit Exceeded", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                } else {
                    JOptionPane.showMessageDialog(this, "Invalid product ID. Product not found in database.", "Database Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (SQLException ex) {
                Logger.getLogger(Invoice.class.getName()).log(Level.SEVERE, null, ex);
            }

            double price = Double.parseDouble(sellingPrice);
            if (price <= 0) {
                JOptionPane.showMessageDialog(this, "Selling price must be greater than zero.", "Invalid Price", JOptionPane.WARNING_MESSAGE);
                jTextField5.requestFocus();
                return;
            }

            String warrentystartdate = null;
            if (warrantyperiod.isEmpty() || warrantyperiod.equalsIgnoreCase("No Warranty")) {
                warrantyperiod = "No Warranty";
                warrentystartdate = null;
            } else if (warrantyperiod.matches("^(?i)(1|2|3)\\s*week$|^(?i)(1|2|3|4|6)\\s*month$|^(?i)(1|2|3|4|5)\\s*year$")) {
                warrentystartdate = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
            } else {
                JOptionPane.showMessageDialog(this,
                        "Invalid warranty format. Use one of: '1 week', '2 week','3 week', '1 month','2 month','3 month', '4 month', '5 month','6 month', '1 year', or '2 year'.",
                        "Invalid Warranty",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }

            RepairItem repairItem = new RepairItem();
            repairItem.setRepairIDNumber(repairumber);
            repairItem.setCustomername(customername);
            repairItem.setCustomermobile(customermobile);
            repairItem.setIminumber(iminumber);
            repairItem.setDevicedetails(devicedetails);
            repairItem.setReceivedate(receivedate);
            repairItem.setStockId(stockId);
            repairItem.setName(productName);
            repairItem.setBrand(brand);
            repairItem.setQty(qty);
            repairItem.setSellingPrice(sellingPrice == null ? "0" : sellingPrice);
            repairItem.setRepairdetails(repairdetails);
            repairItem.setWarrantyperiod(warrantyperiod);
            repairItem.setReturndate(returndate);
            repairItem.setWarrantyStartdate(warrentystartdate); // ADD THIS LINE

            if (repairItemMap.get(stockId) == null) {
                repairItemMap.put(stockId, repairItem);

            } else {

                RepairItem found = repairItemMap.get(stockId);

                int option = JOptionPane.showConfirmDialog(this, "Do you want to Update the Quantity of Product :" + productName, "Message",
                        JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);

                if (option == JOptionPane.YES_OPTION) {
                    found.setQty(String.valueOf(Double.parseDouble(found.getQty()) + Double.parseDouble(qty)));
                }

            }

            loadrepairItem();
            JOptionPane.showMessageDialog(this, "Product added successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

            jTextField6.setText("");
            jLabel29.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jTextField5.setText("");
            jTextField1.setText("");
            jFormattedTextField1.setText("0");

            jTextField6.grabFocus();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "An unexpected error occurred during validation: " + e.getMessage(),
                    "Validation Error", JOptionPane.ERROR_MESSAGE);

        }
    }//GEN-LAST:event_jButton3ActionPerformed

    private void discountFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_discountFieldKeyReleased
        calculate();
        calculateNetTotal();
    }//GEN-LAST:event_discountFieldKeyReleased

    private void paymentFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_paymentFieldKeyReleased
        calculate();
    }//GEN-LAST:event_paymentFieldKeyReleased

    private void printInvoiceButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_printInvoiceButton1ActionPerformed
        try {

            String repairumber = repairNumberField.getText().trim();
            String customerMobile = customerMobileField.getText().trim();
            String customerName = fn.getText().trim();
            String tecnicionEmail = tecLable.getText().trim();
            String warrantyperiod = ln1.getText().trim();
            String warrantystartdate = werrantystart.getText().trim();
            String iminumber = jTextField4.getText().trim();
            String devicedetails = jTextArea1.getText().trim();
            String repairdetails = jTextArea2.getText().trim();
            String repairstatus = String.valueOf(jComboBox1.getSelectedItem());
            String dateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            String paidAmount = paymentField.getText().trim();
            String discount = String.valueOf(discountField.getText()).trim();
            String balance = String.valueOf(balanceField.getText()).trim();
            String total = String.valueOf(totalField.getText()).trim();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

//            String receivedDate = sdf.format(jDateChooser1.getDate());
//            String returnDate = sdf.format(jDateChooser2.getDate());
            String receivedDateSQL = (jDateChooser1.getDate() != null)
                    ? "'" + sdf.format(jDateChooser1.getDate()) + "'"
                    : "NULL";

            String returnDateSQL = "NULL";
            if (jDateChooser2.getDate() != null) {
                returnDateSQL = "'" + sdf.format(jDateChooser2.getDate()) + "'";
            }

            if (customerName.isEmpty() || customerMobile.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter customer name and mobile number.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (!isValidMobile(customerMobile)) {
                JOptionPane.showMessageDialog(this, "Please enter a valid 10-digit mobile number (e.g. 07XXXXXXXX).", "Invalid Mobile", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (repairItemMap.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please add at least one item to the Repair Bill.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (iminumber.isEmpty()) {
                iminumber = "No IMEI Number";
            }
            if (repairdetails.isEmpty()) {
                repairdetails = "No Repair Details";
            }
            if (devicedetails.isEmpty()) {
                devicedetails = "No Device Details";
            }

            if (warrantyperiod == null || warrantyperiod.trim().isEmpty() || warrantyperiod.equalsIgnoreCase("No Warranty")) {
                warrantyperiod = "No Warranty";
                warrantystartdate = null;
            } else {
                if (warrantystartdate == null || warrantystartdate.trim().isEmpty()) {
                    warrantystartdate = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
                }
            }
//customer

            String cusID = null;

            MySQL2.executeIUD("INSERT INTO `customer`(`customer_name`, `mobile_no`) VALUES('" + customerName + "', '" + customerMobile + "')");

            ResultSet rs2 = MySQL2.executesearch("SELECT LAST_INSERT_ID() AS cus_id");
            if (rs2.next()) {
                cusID = rs2.getString("cus_id");
            }

//employee
            ResultSet rsEmp = MySQL2.executesearch("SELECT empid FROM `employee` WHERE email='" + employeeEmail + "'");
            String empID = null;
            if (rsEmp.next()) {
                empID = rsEmp.getString("empid");
            } else {
                JOptionPane.showMessageDialog(this, "Employee not found.", "Error", JOptionPane.ERROR_MESSAGE);
                return;

            }

            ResultSet rsrepairstatus = MySQL2.executesearch("SELECT id FROM `repair_status` WHERE status_type='" + repairstatus + "'");
            String id = null;
            if (rsrepairstatus.next()) {
                id = rsrepairstatus.getString("id");
            } else {
                JOptionPane.showMessageDialog(this, "Repair Status not found.", "Error", JOptionPane.ERROR_MESSAGE);
                return;

            }

            String iminumberSQL = iminumber.replace("'", "''");
            String devicedetailsSQL = devicedetails.replace("'", "''");
            String repairdetailsSQL = repairdetails.replace("'", "''");
//            String receivedDateSQL = (receivedDate == null) ? "NULL" : ("'" + receivedDate + "'");
//            String returnDateSQL = (returnDate == null) ? "NULL" : ("'" + returnDate + "'");

            //insert to repair_bill
            MySQL2.executeIUD(
                    "INSERT INTO `repair_bill` (`repair_bill_id`,`imi_number`,`datetime`,`device_details`,`customer_cus_id`,`employee_empid`,`repair_status_id`,`repair_details`,`discount`,`balance`,`paid_amount`,`totalamount`,`received_date`,`return_date`) "
                    + "VALUES('" + repairumber + "','" + iminumberSQL + "',"
                    + "'" + dateTime + "','" + devicedetailsSQL + "','" + cusID + "',"
                    + "'" + empID + "','" + id + "','" + repairdetailsSQL + "','" + discount + "','" + balance + "','" + paidAmount + "','" + netTotalField.getText() + "',"
                    + receivedDateSQL + "," + returnDateSQL + ")"
            );

            //insert to repair
            for (RepairItem repairItem : repairItemMap.values()) {
                String warrantyPeriod = repairItem.getWarrantyperiod();
                String warrantyStartDate = repairItem.getWarrantyStartdate();

                String sql;
                if (warrantyPeriod == null || warrantyPeriod.trim().isEmpty() || warrantyPeriod.equalsIgnoreCase("No Warranty")) {
                    // No warranty
                    MySQL2.executeIUD("INSERT INTO repair_item (quantity,warrentystartdate,warrantyperiod,repair_bill_repair_bill_id,stock_product_id) "
                            + "VALUES ('" + repairItem.getQty() + "',NULL,'No Warranty','" + repairumber + "','" + repairItem.getStockId() + "')");
                } else {
                    // With warranty
                    if (warrantyStartDate == null || warrantyStartDate.trim().isEmpty()) {
                        warrantyStartDate = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
                    }
                    MySQL2.executeIUD("INSERT INTO repair_item (quantity,warrentystartdate,warrantyperiod,repair_bill_repair_bill_id,stock_product_id) "
                            + "VALUES ('" + repairItem.getQty() + "','" + warrantyStartDate + "','" + warrantyPeriod + "','" + repairumber + "','" + repairItem.getStockId() + "')");
                }

                //stock Update
                MySQL2.executeIUD("UPDATE `stock` SET `qty` =`qty`-'" + repairItem.getQty() + "' WHERE `product_id`='" + repairItem.getStockId() + "'");
                //stock Update
            }

            JOptionPane.showMessageDialog(this, "RepairBill saved successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

            generaterepairPDF(repairumber, dateTime, customerName, customerMobile, employeeEmail, warrantystartdate,
                    warrantyperiod, paidAmount, discount, balance, total, returnDateSQL);

            // --- Reset the form ---
            repairItemMap.clear();
            ((DefaultTableModel) jTable1.getModel()).setRowCount(0);
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            repairNumberField.setText("");
            fn.setText("");
            customerMobileField.setText("");
            jTextField6.setText("");
            jLabel29.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jFormattedTextField1.setText("");
            jTextField5.setText("");
            ln1.setText("");
            werrantystart.setText("");
            jTextField7.setText(" ");
            jTextField8.setText(" ");
            ln1.setText(" ");
            netTotalField.setText("0");
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            jTextField2.setText(" ");
            jTextField1.setText(" ");
            jTextArea1.setText(" ");
            jTextArea2.setText(" ");
            jDateChooserFrom.setDate(null);
            jDateChooserTo.setDate(null);
            jTextField4.setText(" ");
            jDateChooser1.setDate(null);
            jDateChooser2.setDate(null);
            DefaultTableModel model1 = (DefaultTableModel) jTable1.getModel();
            model1.setRowCount(0);
            jComboBox1.setSelectedIndex(0);

            generateRepairID();
            currentDateTime();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error saving invoice: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }

    }//GEN-LAST:event_printInvoiceButton1ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        clearAllFields();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
        advancedrepairbillSearch();
    }//GEN-LAST:event_jButton5ActionPerformed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        jTextField2.setText(" ");
        jDateChooserFrom.setDate(null);
        jDateChooserTo.setDate(null);
        DefaultTableModel model = (DefaultTableModel) repairSearchTable.getModel();
        model.setRowCount(0);
        clearAllFields();
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        try {
            String repairBillId = repairNumberField.getText().trim();
            if (repairBillId.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "Please select a Repair Bill to update.",
                        "Input Required",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            String repairdetails = jTextArea2.getText().trim();
            String repairstatus = jComboBox1.getSelectedItem().toString();
            java.util.Date returnDate = jDateChooser2.getDate();

            ResultSet rsrepairstatus = MySQL2.executesearch(
                    "SELECT id FROM `repair_status` WHERE status_type='" + repairstatus + "'"
            );
            String statusId = null;
            if (rsrepairstatus.next()) {
                statusId = rsrepairstatus.getString("id");
            } else {
                JOptionPane.showMessageDialog(this, "Repair Status not found.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String repairdetailsSQL = repairdetails.replace("'", "''");
            String returnDateSQL = (returnDate == null) ? "NULL" : ("'" + new SimpleDateFormat("yyyy-MM-dd").format(returnDate) + "'");

            String updateQuery = "UPDATE `repair_bill` SET "
                    + "`repair_details`='" + repairdetailsSQL + "', "
                    + "`repair_status_id`='" + statusId + "', "
                    + "`return_date`=" + returnDateSQL + " "
                    + "WHERE `repair_bill_id`='" + repairBillId + "'";

            int result = MySQL2.executeIUD(updateQuery);
            if (result > 0) {
                JOptionPane.showMessageDialog(this, "Repair Bill updated successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "No changes were made. Check Repair Bill ID.", "Warning", JOptionPane.WARNING_MESSAGE);
            }

            advancedrepairbillSearch();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Update failed: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_jButton7ActionPerformed

    private void viewRepairBillPDF(String repairBillID) {
        try {
            // --- Fetch PDF from database ---
            ResultSet rs = MySQL2.executesearch(
                    "SELECT pdffile FROM repair_bill WHERE repair_bill_id='" + repairBillID + "'");

            if (rs != null && rs.next()) {
                byte[] pdfBytes = rs.getBytes("pdffile");

                if (pdfBytes == null || pdfBytes.length == 0) {
                    JOptionPane.showMessageDialog(this, "No PDF found for Repair Bill ID: " + repairBillID);
                    return;
                }

                // --- Save PDF to temporary file ---
                File tempFile = File.createTempFile("RepairBill_" + repairBillID, ".pdf");
                FileOutputStream fos = new FileOutputStream(tempFile);
                fos.write(pdfBytes);
                fos.close();

                // --- Open PDF using system default viewer ---
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(tempFile);
                } else {
                    JOptionPane.showMessageDialog(this, "Cannot open PDF on this system.");
                }

            } else {
                JOptionPane.showMessageDialog(this, "Repair Bill not found: " + repairBillID);
            }

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error opening PDF: " + ex.getMessage());
        }
    }


    private void jButton8ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton8ActionPerformed

        String repairBillID = jTextField2.getText().trim();
        if (repairBillID.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a Repair Bill ID.");
            return;
        }
        viewRepairBillPDF(repairBillID);


    }//GEN-LAST:event_jButton8ActionPerformed

    private void jTextField6KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_jTextField6KeyReleased
        String barcode = jTextField6.getText().trim();
        loadRepairProductByBarcode(barcode);
    }//GEN-LAST:event_jTextField6KeyReleased

    private void advancedrepairbillSearch() {
        try {
            String searchText = jTextField2.getText().trim();

            // --- Prepare optional date filters ---
            String fromDate = null;
            String toDate = null;

            if (jDateChooserFrom.getDate() != null) {
                java.util.Date from = jDateChooserFrom.getDate();
                fromDate = new java.text.SimpleDateFormat("yyyy-MM-dd").format(from);
            } else if (jDateChooserTo.getDate() != null) {
                java.util.Date to = jDateChooserTo.getDate();
                toDate = new java.text.SimpleDateFormat("yyyy-MM-dd").format(to);
            }

            if (searchText.isEmpty() && fromDate == null && toDate == null) {
                JOptionPane.showMessageDialog(this,
                        "Please enter Repair Bill Number / Customer Mobile Number or select a Date Range.",
                        "Input Required",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            // --- Build query dynamically ---
            StringBuilder query = new StringBuilder();
            query.append("SELECT ")
                    .append("r.repair_bill_id AS repair_bill_id, ")
                    .append("r.imi_number AS imi_number, ")
                    .append("r.datetime AS date, ")
                    .append("r.device_details AS device_details, ")
                    .append("r.repair_details AS repair_details, ")
                    .append("r.received_date AS received_date, ")
                    .append("r.return_date AS return_date, ")
                    .append("c.customer_name AS customer_name, ")
                    .append("c.mobile_no AS mobile_no, ")
                    .append("p.product_id AS stock_id, ")//
                    .append("p.selling_price AS selling_price, ")//
                    .append("ri.quantity AS qty, ")//
                    .append("p.productname AS product_name, ")
                    .append("b.brandname AS brand_name, ")
                    .append("r.discount AS discount, ")
                    .append("r.totalamount AS total, ")
                    .append("r.paid_amount AS paid, ")
                    .append("r.balance AS balance, ")
                    .append("COALESCE(ri.warrentystartdate, 'No Warranty') AS warranty_start, ")
                    .append("COALESCE(ri.warrantyperiod, 'No Warranty') AS warranty_period, ")
                    .append("rs.status_type AS repair_Status ")
                    .append("FROM repair_bill r ")
                    .append("LEFT JOIN customer c ON r.customer_cus_id = c.cus_id ")
                    .append("LEFT JOIN repair_item ri ON r.repair_bill_id = ri.repair_bill_repair_bill_id ")
                    .append("LEFT JOIN stock p ON ri.stock_product_id = p.product_id ")
                    .append("LEFT JOIN brand b ON p.brand_brand_id = b.brand_id ")
                    .append("LEFT JOIN repair_status rs ON r.repair_status_id = rs.id ")
                    .append("WHERE 1=1 ");

            if (!searchText.isEmpty()) {
                query.append("AND (CAST(r.repair_bill_id AS CHAR) LIKE '%").append(searchText).append("%' ")
                        .append("OR c.customer_name LIKE '%").append(searchText).append("%' ")
                        .append("OR c.mobile_no LIKE '%").append(searchText).append("%' ")
                        .append("OR p.productname LIKE '%").append(searchText).append("%' ")
                        .append("OR rs.status_type LIKE '%").append(searchText).append("%') ");
            }

            if (fromDate != null && toDate != null) {
                query.append("AND DATE(r.datetime) BETWEEN '").append(fromDate).append("' AND '").append(toDate).append("' ");
            } else if (fromDate != null) {
                query.append("AND DATE(r.datetime) >= '").append(fromDate).append("' ");
            } else if (toDate != null) {
                query.append("AND DATE(r.datetime) <= '").append(toDate).append("' ");
            }

            boolean fillFields = !searchText.isEmpty();
            ResultSet resultset = MySQL2.executesearch(query.toString());
            DefaultTableModel model = (DefaultTableModel) repairSearchTable.getModel();
            model.setRowCount(0);

            boolean found = false;
            while (resultset.next()) {
                found = true;
                Vector<String> row = new Vector<>();
                row.add(resultset.getString("repair_bill_id"));
                row.add(resultset.getString("customer_name"));
                row.add(resultset.getString("mobile_no"));
                row.add(resultset.getString("warranty_period"));
                row.add(resultset.getString("total"));
                row.add(resultset.getString("repair_Status"));

                model.addRow(row);

                if (fillFields) {

                    repairNumberField.setText(resultset.getString("repair_bill_id"));
                    fn.setText(resultset.getString("customer_name"));
                    customerMobileField.setText(resultset.getString("mobile_no"));
                    jTextField4.setText(resultset.getString("imi_number"));
                    ln1.setText(resultset.getString("warranty_period"));
                    jTextArea2.setText(resultset.getString("repair_details"));
                    jComboBox1.setSelectedItem(resultset.getString("repair_Status"));
                    jTextArea1.setText(resultset.getString("device_details"));
                    jLabel29.setText(resultset.getString("brand_name"));
                    jLabel15.setText(resultset.getString("product_name"));
                    jTextField6.setText(resultset.getString("stock_id"));
                    jFormattedTextField1.setText(resultset.getString("qty"));
                    jTextField5.setText(resultset.getString("selling_price"));
                    discountField.setText(resultset.getString("discount"));
                    paymentField.setText(resultset.getString("paid"));
                    balanceField.setText(resultset.getString("balance"));
                    werrantystart.setText(resultset.getString("warranty_start"));
                    netTotalField.setText(resultset.getString("total"));
                    jDateChooser1.setDate(new SimpleDateFormat("yyyy-MM-dd").parse(resultset.getString("received_date")));
                    //jDateChooser2.setDate(new SimpleDateFormat("yyyy-MM-dd").parse(resultset.getString("return_date")));

                }
            }

            repairSearchTable.setModel(model);

            if (!found) {
                JOptionPane.showMessageDialog(this,
                        "No RepairBill found for: " + searchText,
                        "Not Found",
                        JOptionPane.INFORMATION_MESSAGE);
            }

            fn.setEditable(false);
            customerMobileField.setEditable(false);
            jTextField4.setEditable(false);
            ln1.setEditable(false);
            jButton4.setEnabled(false);
            jFormattedTextField1.setEditable(false);
            jDateChooser1.setEnabled(false);
            jButton3.setEnabled(false);
            printInvoiceButton1.setEnabled(false);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Search failed: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearAllFields() {
        try {

            repairNumberField.setText("");
            fn.setText("");
            customerMobileField.setText("");
            jTextField6.setText("");
            jLabel29.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jFormattedTextField1.setText("");
            jTextField5.setText("");
            ln1.setText("");
            werrantystart.setText("");
            jTextField7.setText(" ");
            jTextField8.setText(" ");
            ln1.setText(" ");
            netTotalField.setText("0");
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            jTextField2.setText(" ");
            jTextField1.setText(" ");
            jTextArea1.setText(" ");
            jTextArea2.setText(" ");
            jDateChooser1.setDate(null);
            jDateChooser2.setDate(null);
            jDateChooserFrom.setDate(null);
            jDateChooserTo.setDate(null);
            jTextField4.setText(" ");
            jComboBox1.setSelectedIndex(0);
            DefaultTableModel model1 = (DefaultTableModel) jTable1.getModel();
            model1.setRowCount(0);
            fn.setEditable(true);
            customerMobileField.setEditable(true);
            jTextField4.setEditable(true);
            ln1.setEditable(true);
            jButton4.setEnabled(true);
            jFormattedTextField1.setEditable(true);
            jDateChooser1.setEnabled(true);
            jButton3.setEnabled(true);
            printInvoiceButton1.setEnabled(true);

            DefaultTableModel model = (DefaultTableModel) repairSearchTable.getModel();
            model.setRowCount(0);

            repairItemMap.clear();
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Are you sure you want to clear all fields?",
                    "Confirm Clear",
                    JOptionPane.YES_NO_OPTION);

            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }

            JOptionPane.showMessageDialog(this, "All fields have been cleared successfully.",
                    "Cleared", JOptionPane.INFORMATION_MESSAGE);

            generateRepairID();
            currentDateTime();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error clearing fields: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void generaterepairPDF(String repairBillID, String dateTime, String customerName, String customerMobile, String employeeEmail, String warrantyStart, String warrantyPeriod, String paidAmount, String discount, String balance, String total1, String returnDateSQL) {

        try {
            // --- Fetch employee name ---
            String employeeName = "Unknown";
            try {
                ResultSet rsEmp = MySQL2.executesearch("SELECT first_name FROM employee WHERE email='" + employeeEmail + "'");
                if (rsEmp != null && rsEmp.next()) {
                    employeeName = rsEmp.getString("first_name");
                }
            } catch (Exception e) {
                System.err.println("Employee name fetch failed: " + e.getMessage());
            }

            // --- Fetch extra repair details ---
            String deviceDetails = "";
            String repairDetails = "";
            String receivedDate = "";
            String returnDate = "";

            try {
                ResultSet rsRepair = MySQL2.executesearch("SELECT device_details, repair_details, received_date, return_date "
                        + "FROM repair_bill WHERE repair_bill_id='" + repairBillID + "'");
                if (rsRepair != null && rsRepair.next()) {
                    deviceDetails = rsRepair.getString("device_details");
                    repairDetails = rsRepair.getString("repair_details");
                    receivedDate = rsRepair.getString("received_date");
                    returnDate = rsRepair.getString("return_date");
                }
            } catch (Exception e) {
                System.err.println("Repair details fetch failed: " + e.getMessage());
            }

            // --- Clean repair-level warranty ---
            String repairWarrantyPeriod = (warrantyPeriod == null || warrantyPeriod.trim().isEmpty())
                    ? "No Warranty" : warrantyPeriod.trim();
            String repairWarrantyStart = (warrantyStart == null || warrantyStart.trim().isEmpty())
                    ? "" : warrantyStart.trim();

            // --- File chooser ---
//            JFileChooser fileChooser = new JFileChooser();
//            fileChooser.setDialogTitle("Save Repair Bill PDF");
//            fileChooser.setSelectedFile(new File("RepairBill_" + repairBillID + ".pdf"));
//            int userSelection = fileChooser.showSaveDialog(this);
//            if (userSelection != JFileChooser.APPROVE_OPTION) {
//                JOptionPane.showMessageDialog(this, "PDF save canceled.", "Canceled", JOptionPane.INFORMATION_MESSAGE);
//                return;
//            }
//            File selectedFile = fileChooser.getSelectedFile();
//            String filePath = selectedFile.getAbsolutePath();
//            if (!filePath.toLowerCase().endsWith(".pdf")) {
//                filePath += ".pdf";
//            }
            // --- Auto PDF file path ---
            String fileName = "RepairBill_" + repairBillID + ".pdf";
            String filePath = System.getProperty("java.io.tmpdir") + File.separator + fileName;

            // --- Create PDF ---
            Document document = new Document(PageSize.A5, 30, 20, 10, 10);
            PdfWriter.getInstance(document, new FileOutputStream(filePath));
            document.open();

            // --- Title ---
            Font titleFont = new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, BaseColor.BLACK);
            Paragraph title = new Paragraph("REPAIR BILL", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            document.add(Chunk.NEWLINE);

            // --- Header ---
            Font companyFont = new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD, new BaseColor(30, 30, 30));
            Font subFont = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, BaseColor.DARK_GRAY);
            Paragraph company = new Paragraph("ISURU MOBILE (Pvt) Ltd.", companyFont);
            company.setAlignment(Element.ALIGN_CENTER);
            Paragraph address = new Paragraph(
                    "No. 4/1 , Hadapangoda Road, Poruwadanda | Tel: 077-1196250 | Email: info@isurumobile@gmail.com",
                    subFont);
            address.setAlignment(Element.ALIGN_CENTER);
            document.add(company);
            document.add(address);
            document.add(Chunk.NEWLINE);

            // --- Info Table ---
            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(95f);
            infoTable.setSpacingBefore(5f);
            infoTable.getDefaultCell().setBorder(Rectangle.NO_BORDER);
            Font infoFont = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL);

            infoTable.addCell(makeInfoCell("Repair Bill No:", repairBillID, infoFont));
            infoTable.addCell(makeInfoCell("Date:", dateTime, infoFont));
            infoTable.addCell(makeInfoCell("Customer Name:", customerName, infoFont));
            infoTable.addCell(makeInfoCell("Customer Mobile:", customerMobile, infoFont));
            infoTable.addCell(makeInfoCell("Employee Name:", employeeName, infoFont));
            infoTable.addCell(makeInfoCell("Received Date:", receivedDate, infoFont));
            infoTable.addCell(makeInfoCell("Return Date:", returnDate, infoFont));
            infoTable.addCell(makeInfoCell("Device Details:", deviceDetails, infoFont));
            infoTable.addCell(makeInfoCell("Repair Details:", repairDetails, infoFont));

            String warrantyText = repairWarrantyPeriod.equalsIgnoreCase("No Warranty")
                    ? "No Warranty"
                    : repairWarrantyPeriod + (repairWarrantyStart.isEmpty() ? "" : " (Start: " + repairWarrantyStart + ")");
            infoTable.addCell(makeInfoCell("Warranty:", warrantyText, infoFont));

            document.add(infoTable);
            document.add(Chunk.NEWLINE);

            // --- Product Table ---
            PdfPTable table = new PdfPTable(new float[]{1.8f, 2f, 1.8f, 1.8f, 1.8f, 2f, 2f});
            table.setWidthPercentage(95f);
            table.setSpacingBefore(5f);
            table.setHeaderRows(1);

            // Headers
            table.addCell(headerCell("Repair Bill ID"));
            table.addCell(headerCell("Brand"));
            table.addCell(headerCell("Product Name"));
            table.addCell(headerCell("Quantity"));
            table.addCell(headerCell("Selling Price"));
            table.addCell(headerCell("Warranty Start Date"));
            table.addCell(headerCell("Warranty Period"));

            double subtotal = 0.0;

            try {
                ResultSet rsItems = MySQL2.executesearch("SELECT ri.item_id, ri.quantity, ri.warrantyperiod, ri.warrentystartdate, "
                        + "s.productname, s.selling_price, b.brandname "
                        + "FROM repair_item ri "
                        + "INNER JOIN stock s ON ri.stock_product_id = s.product_id "
                        + "INNER JOIN brand b ON s.brand_brand_id = b.brand_id "
                        + "WHERE ri.repair_bill_repair_bill_id = '" + repairBillID + "'"
                );

                while (rsItems.next()) {
                    int quantity = rsItems.getInt("quantity");
                    double price = rsItems.getDouble("selling_price");
                    String productName = rsItems.getString("productname");
                    String brandName = rsItems.getString("brandname");
                    String rawWarrantyPeriod = rsItems.getString("warrantyperiod");
                    String rawWarrantyStart = rsItems.getString("warrentystartdate");

                    // Determine effective warranty
//                    String effectivePeriod = (rawWarrantyPeriod != null && !rawWarrantyPeriod.trim().isEmpty()
//                            && !rawWarrantyPeriod.equalsIgnoreCase("No Warranty")) ? rawWarrantyPeriod.trim()
//                            : "No Warranty";
//                    String effectiveStart = (rawWarrantyStart != null && !rawWarrantyStart.trim().isEmpty())
//                            ? rawWarrantyStart.trim()
//                            : (repairWarrantyStart.isEmpty() ? "-" : repairWarrantyStart);
                    String effectivePeriod;
                    String effectiveStart;

// --- Determine Warranty Period ---
                    if (rawWarrantyPeriod != null && !rawWarrantyPeriod.trim().isEmpty()
                            && !rawWarrantyPeriod.equalsIgnoreCase("No Warranty")) {
                        effectivePeriod = rawWarrantyPeriod.trim();
                    } else {
                        effectivePeriod = "No Warranty";
                    }

// --- Determine Warranty Start ---
                    if (effectivePeriod.equalsIgnoreCase("No Warranty")) {
                        effectiveStart = "-";
                    } else if (rawWarrantyStart != null && !rawWarrantyStart.trim().isEmpty()) {
                        effectiveStart = rawWarrantyStart.trim();
                    } else {
                        effectiveStart = (repairWarrantyStart == null || repairWarrantyStart.isEmpty()) ? "-" : repairWarrantyStart;
                    }

                    // Add row
                    table.addCell(bodyCell(repairBillID));
                    table.addCell(bodyCell(brandName));
                    table.addCell(bodyCell(productName));
                    table.addCell(bodyCell(String.valueOf(quantity)));
                    table.addCell(bodyCell(String.format("%.2f", price)));
                    table.addCell(bodyCell(effectiveStart));
                    table.addCell(bodyCell(effectivePeriod));

                    subtotal += quantity * price;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            document.add(table);
            document.add(Chunk.NEWLINE);

            // --- Summary Section ---
            PdfPTable summary = new PdfPTable(2);
            summary.setWidths(new float[]{2.5f, 1.8f});
            summary.setWidthPercentage(38f);
            summary.setHorizontalAlignment(Element.ALIGN_RIGHT);
            summary.setSpacingBefore(10f);

            Font labelFont = new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD);
            Font valueFont = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL);

            double discountVal = Double.parseDouble((discount == null || discount.isEmpty()) ? "0" : discount);
            double totalAfterDiscount = subtotal - discountVal;
            double paid = Double.parseDouble((paidAmount == null || paidAmount.isEmpty()) ? "0" : paidAmount);
            double bal = Double.parseDouble((balance == null || balance.isEmpty()) ? "0" : balance);

            summary.addCell(summaryLabel("Subtotal:", labelFont));
            summary.addCell(summaryValue(String.format("%.2f", subtotal), valueFont));
            summary.addCell(summaryLabel("Discount:", labelFont));
            summary.addCell(summaryValue(String.format("%.2f", discountVal), valueFont));
            summary.addCell(summaryLabel("Total:", labelFont));
            summary.addCell(summaryValue(String.format("%.2f", totalAfterDiscount), valueFont));
            summary.addCell(summaryLabel("Paid:", labelFont));
            summary.addCell(summaryValue(String.format("%.2f", paid), valueFont));
            summary.addCell(summaryLabel("Balance:", labelFont));
            summary.addCell(summaryValue(String.format("%.2f", bal), valueFont));

            document.add(summary);
            document.add(Chunk.NEWLINE);

            // --- Footer ---
            LineSeparator ls = new LineSeparator();
            document.add(new Chunk(ls));

            document.add(Chunk.NEWLINE);
            Paragraph note = new Paragraph("This is a computer-generated document. No signature required.",
                    new Font(Font.FontFamily.HELVETICA, 9, Font.ITALIC, BaseColor.GRAY));
            note.setAlignment(Element.ALIGN_CENTER);
            document.add(note);

            Paragraph footer = new Paragraph("Software by Dhesitha Sithum", new Font(Font.FontFamily.HELVETICA, 6, Font.ITALIC, BaseColor.GRAY));
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(2f);
            document.add(footer);

            document.close();

            // --- Convert PDF to byte array ---
            File pdfFile = new File(filePath);
            FileInputStream fis = new FileInputStream(pdfFile);
            byte[] pdfData = fis.readAllBytes();
            fis.close();

            // Convert PDF bytes to hex string for SQL
            StringBuilder hex = new StringBuilder();
            for (byte b : pdfData) {
                hex.append(String.format("%02x", b));
            }

// Construct SQL query string
            String query = "UPDATE `repair_bill` SET `pdffile`=0x" + hex.toString()
                    + " WHERE `repair_bill_id`='" + repairBillID + "'";

// Execute using MySQL2.executeIUD()
            MySQL2.executeIUD(query);

            JOptionPane.showMessageDialog(this, "PDF generated and saved to database successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

            printPDFDirectly(filePath);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "PDF Generation Error: " + e.getMessage() + "\nPath: " + System.getProperty("java.io.tmpdir"), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

// ================= Helper Methods =================
    private PdfPCell headerCell(String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD, BaseColor.WHITE)));
        cell.setBackgroundColor(new BaseColor(45, 46, 62)); // Dark gray like your UI
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6f);
        return cell;
    }

    private PdfPCell bodyCell(String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, new Font(Font.FontFamily.HELVETICA, 9)));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(5f);
        return cell;
    }

    private PdfPCell makeInfoCell(String label, String value, Font font) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(3f);
        Paragraph p = new Paragraph(label + " " + (value == null ? "" : value), font);
        cell.addElement(p);
        return cell;
    }

    private PdfPCell summaryLabel(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(3f);
        return cell;
    }

    private PdfPCell summaryValue(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(3f);
        return cell;
    }

    private void printPDFDirectly(String filePath) {
        try {
            File file = new File(filePath);
            PDDocument document = PDDocument.load(file);

            PrinterJob job = PrinterJob.getPrinterJob();

            PrintService myPrintService = PrintServiceLookup.lookupDefaultPrintService();
            job.setPrintService(myPrintService);

            job.setPageable(new PDFPageable(document));

            job.print();

            document.close();
            JOptionPane.showMessageDialog(this, "Printed Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Printing Failed: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void autoDeleteOldrepairbills() {
        try {
            // --- Delete invoice items without warranty older than 7 weeks ---
            String deleteNoWarranty = "DELETE ri "
                    + "FROM repair_item ri "
                    + "INNER JOIN repair_bill r ON ri.repair_bill_repair_bill_id = r.repair_bill_id "
                    + "WHERE (ri.warrantyperiod IS NULL OR ri.warrantyperiod = '') "
                    + "AND r.datetime < DATE_SUB(NOW(), INTERVAL 13 MONTH)";

            int deletedNoWarranty = MySQL2.executeIUD(deleteNoWarranty);

            // --- Delete invoice items with warranty older than 13 months ---
            String deleteWithWarranty = "DELETE ri "
                    + "FROM repair_item ri "
                    + "INNER JOIN repair_bill r ON ri.repair_bill_repair_bill_id = r.repair_bill_id "
                    + "WHERE (ri.warrantyperiod IS NOT NULL AND ri.warrantyperiod <> '') "
                    + "AND r.datetime < DATE_SUB(NOW(), INTERVAL 13 MONTH)";

            int deletedWithWarranty = MySQL2.executeIUD(deleteWithWarranty);

            // --- Notify user ---
            if (deletedNoWarranty > 0 || deletedWithWarranty > 0) {
                String message = "Old Repair Bills have been automatically deleted:\n"
                        + deletedNoWarranty + " Repair items without warranty\n"
                        + deletedWithWarranty + " Repair items with warranty";
                JOptionPane.showMessageDialog(this, message,
                        "Auto Delete Completed", JOptionPane.INFORMATION_MESSAGE);
            } else {
                System.out.println("No old RepairBill items found for deletion.");
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Auto-delete failed: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void startAutoDeleteTimer() {
        Timer timer = new Timer(true); // true → runs in background

        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                autoDeleteOldrepairbills();
            }
        },
                0, // Run immediately at startup
                24 * 60 * 60 * 1000L);    // Repeat every 24 hours (in milliseconds)

    }

    public static void main(String args[]) {

        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JFormattedTextField balanceField;
    private javax.swing.JTextField customerMobileField;
    private javax.swing.JFormattedTextField discountField;
    private javax.swing.JTextField fn;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private javax.swing.JButton jButton8;
    private javax.swing.JComboBox<String> jComboBox1;
    private com.toedter.calendar.JDateChooser jDateChooser1;
    private com.toedter.calendar.JDateChooser jDateChooser2;
    private com.toedter.calendar.JDateChooser jDateChooserFrom;
    private com.toedter.calendar.JDateChooser jDateChooserTo;
    private javax.swing.JFormattedTextField jFormattedTextField1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel16;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel18;
    private javax.swing.JLabel jLabel19;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel20;
    private javax.swing.JLabel jLabel21;
    private javax.swing.JLabel jLabel22;
    private javax.swing.JLabel jLabel23;
    private javax.swing.JLabel jLabel24;
    private javax.swing.JLabel jLabel25;
    private javax.swing.JLabel jLabel26;
    private javax.swing.JLabel jLabel27;
    private javax.swing.JLabel jLabel28;
    private javax.swing.JLabel jLabel29;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JTable jTable1;
    private javax.swing.JTextArea jTextArea1;
    private javax.swing.JTextArea jTextArea2;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField4;
    private javax.swing.JTextField jTextField5;
    private javax.swing.JTextField jTextField6;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    private javax.swing.JTextField ln1;
    private javax.swing.JFormattedTextField netTotalField;
    private javax.swing.JFormattedTextField paymentField;
    private javax.swing.JButton printInvoiceButton1;
    private javax.swing.JTextField repairNumberField;
    private javax.swing.JTable repairSearchTable;
    private javax.swing.JLabel tecLable;
    private javax.swing.JFormattedTextField totalField;
    private javax.swing.JFormattedTextField werrantystart;
    // End of variables declaration//GEN-END:variables
}

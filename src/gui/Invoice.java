package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import java.io.FileOutputStream;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Chunk;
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
import java.io.IOException;
import java.util.TimerTask;
import javax.swing.JFileChooser;
import java.util.Timer;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import modle.MySQL2;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;

public class Invoice extends javax.swing.JFrame {

    private KeyEventDispatcher scannerDispatcher;
    StringBuilder invoiceBarcodeBuffer = new StringBuilder();
    long lastKeyTime = 0;
    javax.swing.Timer globalScanTimer;
    boolean isScannerInput = false;
    HashMap<String, InvoiceItem> InvoiceItemMap = new HashMap<>();

    private String employeeEmail;
    private String employeeFname;

    private void currentDateTime() {
        java.util.Date d = new java.util.Date();
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
        jTextField7.setText(df.format(d));

        SimpleDateFormat tf = new SimpleDateFormat("HH:mm:ss");
        jTextField8.setText(tf.format(d));
    }

    public Invoice(String empEmail, String fname) {
        initComponents();

        globalScanTimer = new javax.swing.Timer(200, new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                globalScanTimer.stop();
                String scannedBarcode = invoiceBarcodeBuffer.toString().trim();

                if (isScannerInput && scannedBarcode.length() > 0) {
                    System.out.println("Processing Scan: " + scannedBarcode);

                    // වැරදිලා ටයිප් වුනු මුල් අකුර මකනවා
                    removeLeakedInput(scannedBarcode);

                    // බඩු ලෝඩ් කරනවා (Stock Table එකෙන්)
                    handleScannedInvoiceItem(scannedBarcode);
                }

                invoiceBarcodeBuffer.setLength(0);
                isScannerInput = false;
            }
        });
        globalScanTimer.setRepeats(false);

        // --- GLOBAL KEY LISTENER ---
        // --- GLOBAL KEY LISTENER (UPDATED) ---
// පරණ Listener එකක් තිබුනොත් අයින් කරන්න (Safety Check)
        if (this.scannerDispatcher != null) {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this.scannerDispatcher);
        }

        this.scannerDispatcher = new java.awt.KeyEventDispatcher() {
            @Override
            public boolean dispatchKeyEvent(java.awt.event.KeyEvent e) {
                if (e.getID() == java.awt.event.KeyEvent.KEY_TYPED) {
                    char c = e.getKeyChar();
                    long currentTime = System.currentTimeMillis();
                    long timeDiff = currentTime - lastKeyTime;
                    lastKeyTime = currentTime;

                    if (timeDiff > 75) {
                        // Manual Typing
                        invoiceBarcodeBuffer.setLength(0);
                        isScannerInput = false;
                        invoiceBarcodeBuffer.append(c);
                        return false;
                    } else {
                        // Scanner
                        isScannerInput = true;
                        invoiceBarcodeBuffer.append(c);
                        e.consume();
                        return true;
                    }
                }

                if (e.getID() == java.awt.event.KeyEvent.KEY_TYPED) {
                    globalScanTimer.restart();
                }

                // Enter Key Logic
                if (e.getID() == java.awt.event.KeyEvent.KEY_RELEASED
                        && (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER)) {
                    if (invoiceBarcodeBuffer.length() > 0 && isScannerInput) {
                        globalScanTimer.stop();
                        String scannedBarcode = invoiceBarcodeBuffer.toString().trim();

                        removeLeakedInput(scannedBarcode);
                        handleScannedInvoiceItem(scannedBarcode);

                        invoiceBarcodeBuffer.setLength(0);
                        e.consume();
                        return true;
                    }
                }
                return false;
            }
        };

// Listener එක Active කරන්න
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this.scannerDispatcher);

// Window එක X ලකුණින් වැහුවොත් Listener අයින් කරන්න
        this.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (scannerDispatcher != null) {
                    java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(scannerDispatcher);
                }
            }
        });
        javax.swing.JLabel footerLabel = new javax.swing.JLabel("Software Developed By - Dhesitha Sithum");
        footerLabel.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD | java.awt.Font.ITALIC, 14));
        footerLabel.setForeground(new java.awt.Color(100, 100, 100));
        footerLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        footerLabel.setBounds(0, this.getHeight() - 70, this.getWidth(), 30);
        this.getLayeredPane().add(footerLabel, javax.swing.JLayeredPane.POPUP_LAYER);
        autoDeleteOldInvoices();
        startAutoDeleteTimer();

        this.employeeEmail = empEmail;
        this.employeeFname = fname;

        if (empEmail != null) {
            employeeLable.setText(empEmail);
        } else {
            employeeLable.setText(signin.getEmployeeEmail());
        }

        if (fname != null) {
            jTextField3.setText(fname);
        } else {
            jTextField3.setText(signin.getEmployeefname());
        }

        employeeLable.setEnabled(false);
        jTextField3.setEditable(false);

        customerMobileField.setEditable(true);
        customernamefield.setEditable(true);
        jTextField9.setEditable(true);

        generateInvoiceID();
        currentDateTime();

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

    private void handleScannedInvoiceItem(String barcode) {
        barcode = barcode.trim();
        if (barcode.isEmpty()) {
            return;
        }

        try {
            // *** මෙන්න වෙනස: අපි හොයන්නේ STOCK Table එකෙන් ***
            String query = "SELECT stock.product_id, stock.productname, brand.brandname, stock.selling_price, stock.qty "
                    + "FROM stock "
                    + "LEFT JOIN brand ON stock.brand_brand_id = brand.brand_id "
                    + "WHERE (stock.barcode_no = '" + barcode + "' OR stock.product_id = '" + barcode + "') "
                    + "AND stock.status = '1'";

            ResultSet rs = MySQL2.executesearch(query);

            if (rs.next()) {
                jTextField6.setText("");
                jTextField6.setText(rs.getString("product_id"));

                String brand = rs.getString("brandname");
                jLabel14.setText(brand != null ? brand : "Unknown");

                jLabel15.setText(rs.getString("productname"));
                jTextField5.setText(rs.getString("selling_price"));
                jTextField1.setText(rs.getString("qty"));

                jFormattedTextField1.setValue(1);
                jFormattedTextField1.grabFocus();
                jFormattedTextField1.selectAll();
            } else {
                java.awt.Toolkit.getDefaultToolkit().beep();
                // මෙතන Product not found කියලා එන්න ඕන
                JOptionPane.showMessageDialog(this, "Product not found: " + barcode, "Error", JOptionPane.WARNING_MESSAGE);
                jTextField6.setText("");
                jTextField6.grabFocus();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void removeLeakedInput(String barcode) {
        java.awt.Component focusOwner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focusOwner instanceof javax.swing.text.JTextComponent) {
            javax.swing.text.JTextComponent field = (javax.swing.text.JTextComponent) focusOwner;
            String text = field.getText();
            if (barcode.length() > 0 && text.length() > 0) {
                String firstChar = barcode.substring(0, 1);
                if (text.endsWith(firstChar)) {
                    field.setText(text.substring(0, text.length() - 1));
                }
            }
        }
    }

    private void generateInvoiceID() {
        Long id = System.currentTimeMillis();
        InvoiceNumberField.setText(String.valueOf(id));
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

    private void loadInvoiceItem() {
        DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
        model.setRowCount(0);

        total = 0;

        for (InvoiceItem invoiceItem : InvoiceItemMap.values()) {
            Vector<String> vector = new Vector<>();
            vector.add(invoiceItem.getInvoiceNumber());
            vector.add(invoiceItem.getCustomername());
            vector.add(invoiceItem.getCustomermobile());
            vector.add(invoiceItem.getStockID());
            vector.add(invoiceItem.getBrand());
            vector.add(invoiceItem.getName());
            vector.add(invoiceItem.getQty());
            vector.add(invoiceItem.getSellingPrice());
            vector.add(invoiceItem.getWarrantyperiod());

            double itemTotal = Double.parseDouble(invoiceItem.getQty()) * Double.parseDouble(invoiceItem.getSellingPrice());
            total += itemTotal;
            vector.add(String.valueOf(itemTotal));
            model.addRow(vector);
        }
        totalField.setText(String.valueOf(total));
        calculate();
    }

    public JTextField getjTextField2() {
        return customerMobileField;
    }

    public JTextField getjte() {
        return customernamefield;
    }

    //stockid
    public JTextField getjTextField6() {
        return jTextField6;
    }

    //brand name
    public JLabel getjLabel14() {
        return jLabel14;
    }

    //product name
    public JLabel getjLabel15() {
        return jLabel15;
    }

    //selling price  jTextField5
    public JTextField getjTextField5() {
        return jTextField5;
    }

//qty
    public JFormattedTextField getjFormattedTextField1() {
        return jFormattedTextField1;
    }

    //Avalable qty jLabel23
    public JTextField getjtextfield1() {
        return jTextField1;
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

            printInvoiceButton.setEnabled(balance >= 0);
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
            printInvoiceButton.setEnabled(false);
        } else {
            printInvoiceButton.setEnabled(true);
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
        employeeLable = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        InvoiceNumberField = new javax.swing.JTextField();
        jLabel5 = new javax.swing.JLabel();
        customerMobileField = new javax.swing.JTextField();
        jLabel7 = new javax.swing.JLabel();
        jTextField3 = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        jLabel8 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        jFormattedTextField1 = new javax.swing.JFormattedTextField();
        jLabel13 = new javax.swing.JLabel();
        jTextField5 = new javax.swing.JTextField();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jLabel26 = new javax.swing.JLabel();
        customernamefield = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        jTextField6 = new javax.swing.JTextField();
        jLabel11 = new javax.swing.JLabel();
        jLabel12 = new javax.swing.JLabel();
        jTextField7 = new javax.swing.JTextField();
        jTextField8 = new javax.swing.JTextField();
        jLabel16 = new javax.swing.JLabel();
        jTextField9 = new javax.swing.JTextField();
        jLabel17 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jPanel2 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jPanel3 = new javax.swing.JPanel();
        jLabel18 = new javax.swing.JLabel();
        jLabel19 = new javax.swing.JLabel();
        totalField = new javax.swing.JFormattedTextField();
        discountField = new javax.swing.JFormattedTextField();
        paymentField = new javax.swing.JFormattedTextField();
        balanceField = new javax.swing.JFormattedTextField();
        jLabel21 = new javax.swing.JLabel();
        jLabel22 = new javax.swing.JLabel();
        printInvoiceButton = new javax.swing.JButton();
        jLabel24 = new javax.swing.JLabel();
        werrantystart = new javax.swing.JTextField();
        n = new javax.swing.JLabel();
        netTotalField = new javax.swing.JTextField();
        jButton4 = new javax.swing.JButton();
        jTextField2 = new javax.swing.JTextField();
        jButton5 = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        invoiceSearchTable = new javax.swing.JTable();
        jButton6 = new javax.swing.JButton();
        jDateChooserFrom = new com.toedter.calendar.JDateChooser();
        jDateChooserTo = new com.toedter.calendar.JDateChooser();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Invoice");
        setResizable(false);

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel1.setFont(new java.awt.Font("Gadugi", 1, 36)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-invoice-50.png"))); // NOI18N
        jLabel1.setText("Invoice");

        jLabel3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel3.setText("Employee");

        employeeLable.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        employeeLable.setText("EMPLOYEE EMAIL");

        jLabel2.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel2.setText("Invoice Number");

        InvoiceNumberField.setEditable(false);
        InvoiceNumberField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel5.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel5.setText("Customer Name");

        customerMobileField.setEditable(false);
        customerMobileField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel7.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel7.setText("Stock");

        jTextField3.setEditable(false);
        jTextField3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jButton1.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton1.setForeground(new java.awt.Color(51, 51, 255));
        jButton1.setText("Select");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jLabel8.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel8.setText("Quantity");

        jLabel9.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel9.setText("Brand");

        jLabel14.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel14.setText("PRODUCT BRAND HERE");

        jLabel10.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel10.setText("Name");

        jLabel15.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel15.setText("PRODUCT NAME HERE");

        jFormattedTextField1.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(new javax.swing.text.NumberFormatter(new java.text.DecimalFormat("#0.00"))));
        jFormattedTextField1.setHorizontalAlignment(javax.swing.JTextField.CENTER);
        jFormattedTextField1.setText("0");
        jFormattedTextField1.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel13.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel13.setText("Selling Price");

        jTextField5.setEditable(false);
        jTextField5.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jButton2.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton2.setForeground(new java.awt.Color(255, 0, 51));
        jButton2.setText("Clear All");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jButton3.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jButton3.setForeground(new java.awt.Color(51, 255, 0));
        jButton3.setText("Add to Invoice");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jLabel26.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel26.setText("Customer Mobile");

        customernamefield.setEditable(false);
        customernamefield.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel4.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel4.setText("Employee  Name");

        jTextField6.setEditable(false);
        jTextField6.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jTextField6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jTextField6ActionPerformed(evt);
            }
        });

        jLabel11.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel11.setText("Date");

        jLabel12.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel12.setText("Time");

        jTextField7.setEditable(false);
        jTextField7.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jTextField8.setEditable(false);
        jTextField8.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel16.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel16.setText("Warranty Period");

        jTextField9.setEditable(false);
        jTextField9.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel17.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel17.setText("Quantity in Stock");

        jTextField1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(32, 32, 32)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel2)
                            .addComponent(jLabel5))
                        .addGap(29, 29, 29)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(customernamefield, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(InvoiceNumberField, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(jLabel26)
                        .addGap(18, 18, 18)
                        .addComponent(customerMobileField, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 192, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel3)
                        .addGap(18, 18, 18)
                        .addComponent(employeeLable, javax.swing.GroupLayout.PREFERRED_SIZE, 185, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(5, 5, 5)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel8)
                    .addComponent(jLabel7)
                    .addComponent(jLabel4))
                .addGap(20, 20, 20)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(jFormattedTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 123, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(46, 46, 46)
                        .addComponent(jLabel16)
                        .addContainerGap())
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, 217, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 217, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(125, 125, 125)
                                .addComponent(jTextField9, javax.swing.GroupLayout.PREFERRED_SIZE, 282, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(72, 72, 72)
                                .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 71, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(57, 57, 57))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jLabel11))
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                        .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel1Layout.createSequentialGroup()
                                            .addGap(18, 18, 18)
                                            .addComponent(jLabel13)
                                            .addGap(31, 31, 31)
                                            .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, 205, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel1Layout.createSequentialGroup()
                                            .addGap(94, 94, 94)
                                            .addComponent(jLabel14)
                                            .addGap(33, 33, 33)
                                            .addComponent(jLabel12))))
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addGap(3, 3, 3)
                                        .addComponent(jLabel17))
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, 205, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, 205, javax.swing.GroupLayout.PREFERRED_SIZE))))
                                .addGap(0, 0, Short.MAX_VALUE))))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, 456, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 321, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 217, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(jLabel9)
                                    .addComponent(jLabel10))
                                .addGap(38, 38, 38)
                                .addComponent(jLabel15, javax.swing.GroupLayout.PREFERRED_SIZE, 207, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE))))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(0, 0, Short.MAX_VALUE)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                        .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                .addGap(10, 10, 10)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(43, 43, 43))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jFormattedTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel16, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jTextField9, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(5, 5, 5))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel15, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(employeeLable, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                .addGap(10, 10, 10)
                                .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jLabel1)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(InvoiceNumberField, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel7, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(28, 28, 28)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(customernamefield, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(28, 28, 28)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel26, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(customerMobileField, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addGap(0, 0, Short.MAX_VALUE))))
        );

        jTable1.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Invoice Number", "Customer Name", "Customer Mobile", "Stock Id", "Brand", "Product Name", "Quantity", "Selling Price", "Warrenty Period", "Total"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(jTable1);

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
        balanceField.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N

        jLabel21.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel21.setText("Pay Amount");

        jLabel22.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel22.setText("Balance");

        printInvoiceButton.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        printInvoiceButton.setText("Print and Save Invoice");
        printInvoiceButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                printInvoiceButtonActionPerformed(evt);
            }
        });

        jLabel24.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        jLabel24.setText("Warrenty Start Date");

        werrantystart.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        n.setFont(new java.awt.Font("Gadugi", 1, 18)); // NOI18N
        n.setText("Total Amount");

        netTotalField.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(printInvoiceButton, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jLabel21, javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel3Layout.createSequentialGroup()
                                .addComponent(n)
                                .addGap(72, 72, 72)
                                .addComponent(netTotalField))
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel22)
                                    .addComponent(jLabel24)
                                    .addComponent(jLabel18)
                                    .addComponent(jLabel19))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 20, Short.MAX_VALUE)
                                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(totalField, javax.swing.GroupLayout.DEFAULT_SIZE, 215, Short.MAX_VALUE)
                                    .addComponent(werrantystart)
                                    .addComponent(paymentField)
                                    .addComponent(balanceField, javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(discountField, javax.swing.GroupLayout.Alignment.TRAILING))))))
                .addGap(15, 15, 15))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(25, 25, 25)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel19)
                    .addComponent(totalField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(20, 20, 20)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel18)
                    .addComponent(discountField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(20, 20, 20)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel21)
                    .addComponent(paymentField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(20, 20, 20)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel22)
                    .addComponent(balanceField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(werrantystart, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel24))
                .addGap(18, 18, 18)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(n)
                    .addComponent(netTotalField, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(4, 4, 4)
                .addComponent(printInvoiceButton, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jButton4.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton4.setForeground(new java.awt.Color(255, 0, 0));
        jButton4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-go-back (1).gif"))); // NOI18N
        jButton4.setText("Back");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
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

        invoiceSearchTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null}
            },
            new String [] {
                "invoice_no", "date", "customer", "mobile", "product_name", "total", "paid", "balance", "warranty_start", "warranty_period"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane2.setViewportView(invoiceSearchTable);
        if (invoiceSearchTable.getColumnModel().getColumnCount() > 0) {
            invoiceSearchTable.getColumnModel().getColumn(3).setResizable(false);
        }

        jButton6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton6.setText("Clear All");
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 1045, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel2Layout.createSequentialGroup()
                                .addComponent(jDateChooserFrom, javax.swing.GroupLayout.PREFERRED_SIZE, 207, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(87, 87, 87)
                                .addComponent(jDateChooserTo, javax.swing.GroupLayout.PREFERRED_SIZE, 207, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 501, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(75, 75, 75)
                        .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(30, 30, 30)
                        .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 184, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jButton4))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 1520, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 88, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jDateChooserFrom, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jDateChooserTo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 145, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(28, 28, 28)
                        .addComponent(jButton4)
                        .addGap(19, 19, 19)))
                .addContainerGap(26, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(5, 5, 5))
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(14, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(19, Short.MAX_VALUE))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        if (this.scannerDispatcher != null) {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this.scannerDispatcher);
            this.scannerDispatcher = null;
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
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
//        Stock stock = new Stock();
//        stock.setVisible(true);
//        stock.setInvoice(this);

        try {
            // Open Stock window
            Stock stock = new Stock();
            stock.setVisible(true);

            // Pass Repair_Bill reference
            stock.setInvoice(this);

            // Correct SQL query
            String query = "SELECT * FROM `stock` "
                    + "INNER JOIN `brand` ON `stock`.`brand_brand_id` = `brand`.`brand_id` "
                    + "INNER JOIN `category` ON `stock`.`category_category_id` = `category`.`category_id` "
                    + "WHERE LOWER(TRIM(`category`.`category_name`)) <> 'Repair parts' "
                    + "ORDER BY `stock`.`product_id` ASC";

            // Load filtered data into Stock table
            stock.loadStockData(query);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error opening Stock interface for Repair Parts: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }

    }//GEN-LAST:event_jButton1ActionPerformed


    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed

        try {
            double quantity = 0;
            String stockId = jTextField6.getText().trim();
            String brand = jLabel14.getText().trim();
            String productName = jLabel15.getText().trim();
            String invoicenumber = InvoiceNumberField.getText().trim();
            String customername = customernamefield.getText().trim();
            String customermobile = customerMobileField.getText().trim();
            String qty = jFormattedTextField1.getText().trim();
            String sellingPrice = jTextField5.getText().trim();
            String warrantyperiod = jTextField9.getText().trim();

            if (!customermobile.matches("^(?:0|94|\\+94|0094)?(?:(11|21|23|24|25|26|27|31|32|33|34|35|36|37|38|41|45|47|51|52|54|55|57|63|65|66|67|81|91)(0|2|3|4|5|7|9)|7(0|1|2|4|5|6|7|8)\\d)\\d{6}$")) {
                JOptionPane.showMessageDialog(this, "Please enter a valid Mobile Number", "warning", JOptionPane.WARNING_MESSAGE);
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
                customernamefield.requestFocus();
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
            } else if (warrantyperiod.matches("^(?i)(1|2}3)\\s*week$|^(?i)(1|3|4|5|6)\\s*month$|^(?i)(1|2)\\s*year$")) {
                warrentystartdate = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
            } else {
                JOptionPane.showMessageDialog(this,
                        "Invalid warranty format. Use one of: '1 week', '2 week', '1 month', '3 month', '6 month', '1 year', or '2 year'.",
                        "Invalid Warranty",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }

            InvoiceItem invoiceItem = new InvoiceItem();
            invoiceItem.setInvoiceNumber(invoicenumber);
            invoiceItem.setCustomername(customername);
            invoiceItem.setCustomermobile(customermobile);
            invoiceItem.setWarrantyperiod(warrantyperiod);
            invoiceItem.setWarrantyStartdate(warrentystartdate);
            invoiceItem.setBrand(brand);
            invoiceItem.setName(productName);
            invoiceItem.setQty(qty);
            invoiceItem.setSellingPrice(sellingPrice == null ? "0" : sellingPrice);
            invoiceItem.setStockID(stockId);

            if (InvoiceItemMap.get(stockId) == null) {
                InvoiceItemMap.put(stockId, invoiceItem);

            } else {

                InvoiceItem found = InvoiceItemMap.get(stockId);

                int option = JOptionPane.showConfirmDialog(this, "Do you want to Update the Quantity of Product :" + productName, "Message",
                        JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);

                if (option == JOptionPane.YES_OPTION) {
                    found.setQty(String.valueOf(Double.parseDouble(found.getQty()) + Double.parseDouble(qty)));
                }

            }

            loadInvoiceItem();
            JOptionPane.showMessageDialog(this, "Product added successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

            jTextField6.setText("");
            jLabel14.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jTextField5.setText("");
            jTextField1.setText("");
            jFormattedTextField1.setText("0");
            jTextField9.setText("");
            werrantystart.setText("");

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

    private void printInvoiceButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_printInvoiceButtonActionPerformed
        try {

            String invoiceID = InvoiceNumberField.getText();
            String customerMobile = customerMobileField.getText();
            String customerName = customernamefield.getText();
            String employeeEmail = employeeLable.getText();
            String warrantyperiod = jTextField9.getText();
            String warrantystartdate = werrantystart.getText();
            String dateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            String paidAmount = paymentField.getText();
            String discount = String.valueOf(discountField.getText());
            String balance = String.valueOf(balanceField.getText());
            String total = String.valueOf(totalField.getText());

            if (customerName.isEmpty() || customerMobile.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter customer name and mobile number.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (!isValidMobile(customerMobile)) {
                JOptionPane.showMessageDialog(this, "Please enter a valid 10-digit mobile number (e.g. 07XXXXXXXX).", "Invalid Mobile", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (InvoiceItemMap.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please add at least one item to the invoice.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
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

            //insert to inovice
            MySQL2.executeIUD(
                    "INSERT INTO `invoice` (`id`,`datetime`,`paid_amount`,`discount`,`balance`,`employee_empid`,`customer_cus_id`,`total`) VALUES('"
                    + invoiceID + "','" + dateTime + "','" + paidAmount + "','" + discount + "','" + balance + "','" + empID + "','" + cusID + "','" + netTotalField.getText() + "')"
            );

            //insert to inovice
            for (InvoiceItem invoiceItem : InvoiceItemMap.values()) {
                String warrantyPeriod = invoiceItem.getWarrantyperiod();
                String warrantyStartDate = invoiceItem.getWarrantyStartdate();

                String sql;
                if (warrantyPeriod == null || warrantyPeriod.trim().isEmpty() || warrantyPeriod.equalsIgnoreCase("No Warranty")) {
                    // No warranty
                    MySQL2.executeIUD("INSERT INTO invoice_item (quantity, invoice_id, stock_product_id, warrantyperiod, warrentystartdate) "
                            + "VALUES ('" + invoiceItem.getQty() + "', '" + invoiceID + "', '" + invoiceItem.getStockID() + "', 'No Warranty', NULL)");
                } else {
                    // With warranty
                    if (warrantyStartDate == null || warrantyStartDate.trim().isEmpty()) {
                        warrantyStartDate = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
                    }
                    MySQL2.executeIUD("INSERT INTO invoice_item (quantity, invoice_id, stock_product_id, warrantyperiod, warrentystartdate) "
                            + "VALUES ('" + invoiceItem.getQty() + "', '" + invoiceID + "', '" + invoiceItem.getStockID() + "', '"
                            + warrantyPeriod + "', '" + warrantyStartDate + "')");
                }

                //stock Update
                MySQL2.executeIUD("UPDATE `stock` SET `qty` =`qty`-'" + invoiceItem.getQty() + "' WHERE `product_id`='" + invoiceItem.getStockID() + "'");
                //stock Update
            }

            JOptionPane.showMessageDialog(this, "Invoice saved successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

            generateInvoicePDF(invoiceID, dateTime, customerName, customerMobile, employeeEmail, warrantystartdate,
                    warrantyperiod, paidAmount, discount, balance, total);

            // --- Reset the form ---
            InvoiceItemMap.clear();
            ((DefaultTableModel) jTable1.getModel()).setRowCount(0);
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            InvoiceNumberField.setText("");
            customernamefield.setText("");
            customerMobileField.setText("");
            jTextField6.setText("");
            jLabel14.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jFormattedTextField1.setText("");
            jTextField5.setText("");
            jTextField9.setText("");
            werrantystart.setText("");
            jTextField7.setText(" ");
            jTextField8.setText(" ");
            jTextField9.setText(" ");
            netTotalField.setText("0");
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            jTextField2.setText(" ");
            jTextField1.setText(" ");

            jDateChooserFrom.setDate(null);
            jDateChooserTo.setDate(null);

            DefaultTableModel model1 = (DefaultTableModel) jTable1.getModel();
            model1.setRowCount(0);

            DefaultTableModel model2 = (DefaultTableModel) invoiceSearchTable.getModel();
            model2.setRowCount(0);

            generateInvoiceID();
            currentDateTime();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error saving invoice: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }


    }//GEN-LAST:event_printInvoiceButtonActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        clearAllFields();


    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
        advancedInvoiceSearch();
    }//GEN-LAST:event_jButton5ActionPerformed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        jTextField2.setText(" ");
        DefaultTableModel model = (DefaultTableModel) invoiceSearchTable.getModel();
        model.setRowCount(0);
        jDateChooserFrom.setDate(null);
        jDateChooserTo.setDate(null);

    }//GEN-LAST:event_jButton6ActionPerformed

    private void jTextField6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jTextField6ActionPerformed
        String barcode = jTextField6.getText().trim();
        if (!barcode.isEmpty()) {
            handleScannedInvoiceItem(barcode);
        }


    }//GEN-LAST:event_jTextField6ActionPerformed

    private void advancedInvoiceSearch() {

        try {
            String searchText = jTextField2.getText().trim();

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
                        "Please enter Invoice Number / Customer Mobile Number or select a Date Range.",
                        "Input Required",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            // --- Build query dynamically ---
            StringBuilder query = new StringBuilder();
            query.append("SELECT i.id AS invoice_no, i.datetime AS date, ");
            query.append("c.customer_name AS customer, c.mobile_no AS mobile, ");
            query.append("p.productname AS product_name, ");
            query.append("i.total AS total, i.paid_amount AS paid, i.balance AS balance, ");
            query.append("COALESCE(ii.warrentystartdate, 'No Warranty') AS warranty_start, ");
            query.append("COALESCE(ii.warrantyperiod, 'No Warranty') AS warranty_period ");
            query.append("FROM invoice i ");
            query.append("LEFT JOIN customer c ON i.customer_cus_id = c.cus_id ");
            query.append("LEFT JOIN invoice_item ii ON i.id = ii.invoice_id ");
            query.append("LEFT JOIN stock p ON ii.stock_product_id = p.product_id ");
            query.append("WHERE 1=1 ");

            if (!searchText.isEmpty()) {
                query.append("AND (CAST(i.id AS CHAR) LIKE '%").append(searchText).append("%' ")
                        .append("OR c.customer_name LIKE '%").append(searchText).append("%' ")
                        .append("OR c.mobile_no LIKE '%").append(searchText).append("%' ")
                        .append("OR p.productname LIKE '%").append(searchText).append("%') ");
            }

            if (fromDate != null && toDate != null) {
                query.append("AND DATE(i.datetime) BETWEEN '").append(fromDate).append("' AND '").append(toDate).append("' ");
            } else if (fromDate != null) {
                query.append("AND DATE(i.datetime) >= '").append(fromDate).append("' ");
            } else if (toDate != null) {
                query.append("AND DATE(i.datetime) <= '").append(toDate).append("' ");
            }
            query.append("ORDER BY i.datetime DESC ");

            // --- Add date filter if both dates given ---
            if (fromDate != null && toDate != null) {
                query.append(" AND DATE(i.datetime) BETWEEN '")
                        .append(fromDate)
                        .append("' AND '")
                        .append(toDate)
                        .append("'");
            }

            ResultSet resultset = MySQL2.executesearch(query.toString());

            DefaultTableModel model = (DefaultTableModel) invoiceSearchTable.getModel();
            model.setRowCount(0);

            boolean found = false;

            while (resultset.next()) {
                Vector<String> vector = new Vector<>();
                vector.add(resultset.getString("invoice_no"));
                vector.add(resultset.getString("date"));
                vector.add(resultset.getString("customer"));
                vector.add(resultset.getString("mobile"));
                vector.add(resultset.getString("product_name"));
                vector.add(resultset.getString("total"));
                vector.add(resultset.getString("paid"));
                vector.add(resultset.getString("balance"));
                vector.add(resultset.getString("warranty_start"));
                vector.add(resultset.getString("warranty_period"));
                model.addRow(vector);
                found = true;
            }

            if (!found) {
                JOptionPane.showMessageDialog(this,
                        "No invoice found for: " + searchText,
                        "Not Found",
                        JOptionPane.INFORMATION_MESSAGE);
            }

            invoiceSearchTable.setModel(model);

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

            InvoiceNumberField.setText("");
            customernamefield.setText("");
            customerMobileField.setText("");
            jTextField6.setText("");
            jLabel14.setText("PRODUCT BRAND HERE");
            jLabel15.setText("PRODUCT NAME HERE");
            jFormattedTextField1.setText("");
            jTextField5.setText("");
            jTextField9.setText("");
            werrantystart.setText("");
            jTextField7.setText(" ");
            jTextField8.setText(" ");
            jTextField9.setText(" ");
            netTotalField.setText("0");
            totalField.setText("0");
            discountField.setText("0");
            paymentField.setText("0");
            balanceField.setText("0");
            jTextField2.setText(" ");
            jTextField1.setText(" ");

            jDateChooserFrom.setDate(null);
            jDateChooserTo.setDate(null);

            DefaultTableModel model1 = (DefaultTableModel) jTable1.getModel();
            model1.setRowCount(0);

            DefaultTableModel model2 = (DefaultTableModel) invoiceSearchTable.getModel();
            model2.setRowCount(0);

            InvoiceItemMap.clear();
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Are you sure you want to clear all fields?",
                    "Confirm Clear",
                    JOptionPane.YES_NO_OPTION);

            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }

            JOptionPane.showMessageDialog(this, "All fields have been cleared successfully.",
                    "Cleared", JOptionPane.INFORMATION_MESSAGE);

            generateInvoiceID();
            currentDateTime();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error clearing fields: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void generateInvoicePDF(String invoiceID, String dateTime, String customerName, String customerMobile,
            String employeeEmail, String warrantyStart, String warrantyPeriod,
            String paidAmount, String discount, String balance, String total1) {

        try {

            String employeeName = "Unknown";
            try {
                ResultSet rsEmp = MySQL2.executesearch("SELECT first_name FROM employee WHERE email='" + employeeEmail + "'");
                if (rsEmp.next()) {
                    employeeName = rsEmp.getString("first_name");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            String invWPeriod = (warrantyPeriod == null || warrantyPeriod.trim().isEmpty()) ? "No Warranty" : warrantyPeriod.trim();
            String invWStart = (warrantyStart == null || warrantyStart.trim().isEmpty()) ? "" : warrantyStart.trim();

            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setSelectedFile(new File("Invoice_" + invoiceID + ".pdf"));
            if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            String filePath = fileChooser.getSelectedFile().getAbsolutePath();
            if (!filePath.toLowerCase().endsWith(".pdf")) {
                filePath += ".pdf";
            }

            Document document = new Document(PageSize.A5, 30, 15, 10, 10);
            PdfWriter.getInstance(document, new FileOutputStream(filePath));
            document.open();

            // --- Fonts ---
            Font titleFont = new Font(Font.FontFamily.HELVETICA, 14, Font.BOLD);
            Font headerFont = new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD);
            Font normalFont = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL);
            Font smallFont = new Font(Font.FontFamily.HELVETICA, 7, Font.NORMAL, BaseColor.DARK_GRAY);
            Font tableHeadFont = new Font(Font.FontFamily.HELVETICA, 8, Font.BOLD, BaseColor.WHITE);
            Font tableBodyFont = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL);

            // --- HEADER ---
            Paragraph title = new Paragraph("INVOICE", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(2f);
            document.add(title);

            Paragraph company = new Paragraph("ISURU MOBILE (Pvt) Ltd.", headerFont);
            company.setAlignment(Element.ALIGN_CENTER);
            company.setSpacingAfter(0f); // Space අඩු කළා
            document.add(company);

            Paragraph address = new Paragraph("No. 4/1 , Hadapangoda Road, Poruwadanda\nTel: 077-1196250", smallFont);
            address.setAlignment(Element.ALIGN_CENTER);
            address.setSpacingAfter(5f);
            document.add(address);

            LineSeparator ls = new LineSeparator();
            ls.setLineWidth(0.5f);
            document.add(new Chunk(ls));

            // --- INFO TABLE ---
            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(95f);
            infoTable.setSpacingBefore(2f);

            infoTable.addCell(makeInfoCell("Invoice No:", invoiceID, normalFont));
            infoTable.addCell(makeInfoCell("Date:", dateTime, normalFont));
            infoTable.addCell(makeInfoCell("Customer:", customerName, normalFont));
            infoTable.addCell(makeInfoCell("Mobile:", customerMobile, normalFont));
            infoTable.addCell(makeInfoCell("Employee:", employeeName, normalFont));

            String wText = invWPeriod.equals("No Warranty") ? "No Warranty" : invWPeriod + " (Start: " + invWStart + ")";
            infoTable.addCell(makeInfoCell("Warranty:", wText, normalFont));
            document.add(infoTable);

            // --- ITEM TABLE ---
            PdfPTable table = new PdfPTable(new float[]{1.5f, 2f, 2f, 1f, 1.5f, 2f, 1.5f});
            table.setWidthPercentage(95f);
            table.setSpacingBefore(5f);
            table.setHeaderRows(1);

            table.addCell(headerCell("ID", tableHeadFont));
            table.addCell(headerCell("Brand", tableHeadFont));
            table.addCell(headerCell("Item", tableHeadFont));
            table.addCell(headerCell("Qty", tableHeadFont));
            table.addCell(headerCell("Price", tableHeadFont));
            table.addCell(headerCell("W.Start", tableHeadFont));
            table.addCell(headerCell("Period", tableHeadFont));

            double subtotal = 0.0;
            ResultSet rsItems = MySQL2.executesearch(
                    "SELECT ii.quantity, ii.warrantyperiod, ii.warrentystartdate, s.productname, s.selling_price, b.brandname "
                    + "FROM invoice_item ii "
                    + "INNER JOIN stock s ON ii.stock_product_id = s.product_id "
                    + "INNER JOIN brand b ON s.brand_brand_id = b.brand_id "
                    + "WHERE ii.invoice_id = '" + invoiceID + "'");

            while (rsItems.next()) {
                int qty = rsItems.getInt("quantity");
                double price = rsItems.getDouble("selling_price");
                subtotal += qty * price;

                String wS = rsItems.getString("warrentystartdate");
                String wP = rsItems.getString("warrantyperiod");
                String effStart = (wS != null && !wS.isEmpty()) ? wS : "-";
                String effPeriod = (wP != null && !wP.isEmpty()) ? wP : "No";

                table.addCell(bodyCell(invoiceID, tableBodyFont));
                table.addCell(bodyCell(rsItems.getString("brandname"), tableBodyFont));
                table.addCell(bodyCell(rsItems.getString("productname"), tableBodyFont));
                table.addCell(bodyCell(String.valueOf(qty), tableBodyFont));
                table.addCell(bodyCell(String.format("%.2f", price), tableBodyFont));
                table.addCell(bodyCell(effStart, tableBodyFont));
                table.addCell(bodyCell(effPeriod, tableBodyFont));
            }
            document.add(table);

            PdfPTable summary = new PdfPTable(2);
            summary.setWidths(new float[]{3f, 2f});
            summary.setWidthPercentage(40f);
            summary.setHorizontalAlignment(Element.ALIGN_RIGHT);
            summary.setSpacingBefore(5f);

            Font labelFont = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD);
            Font valueFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL);

            // ගණනය කිරීම්
            double discountVal = Double.parseDouble((discount == null || discount.isEmpty()) ? "0" : discount);
            double totalAfterDiscount = subtotal - discountVal;
            double paid = Double.parseDouble((paidAmount == null || paidAmount.isEmpty()) ? "0" : paidAmount);
            double bal = Double.parseDouble((balance == null || balance.isEmpty()) ? "0" : balance);

            // ඔබ එවූ කේත කොටස මෙන්න (Updated for new Helper Methods)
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

            try {

                java.net.URL imageURL = getClass().getResource("/resources/conditions.png");

                if (imageURL != null) {
                    com.itextpdf.text.Image img = com.itextpdf.text.Image.getInstance(imageURL);

                    img.scaleToFit(document.getPageSize().getWidth() - 20, 150f);

                    img.setAlignment(Element.ALIGN_CENTER);
                    img.setSpacingBefore(5f);
                    document.add(img);
                } else {

                    Paragraph fallback = new Paragraph("Conditions Image Not Found!", smallFont);
                    fallback.setAlignment(Element.ALIGN_CENTER);
                    document.add(fallback);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }

            // --- Footer ---
            Paragraph footer = new Paragraph("Software by Dhesitha Sithum", new Font(Font.FontFamily.HELVETICA, 6, Font.ITALIC, BaseColor.GRAY));
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(2f);
            document.add(footer);

            document.close();
            JOptionPane.showMessageDialog(this, "Invoice Saved Successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
            printPDFDirectly(filePath);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

// ================= HELPER METHODS (UPDATED) =================
    private PdfPCell headerCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new BaseColor(45, 46, 62)); // Dark Gray
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(3f);
        return cell;
    }

    private PdfPCell bodyCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(2f);
        return cell;
    }

    private PdfPCell makeInfoCell(String label, String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(label + " " + (value == null ? "" : value), font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(2f);
        return cell;
    }

    private PdfPCell summaryLabel(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(2f);
        return cell;
    }

    private PdfPCell summaryValue(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(2f);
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

    private void autoDeleteOldInvoices() {
        try {
            // --- Delete invoice items without warranty older than 7 weeks ---
            String deleteNoWarranty = "DELETE ii "
                    + "FROM invoice_item ii "
                    + "INNER JOIN invoice i ON ii.invoice_id = i.id "
                    + "WHERE (ii.warrantyperiod IS NULL OR ii.warrantyperiod = '') "
                    + "AND i.datetime < DATE_SUB(NOW(), INTERVAL 7 WEEK)";

            int deletedNoWarranty = MySQL2.executeIUD(deleteNoWarranty);

            // --- Delete invoice items with warranty older than 13 months ---
            String deleteWithWarranty = "DELETE ii "
                    + "FROM invoice_item ii "
                    + "INNER JOIN invoice i ON ii.invoice_id = i.id "
                    + "WHERE (ii.warrantyperiod IS NOT NULL AND ii.warrantyperiod <> '') "
                    + "AND i.datetime < DATE_SUB(NOW(), INTERVAL 13 MONTH)";

            int deletedWithWarranty = MySQL2.executeIUD(deleteWithWarranty);

            // --- Notify user ---
            if (deletedNoWarranty > 0 || deletedWithWarranty > 0) {
                String message = "Old invoices have been automatically deleted:\n"
                        + deletedNoWarranty + " invoice items without warranty\n"
                        + deletedWithWarranty + " invoice items with warranty";
                JOptionPane.showMessageDialog(this, message,
                        "Auto Delete Completed", JOptionPane.INFORMATION_MESSAGE);
            } else {
                System.out.println("No old invoice items found for deletion.");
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
                autoDeleteOldInvoices();
            }
        },
                0, // Run immediately at startup
                24 * 60 * 60 * 1000L);    // Repeat every 24 hours (in milliseconds)

    }

    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        FlatMacDarkLaf.setup();

        /* Create and display the form */
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTextField InvoiceNumberField;
    private javax.swing.JFormattedTextField balanceField;
    private javax.swing.JTextField customerMobileField;
    private javax.swing.JTextField customernamefield;
    private javax.swing.JFormattedTextField discountField;
    private javax.swing.JLabel employeeLable;
    private javax.swing.JTable invoiceSearchTable;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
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
    private javax.swing.JLabel jLabel21;
    private javax.swing.JLabel jLabel22;
    private javax.swing.JLabel jLabel24;
    private javax.swing.JLabel jLabel26;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JTable jTable1;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField5;
    private javax.swing.JTextField jTextField6;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    private javax.swing.JTextField jTextField9;
    private javax.swing.JLabel n;
    private javax.swing.JTextField netTotalField;
    private javax.swing.JFormattedTextField paymentField;
    private javax.swing.JButton printInvoiceButton;
    private javax.swing.JFormattedTextField totalField;
    private javax.swing.JTextField werrantystart;
    // End of variables declaration//GEN-END:variables
}

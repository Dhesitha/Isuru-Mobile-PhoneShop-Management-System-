package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.itextpdf.text.Font;
import com.itextpdf.text.pdf.draw.LineSeparator;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.KeyEventDispatcher;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Vector;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import modle.MySQL2;

public final class sallery extends javax.swing.JFrame {

    private static HashMap<String, String> employeeTypeMap = new HashMap<>();

    StringBuilder salaryBarcodeBuffer = new StringBuilder();
    long lastKeyTime = 0;
    javax.swing.Timer globalScanTimer;
    boolean isScannerInput = false;
    private KeyEventDispatcher scannerDispatcher;

    public sallery() {
        initComponents();

        globalScanTimer = new javax.swing.Timer(200, new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                globalScanTimer.stop();
                String scannedBarcode = salaryBarcodeBuffer.toString().trim();

                if (isScannerInput && scannedBarcode.length() > 0) {
                    System.out.println("Processing (Timer): " + scannedBarcode);
                    removeLeakedInput(scannedBarcode);
                    handleScannedEmployee(scannedBarcode);
                }

                salaryBarcodeBuffer.setLength(0);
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
                        salaryBarcodeBuffer.setLength(0);
                        isScannerInput = false;
                        salaryBarcodeBuffer.append(c);
                        return false;
                    } else {
                        // Scanner
                        isScannerInput = true;
                        salaryBarcodeBuffer.append(c);
                        e.consume();
                        return true;
                    }
                }

                if (e.getID() == java.awt.event.KeyEvent.KEY_RELEASED
                        && (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER)) {

                    if (salaryBarcodeBuffer.length() > 0 && isScannerInput) {
                        globalScanTimer.stop();
                        String scannedBarcode = salaryBarcodeBuffer.toString().trim();
                        System.out.println("Processing (Enter): " + scannedBarcode);
                        removeLeakedInput(scannedBarcode);
                        handleScannedEmployee(scannedBarcode);
                        salaryBarcodeBuffer.setLength(0);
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

        showDate();
        showTime();
        loadDesignation();
        loadLastFiveMonthsSalary();
        jTextField1.getDocument()
                .addDocumentListener(new javax.swing.event.DocumentListener() {
                    @Override
                    public void insertUpdate(javax.swing.event.DocumentEvent e
                    ) {
                        searchEmployee();
                    }

                    @Override
                    public void removeUpdate(javax.swing.event.DocumentEvent e
                    ) {
                        searchEmployee();
                    }

                    @Override
                    public void changedUpdate(javax.swing.event.DocumentEvent e
                    ) {
                        searchEmployee();
                    }

                    private void searchEmployee() {
                        String empID = jTextField1.getText().trim();

                        if (!empID.isEmpty()) {
                            try {

                                LocalDate today = LocalDate.now();
                                LocalDate prevMonth = today.minusMonths(1);

                                String startDate = prevMonth.withDayOfMonth(1).toString();
                                String endDate = prevMonth.withDayOfMonth(prevMonth.lengthOfMonth()).toString();

                                String query = "SELECT "
                                        + "e.first_name AS empFirstName, "
                                        + "e.last_name AS empLastName, "
                                        + "et.name AS designation, "
                                        + "COALESCE(SUM(CASE WHEN a.status='Present' THEN 1 ELSE 0 END), 0) AS totalDays, "
                                        + "COALESCE(SUM(CASE WHEN a.status='Leave' THEN 1 ELSE 0 END), 0) AS leaveDays, "
                                        + "COALESCE(SUM(a.totalworkhours), 0) AS totalWorkHours, "
                                        + "COALESCE(SUM(a.ot_hours), 0) AS otHours "
                                        + "FROM employee e "
                                        + "LEFT JOIN attendence a ON e.empid = a.employee_empid "
                                        + "AND a.attendence_date >= '" + startDate + "' "
                                        + "AND a.attendence_date <= '" + endDate + "' "
                                        + "LEFT JOIN employee_type et ON e.employee_type_id = et.id "
                                        + "WHERE e.empid = '" + empID + "' "
                                        + "GROUP BY e.empid";

                                ResultSet rs = modle.MySQL2.executesearch(query);

                                if (rs.next()) {
                                    jTextField3.setText(rs.getString("empFirstName") + " " + rs.getString("empLastName"));
                                    jComboBox1.setSelectedItem(rs.getString("designation"));
                                    jTextField14.setText(rs.getString("totalDays"));
                                    jTextField18.setText(rs.getString("leaveDays"));
                                    jTextField17.setText(rs.getString("totalWorkHours"));
                                    jTextField16.setText(rs.getString("otHours"));
                                } else {
                                    jTextField3.setText("");
                                    jComboBox1.setSelectedIndex(0);
                                    jTextField14.setText("");
                                    jTextField18.setText("");
                                    jTextField17.setText("");
                                    jTextField16.setText("");
                                }

                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        } else {

                            jTextField3.setText("");
                            jComboBox1.setSelectedIndex(0);
                            jTextField14.setText("");
                            jTextField18.setText("");
                            jTextField17.setText("");
                            jTextField16.setText("");
                        }
                    }
                }
                );
    }

    // *** 1. Handle Scanned Barcode ***
    private void handleScannedEmployee(String barcode) {
        if (barcode.isEmpty()) {
            return;
        }

        try {
            // බාර්කෝඩ් එකෙන් Employee ID එක ගන්නවා
            String query = "SELECT empid FROM employee WHERE barcode_no = '" + barcode + "'";
            ResultSet rs = MySQL2.executesearch(query);

            if (rs.next()) {
                String empId = rs.getString("empid");

                // *** Magic Part ***
                // අපි Employee ID එක Text Field එකට දානවා.
                // එතකොට ඔයා කලින් ලියපු Document Listener එක ඉබේම වැඩ කරලා ඉතුරු ටික පුරවනවා.
                jTextField1.setText(empId);

            } else {
                java.awt.Toolkit.getDefaultToolkit().beep();
                JOptionPane.showMessageDialog(this, "Employee not found for Barcode: " + barcode, "Not Found", JOptionPane.WARNING_MESSAGE);
                jTextField1.setText("");
            }
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Scan Error: " + e.getMessage());
        }
    }

    // *** 2. Remove Leaked Input ***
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

    void showDate() {
        Date d = new Date();
        SimpleDateFormat s = new SimpleDateFormat("dd/MM/yyyy");
        jLabel13.setText(s.format(d));

    }

    void showTime() {

        new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                jLabel10.setText(s.format(d));

            }

        }
        ).start();

    }

    private void loadDesignation() {
        try {

            ResultSet resultset = MySQL2.executesearch("SELECT * FROM `employee_type`");

            Vector<String> vector = new Vector<>();
            vector.add("Select");

            while (resultset.next()) {
                vector.add(resultset.getString("name"));
                employeeTypeMap.put(resultset.getString("name"), resultset.getString("id"));
            }

            DefaultComboBoxModel model = new DefaultComboBoxModel(vector);
            jComboBox1.setModel(model);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jPanel2 = new javax.swing.JPanel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jTextField5 = new javax.swing.JTextField();
        jTextField6 = new javax.swing.JTextField();
        jTextField7 = new javax.swing.JTextField();
        jTextField12 = new javax.swing.JTextField();
        jLabel19 = new javax.swing.JLabel();
        jTextField15 = new javax.swing.JTextField();
        jTextField10 = new javax.swing.JTextField();
        jLabel11 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jTextField8 = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jComboBox1 = new javax.swing.JComboBox<>();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jLabel12 = new javax.swing.JLabel();
        jTextField3 = new javax.swing.JTextField();
        jLabel14 = new javax.swing.JLabel();
        jLabel16 = new javax.swing.JLabel();
        jPanel4 = new javax.swing.JPanel();
        jLabel15 = new javax.swing.JLabel();
        jTextField14 = new javax.swing.JTextField();
        jLabel17 = new javax.swing.JLabel();
        jTextField16 = new javax.swing.JTextField();
        jLabel18 = new javax.swing.JLabel();
        jTextField17 = new javax.swing.JTextField();
        jLabel20 = new javax.swing.JLabel();
        jTextField18 = new javax.swing.JTextField();
        jButton4 = new javax.swing.JButton();
        jLabel10 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jTextField2 = new javax.swing.JTextField();
        jButton3 = new javax.swing.JButton();
        jDateChooser1 = new com.toedter.calendar.JDateChooser();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Salary");
        setResizable(false);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-money-50.png"))); // NOI18N
        jLabel1.setText("Salary Management");

        jLabel2.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel2.setText("Employee ID");

        jLabel3.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel3.setText("Pay Date");

        jLabel4.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel4.setText("Designation");

        jTextField1.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jPanel2.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));
        jPanel2.setForeground(new java.awt.Color(255, 51, 51));

        jLabel5.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel5.setText("Atendence Allowance");

        jLabel6.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel6.setText("Commission");

        jLabel7.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel7.setText("OT Pay");

        jLabel8.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel8.setText("Other Ernings");

        jTextField5.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jTextField6.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jTextField7.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jTextField12.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel19.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel19.setText("Net Salary");

        jTextField15.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jTextField10.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel11.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel11.setText("Total Deduction");

        jLabel9.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel9.setText("Basic Salary");

        jTextField8.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jButton1.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton1.setText("Calculate Salary And Print");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(jLabel5))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel6)
                            .addComponent(jLabel7)
                            .addComponent(jLabel8)
                            .addComponent(jLabel11)
                            .addComponent(jLabel9)
                            .addComponent(jLabel19))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jButton1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jTextField10)
                    .addComponent(jTextField8)
                    .addComponent(jTextField6)
                    .addComponent(jTextField7)
                    .addComponent(jTextField5)
                    .addComponent(jTextField12)
                    .addComponent(jTextField15))
                .addGap(67, 67, 67))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel9)
                    .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel5)
                    .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel6)
                    .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel7)
                    .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel8)
                    .addComponent(jTextField12, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jTextField15, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel11))
                .addGap(15, 15, 15)
                .addComponent(jButton1)
                .addGap(15, 15, 15)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel19)
                    .addComponent(jTextField10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18))
        );

        jButton2.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton2.setForeground(new java.awt.Color(255, 0, 51));
        jButton2.setText("Clear");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jComboBox1.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        jTable1.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Employee ID", "Employee Name", "Basic Salary", "Designation", "Attendence Allownces", "Commission", "OT Pay", "Other Ernings", "Deduction", "Number of Attendence Date", "OT Hours", "Net Salary", "Pay Date"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(jTable1);

        jLabel12.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel12.setText("Employee Name");

        jTextField3.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel14.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel14.setText(" Time");

        jLabel16.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jPanel4.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel15.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel15.setText("Number of Attendence Date");

        jTextField14.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel17.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel17.setText("OT Hours");

        jTextField16.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel18.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel18.setText("Total Hours Worked");

        jTextField17.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel20.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel20.setText("Number of Leave Date");

        jTextField18.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel18)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jTextField17, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel17)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jTextField16, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel15)
                        .addGap(18, 18, 18)
                        .addComponent(jTextField14, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel20)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jTextField18, javax.swing.GroupLayout.PREFERRED_SIZE, 266, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(16, Short.MAX_VALUE))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel15)
                    .addComponent(jTextField14, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel20)
                    .addComponent(jTextField18, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel17)
                    .addComponent(jTextField16, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jTextField17, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel18))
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

        jLabel10.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel13.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jTextField2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jButton3.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton3.setText("View Pay Sheet");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jDateChooser1.setFont(new java.awt.Font("Segoe UI", 0, 16)); // NOI18N

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(44, 44, 44)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(jButton4)
                        .addGap(86, 86, 86)
                        .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 263, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(30, 30, 30)
                        .addComponent(jDateChooser1, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(33, 33, 33)
                        .addComponent(jButton3)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 121, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 1257, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(jPanel1Layout.createSequentialGroup()
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                        .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 256, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 426, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGap(43, 43, 43)
                                    .addComponent(jLabel3))
                                .addComponent(jLabel2)
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(jLabel12)
                                        .addComponent(jLabel4))
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addGroup(jPanel1Layout.createSequentialGroup()
                                            .addGap(18, 18, 18)
                                            .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 256, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                                            .addGap(18, 18, 18)
                                            .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 256, javax.swing.GroupLayout.PREFERRED_SIZE))))
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addGap(6, 6, 6)
                                    .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                    .addComponent(jLabel16)))
                            .addGap(18, 18, 18)
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, 209, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGap(41, 41, 41)
                                    .addComponent(jLabel14)
                                    .addGap(29, 29, 29)
                                    .addComponent(jLabel10, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addGap(15, 15, 15))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 68, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(25, 25, 25)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(15, 15, 15)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel4))
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(49, 49, 49)
                                .addComponent(jLabel16))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(33, 33, 33)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 109, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(15, 15, 15)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jButton2)
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jButton4)
                                .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(5, 5, 5))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jButton3)
                            .addComponent(jDateChooser1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(12, 12, 12))))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        if (this.scannerDispatcher != null) {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this.scannerDispatcher);
            this.scannerDispatcher = null;
        }

        // 2. Stop Timer
        if (globalScanTimer != null && globalScanTimer.isRunning()) {
            globalScanTimer.stop();
        }
        this.dispose();

        if (SessionData.userType == null || SessionData.userType.trim().isEmpty()) {
            javax.swing.JOptionPane.showMessageDialog(this,
                    "Session expired or user type not set! Please log in again.");
            new signin().setVisible(true);
            return;
        }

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

    public void loadLastFiveMonthsSalary() {
        try {
            DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
            model.setRowCount(0);

            String query
                    = "SELECT "
                    + "s.employee_empid, "
                    + "CONCAT(e.first_name, ' ', e.last_name) AS empName, "
                    + "s.basic_salary, "
                    + "et.name AS designation, "
                    + "s.attendence_allownces, "
                    + "s.commision, "
                    + "s.ot_pay, "
                    + "s.other_earnings, "
                    + "s.deductions, "
                    + "s.numberof_attendance_date, "
                    + "(SELECT COALESCE(SUM(ot_hours), 0) FROM attendence "
                    + " WHERE employee_empid = s.employee_empid "
                    + " AND MONTH(attendence_date) = MONTH(DATE_SUB(s.pay_date, INTERVAL 1 MONTH)) "
                    + " AND YEAR(attendence_date) = YEAR(DATE_SUB(s.pay_date, INTERVAL 1 MONTH))) AS otHours, "
                    + "s.netsalary, "
                    + "s.pay_date "
                    + "FROM sallery s "
                    + "INNER JOIN employee e ON s.employee_empid = e.empid "
                    + "INNER JOIN employee_type et ON e.employee_type_id = et.id "
                    + "WHERE s.pay_date >= DATE_SUB(CURDATE(), INTERVAL 5 MONTH) "
                    + "ORDER BY s.pay_date DESC";

            ResultSet rs = MySQL2.executesearch(query);

            while (rs.next()) {
                Vector<String> v = new Vector<>();
                v.add(rs.getString("employee_empid"));
                v.add(rs.getString("empName"));
                v.add(rs.getString("basic_salary"));
                v.add(rs.getString("designation"));
                v.add(rs.getString("attendence_allownces"));
                v.add(rs.getString("commision"));
                v.add(rs.getString("ot_pay"));
                v.add(rs.getString("other_earnings"));
                v.add(rs.getString("deductions"));
                v.add(rs.getString("numberof_attendance_date"));
                v.add(rs.getString("otHours"));
                v.add(rs.getString("netsalary"));
                v.add(rs.getString("pay_date"));

                model.addRow(v);
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Loading Error: " + e.getMessage());
        }
    }

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        calculateSalary();
        clearAll();


    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        clearAll();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        String empId = jTextField2.getText().trim();
        autoOpenLastPaysheet(empId);
    }//GEN-LAST:event_jButton3ActionPerformed

    public static boolean isEmployeeExists(String empId) {
        try {
            ResultSet rs = MySQL2.executesearch("SELECT empid FROM employee WHERE empid = '" + empId + "'");
            return rs.next(); // returns true if exists
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void calculateSalary() {
        try {

            jTextField1.setBackground(Color.WHITE);
            jTextField3.setBackground(Color.WHITE);
            jTextField5.setBackground(Color.WHITE);
            jTextField6.setBackground(Color.WHITE);
            jTextField7.setBackground(Color.WHITE);
            jTextField12.setBackground(Color.WHITE);
            jTextField15.setBackground(Color.WHITE);

            boolean valid = true;

            if (jTextField1.getText().trim().isEmpty()) {
                jTextField1.setBackground(new Color(255, 102, 102)); // light red
                valid = false;
            }
            if (jTextField8.getText().trim().isEmpty()) {
                jTextField8.setBackground(new Color(255, 102, 102));
                valid = false;
            }
            if (jTextField5.getText().trim().isEmpty()) {
                jTextField5.setBackground(new Color(255, 102, 102));
                valid = false;
            }
            if (jTextField6.getText().trim().isEmpty()) {
                jTextField6.setBackground(new Color(255, 102, 102));
                valid = false;
            }
            if (jTextField7.getText().trim().isEmpty()) {
                jTextField7.setBackground(new Color(255, 102, 102));
                valid = false;
            }
            if (jTextField12.getText().trim().isEmpty()) {
                jTextField12.setBackground(new Color(255, 102, 102));
                valid = false;
            }
            if (jTextField15.getText().trim().isEmpty()) {
                jTextField15.setBackground(new Color(255, 102, 102));
                valid = false;
            }

            if (!valid) {
                JOptionPane.showMessageDialog(this, "Please fill in all required fields!");
                return;
            }

            try {
                Double.parseDouble(jTextField8.getText());
                Double.parseDouble(jTextField5.getText());
                Double.parseDouble(jTextField6.getText());
                Double.parseDouble(jTextField7.getText());
                Double.parseDouble(jTextField12.getText());
                Double.parseDouble(jTextField15.getText());
            } catch (NumberFormatException nfe) {
                JOptionPane.showMessageDialog(this, "Please enter valid numeric values for salary fields!");

                // Highlight non-numeric fields
                highlightNonNumeric(jTextField8);
                highlightNonNumeric(jTextField5);
                highlightNonNumeric(jTextField6);
                highlightNonNumeric(jTextField7);
                highlightNonNumeric(jTextField12);
                highlightNonNumeric(jTextField15);

                return;
            }

            double basic = Double.parseDouble(jTextField8.getText());
            double allowance = Double.parseDouble(jTextField5.getText());
            double commission = Double.parseDouble(jTextField6.getText());
            double otRate = Double.parseDouble(jTextField7.getText());
            double other = Double.parseDouble(jTextField12.getText());
            double deduction = Double.parseDouble(jTextField15.getText());

            String empId = jTextField1.getText().trim();
            if (empId.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter Employee ID!");
                return;
            }

            // Check if employee exists
            String checkQuery = "SELECT empid FROM employee WHERE empid = '" + empId + "'";
            ResultSet rsEmp = MySQL2.executesearch(checkQuery);
            if (!rsEmp.next()) {
                JOptionPane.showMessageDialog(this, "Employee " + empId + " does not exist!");
                return;
            }
            rsEmp.close();

            LocalDate today = LocalDate.now();
            LocalDate prevMonthData = today.minusMonths(1);
            int prevMonth = prevMonthData.getMonthValue();
            int prevYear = prevMonthData.getYear();

            LocalDate startDate = prevMonthData.withDayOfMonth(1);
            LocalDate endDate = prevMonthData.withDayOfMonth(prevMonthData.lengthOfMonth());

            System.out.println("Calculating Salary for period: " + startDate + " to " + endDate);

            // Check if salary for this month already exists
            String checkSalaryQuery = "SELECT * FROM sallery WHERE employee_empid = '" + empId + "' "
                    + "AND MONTH(pay_date) = " + LocalDate.now().getMonthValue() + " " // පඩි ගෙවන්නේ මේ මාසෙදිද?
                    + "AND YEAR(pay_date) = " + LocalDate.now().getYear();
            ResultSet rsCheckSalary = MySQL2.executesearch(checkSalaryQuery);
            if (rsCheckSalary.next()) {
                JOptionPane.showMessageDialog(this, "Salary for this month has already been issued for Employee " + empId);
                rsCheckSalary.close();
                return;
            }
            rsCheckSalary.close();

            // Count attendance in this month
            String attQuery = "SELECT COUNT(*) AS attendance_count, "
                    + "SUM(ot_hours) AS total_ot_hours, "
                    + "SUM(totalworkhours) AS total_work_hours "
                    + "FROM attendence "
                    + "WHERE employee_empid = '" + empId + "' "
                    + "AND status = 'Present' "
                    + "AND MONTH(attendence_date) = " + prevMonth + " "
                    + "AND YEAR(attendence_date) = " + prevYear;

            ResultSet rsAtt = MySQL2.executesearch(attQuery);

            int attendance = 0;
            double otHours = 0;
            double totalWorkHours = 0;

            if (rsAtt.next()) {
                attendance = rsAtt.getInt("attendance_count");
                otHours = rsAtt.getDouble("total_ot_hours");
                totalWorkHours = rsAtt.getDouble("total_work_hours");
            }

            rsAtt.close();

            // Count leave days in this month
            String leaveQuery = "SELECT COUNT(*) AS leave_count FROM attendence "
                    + "WHERE employee_empid = '" + empId + "' "
                    + "AND status = 'Leave' "
                    + "AND MONTH(attendence_date) = " + prevMonth + " " // ගිය මාසය
                    + "AND YEAR(attendence_date) = " + prevYear;

            ResultSet rsLeave = MySQL2.executesearch(leaveQuery);
            int leaveDays = 0;
            if (rsLeave.next()) {
                leaveDays = rsLeave.getInt("leave_count");
            }
            rsLeave.close();

            // Display attendance info
            jTextField14.setText(String.valueOf(attendance));
            jTextField17.setText(String.valueOf(totalWorkHours)); // optional field for total work hours
            jTextField16.setText(String.valueOf(otHours)); // optional field for OT hours
            jTextField18.setText(String.valueOf(leaveDays)); // optional field for leave days

            // OT payment
            double otPayment = otHours * otRate;

            // Net salary
            double netSalary = basic + allowance + commission + otPayment + other - deduction;

            // Insert salary
            Timestamp timestamp = Timestamp.valueOf(LocalDateTime.now());
            String insert = "INSERT INTO sallery ("
                    + "pay_date, employee_empid, basic_salary, attendence_allownces, commision, "
                    + "ot_pay, other_earnings, deductions, netsalary, numberof_attendance_date"
                    + ") VALUES ("
                    + "'" + timestamp + "', "
                    + "'" + empId + "', "
                    + basic + ", "
                    + allowance + ", "
                    + commission + ", "
                    + otPayment + ", "
                    + other + ", "
                    + deduction + ", "
                    + netSalary + ", "
                    + attendance
                    + ")";
            int result = MySQL2.executeIUD(insert);

            if (result > 0) {
                JOptionPane.showMessageDialog(this,
                        "Salary saved successfully!\nPeriod: " + startDate + " to " + endDate
                        + "\nAttendance: " + attendance
                        + "\nOT Hours: " + otHours
                        + "\nTotal Work Hours: " + totalWorkHours
                        + "\nLeave Days: " + leaveDays
                        + "\nNet Salary: " + netSalary);
                jTextField10.setText(String.valueOf(netSalary));
                generatePaySheet(empId);
                loadLastFiveMonthsSalary();

                Color defaultColor = new Color(60, 63, 65);

                jTextField1.setBackground(null);
                jTextField3.setBackground(null);
                jTextField5.setBackground(null);
                jTextField6.setBackground(null);
                jTextField7.setBackground(null);
                jTextField12.setBackground(null);
                jTextField15.setBackground(null);
                jTextField8.setBackground(null);

            } else {
                JOptionPane.showMessageDialog(this, "Failed to save salary!");
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    private void highlightNonNumeric(javax.swing.JTextField field) {
        try {
            Double.parseDouble(field.getText());
            field.setBackground(Color.WHITE); // valid number
        } catch (NumberFormatException e) {
            field.setBackground(new Color(255, 102, 102)); // invalid number
        }
    }

    public static void generatePaySheet(String empId) {
        try {
            // --- 1. Data Fetching ---
            String query = "SELECT "
                    + "s.employee_empid, "
                    + "CONCAT(e.first_name,' ',e.last_name) AS empName, "
                    + "et.name AS designation, "
                    + "e.mobile, "
                    + "e.email, "
                    + "s.basic_salary, "
                    + "s.attendence_allownces, "
                    + "s.commision, "
                    + "s.ot_pay, "
                    + "s.other_earnings, "
                    + "s.deductions, "
                    + "s.netsalary, "
                    + "s.pay_date "
                    + "FROM sallery s "
                    + "INNER JOIN employee e ON s.employee_empid = e.empid "
                    + "INNER JOIN employee_type et ON e.employee_type_id = et.id "
                    + "WHERE s.employee_empid = '" + empId + "' "
                    + "ORDER BY s.pay_date DESC LIMIT 1";

            ResultSet rs = MySQL2.executesearch(query);

            if (!rs.next()) {
                JOptionPane.showMessageDialog(null, "❌ No salary record found!");
                return;
            }

            String empName = rs.getString("empName");
            String designation = rs.getString("designation");
            String payDate = rs.getString("pay_date");
            String mobile = rs.getString("mobile");
            String empEmail = rs.getString("email");

            double basic = rs.getDouble("basic_salary");
            double allowance = rs.getDouble("attendence_allownces");
            double commission = rs.getDouble("commision");
            double otPay = rs.getDouble("ot_pay");
            double other = rs.getDouble("other_earnings");
            double deduction = rs.getDouble("deductions");
            double netSalary = rs.getDouble("netsalary");
            double totalEarnings = basic + allowance + commission + otPay + other;

            LocalDate pDate = LocalDate.parse(payDate.substring(0, 10));
            LocalDate salaryMonthDate = pDate.minusMonths(1);
            String salaryMonth = salaryMonthDate.getMonth().toString();
            int salaryYear = salaryMonthDate.getYear();
            String salaryFor = salaryMonth + " " + salaryYear;

            rs.close();

            // --- 3. Create PDF ---
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Document doc = new Document(PageSize.A5, 20, 20, 20, 20);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);

            doc.open();

            // --- Fonts ---
            BaseColor themeColor = new BaseColor(41, 128, 185);
            Font titleFont = new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD, themeColor);
            Font subTitleFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, BaseColor.DARK_GRAY);
            Font headerFont = new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD, BaseColor.WHITE);
            Font normalFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, BaseColor.BLACK);
            Font boldFont = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD, BaseColor.BLACK);

            // --- HEADER ---
            PdfPTable headerTable = new PdfPTable(1);
            headerTable.setWidthPercentage(100);

            PdfPCell titleCell = new PdfPCell(new Phrase("ISURU MOBILE (PVT) LTD", titleFont));
            titleCell.setBorder(Rectangle.NO_BORDER);
            titleCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            headerTable.addCell(titleCell);

            PdfPCell subCell = new PdfPCell(new Phrase("No. 4/1, Hadapangoda Road, Poruwadanda\nTel: 077-1196250", subTitleFont));
            subCell.setBorder(Rectangle.NO_BORDER);
            subCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            subCell.setPaddingBottom(5);
            headerTable.addCell(subCell);

            doc.add(headerTable);

            LineSeparator ls = new LineSeparator();
            ls.setLineColor(themeColor);
            doc.add(new Chunk(ls));
            doc.add(new Paragraph("\n"));

            // --- ⭐ PAYSLIP TITLE WITH MONTH (Updated Here) ---
            PdfPTable infoTable = new PdfPTable(1);
            infoTable.setWidthPercentage(100);

            // Title: "PAYSLIP FOR NOVEMBER 2025"
            PdfPCell slipTitle = new PdfPCell(new Phrase("PAYSLIP FOR " + salaryFor, new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BaseColor.BLACK)));
            slipTitle.setBorder(Rectangle.NO_BORDER);
            slipTitle.setHorizontalAlignment(Element.ALIGN_CENTER);
            slipTitle.setPaddingBottom(10);
            infoTable.addCell(slipTitle);

            doc.add(infoTable);

            // --- EMP DETAILS ---
            PdfPTable empTable = new PdfPTable(2);
            empTable.setWidthPercentage(100);
            empTable.setSpacingAfter(10);
            empTable.setWidths(new float[]{1f, 1f});

            empTable.addCell(createDetailCell("Employee ID:", empId, boldFont, normalFont));
            empTable.addCell(createDetailCell("Designation:", designation, boldFont, normalFont));
            empTable.addCell(createDetailCell("Name:", empName, boldFont, normalFont));
            empTable.addCell(createDetailCell("Pay Date:", payDate.substring(0, 10), boldFont, normalFont)); // Payment Date shown here

            doc.add(empTable);

            // --- SALARY TABLE ---
            PdfPTable salaryTable = new PdfPTable(2);
            salaryTable.setWidthPercentage(100);
            salaryTable.setWidths(new float[]{3f, 1f});

            salaryTable.addCell(createHeaderCell("Description", headerFont, themeColor));
            salaryTable.addCell(createHeaderCell("Amount (Rs)", headerFont, themeColor));

            salaryTable.addCell(createRowCell("Basic Salary", normalFont));
            salaryTable.addCell(createValueCell(String.format("%.2f", basic), normalFont));

            salaryTable.addCell(createRowCell("Attendance Allowance", normalFont));
            salaryTable.addCell(createValueCell(String.format("%.2f", allowance), normalFont));

            salaryTable.addCell(createRowCell("Commission", normalFont));
            salaryTable.addCell(createValueCell(String.format("%.2f", commission), normalFont));

            salaryTable.addCell(createRowCell("OT Payment", normalFont));
            salaryTable.addCell(createValueCell(String.format("%.2f", otPay), normalFont));

            salaryTable.addCell(createRowCell("Other Earnings", normalFont));
            salaryTable.addCell(createValueCell(String.format("%.2f", other), normalFont));

            PdfPCell totalEarnLabel = new PdfPCell(new Phrase("Total Earnings", boldFont));
            totalEarnLabel.setBackgroundColor(new BaseColor(240, 240, 240));
            totalEarnLabel.setPadding(6);
            salaryTable.addCell(totalEarnLabel);

            PdfPCell totalEarnValue = new PdfPCell(new Phrase(String.format("%.2f", totalEarnings), boldFont));
            totalEarnValue.setBackgroundColor(new BaseColor(240, 240, 240));
            totalEarnValue.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalEarnValue.setPadding(6);
            salaryTable.addCell(totalEarnValue);

            salaryTable.addCell(createRowCell("Total Deductions", normalFont));
            Font redFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, BaseColor.RED);
            salaryTable.addCell(createValueCell(String.format("(%.2f)", deduction), redFont));

            doc.add(salaryTable);
            doc.add(new Paragraph("\n"));

            // --- NET SALARY ---
            PdfPTable netTable = new PdfPTable(2);
            netTable.setWidthPercentage(100);
            netTable.setWidths(new float[]{3f, 1f});

            PdfPCell netLabel = new PdfPCell(new Phrase("NET SALARY PAYABLE", new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BaseColor.WHITE)));
            netLabel.setBackgroundColor(themeColor);
            netLabel.setPadding(8);
            netLabel.setBorder(Rectangle.NO_BORDER);
            netTable.addCell(netLabel);

            PdfPCell netValue = new PdfPCell(new Phrase("Rs. " + String.format("%.2f", netSalary), new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BaseColor.WHITE)));
            netValue.setBackgroundColor(themeColor);
            netValue.setHorizontalAlignment(Element.ALIGN_RIGHT);
            netValue.setPadding(8);
            netValue.setBorder(Rectangle.NO_BORDER);
            netTable.addCell(netValue);

            doc.add(netTable);

            // Footer
            Paragraph sign = new Paragraph("\n\n___________________\nAuthorized Signature", subTitleFont);
            sign.setAlignment(Element.ALIGN_RIGHT);
            doc.add(sign);

            Paragraph footer = new Paragraph("Software by Dhesitha Sithum", new com.itextpdf.text.Font(com.itextpdf.text.Font.FontFamily.HELVETICA, 6, com.itextpdf.text.Font.ITALIC, BaseColor.GRAY));
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(10f);
            doc.add(footer);

            doc.close();

            // --- Save & Open ---
            File pdfFile = new File("PaySheet_" + empId + ".pdf");
            FileOutputStream fos = new FileOutputStream(pdfFile);
            baos.writeTo(fos);
            fos.close();

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(pdfFile);
            }

            String hexPdf = MySQL2.convertBytesToHex(baos.toByteArray());
            MySQL2.executeIUD("UPDATE sallery SET payfile = '" + hexPdf + "' WHERE employee_empid = '" + empId + "' ORDER BY pay_date DESC LIMIT 1");

            if (empEmail != null && !empEmail.isEmpty()) {
                sendPayslipEmail(empEmail, empName, salaryFor, pdfFile.getAbsolutePath()); // Pass Month Name Here
                JOptionPane.showMessageDialog(null, "✔ Paysheet Generated & Email Sent!");
            } else {
                JOptionPane.showMessageDialog(null, "✔ Paysheet Generated (Email not found)!");
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error: " + e.getMessage());
        }
    }

    private static PdfPCell createHeaderCell(String text, Font font, BaseColor bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6);
        return cell;
    }

    private static PdfPCell createRowCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(6);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private static PdfPCell createValueCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(6);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private static PdfPCell createDetailCell(String label, String value, Font labelFont, Font valFont) {

        Paragraph p = new Paragraph();
        p.add(new Chunk(label + " ", labelFont));
        p.add(new Chunk(value, valFont));

        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4);
        return cell;
    }

    private static void sendPayslipEmail(String toEmail, String empName, String month, String filePath) {
        new Thread(() -> {
            try {
                final String from = "your@gmail.com";
                final String appPassword = "app password";

                // Email විස්තර
                String subject = "Payslip for " + month + " - Isuru Mobile";
                String body = "Dear " + empName + ",\n\n"
                        + "Your salary for the month of " + month + " has been processed.\n"
                        + "Please find the attached Payslip for your reference.\n\n"
                        + "Thank you,\n"
                        + "Isuru Mobile Management";

                // Mail Setup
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

                // 1. Text Part
                jakarta.mail.internet.MimeBodyPart textPart = new jakarta.mail.internet.MimeBodyPart();
                textPart.setText(body);

                // 2. PDF Attachment Part
                jakarta.mail.internet.MimeBodyPart attachmentPart = new jakarta.mail.internet.MimeBodyPart();
                File f = new File(filePath);
                if (f.exists()) {
                    jakarta.activation.DataSource source = new jakarta.activation.FileDataSource(f);
                    attachmentPart.setDataHandler(new jakarta.activation.DataHandler(source));
                    attachmentPart.setFileName(f.getName());
                }

                // Combine Text + PDF
                jakarta.mail.Multipart multipart = new jakarta.mail.internet.MimeMultipart();
                multipart.addBodyPart(textPart);
                if (f.exists()) {
                    multipart.addBodyPart(attachmentPart);
                }

                message.setContent(multipart);

                jakarta.mail.Transport.send(message);
                javax.swing.SwingUtilities.invokeLater(() -> {
                    javax.swing.JOptionPane.showMessageDialog(null,
                            "✅ Payslip Email sent successfully to: " + toEmail,
                            "Email Sent",
                            javax.swing.JOptionPane.INFORMATION_MESSAGE);
                });

            } catch (Exception e) {
                e.printStackTrace();
                System.out.println("❌ Failed to send email: " + e.getMessage());
            }
        }).start();
    }

    private int getDesignationId(String designationName) {
        int id = -1;
        try {
            ResultSet rs = MySQL2.executesearch(
                    "SELECT id FROM employee_type WHERE name = '" + designationName + "'"
            );
            if (rs.next()) {
                id = rs.getInt("id");
            } else {
                System.out.println("No matching designation found for: " + designationName);
            }
            rs.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return id;
    }

    private void autoOpenLastPaysheet(String empId) {

        try {

            if (empId == null || empId.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter Employee ID");
                return;
            }

            String query = "SELECT s.employee_empid AS empID, s.pay_date, s.netsalary, s.payfile, "
                    + "e.first_name, e.last_name "
                    + "FROM sallery s "
                    + "INNER JOIN employee e ON s.employee_empid = e.empid "
                    + "WHERE s.employee_empid = '" + empId + "' "
                    + "ORDER BY s.pay_date DESC LIMIT 1";

            ResultSet rs = MySQL2.executesearch(query);

            if (!rs.next()) {
                JOptionPane.showMessageDialog(this,
                        "No salary records for Employee " + empId);
                return;
            }

            // Assign Values
            Date lastDate = rs.getDate("pay_date");
            String hex = rs.getString("payfile");
            byte[] pdfBytes = MySQL2.convertHexToBytes(hex);

            jTextField10.setText(rs.getString("netsalary"));  // netsalary
            jDateChooser1.setDate(lastDate);                  // choose pay date

            if (pdfBytes == null) {
                JOptionPane.showMessageDialog(this, "Paysheet exists but no PDF stored!");
                return;
            }

            // Save temp PDF
            File temp = File.createTempFile("paysheet_last_" + empId, ".pdf");
            FileOutputStream fos = new FileOutputStream(temp);
            fos.write(pdfBytes);
            fos.close();

            Desktop.getDesktop().open(temp);

            JOptionPane.showMessageDialog(this, "Latest paysheet opened! (" + lastDate + ")");

            rs.close();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
        }

        jTextField10.setText(" ");
        jTextField2.setText(" ");
        jDateChooser1.setDate(null);
    }

    private void clearAll() {
        jTextField1.setText("");
        jTextField3.setText("");
        jTextField8.setText("");
        jTextField5.setText("");
        jTextField6.setText("");
        jTextField7.setText("");
        jTextField12.setText("");
        jTextField15.setText("");
        jTextField10.setText("");
        jTextField2.setText("");
        jTextField14.setText("");
        jTextField18.setText("");
        jTextField16.setText("");
        jTextField17.setText("");

        if (jComboBox1.getItemCount() > 0) {
            jComboBox1.setSelectedIndex(0);
        }

        jDateChooser1.setDate(null);
        JOptionPane.showMessageDialog(this, "All fields cleared successfully!");
    }

    public static void main(String args[]) {
        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JComboBox<String> jComboBox1;
    private com.toedter.calendar.JDateChooser jDateChooser1;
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
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JTable jTable1;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField10;
    private javax.swing.JTextField jTextField12;
    private javax.swing.JTextField jTextField14;
    private javax.swing.JTextField jTextField15;
    private javax.swing.JTextField jTextField16;
    private javax.swing.JTextField jTextField17;
    private javax.swing.JTextField jTextField18;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField5;
    private javax.swing.JTextField jTextField6;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    // End of variables declaration//GEN-END:variables
}

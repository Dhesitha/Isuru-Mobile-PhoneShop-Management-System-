package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Image;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.layout.property.TextAlignment;
import java.awt.*;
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
import javax.swing.Timer;
import modle.MySQL2;
import gui.SessionData;
import java.awt.Color;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public class Attendence extends javax.swing.JFrame {

    StringBuilder attendanceBarcodeBuffer = new StringBuilder();
    long lastKeyTime = 0;
    javax.swing.Timer globalScanTimer;
    boolean isScannerInput = false;
    private KeyEventDispatcher scannerDispatcher;
    private final String empEmail;
    private String fname;
    private String lname;
    private static HashMap<String, String> employeeTypeMap = new HashMap<>();

    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DateTimeFormatter dateOnly = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public Attendence(String email, String fname, String lname) {
        initComponents();
        installPlaceholder(jTextField9, "Employee Name or Employee ID");
        this.empEmail = email;
        this.fname = fname;
        this.lname = lname;

        globalScanTimer = new javax.swing.Timer(200, new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                globalScanTimer.stop();
                String scannedBarcode = attendanceBarcodeBuffer.toString().trim();

                if (isScannerInput && scannedBarcode.length() > 0) {
                    System.out.println("Processing Attendance: " + scannedBarcode);
                    removeLeakedInput(scannedBarcode);
                    handleScannedAttendance(scannedBarcode);
                }

                attendanceBarcodeBuffer.setLength(0);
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
                        attendanceBarcodeBuffer.setLength(0);
                        isScannerInput = false;
                        attendanceBarcodeBuffer.append(c);
                        return false;
                    } else {
                        // Scanner
                        isScannerInput = true;
                        attendanceBarcodeBuffer.append(c);
                        e.consume();
                        return true;
                    }
                }

                if (e.getID() == java.awt.event.KeyEvent.KEY_RELEASED
                        && (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER)) {
                    if (attendanceBarcodeBuffer.length() > 0 && isScannerInput) {
                        globalScanTimer.stop();
                        String scannedBarcode = attendanceBarcodeBuffer.toString().trim();
                        System.out.println("Processing (Enter): " + scannedBarcode);
                        removeLeakedInput(scannedBarcode);
                        handleScannedAttendance(scannedBarcode);
                        attendanceBarcodeBuffer.setLength(0);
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

        jTextField11.setText(email);
        jTextField11.setEditable(false);
        jTextField10.setText(fname);
        jTextField10.setEditable(false);
        jTextField5.setText(lname);
        jTextField5.setEditable(false);
        jButton1.setEnabled(false);
        model = new DefaultTableModel(new String[]{
            "Employee ID", "Barcode", "Name", "Designation",
            "Check In", "Check Out", "Status",
            "Regular Hours", "Total Hours", "OT Hours", "Early Leave"
        }, 0);

        table = new JTable(model); // initialize table
        add(new JScrollPane(table), BorderLayout.CENTER);

        addLiveValidation(jTextField2, "id");       // Employee ID
        addLiveValidation(jTextField10, "name");    // First Name
        addLiveValidation(jTextField5, "name");     // Last Name
        addLiveValidation(jTextField11, "email");   // Email
        addLiveValidation(jTextField1, "barcode");  // Barcode
        jTextField2.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                loadEmployeeDetails();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                loadEmployeeDetails();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                loadEmployeeDetails();
            }
        });

        showDate();
        showTime();
        loadDesignation();

    }

    private void handleScannedAttendance(String barcode) {
        barcode = barcode.trim();
        if (barcode.isEmpty()) {
            return;
        }

        try {
            // 1. Employee විස්තර හොයාගැනීම
            String queryEmp = "SELECT e.empid, e.first_name, e.last_name, e.email, et.name AS designation "
                    + "FROM employee e "
                    + "INNER JOIN employee_type et ON e.employee_type_id = et.id "
                    + "WHERE e.barcode_no = '" + barcode + "'";

            ResultSet rsEmp = MySQL2.executesearch(queryEmp);

            if (rsEmp.next()) {
                String empId = rsEmp.getString("empid");
                String fName = rsEmp.getString("first_name");
                String lName = rsEmp.getString("last_name");
                String email = rsEmp.getString("email");
                String designation = rsEmp.getString("designation");

                // === 2. UI එකට ඩේටා ටික ලෝඩ් කිරීම (VISUAL LOAD) ===
                jTextField1.setText(barcode);
                jTextField2.setText(empId);
                jTextField10.setText(fName);
                jTextField5.setText(lName);
                jTextField11.setText(email);
                jComboBox2.setSelectedItem(designation);

                // 3. Attendance Status පරීක්ෂා කිරීම
                String todayDate = new SimpleDateFormat("yyyy-MM-dd").format(new Date());

                ResultSet rsAtt = MySQL2.executesearch("SELECT check_in_time, check_out_time FROM attendence "
                        + "WHERE employee_empid='" + empId + "' AND attendence_date='" + todayDate + "'");

                if (rsAtt.next()) {
                    // --- දැනටමත් Check In වී ඇත ---
                    String checkOutTime = rsAtt.getString("check_out_time");

                    if (checkOutTime == null || checkOutTime.isEmpty()) {
                        // Check In වී ඇත, නමුත් Check Out වී නැත -> CHECK OUT Prompt
                        int option = JOptionPane.showConfirmDialog(this,
                                "Employee Found: " + fName + " " + lName + "\nStatus: Already Checked IN.\n\nDo you want to mark Check OUT?",
                                "Confirm Check OUT", JOptionPane.YES_NO_OPTION);

                        if (option == JOptionPane.YES_OPTION) {
                            jButton2ActionPerformed(null); // Check Out Button එක ඔබනවා වගේ වැඩ කරනවා
                        }
                    } else {
                        // දැනටමත් Check Out වී ඇත (වැඩ ඉවරයි)
                        JOptionPane.showMessageDialog(this, "Employee " + fName + " has already finished work today.", "Info", JOptionPane.INFORMATION_MESSAGE);
                        // කැමති නම් මෙතනදි clearFieldsAfterScan(); කෝල් කරන්න
                    }
                } else {
                    // --- අද දිනට වාර්තා වී නැත -> CHECK IN Prompt ---

                    // මෙතන තමයි වෙනස: කෙලින්ම Mark නොවී අහනවා
                    int option = JOptionPane.showConfirmDialog(this,
                            "Employee Found: " + fName + " " + lName + "\n\nDo you want to mark Check IN?",
                            "Confirm Check IN", JOptionPane.YES_NO_OPTION);

                    if (option == JOptionPane.YES_OPTION) {
                        jButton1ActionPerformed(null); // Check In Button එක ඔබනවා වගේ වැඩ කරනවා
                    }
                }

            } else {
                java.awt.Toolkit.getDefaultToolkit().beep();
                JOptionPane.showMessageDialog(this, "Employee not found for Barcode: " + barcode, "Error", JOptionPane.ERROR_MESSAGE);
                jTextField1.setText("");
                jTextField1.grabFocus();
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Scan Error: " + e.getMessage());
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

    private void addLiveValidation(JTextField field, String type) {
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                validateField();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                validateField();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                validateField();
            }

            private void validateField() {
                String text = field.getText().trim();
                boolean valid = false;

                switch (type) {
                    case "id":
                        // Must be numeric AND exist in database
                        valid = text.matches("\\d+");
                        if (valid) {
                            try {
                                ResultSet rs = MySQL2.executesearch("SELECT empid FROM employee WHERE empid='" + text + "'");
                                valid = rs.next(); // true only if employee exists
                                rs.close();
                            } catch (Exception e) {
                                e.printStackTrace();
                                valid = false;
                            }
                        }
                        break;

                    case "name":
                        // Must contain only letters and match either first or last name in database
                        valid = text.matches("[A-Za-z ]+");
                        if (valid) {
                            try {
                                ResultSet rs = MySQL2.executesearch(
                                        "SELECT * FROM employee WHERE first_name='" + text + "' OR last_name='" + text + "'"
                                );
                                valid = rs.next(); // true only if exists
                                rs.close();
                            } catch (Exception e) {
                                e.printStackTrace();
                                valid = false;
                            }
                        }
                        break;

                    case "email":
                        // Must be valid format AND exist in database for the employee ID entered
                        valid = text.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
                        if (valid) {
                            try {
                                String empId = jTextField2.getText().trim();
                                ResultSet rs = MySQL2.executesearch(
                                        "SELECT email FROM employee WHERE empid='" + empId + "' AND email='" + text + "'"
                                );
                                valid = rs.next(); // true only if email matches employee
                                rs.close();
                            } catch (Exception e) {
                                e.printStackTrace();
                                valid = false;
                            }
                        }
                        break;

                    case "barcode":
                        // Must be numeric, at least 4 digits
                        valid = text.matches("\\d{4,}");

                        // ✅ Database check: barcode must match the employee ID entered
                        if (valid) {
                            try {
                                String empId = jTextField2.getText().trim();
                                if (!empId.isEmpty()) {
                                    ResultSet rs = MySQL2.executesearch(
                                            "SELECT * FROM employee WHERE empid='" + empId + "' AND barcode_no='" + text + "'"
                                    );
                                    valid = rs.next(); // true only if barcode matches this employee
                                    rs.close();
                                } else {
                                    valid = false; // Employee ID empty → cannot validate barcode
                                }
                            } catch (Exception e) {
                                e.printStackTrace();
                                valid = false;
                            }
                        }
                        break;

                }

                field.setBackground(valid ? Color.GREEN : Color.PINK);
                if (valid) {
                    field.setBackground(Color.GREEN); // valid → green
                } else {
                    field.setBackground(Color.PINK);  // invalid → pink
                }
                field.setForeground(Color.BLACK);
                checkAllFields();
            }
        });
    }

    private void checkAllFields() {
        boolean allValid
                = jTextField2.getBackground().equals(Color.GREEN)
                && jTextField10.getBackground().equals(Color.GREEN)
                && jTextField5.getBackground().equals(Color.GREEN)
                && jTextField11.getBackground().equals(Color.GREEN)
                && jTextField1.getBackground().equals(Color.GREEN);

        jButton1.setEnabled(allValid);
    }

    private void loadEmployeeDetails() {
        String empId = jTextField2.getText().trim();

        if (!empId.matches("\\d+")) {
            jTextField10.setText(""); // First Name
            jTextField5.setText("");  // Last Name
            jTextField11.setText(""); // Email
            jComboBox2.setSelectedIndex(0);
            jComboBox2.setEnabled(true);
            jTextField1.setText(" ");
            return;
        }

        try {
            ResultSet rs = MySQL2.executesearch(
                    "SELECT e.first_name, e.last_name, e.email,e.barcode_no, et.name AS designation "
                    + "FROM employee e "
                    + "INNER JOIN employee_type et ON e.employee_type_id = et.id "
                    + "WHERE e.empid = '" + empId + "'"
            );

            if (rs.next()) {
                jTextField10.setText(rs.getString("first_name"));
                jTextField5.setText(rs.getString("last_name"));
                jTextField11.setText(rs.getString("email"));
                jComboBox2.setSelectedItem(rs.getString("designation"));
                jTextField1.setText(rs.getString("barcode_no"));

                jComboBox2.setEnabled(false);
            } else {
                jTextField10.setText("");
                jTextField5.setText("");
                jTextField11.setText("");
                jComboBox2.setSelectedIndex(0);
                jComboBox2.setEnabled(true);
                jTextField1.setText("");
            }

            rs.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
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
            jComboBox2.setModel(model);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    void showDate() {
        Date d = new Date();
        SimpleDateFormat s = new SimpleDateFormat("dd/MM/yyyy");
        jLabel21.setText(s.format(d));

    }

    void showTime() {

        new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                jLabel4.setText(s.format(d));

            }

        }
        ).start();

    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel1 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jPanel1 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jTextField2 = new javax.swing.JTextField();
        jLabel9 = new javax.swing.JLabel();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jComboBox2 = new javax.swing.JComboBox<>();
        jPanel2 = new javax.swing.JPanel();
        jLabel5 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jLabel12 = new javax.swing.JLabel();
        jTextField4 = new javax.swing.JTextField();
        jTextField6 = new javax.swing.JTextField();
        jTextField7 = new javax.swing.JTextField();
        jTextField8 = new javax.swing.JTextField();
        jTextField9 = new javax.swing.JTextField();
        jButton4 = new javax.swing.JButton();
        jCalendar1 = new com.toedter.calendar.JCalendar();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jButton5 = new javax.swing.JButton();
        jTextField5 = new javax.swing.JTextField();
        jLabel13 = new javax.swing.JLabel();
        jTextField10 = new javax.swing.JTextField();
        jTextField11 = new javax.swing.JTextField();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        jLabel21 = new javax.swing.JLabel();
        jButton6 = new javax.swing.JButton();
        jButton7 = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Attendence");
        setResizable(false);

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 36)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-attendance-40.png"))); // NOI18N
        jLabel1.setText("Employee Attendence");

        jLabel4.setBackground(new java.awt.Color(255, 255, 255));
        jLabel4.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-clock-50.png"))); // NOI18N

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel2.setText("Designation");

        jLabel3.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel3.setText("Barcode");

        jLabel6.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel6.setText("Employee ID");

        jTextField1.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jTextField1.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField1KeyReleased(evt);
            }
        });

        jTextField2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jLabel9.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jButton1.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jButton1.setText("Check IN");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jButton2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jButton2.setText("Check Out");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jButton3.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jButton3.setForeground(new java.awt.Color(0, 204, 0));
        jButton3.setText("Clear All");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jComboBox2.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jComboBox2.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jButton1)
                                .addGap(2, 2, 2))
                            .addComponent(jLabel6, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 134, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel2, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 112, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel3, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 111, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                                .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, 231, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(237, 237, 237))
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel1Layout.createSequentialGroup()
                                    .addGap(139, 139, 139)
                                    .addComponent(jButton2))
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addGap(10, 10, 10)
                                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                        .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 237, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 237, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jComboBox2, javax.swing.GroupLayout.PREFERRED_SIZE, 237, javax.swing.GroupLayout.PREFERRED_SIZE))))))
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel1Layout.createSequentialGroup()
                        .addGap(35, 35, 35)
                        .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, 340, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGap(51, 51, 51)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel3))
                .addGap(10, 10, 10)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel6, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jComboBox2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(12, 12, 12)
                .addComponent(jLabel9)
                .addGap(40, 40, 40)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton1)
                    .addComponent(jButton2))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jButton3)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jPanel2.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel5.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel5.setText("Regular Hours");

        jLabel10.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel10.setText("Total Work Hours");

        jLabel11.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel11.setText("OT Hours");

        jLabel12.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel12.setText("Early Leave Hours");

        jTextField4.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jTextField6.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jTextField7.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jTextField8.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jTextField9.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jTextField9.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                jTextField9KeyPressed(evt);
            }
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField9KeyReleased(evt);
            }
        });

        jButton4.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton4.setText("Search");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(jTextField9, javax.swing.GroupLayout.PREFERRED_SIZE, 311, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 60, Short.MAX_VALUE)
                        .addComponent(jButton4))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 139, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel10)
                            .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                .addComponent(jLabel12, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jLabel11, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                        .addGap(48, 48, 48)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jTextField4)
                            .addComponent(jTextField6)
                            .addComponent(jTextField7)
                            .addComponent(jTextField8, javax.swing.GroupLayout.DEFAULT_SIZE, 263, Short.MAX_VALUE))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 10, Short.MAX_VALUE)
                .addComponent(jCalendar1, javax.swing.GroupLayout.PREFERRED_SIZE, 299, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(17, 17, 17)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel5)
                            .addComponent(jTextField4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel10)
                            .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel11)
                            .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel12)
                            .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addComponent(jCalendar1, javax.swing.GroupLayout.PREFERRED_SIZE, 156, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jTextField9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton4))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null, null, null, null, null}
            },
            new String [] {
                "Employee_id", "Barcode Number", "Employee Name", "Designation", "Chech IN", "Check Out", "Status", "Regular Hours", "Total Work Hours", "OT Hours", "Early Leave Hours"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false, false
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

        jButton5.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton5.setForeground(new java.awt.Color(255, 0, 0));
        jButton5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-go-back (1).gif"))); // NOI18N
        jButton5.setText("Back");
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        jTextField5.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel13.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel13.setText("Last Name ");

        jTextField10.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jTextField11.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel14.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel14.setText("Employee Email  ");

        jLabel15.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel15.setText("First Name");

        jLabel21.setBackground(new java.awt.Color(255, 255, 0));
        jLabel21.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel21.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-date-64.png"))); // NOI18N

        jButton6.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton6.setText("View Daily Attendence Excel Report");
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        jButton7.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton7.setText("View Daily Attendence PDF Report");
        jButton7.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton7ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(9, 9, 9)
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 430, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 297, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(86, 86, 86)
                                .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel14)
                                    .addComponent(jLabel15))
                                .addGap(18, 18, 18)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(jTextField11)
                                    .addComponent(jTextField10, javax.swing.GroupLayout.PREFERRED_SIZE, 282, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(28, 28, 28)
                                .addComponent(jLabel13)
                                .addGap(18, 18, 18)
                                .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 425, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 1310, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jButton5)
                                .addGap(339, 339, 339)
                                .addComponent(jButton6)
                                .addGap(58, 58, 58)
                                .addComponent(jButton7)))
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(38, 38, 38)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel14)
                            .addComponent(jTextField11, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel15)
                            .addComponent(jTextField10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel13)
                            .addComponent(jTextField5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(26, 26, 26)
                        .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addGap(18, 18, 18)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 121, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton6)
                    .addComponent(jButton7)
                    .addComponent(jButton5))
                .addGap(20, 20, 20))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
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
    }//GEN-LAST:event_jButton5ActionPerformed
//check in
    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed

        try {
            final String barcode = jTextField1.getText().trim();
            final String empId = jTextField2.getText().trim();
            final String designation = (String) jComboBox2.getSelectedItem();
            int employee_type_id = getDesignationId(designation);
            final String email = jTextField11.getText().trim();
            final String firstName = jTextField10.getText().trim();
            final String lastName = jTextField5.getText().trim();

            if (empId.isEmpty() || barcode.isEmpty() || email.isEmpty()
                    || firstName.isEmpty() || lastName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "All fields must be filled!");
                return;
            }

            if (!empId.matches("\\d+")) {
                JOptionPane.showMessageDialog(this, "Employee ID must be numeric!");
                return;
            }

            if (!firstName.matches("[A-Za-z ]+")) {
                JOptionPane.showMessageDialog(this, "First Name must contain letters only!");
                return;
            }

            if (!lastName.matches("[A-Za-z ]+")) {
                JOptionPane.showMessageDialog(this, "Last Name must contain letters only!");
                return;
            }

            if (!barcode.matches("\\d{4,}")) {
                JOptionPane.showMessageDialog(this, "Barcode must be numeric and at least 4 digits!");
                return;
            }

            // Validate Designation
            if (employee_type_id == -1) {
                MySQL2.executeIUD("INSERT INTO employee_type (name) VALUES ('" + designation + "')");
                employee_type_id = getDesignationId(designation);
            }

            // Verify Employee Exists
            ResultSet empCheck = MySQL2.executesearch(
                    "SELECT empid FROM employee WHERE empid = '" + empId + "'");
            if (empCheck.next()) {
                String existingEmpId = empCheck.getString("empid");
                empCheck.close();
                if (!existingEmpId.equals(empId)) {
                    JOptionPane.showMessageDialog(this,
                            "This email belongs to Employee ID: " + existingEmpId
                            + "\nCannot use another employee's email.");
                    return;
                }
            }
            empCheck.close();

            LocalDateTime now = LocalDateTime.now();
            String checkIn = dtf.format(now);
            String attendDate = dateOnly.format(now);

            // ✅ 1. CHECK IF RECORD ALREADY EXISTS
            ResultSet rs = MySQL2.executesearch(
                    "SELECT * FROM attendence WHERE attendence_date = '" + attendDate
                    + "' AND employee_empid = '" + empId + "'");

            if (rs.next()) {
                rs.close();
                JOptionPane.showMessageDialog(this, "Attendance already marked today.");
                return;
            }
            rs.close();

            ResultSet checkEmpEmail = MySQL2.executesearch(
                    "SELECT email FROM employee WHERE empid='" + empId + "'"
            );
            if (checkEmpEmail.next()) {
                String correctEmail = checkEmpEmail.getString("email");
                checkEmpEmail.close();
                if (!correctEmail.equalsIgnoreCase(email)) {
                    JOptionPane.showMessageDialog(this,
                            "Email does NOT match the registered email!\n"
                            + "Registered Email: " + correctEmail);
                    return;
                }
            } else {
                checkEmpEmail.close();
                JOptionPane.showMessageDialog(this, "Employee ID not found!");
                return;
            }

            // ✅ AUTO STATUS = PRESENT
            String status = "Present";

            // ✅ 2. INSERT NEW CHECK-IN RECORD
            String insert = "INSERT INTO attendence "
                    + "(check_in_time, check_out_time, attendence_date, regularhours, totalworkhours, "
                    + "ot_hours, earlly_leave_hours, employee_type_id, barcode, emp_name, employee_empid, status) "
                    + "VALUES ("
                    + "'" + checkIn + "', " // check_in_time
                    + "NULL, " // check_out_time
                    + "'" + attendDate + "', " // attendence_date
                    + "0, " // regularhours
                    + "0, " // totalworkhours
                    + "0, " // ot_hours
                    + "0, " // earlly_leave_hours
                    + employee_type_id + ", " // employee_type_id
                    + "'" + barcode + "', " // barcode
                    + "'" + (firstName + " " + lastName).replace("'", "\\'") + "', " // emp_name
                    + "'" + empId + "', " // employee_empid
                    + "'" + status + "'" // status
                    + ")";

            int res = MySQL2.executeIUD(insert);

            if (res > 0) {
                JOptionPane.showMessageDialog(this, "Check IN recorded at " + checkIn + " | Status: Present");
            } else {
                JOptionPane.showMessageDialog(this, "Failed to insert Check IN.");
            }

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error on Check IN: " + ex.getMessage());
        }
        jTextField1.setText(" ");
        jTextField2.setText(" ");
        jComboBox2.setSelectedIndex(0);
        jTextField4.setText("  ");
        jTextField6.setText(" ");
        jTextField7.setText(" ");
        jTextField9.setText(" ");
        jTextField8.setText(" ");
        ((DefaultTableModel) jTable1.getModel()).setRowCount(0);
        installPlaceholder(jTextField9, "Employee Name or Employee ID");

    }//GEN-LAST:event_jButton1ActionPerformed

    //check out
    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed

        try {
            final String empId = jTextField2.getText().trim();
            if (empId.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter Employee ID before Check OUT.");
                return;
            }
            if (!empId.matches("\\d+")) {
                JOptionPane.showMessageDialog(this, "Employee ID must be numeric!");
                return;
            }
            ResultSet rsEmp = MySQL2.executesearch("SELECT * FROM employee WHERE empid='" + empId + "'");
            if (!rsEmp.next()) {
                JOptionPane.showMessageDialog(this, "Employee ID not found in database!");
                rsEmp.close();
                return;
            }
            rsEmp.close();
            LocalDateTime now = LocalDateTime.now();
            String checkOut = dtf.format(now);
            String attendDate = dateOnly.format(now);

            // ✅ 1. Update check-out only if today's record exists (composite PK logic)
            ResultSet rsToday = MySQL2.executesearch(
                    "SELECT check_in_time, check_out_time FROM attendence "
                    + "WHERE employee_empid='" + empId + "' AND attendence_date='" + attendDate + "'"
            );

            if (!rsToday.next()) {
                JOptionPane.showMessageDialog(this, "No Check IN found for today for employee " + empId);
                rsToday.close();
                return;
            }

            String checkInStr = rsToday.getString("check_in_time");
            String checkOutStr = rsToday.getString("check_out_time");
            rsToday.close();

            // 4️⃣ Prevent multiple Check-OUTs
            if (checkOutStr != null && !checkOutStr.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Employee has already checked out today at " + checkOutStr);
                return;
            }
            LocalDateTime checkInTime = LocalDateTime.parse(checkInStr, dtf);
            LocalDateTime checkOutTime = now;

            double totalHours = calculateHours(checkInTime, checkOutTime);
            double regularHours = Math.min(totalHours, 9.0);
            double otHours = Math.max(totalHours - 9.0, 0.0);
            double earlyLeave = Math.max(9.0 - totalHours, 0.0);

            // ✅ 4. UPDATE CALCULATED HOURS IN DATABASE
            String updateHours = "UPDATE attendence SET "
                    + "check_out_time = '" + checkOut + "', "
                    + "regularhours = " + formatDouble(regularHours) + ", "
                    + "totalworkhours = " + formatDouble(totalHours) + ", "
                    + "ot_hours = " + formatDouble(otHours) + ", "
                    + "earlly_leave_hours = " + formatDouble(earlyLeave)
                    + " WHERE employee_empid = '" + empId + "' AND attendence_date = '" + attendDate + "'";

            int rowsUpdated = MySQL2.executeIUD(updateHours);
            if (rowsUpdated == 0) {
                JOptionPane.showMessageDialog(this, "Failed to update Check OUT. Please check attendance record.");
                return;
            }

            // ✅ 5. UPDATE UI FIELDS
            jTextField6.setText(String.valueOf(formatDouble(totalHours)));      // total work hours
            jTextField4.setText(String.valueOf(formatDouble(regularHours)));    // regular hours (max 9)
            jTextField7.setText(String.valueOf(formatDouble(otHours)));         // OT hours
            jTextField8.setText(String.valueOf(formatDouble(earlyLeave)));      // early leave hours

            JOptionPane.showMessageDialog(this, "Check OUT recorded at " + checkOut);

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error on Check OUT: " + ex.getMessage());
        }

        jTextField1.setText(" ");
        jTextField2.setText(" ");
        jComboBox2.setSelectedIndex(0);
        jTextField4.setText("  ");
        jTextField6.setText(" ");
        jTextField7.setText(" ");
        jTextField9.setText(" ");
        jTextField8.setText(" ");
        jTextField1.setBackground(Color.WHITE);
        jTextField2.setBackground(Color.WHITE);
        jTextField10.setBackground(Color.WHITE);
        jTextField5.setBackground(Color.WHITE);
        jTextField11.setBackground(Color.WHITE);
        ((DefaultTableModel) jTable1.getModel()).setRowCount(0);
        installPlaceholder(jTextField9, "Employee Name or Employee ID");

    }//GEN-LAST:event_jButton2ActionPerformed

    private void installPlaceholder(JTextField tf, String placeholder) {
        tf.setForeground(Color.GRAY);
        tf.setText(placeholder);
        tf.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                if (tf.getText().equals(placeholder)) {
                    tf.setText("");
                    tf.setForeground(Color.BLACK);
                }
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                if (tf.getText().isEmpty()) {
                    tf.setForeground(Color.GRAY);
                    tf.setText(placeholder);
                }
            }
        });
    }

    public void liveSearch() {

        try {
            String search = jTextField9.getText().trim();

            if (search.equals("Employee Name or Employee ID or Barcode")) {
                search = "";
            }

            // Date check
            Date selectedDate = jCalendar1.getDate();
            if (selectedDate == null) {
                return;
            }

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
            String date = sdf.format(selectedDate);

            // Build dynamic query
            StringBuilder query = new StringBuilder();

            query.append("SELECT a.employee_empid AS employee_id, a.barcode AS barcode_number, ");
            query.append("a.emp_name AS employee_name, et.name AS designation, ");
            query.append("a.check_in_time AS check_in, a.check_out_time AS check_out, ");
            query.append("a.status AS status, a.regularhours AS regular_hours, ");
            query.append("a.totalworkhours AS total_work_hours, a.ot_hours AS ot_hours, ");
            query.append("a.earlly_leave_hours AS earlly_leave_hours ");
            query.append("FROM attendence a ");
            query.append("LEFT JOIN employee_type et ON et.id = a.employee_type_id ");
            query.append("WHERE a.attendence_date = '").append(date).append("' ");

            // Add search filters
            if (!search.isEmpty()) {
                query.append("AND (a.employee_empid LIKE '%").append(search).append("%' ");
                query.append("OR a.barcode LIKE '%").append(search).append("%' ");
                query.append("OR a.emp_name LIKE '%").append(search).append("%') ");
            }

            query.append("ORDER BY a.check_in_time");

            ResultSet rs = MySQL2.executesearch(query.toString());

            DefaultTableModel model = (DefaultTableModel) jTable1.getModel();
            model.setRowCount(0);

            while (rs.next()) {
                model.addRow(new Object[]{
                    rs.getString("employee_id"),
                    rs.getString("barcode_number"),
                    rs.getString("employee_name"),
                    rs.getString("designation"),
                    rs.getString("check_in"),
                    rs.getString("check_out"),
                    rs.getString("status"),
                    rs.getString("regular_hours"),
                    rs.getString("total_work_hours"),
                    rs.getString("ot_hours"),
                    rs.getString("earlly_leave_hours")
                });
            }

            rs.close();

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Live Search Error: " + ex.getMessage());
        }
    }

    private void exportExcel() {
        try {
            String filePath = "attendance_report.xlsx";
            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Daily Attendance Report");

            // Header row
            String[] columns = {
                "Employee ID", "Barcode", "Name", "Designation",
                "Check In", "Check Out", "Status",
                "Regular Hours", "Total Work Hours", "OT Hours", "Early Leave Hours"
            };

            Row header = sheet.createRow(0);
            for (int i = 0; i < columns.length; i++) {
                header.createCell(i).setCellValue(columns[i]);
            }

            // ✅ Corrected Query (NO attendence_status table)
            String query
                    = "SELECT a.employee_empid AS empid, a.barcode AS barcode_no, a.emp_name AS name, "
                    + "et.name AS designation, a.check_in_time, a.check_out_time, a.status, "
                    + "a.regularhours, a.totalworkhours, a.ot_hours, a.earlly_leave_hours "
                    + "FROM attendence a "
                    + "LEFT JOIN employee_type et ON et.id = a.employee_type_id "
                    + "WHERE a.attendence_date = CURDATE() "
                    + "ORDER BY a.employee_empid";

            ResultSet rs = MySQL2.executesearch(query);

            // Populate Excel rows
            int rowNum = 1;
            while (rs.next()) {
                Row row = sheet.createRow(rowNum++);

                row.createCell(0).setCellValue(rs.getString("empid"));
                row.createCell(1).setCellValue(rs.getString("barcode_no"));
                row.createCell(2).setCellValue(rs.getString("name"));
                row.createCell(3).setCellValue(rs.getString("designation"));
                row.createCell(4).setCellValue(rs.getString("check_in_time") != null ? rs.getString("check_in_time") : "");
                row.createCell(5).setCellValue(rs.getString("check_out_time") != null ? rs.getString("check_out_time") : "");
                row.createCell(6).setCellValue(rs.getString("status") != null ? rs.getString("status") : "");
                row.createCell(7).setCellValue(rs.getString("regularhours") != null ? rs.getString("regularhours") : "");
                row.createCell(8).setCellValue(rs.getString("totalworkhours") != null ? rs.getString("totalworkhours") : "");
                row.createCell(9).setCellValue(rs.getString("ot_hours") != null ? rs.getString("ot_hours") : "");
                row.createCell(10).setCellValue(rs.getString("earlly_leave_hours") != null ? rs.getString("earlly_leave_hours") : "");
            }

            rs.close();

            // Auto column width
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Save Excel file
            try (FileOutputStream fos = new FileOutputStream(filePath)) {
                workbook.write(fos);
            }

            workbook.close();
            JOptionPane.showMessageDialog(this, "Excel exported successfully!");

            // Auto open file
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(new java.io.File(filePath));
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error exporting Excel: " + e.getMessage());
        }
    }

    private JTable table;
    private DefaultTableModel model;

    private void exportPDF() {
        try {
            String filePath = "attendance_report.pdf";

            // ✅ Corrected Query (No attendence_status table)
            String query
                    = "SELECT a.employee_empid AS empid, a.barcode AS barcode_no, a.emp_name AS name, "
                    + "et.name AS designation, a.check_in_time, a.check_out_time, a.status, "
                    + "a.regularhours, a.totalworkhours, a.ot_hours, a.earlly_leave_hours "
                    + "FROM attendence a "
                    + "LEFT JOIN employee_type et ON et.id = a.employee_type_id "
                    + "WHERE a.attendence_date = CURDATE() "
                    + "ORDER BY a.employee_empid";

            ResultSet rs = MySQL2.executesearch(query);

            // Initialize PDF
            PdfWriter writer = new PdfWriter(filePath);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Title
            document.add(new Paragraph("Daily Attendance Report")
                    .setBold().setFontSize(16)
                    .setTextAlignment(TextAlignment.CENTER));
            document.add(new Paragraph(" "));

            // Table header
            String[] columns = {
                "Employee ID", "Barcode", "Name", "Designation",
                "Check In", "Check Out", "Status",
                "Regular Hours", "Total Work Hours", "OT Hours", "Early Leave Hours"
            };

            Table pdfTable = new Table(columns.length);

            for (String col : columns) {
                pdfTable.addHeaderCell(col);
            }

            // Table data
            while (rs.next()) {
                pdfTable.addCell(rs.getString("empid"));
                pdfTable.addCell(rs.getString("barcode_no"));
                pdfTable.addCell(rs.getString("name"));
                pdfTable.addCell(rs.getString("designation"));
                pdfTable.addCell(rs.getString("check_in_time") != null ? rs.getString("check_in_time") : "");
                pdfTable.addCell(rs.getString("check_out_time") != null ? rs.getString("check_out_time") : "");
                pdfTable.addCell(rs.getString("status") != null ? rs.getString("status") : "");
                pdfTable.addCell(rs.getString("regularhours") != null ? rs.getString("regularhours") : "");
                pdfTable.addCell(rs.getString("totalworkhours") != null ? rs.getString("totalworkhours") : "");
                pdfTable.addCell(rs.getString("ot_hours") != null ? rs.getString("ot_hours") : "");
                pdfTable.addCell(rs.getString("earlly_leave_hours") != null ? rs.getString("earlly_leave_hours") : "");
            }

            document.add(pdfTable);
            document.close();

            JOptionPane.showMessageDialog(this, "PDF exported successfully!");

            // Auto open file
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(new java.io.File(filePath));
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error exporting PDF: " + e.getMessage());
        }
    }


    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        liveSearch();
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        jTextField1.setText(" ");
        jTextField2.setText(" ");
        jComboBox2.setSelectedIndex(0);
        jComboBox2.setEnabled(true);
        jTextField4.setText("  ");
        jTextField6.setText(" ");
        jTextField7.setText(" ");
        jTextField9.setText(" ");
        jTextField8.setText(" ");
        jTextField2.setEditable(true);
        ((DefaultTableModel) jTable1.getModel()).setRowCount(0);
        installPlaceholder(jTextField9, "Employee Name or Employee ID");
    }//GEN-LAST:event_jButton3ActionPerformed

    private void jTextField9KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_jTextField9KeyReleased
        liveSearch();
    }//GEN-LAST:event_jTextField9KeyReleased

    private void jTextField9KeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_jTextField9KeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            liveSearch();
        }
    }//GEN-LAST:event_jTextField9KeyPressed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        exportExcel();
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        exportPDF();
    }//GEN-LAST:event_jButton7ActionPerformed

    private void jTable1MouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jTable1MouseClicked

        int r = jTable1.getSelectedRow();
        if (r != -1) {
            jTextField4.setText(String.valueOf(jTable1.getValueAt(r, 7))); // Regular Hours
            jTextField6.setText(String.valueOf(jTable1.getValueAt(r, 8))); // Total Work Hours
            jTextField7.setText(String.valueOf(jTable1.getValueAt(r, 9))); // OT Hours
            jTextField8.setText(String.valueOf(jTable1.getValueAt(r, 10))); // Early Leave Hours

        }

    }//GEN-LAST:event_jTable1MouseClicked

    private void jTextField1KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_jTextField1KeyReleased
        String barcode = jTextField1.getText().trim();
        loadEmployeeByBarcode(barcode);
    }//GEN-LAST:event_jTextField1KeyReleased

    private double calculateHours(LocalDateTime in, LocalDateTime out) {
        long seconds = ChronoUnit.SECONDS.between(in, out);
        double hours = seconds / 3600.0;
        return Math.round(hours * 100.0) / 100.0; // round to 2 decimals
    }

    private String formatDouble(double v) {
        return String.format("%.2f", v);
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

    // === 🔎 LOAD EMPLOYEE BY BARCODE ===
    private void loadEmployeeByBarcode(String barcode) {
        if (barcode.isEmpty()) {
            return;
        }
        try {
            String query = "SELECT e.empid, e.first_name, e.last_name, e.email, et.name AS designation "
                    + "FROM employee e "
                    + "INNER JOIN employee_type et ON e.employee_type_id = et.id "
                    + "WHERE e.barcode_no = '" + barcode + "'";

            ResultSet rs = MySQL2.executesearch(query);

            if (rs.next()) {

                jTextField2.setText(rs.getString("empid"));
                jTextField10.setText(rs.getString("first_name"));
                jTextField5.setText(rs.getString("last_name"));
                jTextField11.setText(rs.getString("email"));
                jComboBox2.setSelectedItem(rs.getString("designation"));
                jTextField2.setEditable(false);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private com.toedter.calendar.JCalendar jCalendar1;
    private javax.swing.JComboBox<String> jComboBox2;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel21;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JTable jTable1;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField10;
    private javax.swing.JTextField jTextField11;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField4;
    private javax.swing.JTextField jTextField5;
    private javax.swing.JTextField jTextField6;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    private javax.swing.JTextField jTextField9;
    // End of variables declaration//GEN-END:variables
}

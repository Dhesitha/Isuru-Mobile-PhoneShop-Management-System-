/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.property.TextAlignment;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.Timer;
import gui.SessionData;
import java.awt.Desktop;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;
import javax.swing.JOptionPane;
import modle.MySQL2;

import com.itextpdf.kernel.events.Event;
import com.itextpdf.kernel.events.IEventHandler;
import com.itextpdf.kernel.events.PdfDocumentEvent;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.layout.Canvas;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.property.TextAlignment;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.property.UnitValue;
import java.awt.Color;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.table.DefaultTableModel;

public class Dashboard extends javax.swing.JFrame {

    /**
     * Creates new form Dashboard
     */
    private String empEmail;
    private String fname;
    private String lname;

    public Dashboard() {
        initComponents();
        showDate();
        showTime();
        showSystemOpenTime();
        populateMonthlyAttendance();
        this.empEmail = SessionData.userEmail;
        jTextField1.setText(SessionData.userEmail);
        jTextField1.setEditable(false);
        loadDashboardData();
        loadAdminDetails();
        new javax.swing.Timer(20000, e -> loadDashboardData()).start();

    }

    private void loadAdminDetails() {
        try {
            if (this.empEmail != null && !this.empEmail.isEmpty()) {
                ResultSet rs = MySQL2.executesearch("SELECT first_name, last_name FROM employee WHERE email='" + this.empEmail + "'");
                if (rs.next()) {
                    this.fname = rs.getString("first_name");
                    this.lname = rs.getString("last_name");

                    // Update global session just in case
                    SessionData.firstName = this.fname;
                    SessionData.lastName = this.lname;
                }
            }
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

        new Timer(0, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                jLabel20.setText(s.format(d));

            }

        }
        ).start();

    }

    private void loadDashboardData() {
        try {
            // 1️⃣ Total products
            ResultSet rsProducts = modle.MySQL2.executesearch("SELECT COUNT(*) AS total FROM stock");
            if (rsProducts.next()) {
                jLabel8.setText(rsProducts.getString("total"));
            }

            // 2️⃣ Total Sales Revenue (from invoices + repairs)
            double totalInvoice = 0;
            double totalRepair = 0;
            try {
                // Total from invoice table for current month
                ResultSet rsInvoice = modle.MySQL2.executesearch(
                        "SELECT SUM(total) AS totalInvoice "
                        + "FROM invoice "
                        + "WHERE MONTH(datetime) = MONTH(CURRENT_DATE()) "
                        + "AND YEAR(datetime) = YEAR(CURRENT_DATE())"
                );
                if (rsInvoice.next()) {
                    totalInvoice = rsInvoice.getDouble("totalInvoice");
                }

                // Total from repair_bill for current month
                ResultSet rsRepair = modle.MySQL2.executesearch(
                        "SELECT IFNULL(SUM(totalamount), 0) AS totalRepair "
                        + "FROM repair_bill rb "
                        + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                        + "WHERE TRIM(rs.status_type) = 'Repair Complete and Return' "
                        + "AND rb.datetime IS NOT NULL "
                        + "AND MONTH(rb.datetime) = MONTH(CURRENT_DATE()) "
                        + "AND YEAR(rb.datetime) = YEAR(CURRENT_DATE())"
                );
                if (rsRepair.next()) {
                    totalRepair = rsRepair.getDouble("totalRepair");
                }

            } catch (SQLException sqle) {
                sqle.printStackTrace();
                JOptionPane.showMessageDialog(this, "Database error: " + sqle.getMessage());
            }

            double grandTotal = totalInvoice + totalRepair;
            jLabel9.setText("Rs. " + grandTotal);

            // 3️⃣ Total Repairs Completed
            ResultSet rsCompleted = modle.MySQL2.executesearch(
                    "SELECT COUNT(*) AS completed "
                    + "FROM repair_bill rb "
                    + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                    + "WHERE rs.status_type = 'Repair Complete and Return'"
            );
            if (rsCompleted.next()) {
                jLabel10.setText(rsCompleted.getString("completed"));
            }

            // 4️⃣ Total Repairs Uncompleted
            ResultSet rsUncompleted = modle.MySQL2.executesearch(
                    "SELECT COUNT(*) AS uncompleted "
                    + "FROM repair_bill rb "
                    + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                    + "WHERE rs.status_type IN ('Repair UnComplete','Receive Repair Job')"
            );
            if (rsUncompleted.next()) {
                jLabel24.setText(rsUncompleted.getString("uncompleted"));
            }

            // Total Repairs Complete Not Return
            ResultSet rsNotReturned = modle.MySQL2.executesearch(
                    "SELECT COUNT(*) AS notReturned "
                    + "FROM repair_bill rb "
                    + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                    + "WHERE rs.status_type = 'Repair Complete and Not Return'"
            );
            if (rsNotReturned.next()) {
                jLabel19.setText(rsNotReturned.getString("notReturned"));
            }

            // 5️⃣ Total Repair Income
            ResultSet rsRepairIncome = modle.MySQL2.executesearch(
                    "SELECT SUM(totalamount) AS totalRepairIncome "
                    + "FROM repair_bill rb "
                    + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                    + "WHERE rs.status_type = 'Repair Complete and Return' "
                    + "AND rb.datetime IS NOT NULL "
                    + "AND DATE(rb.datetime) = CURRENT_DATE()"
            );

            if (rsRepairIncome.next()) {
                String repairIncome = rsRepairIncome.getString("totalRepairIncome");
                jLabel15.setText("Rs. " + (repairIncome != null ? repairIncome : "0"));
            }

            // 6️⃣ Total Invoice Income
            ResultSet rsInvoiceIncome = modle.MySQL2.executesearch(
                    "SELECT SUM(total) AS totalInvoiceIncome "
                    + "FROM invoice "
                    + "WHERE DATE(datetime) = CURRENT_DATE()"
            );

            if (rsInvoiceIncome.next()) {
                String invoiceIncome = rsInvoiceIncome.getString("totalInvoiceIncome");
                jLabel16.setText("Rs. " + (invoiceIncome != null ? invoiceIncome : "0"));
            }

            // 7️⃣ Load low products to table
            try {
                javax.swing.table.DefaultTableModel dtm = (javax.swing.table.DefaultTableModel) jTable4.getModel();
                dtm.setRowCount(0);

                ResultSet rsItems = modle.MySQL2.executesearch(
                        "SELECT \n"
                        + "    s.product_id,\n"
                        + "    s.productname,\n"
                        + "    b.brandname,\n"
                        + "    b.model,\n"
                        + "    s.qty AS Quantity\n"
                        + "FROM stock s\n"
                        + "INNER JOIN brand b ON s.brand_brand_id = b.brand_id\n"
                        + "WHERE s.qty <= 2\n"
                        + "ORDER BY s.qty ASC;"
                );
                while (rsItems.next()) {
                    Vector<Object> v = new Vector<>();
                    v.add(rsItems.getString("product_id"));
                    v.add(rsItems.getString("productname"));
                    v.add(rsItems.getString("brandname"));
                    v.add(rsItems.getString("model"));
                    v.add(rsItems.getInt("Quantity"));
                    dtm.addRow(v);
                }
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error loading dashboard data: " + e.getMessage());
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading dashboard data: " + e.getMessage());
        }
    }

    private void showSystemOpenTime() {

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String openTime = sdf.format(new Date());

        jLabel25.setText(openTime);
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel3 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        jPanel1 = new javax.swing.JPanel();
        jToggleButton1 = new javax.swing.JToggleButton();
        jToggleButton3 = new javax.swing.JToggleButton();
        jToggleButton4 = new javax.swing.JToggleButton();
        jToggleButton5 = new javax.swing.JToggleButton();
        jToggleButton6 = new javax.swing.JToggleButton();
        jToggleButton9 = new javax.swing.JToggleButton();
        jToggleButton11 = new javax.swing.JToggleButton();
        panel_load5 = new javax.swing.JPanel();
        jLabel22 = new javax.swing.JLabel();
        jPanel2 = new javax.swing.JPanel();
        jLabel8 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jPanel4 = new javax.swing.JPanel();
        jLabel9 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jPanel5 = new javax.swing.JPanel();
        jLabel10 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jPanel9 = new javax.swing.JPanel();
        jLabel15 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jPanel10 = new javax.swing.JPanel();
        jLabel16 = new javax.swing.JLabel();
        jLabel17 = new javax.swing.JLabel();
        jPanel11 = new javax.swing.JPanel();
        jLabel19 = new javax.swing.JLabel();
        jLabel18 = new javax.swing.JLabel();
        jPanel13 = new javax.swing.JPanel();
        jScrollPane3 = new javax.swing.JScrollPane();
        jTable3 = new javax.swing.JTable();
        jPanel14 = new javax.swing.JPanel();
        jScrollPane4 = new javax.swing.JScrollPane();
        jTable4 = new javax.swing.JTable();
        jPanel12 = new javax.swing.JPanel();
        jLabel24 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jPanel15 = new javax.swing.JPanel();
        jLabel25 = new javax.swing.JLabel();
        jLabel29 = new javax.swing.JLabel();
        jButton1 = new javax.swing.JButton();
        jLabel20 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel21 = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Admin Panel");
        setResizable(false);

        jPanel3.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel1.setText("Admin Email  ");

        jTextField1.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N

        jLabel4.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-home.gif"))); // NOI18N
        jLabel4.setText("Admin Dashboard");

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jToggleButton1.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-attendance-40.png"))); // NOI18N
        jToggleButton1.setText("Attendence");
        jToggleButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton1ActionPerformed(evt);
            }
        });

        jToggleButton3.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton3.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-inventory-50.png"))); // NOI18N
        jToggleButton3.setText("Inventry");
        jToggleButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton3ActionPerformed(evt);
            }
        });

        jToggleButton4.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-employee-64.png"))); // NOI18N
        jToggleButton4.setText("employee");
        jToggleButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton4ActionPerformed(evt);
            }
        });

        jToggleButton5.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-invoice-50.png"))); // NOI18N
        jToggleButton5.setText("Invoices");
        jToggleButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton5ActionPerformed(evt);
            }
        });

        jToggleButton6.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton6.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-bill-50.png"))); // NOI18N
        jToggleButton6.setText("Repair Bills");
        jToggleButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton6ActionPerformed(evt);
            }
        });

        jToggleButton9.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton9.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-logout-50.png"))); // NOI18N
        jToggleButton9.setText("LogOut");
        jToggleButton9.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton9ActionPerformed(evt);
            }
        });

        jToggleButton11.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jToggleButton11.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-money-50.png"))); // NOI18N
        jToggleButton11.setText("Salaries");
        jToggleButton11.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton11ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jToggleButton11, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jToggleButton6, javax.swing.GroupLayout.DEFAULT_SIZE, 250, Short.MAX_VALUE)
                    .addComponent(jToggleButton5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jToggleButton3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jToggleButton4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jToggleButton1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jToggleButton9, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(0, 6, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(jToggleButton1)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton4)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton3)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton5)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton6)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton11)
                .addGap(15, 15, 15)
                .addComponent(jToggleButton9, javax.swing.GroupLayout.PREFERRED_SIZE, 56, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 119, Short.MAX_VALUE))
        );

        panel_load5.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));
        panel_load5.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jLabel22.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/Untitled design.gif"))); // NOI18N
        panel_load5.add(jLabel22, new org.netbeans.lib.awtextra.AbsoluteConstraints(860, 10, 390, -1));

        jPanel2.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel8.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel8.setText("1500");

        jLabel6.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel6.setText("Total Products");

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGap(41, 41, 41)
                        .addComponent(jLabel8))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGap(25, 25, 25)
                        .addComponent(jLabel6)))
                .addContainerGap(29, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addComponent(jLabel6)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel8)
                .addContainerGap(9, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel2, new org.netbeans.lib.awtextra.AbsoluteConstraints(610, 120, 200, 100));

        jPanel4.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel9.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel9.setText("Rs.150000");

        jLabel5.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel5.setText("Total Sales Revenue in Month");

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel4Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 310, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGap(63, 63, 63)
                .addComponent(jLabel9)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel9)
                .addContainerGap(16, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(380, 260, -1, 110));

        jPanel5.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel10.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel10.setText("150");

        jLabel7.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel7.setText("Total Repairs Completed");

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel7, javax.swing.GroupLayout.PREFERRED_SIZE, 306, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGap(91, 91, 91)
                        .addComponent(jLabel10)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addComponent(jLabel7, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel10)
                .addContainerGap(23, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel5, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 140, 270, -1));

        jPanel9.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel15.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel15.setText("Rs.150000");

        jLabel14.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel14.setText("Total Repair Income(Day)");

        javax.swing.GroupLayout jPanel9Layout = new javax.swing.GroupLayout(jPanel9);
        jPanel9.setLayout(jPanel9Layout);
        jPanel9Layout.setHorizontalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, 286, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGap(28, 28, 28)
                .addComponent(jLabel15)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel9Layout.setVerticalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel15)
                .addContainerGap(20, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 10, -1, -1));

        jPanel10.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel16.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel16.setText("Rs.150000");

        jLabel17.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel17.setText("Total Invoice Income(Day)");

        javax.swing.GroupLayout jPanel10Layout = new javax.swing.GroupLayout(jPanel10);
        jPanel10.setLayout(jPanel10Layout);
        jPanel10Layout.setHorizontalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(jLabel16)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addComponent(jLabel17)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        jPanel10Layout.setVerticalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel16)
                .addContainerGap(20, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel10, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 10, -1, -1));

        jPanel11.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel19.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel19.setText(" 150");

        jLabel18.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel18.setText("Total Repairs Complete not Return");

        javax.swing.GroupLayout jPanel11Layout = new javax.swing.GroupLayout(jPanel11);
        jPanel11.setLayout(jPanel11Layout);
        jPanel11Layout.setHorizontalGroup(
            jPanel11Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel11Layout.createSequentialGroup()
                .addGroup(jPanel11Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel11Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel18, javax.swing.GroupLayout.PREFERRED_SIZE, 355, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel11Layout.createSequentialGroup()
                        .addGap(125, 125, 125)
                        .addComponent(jLabel19)))
                .addGap(5, 5, 5))
        );
        jPanel11Layout.setVerticalGroup(
            jPanel11Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel11Layout.createSequentialGroup()
                .addComponent(jLabel18, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel19)
                .addContainerGap(16, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel11, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 260, 360, 110));

        jPanel13.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(0, 255, 255)));

        jTable3.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jTable3.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "EmpID", "Name", "Attendence Date", "Leave Date"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane3.setViewportView(jTable3);

        javax.swing.GroupLayout jPanel13Layout = new javax.swing.GroupLayout(jPanel13);
        jPanel13.setLayout(jPanel13Layout);
        jPanel13Layout.setHorizontalGroup(
            jPanel13Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel13Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 615, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(8, Short.MAX_VALUE))
        );
        jPanel13Layout.setVerticalGroup(
            jPanel13Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel13Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane3, javax.swing.GroupLayout.DEFAULT_SIZE, 122, Short.MAX_VALUE)
                .addGap(16, 16, 16))
        );

        panel_load5.add(jPanel13, new org.netbeans.lib.awtextra.AbsoluteConstraints(600, 460, -1, 160));

        jPanel14.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(0, 255, 255)));

        jTable4.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jTable4.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Products", "Brand", "Model", "Quantity"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane4.setViewportView(jTable4);

        javax.swing.GroupLayout jPanel14Layout = new javax.swing.GroupLayout(jPanel14);
        jPanel14.setLayout(jPanel14Layout);
        jPanel14Layout.setHorizontalGroup(
            jPanel14Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel14Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 562, Short.MAX_VALUE)
                .addContainerGap())
        );
        jPanel14Layout.setVerticalGroup(
            jPanel14Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 144, Short.MAX_VALUE)
        );

        panel_load5.add(jPanel14, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 460, -1, -1));

        jPanel12.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel24.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel24.setText("150");

        jLabel11.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel11.setText("Total Repairs Uncompleted");

        javax.swing.GroupLayout jPanel12Layout = new javax.swing.GroupLayout(jPanel12);
        jPanel12.setLayout(jPanel12Layout);
        jPanel12Layout.setHorizontalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel12Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 280, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
            .addGroup(jPanel12Layout.createSequentialGroup()
                .addGap(99, 99, 99)
                .addComponent(jLabel24)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel12Layout.setVerticalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel12Layout.createSequentialGroup()
                .addComponent(jLabel11)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel24)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel12, new org.netbeans.lib.awtextra.AbsoluteConstraints(290, 140, 290, 110));

        jPanel15.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel25.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jLabel25.setText("150");

        jLabel29.setFont(new java.awt.Font("Tahoma", 1, 20)); // NOI18N
        jLabel29.setText("Open Time");

        javax.swing.GroupLayout jPanel15Layout = new javax.swing.GroupLayout(jPanel15);
        jPanel15.setLayout(jPanel15Layout);
        jPanel15Layout.setHorizontalGroup(
            jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel15Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel25, javax.swing.GroupLayout.DEFAULT_SIZE, 186, Short.MAX_VALUE)
                    .addGroup(jPanel15Layout.createSequentialGroup()
                        .addGap(33, 33, 33)
                        .addComponent(jLabel29)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jPanel15Layout.setVerticalGroup(
            jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel15Layout.createSequentialGroup()
                .addComponent(jLabel29)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jLabel25)
                .addContainerGap(25, Short.MAX_VALUE))
        );

        panel_load5.add(jPanel15, new org.netbeans.lib.awtextra.AbsoluteConstraints(610, 10, -1, 100));

        jButton1.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton1.setText("View Monthly Attendence Report");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });
        panel_load5.add(jButton1, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 400, 360, -1));

        jLabel20.setBackground(new java.awt.Color(255, 255, 255));
        jLabel20.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel20.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-clock-50.png"))); // NOI18N

        jLabel2.setFont(new java.awt.Font("Rockwell Condensed", 3, 36)); // NOI18N
        jLabel2.setForeground(new java.awt.Color(0, 0, 255));
        jLabel2.setText("Isuru  Mobile Shop");

        jLabel3.setFont(new java.awt.Font("Times New Roman", 3, 18)); // NOI18N
        jLabel3.setText("No:4/1, Handapangoda Road , Poruwadnda");

        jLabel21.setBackground(new java.awt.Color(255, 255, 0));
        jLabel21.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel21.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-date-64.png"))); // NOI18N

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panel_load5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel1)
                        .addGap(18, 18, 18)
                        .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 390, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jLabel4))
                .addGap(18, 18, 18)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel20, javax.swing.GroupLayout.PREFERRED_SIZE, 297, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(63, 63, 63)
                        .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 289, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(103, 103, 103)
                        .addComponent(jLabel3)))
                .addGap(0, 253, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel4)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel1)))
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGap(5, 5, 5)
                                .addComponent(jLabel2))
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                                .addContainerGap()
                                .addComponent(jLabel3)))
                        .addGap(5, 5, 5)
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel20, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(panel_load5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    class FooterHandler implements IEventHandler {

        public void handleEvent(Event event) {
            PdfDocumentEvent docEvent = (PdfDocumentEvent) event;
            PdfDocument pdf = docEvent.getDocument();
            PdfPage page = docEvent.getPage();
            Rectangle pageSize = page.getPageSize();

            PdfCanvas pdfCanvas = new PdfCanvas(page);
            Canvas canvas = new Canvas(pdfCanvas, pdf, pageSize);
            int pageNumber = pdf.getPageNumber(page);

            Paragraph p = new Paragraph(String.format("Page %d", pageNumber))
                    .setFontSize(9)
                    .setTextAlignment(TextAlignment.CENTER);

            canvas.showTextAligned(p, pageSize.getWidth() / 2, 15, TextAlignment.CENTER);
            canvas.close();
        }
    }

    private void exportPDF() {
        String filePath = "attendance_report_monthly.pdf";
        Document document = null;
        try {
            // Fetch monthly data from DB
            String query = "SELECT e.empid, e.barcode_no, e.first_name, et.name AS designation, "
                    + "a.check_in_time, a.check_out_time, a.status, a.attendence_date, "
                    + "a.regularhours, a.totalworkhours, a.ot_hours, a.earlly_leave_hours "
                    + "FROM employee e "
                    + "LEFT JOIN employee_type et ON e.employee_type_id = et.id "
                    + "LEFT JOIN attendence a ON e.empid = a.employee_empid "
                    + "WHERE MONTH(a.attendence_date) = MONTH(CURDATE()) "
                    + "AND YEAR(a.attendence_date) = YEAR(CURDATE()) "
                    + "ORDER BY a.attendence_date";

            ResultSet rs = MySQL2.executesearch(query);

            // Initialize PDF
            PdfWriter writer = new PdfWriter(filePath);
            PdfDocument pdf = new PdfDocument(writer);
            document = new Document(pdf, com.itextpdf.kernel.geom.PageSize.A4.rotate());
            document.setMargins(20, 20, 40, 20); // bottom margin bigger for footer

            // Title
            Paragraph title = new Paragraph("Monthly Attendance Report")
                    .setFontSize(18)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(10);
            document.add(title);

            // Table columns
            String[] columns = {"Employee ID", "Barcode", "Name", "Designation",
                "Check In", "Check Out", "Status", "Date",
                "Regular Hours", "Total Work Hours", "OT Hours", "Early Leave Hours"};

            // Table with column widths
            float[] columnWidths = {70f, 90f, 100f, 100f, 70f, 70f, 60f, 70f, 70f, 90f, 60f, 80f};
            Table pdfTable = new Table(columnWidths);
            pdfTable.setWidth(UnitValue.createPercentValue(100));
            pdfTable.setMarginTop(10f);
            pdfTable.setMarginBottom(10f);

            // Header style
            DeviceRgb headerBg = new DeviceRgb(45, 62, 80);
            for (String col : columns) {
                Cell headerCell = new Cell().add(new Paragraph(col))
                        .setBackgroundColor(headerBg)
                        .setFontColor(ColorConstants.WHITE)
                        .setTextAlignment(TextAlignment.CENTER)
                        .setPadding(5f)
                        .setBold();
                pdfTable.addHeaderCell(headerCell);
            }

            // Add table data with alternating row colors
            boolean alternate = false;

            // To calculate summary
            Map<String, int[]> summaryMap = new LinkedHashMap<>();
            // key: empid, value: [presentCount, leaveCount]

            while (rs.next()) {
                com.itextpdf.kernel.colors.Color rowBg = alternate ? new DeviceRgb(235, 235, 235) : ColorConstants.WHITE;
                alternate = !alternate;

                String empid = rs.getString("empid");
                String status = rs.getString("status");

                // Update summary counts
                if (!summaryMap.containsKey(empid)) {
                    summaryMap.put(empid, new int[]{0, 0});
                }
                int[] counts = summaryMap.get(empid);
                if (status != null && status.equalsIgnoreCase("Present")) {
                    counts[0]++; // present
                } else {
                    counts[1]++; // leave
                }

                pdfTable.addCell(new Cell().add(new Paragraph(empid != null ? empid : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("barcode_no") != null ? rs.getString("barcode_no") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("first_name") != null ? rs.getString("first_name") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("designation") != null ? rs.getString("designation") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("check_in_time") != null ? rs.getString("check_in_time") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("check_out_time") != null ? rs.getString("check_out_time") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(status != null ? status : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("attendence_date") != null ? rs.getString("attendence_date") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("regularhours") != null ? rs.getString("regularhours") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("totalworkhours") != null ? rs.getString("totalworkhours") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("ot_hours") != null ? rs.getString("ot_hours") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
                pdfTable.addCell(new Cell().add(new Paragraph(rs.getString("earlly_leave_hours") != null ? rs.getString("earlly_leave_hours") : "")).setBackgroundColor(rowBg).setTextAlignment(TextAlignment.CENTER));
            }

            document.add(pdfTable);

            // Add Monthly Summary Table
            Paragraph summaryTitle = new Paragraph("Monthly Summary (Present / Leave)")
                    .setBold()
                    .setFontSize(14)
                    .setMarginTop(10)
                    .setTextAlignment(TextAlignment.LEFT);
            document.add(summaryTitle);

            Table summaryTable = new Table(new float[]{100f, 60f, 60f});
            summaryTable.setWidth(UnitValue.createPercentValue(50));
            summaryTable.addHeaderCell(new Cell().add(new Paragraph("Employee ID")).setBackgroundColor(headerBg).setFontColor(ColorConstants.WHITE).setBold());
            summaryTable.addHeaderCell(new Cell().add(new Paragraph("Present")).setBackgroundColor(headerBg).setFontColor(ColorConstants.WHITE).setBold());
            summaryTable.addHeaderCell(new Cell().add(new Paragraph("Leave")).setBackgroundColor(headerBg).setFontColor(ColorConstants.WHITE).setBold());

            for (Map.Entry<String, int[]> entry : summaryMap.entrySet()) {
                summaryTable.addCell(new Cell().add(new Paragraph(entry.getKey())));
                summaryTable.addCell(new Cell().add(new Paragraph(String.valueOf(entry.getValue()[0]))));
                summaryTable.addCell(new Cell().add(new Paragraph(String.valueOf(entry.getValue()[1]))));
            }

            document.add(summaryTable);

            JOptionPane.showMessageDialog(null, "Monthly PDF report exported successfully!");

            // Open PDF automatically
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(new File(filePath));
            }

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error exporting PDF: " + e.getMessage());
        } finally {
            if (document != null) {
                document.close(); // close manually
            }
        }
    }

    public void populateMonthlyAttendance() {
        try {
            String query = "SELECT e.empid, e.first_name, "
                    + "SUM(CASE WHEN a.status = 'Present' THEN 1 ELSE 0 END) AS attendance_count, "
                    + "SUM(CASE WHEN a.status = 'Leave' THEN 1 ELSE 0 END) AS leave_count "
                    + "FROM employee e "
                    + "LEFT JOIN attendence a ON e.empid = a.employee_empid "
                    + "   AND MONTH(a.attendence_date) = MONTH(CURDATE()) "
                    + "   AND YEAR(a.attendence_date) = YEAR(CURDATE()) "
                    + "GROUP BY e.empid, e.first_name "
                    + "ORDER BY e.empid";

            ResultSet rs = MySQL2.executesearch(query);

            DefaultTableModel model = (DefaultTableModel) jTable3.getModel();
            model.setRowCount(0);

            while (rs.next()) {
                model.addRow(new Object[]{
                    rs.getString("empid"),
                    rs.getString("first_name"),
                    rs.getInt("attendance_count"),
                    rs.getInt("leave_count")
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    private void jToggleButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton1ActionPerformed
        new Attendence(empEmail, fname, lname).setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton1ActionPerformed

    private void jToggleButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton4ActionPerformed
        new EmployeeRegistration().setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton4ActionPerformed

    private void jToggleButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton5ActionPerformed
        new Invoice(empEmail, fname).setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton5ActionPerformed

    private void jToggleButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton6ActionPerformed
        new Repair_Bill(empEmail, fname).setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton6ActionPerformed

    private void jToggleButton11ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton11ActionPerformed
        new sallery().setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton11ActionPerformed

    private void jToggleButton9ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton9ActionPerformed
        new Home(empEmail, fname, lname).setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton9ActionPerformed

    private void jToggleButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton3ActionPerformed
        new Stock().setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jToggleButton3ActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        exportPDF();
    }//GEN-LAST:event_jButton1ActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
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
    private javax.swing.JLabel jLabel24;
    private javax.swing.JLabel jLabel25;
    private javax.swing.JLabel jLabel29;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel10;
    private javax.swing.JPanel jPanel11;
    private javax.swing.JPanel jPanel12;
    private javax.swing.JPanel jPanel13;
    private javax.swing.JPanel jPanel14;
    private javax.swing.JPanel jPanel15;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel9;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JTable jTable3;
    private javax.swing.JTable jTable4;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JToggleButton jToggleButton1;
    private javax.swing.JToggleButton jToggleButton11;
    private javax.swing.JToggleButton jToggleButton3;
    private javax.swing.JToggleButton jToggleButton4;
    private javax.swing.JToggleButton jToggleButton5;
    private javax.swing.JToggleButton jToggleButton6;
    private javax.swing.JToggleButton jToggleButton9;
    private javax.swing.JPanel panel_load5;
    // End of variables declaration//GEN-END:variables
}

package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.sql.ResultSet;
import java.util.Properties;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import modle.MySQL2;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import jakarta.activation.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JDialog;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.draw.LineSeparator;

public final class Report extends javax.swing.JFrame {

    private String empEmail;
    private String fname;
    private String lname;
    private JDialog loadingDialog;

    public Report(String empEmail, String fname, String lname) {
        initComponents();
        javax.swing.JLabel footerLabel = new javax.swing.JLabel("Software Developed By - Dhesitha Sithum");
        footerLabel.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD | java.awt.Font.ITALIC, 14));
        footerLabel.setForeground(new java.awt.Color(100, 100, 100));
        footerLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        footerLabel.setBounds(0, this.getHeight() - 70, this.getWidth(), 30);
        this.getLayeredPane().add(footerLabel, javax.swing.JLayeredPane.POPUP_LAYER);
        showDate();
        showTime();
        generateReportID();
        loadData();
        loadTodayReports();
        this.empEmail = empEmail;
        this.fname = fname;
        this.lname = lname;
        jTextField7.setText(empEmail);
        jTextField6.setText(fname + " " + lname);
        jTextField1.setEnabled(false);
    }

    private void generateReportID() {
        Long id = System.currentTimeMillis();
        jTextField1.setText(String.valueOf(id));

    }

    void showDate() {
        Date d = new Date();
        SimpleDateFormat s = new SimpleDateFormat("dd/MM/yyyy");
        jLabel5.setText(s.format(d));
        jTextField2.setText(s.format(d));
    }

    void showTime() {

        new Timer(0, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                jLabel4.setText(s.format(d));
                jTextField3.setText(s.format(d));
            }

        }
        ).start();

    }

    private void loadData() {

        try {
            ResultSet rsRepairIncome = modle.MySQL2.executesearch(
                    "SELECT SUM(totalamount) AS totalRepairIncome "
                    + "FROM repair_bill rb "
                    + "INNER JOIN repair_status rs ON rb.repair_status_id = rs.id "
                    + "WHERE rs.status_type = 'Repair Complete and Return' "
                    + "AND rb.datetime IS NOT NULL "
                    + "AND DATE(rb.datetime) = CURRENT_DATE()"
            );
            double repairIncome = 0;
            if (rsRepairIncome.next()) {
                repairIncome = rsRepairIncome.getDouble("totalRepairIncome");
                jLabel12.setText("Rs. " + repairIncome);
            } else {
                jLabel12.setText("Rs. 0");
            }

            // 6️⃣ Total Invoice Income
            ResultSet rsInvoiceIncome = modle.MySQL2.executesearch(
                    "SELECT SUM(total) AS totalInvoiceIncome "
                    + "FROM invoice "
                    + "WHERE DATE(datetime) = CURRENT_DATE()"
            );

            double invoiceIncome = 0;
            if (rsInvoiceIncome.next()) {
                invoiceIncome = rsInvoiceIncome.getDouble("totalInvoiceIncome");
                jLabel9.setText("Rs. " + invoiceIncome);
            } else {
                jLabel9.setText("Rs. 0");
            }

            double totalIncome = repairIncome + invoiceIncome;
            jLabel13.setText("Rs. " + totalIncome);

        } catch (Exception e) {
        }
    }

    public void loadTodayReports() {
        try {

            DefaultTableModel invoiceModel = (DefaultTableModel) jTable2.getModel();
            DefaultTableModel repairModel = (DefaultTableModel) jTable1.getModel();

            invoiceModel.setRowCount(0);
            repairModel.setRowCount(0);

            ResultSet rsInvoice = modle.MySQL2.executesearch(
                    "SELECT i.id AS invoiceId, "
                    + "c.customer_name AS customerName, "
                    + "GROUP_CONCAT(CONCAT(s.productname, '(', ii.quantity, ')') SEPARATOR ', ') AS productDetails, "
                    + "SUM(ii.quantity) AS totalQuantity, "
                    + "i.discount AS discount, "
                    + "i.total AS totalAmount "
                    + "FROM invoice i "
                    + "INNER JOIN customer c ON i.customer_cus_id = c.cus_id "
                    + "INNER JOIN invoice_item ii ON i.id = ii.invoice_id "
                    + "INNER JOIN stock s ON ii.stock_product_id = s.product_id "
                    + "WHERE DATE(i.datetime) = CURRENT_DATE() "
                    + "GROUP BY i.id, c.customer_name, i.discount, i.total"
            );

            while (rsInvoice.next()) {
                invoiceModel.addRow(new Object[]{
                    rsInvoice.getString("invoiceId"),
                    rsInvoice.getString("customerName"),
                    rsInvoice.getString("productDetails"),
                    rsInvoice.getString("totalQuantity"),
                    rsInvoice.getString("discount"),
                    rsInvoice.getString("totalAmount")
                });
            }

            ResultSet rsRepair = modle.MySQL2.executesearch(
                    "SELECT rb.repair_bill_id AS repairId, "
                    + "c.customer_name AS customerName, "
                    + "GROUP_CONCAT(CONCAT(s.productname, '(', ri.quantity, ')') SEPARATOR ', ') AS productDetails, "
                    + "SUM(ri.quantity) AS totalQuantity, "
                    + "rb.discount AS discount, "
                    + "rb.totalamount AS totalAmount "
                    + "FROM repair_bill rb "
                    + "INNER JOIN customer c ON rb.customer_cus_id = c.cus_id "
                    + "INNER JOIN repair_item ri ON rb.repair_bill_id = ri.repair_bill_repair_bill_id "
                    + "INNER JOIN stock s ON ri.stock_product_id = s.product_id "
                    + "WHERE DATE(rb.datetime) = CURRENT_DATE() "
                    + "AND rb.datetime IS NOT NULL "
                    + "AND rb.repair_status_id = (SELECT id FROM repair_status WHERE status_type = 'Repair Complete and Return') "
                    + "GROUP BY rb.repair_bill_id, c.customer_name, rb.discount, rb.totalamount"
            );

            while (rsRepair.next()) {
                repairModel.addRow(new Object[]{
                    rsRepair.getString("repairId"),
                    rsRepair.getString("customerName"),
                    rsRepair.getString("productDetails"),
                    rsRepair.getString("totalQuantity"),
                    rsRepair.getString("discount"),
                    rsRepair.getString("totalAmount")
                });
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jTextField2 = new javax.swing.JTextField();
        jTextField3 = new javax.swing.JTextField();
        jButton2 = new javax.swing.JButton();
        jPanel2 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jScrollPane2 = new javax.swing.JScrollPane();
        jTable2 = new javax.swing.JTable();
        jLabel17 = new javax.swing.JLabel();
        jLabel18 = new javax.swing.JLabel();
        jButton6 = new javax.swing.JButton();
        jPanel4 = new javax.swing.JPanel();
        jPanel5 = new javax.swing.JPanel();
        jLabel9 = new javax.swing.JLabel();
        jPanel6 = new javax.swing.JPanel();
        jLabel12 = new javax.swing.JLabel();
        jPanel7 = new javax.swing.JPanel();
        jLabel13 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        jLabel16 = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel19 = new javax.swing.JLabel();
        jTextField6 = new javax.swing.JTextField();
        jLabel20 = new javax.swing.JLabel();
        jTextField7 = new javax.swing.JTextField();
        jLabel21 = new javax.swing.JLabel();
        jTextField8 = new javax.swing.JTextField();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("Reports");
        setResizable(false);

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel2.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        jLabel2.setText("Report Generation");

        jLabel6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel6.setText("Report ID");

        jLabel7.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel7.setText("Date");

        jLabel8.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel8.setText("Time");

        jTextField1.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N

        jTextField2.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N

        jTextField3.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N

        jButton2.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton2.setText("Generate Report and Send Email");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 244, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(jButton2)
                        .addGroup(jPanel1Layout.createSequentialGroup()
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addComponent(jLabel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jLabel6, javax.swing.GroupLayout.DEFAULT_SIZE, 102, Short.MAX_VALUE)
                                .addComponent(jLabel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addGap(18, 18, 18)
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addComponent(jTextField1, javax.swing.GroupLayout.DEFAULT_SIZE, 270, Short.MAX_VALUE)
                                .addComponent(jTextField2)
                                .addComponent(jTextField3)))))
                .addContainerGap(28, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addComponent(jLabel2)
                .addGap(24, 24, 24)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel6)
                    .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel7)
                    .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel8)
                    .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(44, 44, 44)
                .addComponent(jButton2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(40, 40, 40))
        );

        jPanel2.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null},
                {null, null, null, null, null, null},
                {null, null, null, null, null, null},
                {null, null, null, null, null, null}
            },
            new String [] {
                "Repair Bill ID", "Customer Name", "Product Name", "Quantity", "Discount", "Total Amount"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(jTable1);

        jTable2.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null},
                {null, null, null, null, null, null},
                {null, null, null, null, null, null},
                {null, null, null, null, null, null}
            },
            new String [] {
                "Invoice ID", "Customer Name", "Product Name", "Quantity", "Discount", "Total Amount"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane2.setViewportView(jTable2);

        jLabel17.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        jLabel17.setText("Sales Invoices");

        jLabel18.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        jLabel18.setText("Repair Bills");

        jButton6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jButton6.setForeground(new java.awt.Color(255, 0, 0));
        jButton6.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-go-back (1).gif"))); // NOI18N
        jButton6.setText("Back");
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
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                        .addGap(48, 48, 48)
                        .addComponent(jButton6)
                        .addGap(307, 1260, Short.MAX_VALUE))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 1357, Short.MAX_VALUE)
                            .addComponent(jLabel17, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 198, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel18, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 157, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jScrollPane2, javax.swing.GroupLayout.Alignment.LEADING))
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                .addGap(11, 11, 11)
                .addComponent(jLabel17)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel18)
                .addGap(11, 11, 11)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(jButton6)
                .addGap(3, 3, 3))
        );

        jPanel4.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jPanel5.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel9.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel9.setText("150000");

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGap(42, 42, 42)
                .addComponent(jLabel9)
                .addContainerGap(41, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addComponent(jLabel9)
                .addContainerGap(29, Short.MAX_VALUE))
        );

        jPanel6.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel12.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel12.setText("150000");

        javax.swing.GroupLayout jPanel6Layout = new javax.swing.GroupLayout(jPanel6);
        jPanel6.setLayout(jPanel6Layout);
        jPanel6Layout.setHorizontalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addGap(44, 44, 44)
                .addComponent(jLabel12)
                .addContainerGap(44, Short.MAX_VALUE))
        );
        jPanel6Layout.setVerticalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addGap(25, 25, 25)
                .addComponent(jLabel12)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jPanel7.setBorder(javax.swing.BorderFactory.createMatteBorder(15, 1, 1, 1, new java.awt.Color(255, 102, 0)));

        jLabel13.setFont(new java.awt.Font("Tahoma", 1, 36)); // NOI18N
        jLabel13.setText("150000");

        javax.swing.GroupLayout jPanel7Layout = new javax.swing.GroupLayout(jPanel7);
        jPanel7.setLayout(jPanel7Layout);
        jPanel7Layout.setHorizontalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(55, 55, 55)
                .addComponent(jLabel13)
                .addContainerGap(61, Short.MAX_VALUE))
        );
        jPanel7Layout.setVerticalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(28, 28, 28)
                .addComponent(jLabel13)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jLabel14.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel14.setText("Total Invoice Income");

        jLabel15.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel15.setText("Total Repair Income");

        jLabel16.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel16.setText("Total Revenue in Day");

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel14, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(40, 40, 40)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel15, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(40, 40, 40)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel16, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(34, Short.MAX_VALUE))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel4Layout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel14)
                    .addComponent(jLabel15)
                    .addComponent(jLabel16))
                .addGap(5, 5, 5)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 36)); // NOI18N
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-reports-64.png"))); // NOI18N
        jLabel1.setText("Reports");

        jLabel4.setBackground(new java.awt.Color(255, 255, 255));
        jLabel4.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-clock-50.png"))); // NOI18N

        jLabel5.setBackground(new java.awt.Color(255, 255, 0));
        jLabel5.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-date-64.png"))); // NOI18N

        jLabel19.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel19.setText("Employee Name");

        jTextField6.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jLabel20.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel20.setText("Employee Email");

        jTextField7.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        jLabel21.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        jLabel21.setText("Employee ID");

        jTextField8.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                .addGroup(layout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 58, Short.MAX_VALUE)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(layout.createSequentialGroup()
                            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(jLabel20, javax.swing.GroupLayout.PREFERRED_SIZE, 143, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jLabel19, javax.swing.GroupLayout.PREFERRED_SIZE, 143, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 118, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGap(18, 18, 18)
                            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, 315, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, 315, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, 315, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addContainerGap(140, Short.MAX_VALUE))
                .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                    .addGap(24, 24, 24)
                    .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 212, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(204, 204, 204)
                    .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 269, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(95, 95, 95)
                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(89, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel1)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(24, 24, 24)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel20)
                            .addComponent(jTextField7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel19)
                            .addComponent(jTextField6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel21)
                            .addComponent(jTextField8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(49, 49, 49)
                        .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 13, Short.MAX_VALUE))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed

        loadingDialog = new JDialog(this, "Processing...", true);
        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setString("Generating Advanced Report & Sending Email...");
        progressBar.setStringPainted(true);
        loadingDialog.add(BorderLayout.CENTER, progressBar);
        loadingDialog.setSize(400, 100);
        loadingDialog.setLocationRelativeTo(this);
        loadingDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        Thread worker = new Thread(() -> {
            try {
                // --- 1️⃣ READ DETAILS FROM INTERFACE ---
                String reportId = jTextField1.getText();
                String dateStrFromField = jTextField2.getText();
                String time = jTextField3.getText();
                String empName = jTextField6.getText();
                String invoiceIncome = jLabel9.getText().replace("Rs. ", "");
                String repairIncome = jLabel12.getText().replace("Rs. ", "");
                String totalRevenue = jLabel13.getText().replace("Rs. ", "");

                String adminEmail = "";
                try {
                    ResultSet rsAdmin = MySQL2.executesearch("SELECT email FROM employee INNER JOIN employee_type ON employee.employee_type_id = employee_type.id WHERE employee_type.name = 'Admin' LIMIT 1");
                    if (rsAdmin.next()) {
                        adminEmail = rsAdmin.getString("email");
                    } else {

                        SwingUtilities.invokeLater(() -> {
                            loadingDialog.dispose();
                            JOptionPane.showMessageDialog(Report.this, "Error: Admin email not found in database.");
                        });
                        return;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                final String finalAdminEmail = adminEmail;

                String dateTimeStr = dateStrFromField + " " + time;
                SimpleDateFormat inputFormat = new SimpleDateFormat("dd/MM/yyyy hh:mm:ss a");
                SimpleDateFormat mysqlFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                Date parsedDate = inputFormat.parse(dateTimeStr);
                String formattedDateTime = mysqlFormat.format(parsedDate);

                // --- 3️⃣ GET EMPLOYEE ID ---
                ResultSet rsEmp = MySQL2.executesearch("SELECT empid FROM employee WHERE CONCAT(first_name,' ',last_name)='" + empName + "'");
                String empIdVal = "";
                if (rsEmp.next()) {
                    empIdVal = rsEmp.getString("empid");
                }
                final String finalEmpId = empIdVal;
                SwingUtilities.invokeLater(() -> jTextField8.setText(finalEmpId));

                // --- 4️⃣ CREATE PDF FILE (ADVANCED LAYOUT) ---
                String fileName = "DailyReport_" + reportId + ".pdf";
                String filePath = System.getProperty("java.io.tmpdir") + File.separator + fileName;
                Document pdf = new Document(PageSize.A4, 30, 30, 40, 40); // Better margins
                PdfWriter writer = PdfWriter.getInstance(pdf, new FileOutputStream(filePath));

                // Add Footer with Page Number
                writer.setPageEvent(new PdfPageEventHelper() {
                    public void onEndPage(PdfWriter writer, Document document) {
                        PdfContentByte cb = writer.getDirectContent();
                        Phrase footer = new Phrase("Page " + document.getPageNumber(), new Font(Font.FontFamily.HELVETICA, 8));
                        ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, footer, (document.right() - document.left()) / 2 + document.leftMargin(), document.bottom() - 10, 0);
                    }
                });

                pdf.open();

                // --- FONTS & COLORS ---
                Font titleFont = new Font(Font.FontFamily.HELVETICA, 20, Font.BOLD, new BaseColor(44, 62, 80)); // Dark Blue
                Font headerFont = new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BaseColor.WHITE);
                Font normalFont = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, BaseColor.BLACK);
                Font subTitleFont = new Font(Font.FontFamily.HELVETICA, 14, Font.BOLD, new BaseColor(127, 140, 141)); // Gray

                // --- HEADER SECTION ---
                Paragraph title = new Paragraph("ISURU MOBILE - DAILY BUSINESS REPORT", titleFont);
                title.setAlignment(Element.ALIGN_CENTER);
                pdf.add(title);

                pdf.add(new Paragraph("\n")); // Space

                // --- INFO GRID (2 Columns) ---
                PdfPTable infoTable = new PdfPTable(2);
                infoTable.setWidthPercentage(100);
                infoTable.setWidths(new float[]{1, 1});

                // Left Side: Report Info
                PdfPTable leftInfo = new PdfPTable(1);
                leftInfo.addCell(getNoBorderCell("Report ID: " + reportId, normalFont));
                leftInfo.addCell(getNoBorderCell("Date: " + dateStrFromField, normalFont));
                leftInfo.addCell(getNoBorderCell("Generated By: " + empName, normalFont));

                // Right Side: Financial Summary
                PdfPTable rightInfo = new PdfPTable(2);
                rightInfo.setWidths(new float[]{2, 1});
                rightInfo.addCell(getNoBorderCell("Invoice Income:", normalFont));
                rightInfo.addCell(getNoBorderCell("Rs. " + invoiceIncome, normalFont));
                rightInfo.addCell(getNoBorderCell("Repair Income:", normalFont));
                rightInfo.addCell(getNoBorderCell("Rs. " + repairIncome, normalFont));
                PdfPCell totalCell = getNoBorderCell("Total Revenue: Rs. " + totalRevenue, new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BaseColor.RED));
                totalCell.setColspan(2);
                rightInfo.addCell(totalCell);

                PdfPCell cellLeft = new PdfPCell(leftInfo);
                cellLeft.setBorder(Rectangle.NO_BORDER);
                PdfPCell cellRight = new PdfPCell(rightInfo);
                cellRight.setBorder(Rectangle.NO_BORDER);
                infoTable.addCell(cellLeft);
                infoTable.addCell(cellRight);
                pdf.add(infoTable);

                pdf.add(new Chunk(new LineSeparator())); // Line
                pdf.add(new Paragraph("\n"));

                // --- SECTION 1: SALES INVOICES ---
                pdf.add(new Paragraph("Sales Invoices Summary", subTitleFont));
                pdf.add(new Paragraph(" "));

                PdfPTable invoiceTable = new PdfPTable(4);
                invoiceTable.setWidthPercentage(100);
                invoiceTable.setWidths(new float[]{2, 3, 2, 2});
                // Headers
                addTableHeader(invoiceTable, headerFont, "Invoice ID", "Customer", "Product Info", "Amount");

                for (int i = 0; i < jTable2.getRowCount(); i++) {
                    String invId = String.valueOf(jTable2.getValueAt(i, 0));
                    String cust = String.valueOf(jTable2.getValueAt(i, 1));
                    String prod = String.valueOf(jTable2.getValueAt(i, 2)); // Product name
                    String amt = String.valueOf(jTable2.getValueAt(i, 5));

                    addTableRow(invoiceTable, normalFont, i, invId, cust, prod, amt);
                }
                pdf.add(invoiceTable);
                pdf.add(new Paragraph("\n"));

                // --- SECTION 2: REPAIR BILLS ---
                pdf.add(new Paragraph("Completed Repairs Summary", subTitleFont));
                pdf.add(new Paragraph(" "));

                PdfPTable repairTable = new PdfPTable(4);
                repairTable.setWidthPercentage(100);
                repairTable.setWidths(new float[]{2, 3, 2, 2});
                addTableHeader(repairTable, headerFont, "Repair ID", "Customer", "Device", "Amount");

                for (int i = 0; i < jTable1.getRowCount(); i++) {
                    String repId = String.valueOf(jTable1.getValueAt(i, 0));
                    String cust = String.valueOf(jTable1.getValueAt(i, 1));
                    String dev = String.valueOf(jTable1.getValueAt(i, 2));
                    String amt = String.valueOf(jTable1.getValueAt(i, 5));

                    addTableRow(repairTable, normalFont, i, repId, cust, dev, amt);
                }
                pdf.add(repairTable);
                pdf.add(new Paragraph("\n"));

                // --- SECTION 3: LOW STOCK ITEMS (NEW) ---
                pdf.add(new Paragraph("⚠️ Low Stock Alert (Qty < 5)", new Font(Font.FontFamily.HELVETICA, 14, Font.BOLD, BaseColor.RED)));
                pdf.add(new Paragraph(" "));

                PdfPTable stockTable = new PdfPTable(3);
                stockTable.setWidthPercentage(100);
                stockTable.setWidths(new float[]{2, 4, 1});
                addTableHeader(stockTable, headerFont, "Product ID", "Product Name", "Qty");

                ResultSet rsStock = MySQL2.executesearch("SELECT product_id, productname, qty FROM stock WHERE qty < 5 ORDER BY qty ASC");
                int stockRow = 0;
                boolean hasLowStock = false;
                while (rsStock.next()) {
                    hasLowStock = true;
                    addTableRow(stockTable, normalFont, stockRow++,
                            rsStock.getString("product_id"),
                            rsStock.getString("productname"),
                            rsStock.getString("qty"));
                }
                if (!hasLowStock) {
                    PdfPCell noData = new PdfPCell(new Phrase("All stock levels are healthy.", normalFont));
                    noData.setColspan(3);
                    noData.setHorizontalAlignment(Element.ALIGN_CENTER);
                    noData.setPadding(10);
                    stockTable.addCell(noData);
                }
                pdf.add(stockTable);
                pdf.add(new Paragraph("\n"));

                // --- SECTION 4: DAILY ATTENDANCE (NEW) ---
                pdf.add(new Paragraph("Daily Attendance", subTitleFont));
                pdf.add(new Paragraph(" "));

                PdfPTable attTable = new PdfPTable(4);
                attTable.setWidthPercentage(100);
                addTableHeader(attTable, headerFont, "Emp ID", "Name", "In Time", "Status");

                // Assuming table 'attendence' has employee_empid, in_time, attendence_date, status
                ResultSet rsAtt = MySQL2.executesearch("SELECT e.empid, e.first_name, e.last_name, a.check_in_time, a.status "
                        + "FROM attendence a "
                        + "INNER JOIN employee e ON a.employee_empid = e.empid "
                        + "WHERE DATE(a.attendence_date) = CURRENT_DATE()");
                int attRow = 0;
                boolean hasAtt = false;
                while (rsAtt.next()) {
                    hasAtt = true;
                    addTableRow(attTable, normalFont, attRow++,
                            rsAtt.getString("empid"),
                            rsAtt.getString("first_name") + " " + rsAtt.getString("last_name"),
                            rsAtt.getString("check_in_time"),
                            rsAtt.getString("status"));
                }
                if (!hasAtt) {
                    PdfPCell noData = new PdfPCell(new Phrase("No attendance marked for today.", normalFont));
                    noData.setColspan(4);
                    noData.setHorizontalAlignment(Element.ALIGN_CENTER);
                    noData.setPadding(10);
                    attTable.addCell(noData);
                }
                pdf.add(attTable);
                Paragraph footer = new Paragraph("Software by Dhesitha Sithum", new Font(Font.FontFamily.HELVETICA, 6, Font.ITALIC, BaseColor.GRAY));
                footer.setAlignment(Element.ALIGN_CENTER);
                footer.setSpacingBefore(2f);
                pdf.add(footer);
                pdf.close(); // Save PDF

                // --- 5️⃣ DATABASE SAVE & EMAIL ---
                File pdfFile = new File(filePath);
                FileInputStream fis = new FileInputStream(pdfFile);
                byte[] pdfData = new byte[(int) pdfFile.length()];
                fis.read(pdfData);
                fis.close();
                String pdfHex = MySQL2.convertBytesToHex(pdfData);

                String insertQuery = "INSERT INTO report (report_id, repair_income, invoice_income, generated_datetime, employee_empid, totalrevenue, pdffiles) VALUES ("
                        + "'" + reportId + "', " + repairIncome + ", " + invoiceIncome + ", '" + formattedDateTime + "', "
                        + "'" + empIdVal + "', " + totalRevenue + ", x'" + pdfHex + "')";
                MySQL2.executeIUD(insertQuery);

                sendEmailWithAttachment(finalAdminEmail, "Daily Report - " + dateStrFromField,
                        "Please find the attached daily business report.", filePath);

                SwingUtilities.invokeLater(() -> {
                    loadingDialog.dispose();
                    JOptionPane.showMessageDialog(Report.this, "Advanced Report Generated & Sent Successfully!");
                });

            } catch (Exception e) {
                e.printStackTrace();
                SwingUtilities.invokeLater(() -> {
                    loadingDialog.dispose();
                    JOptionPane.showMessageDialog(Report.this, "Error: " + e.getMessage());
                });
            }
        });
        worker.start();
        loadingDialog.setVisible(true);

    }//GEN-LAST:event_jButton2ActionPerformed

    // --- Helper for Table Header Styling ---
    private void addTableHeader(PdfPTable table, Font font, String... headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setBackgroundColor(new BaseColor(52, 73, 94)); // Dark Blue/Gray Background
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(8);
            table.addCell(cell);
        }
    }

    // --- Helper for Table Row Styling (Alternating Colors) ---
    private void addTableRow(PdfPTable table, Font font, int rowIndex, String... values) {
        BaseColor rowColor = (rowIndex % 2 == 0) ? BaseColor.WHITE : new BaseColor(240, 240, 240); // Light Gray for alternate
        for (String val : values) {
            PdfPCell cell = new PdfPCell(new Phrase(val == null ? "-" : val, font));
            cell.setBackgroundColor(rowColor);
            cell.setPadding(6);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(cell);
        }
    }

    // --- Helper for No Border Cells ---
    private PdfPCell getNoBorderCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4);
        return cell;
    }

    private void sendEmailWithAttachment(String toEmail, String subject, String body, String filePath) {
        try {
            final String from = "your@gmail.com";

            final String appPassword = "app password";

            Properties props = new Properties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "587");
            props.put("mail.smtp.ssl.trust", "smtp.gmail.com");

            // Required for some modern JDKs
            props.put("mail.smtp.starttls.required", "true");
            props.put("mail.smtp.ssl.protocols", "TLSv1.2");

            Session session = Session.getInstance(props, new jakarta.mail.Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(from, appPassword);
                }
            });

            // Debugging
            session.setDebug(true);

            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject(subject);

            // 1. Body Text
            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(body);

            // 2. Attachment - THIS IS THE FIX FOR THE DATASOURCE ERROR
            MimeBodyPart attachmentPart = new MimeBodyPart();
            File f = new File(filePath);

            if (f.exists()) {
                // Using FileDataSource explicitly avoids the "NoClassDefFoundError" 
                // when using jakarta.activation properly
                DataSource source = new FileDataSource(f);
                attachmentPart.setDataHandler(new DataHandler(source));
                attachmentPart.setFileName(f.getName());
            } else {
                System.out.println("File not found for attachment: " + filePath);
            }

            Multipart multipart = new MimeMultipart();
            multipart.addBodyPart(textPart);
            if (f.exists()) {
                multipart.addBodyPart(attachmentPart);
            }

            message.setContent(multipart);

            Transport.send(message);

            JOptionPane.showMessageDialog(this, "✅ Report sent to " + toEmail);
            System.exit(0);
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "❌ Email sending failed: " + e.getMessage());
        }
    }


    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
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

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        FlatMacDarkLaf.setup();

    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton6;
    private javax.swing.JLabel jLabel1;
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
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JPanel jPanel7;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JTable jTable1;
    private javax.swing.JTable jTable2;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField6;
    private javax.swing.JTextField jTextField7;
    private javax.swing.JTextField jTextField8;
    // End of variables declaration//GEN-END:variables
}

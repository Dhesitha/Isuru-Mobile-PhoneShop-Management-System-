package gui;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import java.awt.Color;
import java.awt.Font;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;

public class DB_Repair_Tool extends javax.swing.JFrame {

    public DB_Repair_Tool() {
        initComponents();
        // අමතර UI සැකසුම්
        this.setLocationRelativeTo(null); // මැදට ගන්නවා
        this.setTitle("Database Repair Tool - Isuru Mobile");
    }

    // === ♻️ RESTORE METHOD (Standalone) ===
    private void startRestoreProcess() {
        // 1. Admin Password එක ඉල්ලීම (ආරක්ෂාවට)
        String inputPass = JOptionPane.showInputDialog(this, "Enter Admin Password to Restore:", "Security Check", JOptionPane.WARNING_MESSAGE);

        if (inputPass == null || !inputPass.equals("1234")) {
            JOptionPane.showMessageDialog(this, "Incorrect Password! Access Denied.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 2. File Chooser එක පෙන්වීම
        JFileChooser fileChooser = new JFileChooser("C:\\IsuruMobile_Backups");
        fileChooser.setDialogTitle("Select Backup File (.sql)");
        fileChooser.setFileFilter(new FileNameExtensionFilter("SQL Backup Files", "sql"));

        int userSelection = fileChooser.showOpenDialog(this);

        if (userSelection == JFileChooser.APPROVE_OPTION) {
            File fileToRestore = fileChooser.getSelectedFile();

            // තහවුරු කරගැනීම
            int confirm = JOptionPane.showConfirmDialog(this,
                    "WARNING: This will REPLACE all current data with the selected backup.\n"
                    + "File: " + fileToRestore.getName() + "\n"
                    + "Are you sure?",
                    "Confirm Restore", JOptionPane.YES_NO_OPTION);

            if (confirm == JOptionPane.YES_OPTION) {
                lblStatus.setText("Status: Restoring... Please Wait.");
                lblStatus.setForeground(Color.YELLOW);
                btnRestore.setEnabled(false); // දුවන අතරතුර බට්න් ඔබන්න බැරි කරන්න

                new Thread(() -> {
                    try {
                        // --- සැකසුම් ---
                        String dbUser = "root";
                        String dbPass = "";
                        String dbName = "isuru_mobile";
                        String mysqlPath = "D:\\xampp\\mysql\\bin\\mysql.exe"; // mysql.exe path එක

                        java.util.List<String> command = new java.util.ArrayList<>();
                        command.add(mysqlPath);
                        command.add("-u" + dbUser);
                        if (!dbPass.isEmpty()) {
                            command.add("-p" + dbPass);
                        }
                        command.add(dbName);

                        ProcessBuilder pb = new ProcessBuilder(command);
                        pb.redirectInput(fileToRestore); // SQL ෆයිල් එක Input එකක් ලෙස
                        pb.redirectErrorStream(true);

                        Process process = pb.start();

                        // Output කියවීම
                        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                        StringBuilder output = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            output.append(line).append("\n");
                        }

                        int processComplete = process.waitFor();

                        if (processComplete == 0) {
                            javax.swing.SwingUtilities.invokeLater(() -> {
                                lblStatus.setText("Status: Restore Successful! ✅");
                                lblStatus.setForeground(Color.GREEN);
                                JOptionPane.showMessageDialog(null, "Database Restored Successfully!\nPlease Restart the Main Software.", "Success", JOptionPane.INFORMATION_MESSAGE);
                                System.exit(0); // Tool එක වහනවා
                            });
                        } else {
                            javax.swing.SwingUtilities.invokeLater(() -> {
                                lblStatus.setText("Status: Restore Failed ❌");
                                lblStatus.setForeground(Color.RED);
                                JOptionPane.showMessageDialog(null, "Restore Failed!\n" + output.toString(), "Error", JOptionPane.ERROR_MESSAGE);
                                btnRestore.setEnabled(true);
                            });
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                        javax.swing.SwingUtilities.invokeLater(() -> {
                            lblStatus.setText("Status: Error Occurred");
                            JOptionPane.showMessageDialog(null, "Java Error: " + e.getMessage());
                            btnRestore.setEnabled(true);
                        });
                    }
                }).start();
            }
        }
    }


    private void initComponents() {
        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        btnRestore = new javax.swing.JButton();
        lblStatus = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        jPanel1.setBackground(new java.awt.Color(30, 30, 30)); // Dark Background

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 24));
        jLabel1.setForeground(new java.awt.Color(255, 255, 255));
        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setText("Database Repair Tool");

        jLabel2.setFont(new java.awt.Font("Segoe UI", 0, 14));
        jLabel2.setForeground(new java.awt.Color(204, 204, 204));
        jLabel2.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel2.setText("Use this tool only if the system fails to load data.");

        btnRestore.setBackground(new java.awt.Color(255, 51, 51)); // Red Button
        btnRestore.setFont(new java.awt.Font("Segoe UI", 1, 18));
        btnRestore.setForeground(new java.awt.Color(255, 255, 255));
        btnRestore.setText("Select Backup & Restore");
        btnRestore.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnRestore.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                startRestoreProcess();
            }
        });

        lblStatus.setFont(new java.awt.Font("Segoe UI", 1, 14));
        lblStatus.setForeground(new java.awt.Color(255, 255, 0));
        lblStatus.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblStatus.setText("Status: Ready");

        jLabel3.setForeground(new java.awt.Color(100, 100, 100));
        jLabel3.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel3.setText("Software Developed By - Dhesitha Sithum");

        // Layout Setup
        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
                jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jLabel2, javax.swing.GroupLayout.DEFAULT_SIZE, 400, Short.MAX_VALUE)
                        .addComponent(lblStatus, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                                .addContainerGap(50, Short.MAX_VALUE)
                                .addComponent(btnRestore, javax.swing.GroupLayout.PREFERRED_SIZE, 300, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(50, 50, 50))
        );
        jPanel1Layout.setVerticalGroup(
                jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(30, 30, 30)
                                .addComponent(jLabel1)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jLabel2)
                                .addGap(40, 40, 40)
                                .addComponent(btnRestore, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(30, 30, 30)
                                .addComponent(lblStatus)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 30, Short.MAX_VALUE)
                                .addComponent(jLabel3)
                                .addGap(15, 15, 15))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE));
        layout.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE));

        pack();
    }

    public static void main(String args[]) {
        try {
            FlatMacDarkLaf.setup(); // Theme
        } catch (Exception ex) {
            System.err.println("Failed to initialize LaF");
        }
        java.awt.EventQueue.invokeLater(() -> {
            new DB_Repair_Tool().setVisible(true);
        });
    }

    // Variables
    private javax.swing.JButton btnRestore;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JLabel lblStatus;
}

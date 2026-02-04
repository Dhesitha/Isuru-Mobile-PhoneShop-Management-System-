package gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.sql.ResultSet;
import java.util.Properties;
import java.util.Random;
import javax.swing.*;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import modle.MySQL2;

public class ForgotPassword extends javax.swing.JFrame {

    private int randomCode;
    private String userEmail;
    private String adminEmail;

    public ForgotPassword() {
        initComponents();
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        txtEmail = new javax.swing.JTextField();
        txtNewPass = new javax.swing.JPasswordField();
        txtConfirmPass = new javax.swing.JPasswordField();
        btnReset = new javax.swing.JButton();
        btnBack = new javax.swing.JButton();
        btnShowHide = new javax.swing.JToggleButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Forgot Password");
        setResizable(false);
        getContentPane().setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        // === DARK BACKGROUND COLOR ===
        jPanel1.setBackground(new java.awt.Color(35, 45, 65)); // Dark Navy Blue
        jPanel1.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        // === TITLE ===
        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 24));
        jLabel1.setForeground(new java.awt.Color(255, 255, 255));
        jLabel1.setText("Reset Password");
        jPanel1.add(jLabel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 20, -1, -1));

        // === LABELS ===
        jLabel2.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel2.setForeground(new java.awt.Color(255, 255, 255));
        jLabel2.setText("Email:");
        jPanel1.add(jLabel2, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 80, -1, -1));

        jLabel3.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel3.setForeground(new java.awt.Color(255, 255, 255));
        jLabel3.setText("New Password:");
        jPanel1.add(jLabel3, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 130, -1, -1));

        jLabel4.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel4.setForeground(new java.awt.Color(255, 255, 255));
        jLabel4.setText("Confirm Password:");
        jPanel1.add(jLabel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 180, -1, -1));

        // === INPUTS ===
        txtEmail.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtEmail.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        jPanel1.add(txtEmail, new org.netbeans.lib.awtextra.AbsoluteConstraints(210, 75, 230, 30));

        txtNewPass.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtNewPass.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        jPanel1.add(txtNewPass, new org.netbeans.lib.awtextra.AbsoluteConstraints(210, 125, 230, 30));

        txtConfirmPass.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtConfirmPass.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        jPanel1.add(txtConfirmPass, new org.netbeans.lib.awtextra.AbsoluteConstraints(210, 175, 230, 30));

        // === SHOW/HIDE BTN ===
        btnShowHide.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-eye-48.png")));
        btnShowHide.setBorder(null);
        btnShowHide.setContentAreaFilled(false);
        btnShowHide.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnShowHide.addActionListener(evt -> btnShowHideActionPerformed(evt));
        jPanel1.add(btnShowHide, new org.netbeans.lib.awtextra.AbsoluteConstraints(450, 125, 40, 30));

        // === RESET BTN ===
        btnReset.setBackground(new java.awt.Color(72, 136, 247));
        btnReset.setFont(new java.awt.Font("Segoe UI", 1, 16));
        btnReset.setForeground(new java.awt.Color(255, 255, 255));
        btnReset.setText("Verify & Reset");
        btnReset.setBorderPainted(false);
        btnReset.setFocusPainted(false);
        btnReset.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnReset.addActionListener(evt -> btnResetActionPerformed(evt));
        jPanel1.add(btnReset, new org.netbeans.lib.awtextra.AbsoluteConstraints(210, 230, 230, 40));

        // === BACK BTN ===
        btnBack.setBackground(new java.awt.Color(108, 117, 125));
        btnBack.setFont(new java.awt.Font("Segoe UI", 1, 14));
        btnBack.setForeground(new java.awt.Color(255, 255, 255));
        btnBack.setText("Back");
        btnBack.setBorderPainted(false);
        btnBack.setFocusPainted(false);
        btnBack.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnBack.addActionListener(evt -> {
            new signin().setVisible(true);
            dispose();
        });
        jPanel1.add(btnBack, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 230, 120, 40));

        getContentPane().add(jPanel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 520, 350)); // Height increased slightly

        pack();
        setLocationRelativeTo(null);
    }

    private void btnShowHideActionPerformed(java.awt.event.ActionEvent evt) {
        if (btnShowHide.isSelected()) {
            txtNewPass.setEchoChar((char) 0);
            txtConfirmPass.setEchoChar((char) 0);
            btnShowHide.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-hide-48.png")));
        } else {
            txtNewPass.setEchoChar('*');
            txtConfirmPass.setEchoChar('*');
            btnShowHide.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-eye-48.png")));
        }
    }

    private void btnResetActionPerformed(java.awt.event.ActionEvent evt) {
        userEmail = txtEmail.getText().trim();
        String newPass = new String(txtNewPass.getPassword()).trim();
        String confirmPass = new String(txtConfirmPass.getPassword()).trim();

        if (userEmail.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields!", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!newPass.equals(confirmPass)) {
            JOptionPane.showMessageDialog(this, "Passwords do not match!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Password Strength Validation (Optional - Uncomment if needed)
        /*
        if (!newPass.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,10}$")) {
             JOptionPane.showMessageDialog(this, "Password too weak! (Need 8-10 chars, Upper, Lower, Number & Special)", "Warning", JOptionPane.WARNING_MESSAGE);
             return;
        }
         */
        JDialog loadingDialog = createLoadingDialog();

        SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                try {
                    // 1. Check if USER exists
                    ResultSet rsUser = MySQL2.executesearch("SELECT * FROM employee WHERE email='" + userEmail + "'");

                    if (rsUser.next()) {
                        // 2. Find ADMIN Email
                        ResultSet rsAdmin = MySQL2.executesearch("SELECT email FROM employee WHERE employee_type_id = (SELECT id FROM employee_type WHERE name = 'Admin') LIMIT 1");

                        if (rsAdmin.next()) {
                            adminEmail = rsAdmin.getString("email");

                            // Generate OTP
                            Random rand = new Random();
                            randomCode = rand.nextInt(900000) + 100000;

                            // 3. Send Email to ADMIN
                            return sendEmail(adminEmail, randomCode);
                        } else {
                            return false; // No Admin found
                        }
                    } else {
                        return false; // User not found
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    SwingUtilities.invokeLater(()
                            -> JOptionPane.showMessageDialog(ForgotPassword.this, "Database error: " + ex.getMessage())
                    );
                    // ⭐ FIX: Return FALSE instead of NULL to prevent crash
                    return false;
                }
            }

            @Override
            protected void done() {
                loadingDialog.dispose();
                try {
                    boolean success = get(); // Now this won't throw NullPointerException

                    if (success) {
                        String userEnteredCode = JOptionPane.showInputDialog(ForgotPassword.this,
                                "OTP sent to ADMIN (" + adminEmail + ").\nPlease ask Admin for the code:",
                                "Admin Verification Required", JOptionPane.PLAIN_MESSAGE);

                        if (userEnteredCode != null && userEnteredCode.equals(String.valueOf(randomCode))) {
                            // Reset Password
                            MySQL2.executeIUD("UPDATE employee SET password='" + newPass + "' WHERE email='" + userEmail + "'");

                            JOptionPane.showMessageDialog(ForgotPassword.this, "Password Reset Successful!");
                            new signin().setVisible(true);
                            dispose();
                        } else {
                            if (userEnteredCode != null) // Only show error if not cancelled
                            {
                                JOptionPane.showMessageDialog(ForgotPassword.this, "Invalid OTP!", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    } else {
                        JOptionPane.showMessageDialog(ForgotPassword.this, "User not found OR Admin email issue!", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };

        worker.execute();
        loadingDialog.setVisible(true);
    }

    private JDialog createLoadingDialog() {
        JDialog dialog = new JDialog(this, "Processing", true);
        dialog.setUndecorated(true);
        dialog.setSize(300, 80);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setLayout(null);
        panel.setBackground(new java.awt.Color(35, 45, 65));
        panel.setBorder(BorderFactory.createLineBorder(new Color(72, 136, 247), 2));

        JLabel lblLoading = new JLabel("Requesting Admin Verification...", SwingConstants.CENTER);
        lblLoading.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblLoading.setForeground(Color.WHITE);
        lblLoading.setBounds(0, 15, 300, 20);
        panel.add(lblLoading);

        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setBounds(20, 45, 260, 10);
        progressBar.setBackground(new Color(60, 70, 90));
        progressBar.setForeground(new Color(72, 136, 247));
        progressBar.setBorderPainted(false);
        panel.add(progressBar);

        dialog.add(panel);
        return dialog;
    }

    private boolean sendEmail(String toEmail, int otpCode) {
        final String fromEmail = "your@gmail.com";
        final String emailPassword = "app password";

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(fromEmail, emailPassword);
            }
        });

        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject("Password Reset Request (Admin Verification)");

            message.setText("An employee (" + userEmail + ") has requested a password reset.\n\n"
                    + "The Verification OTP is: " + otpCode + "\n\n"
                    + "Please provide this code to the employee only if you authorize this action.\n\n"
                    + "- Isuru Mobile Security System");

            Transport.send(message);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> new ForgotPassword().setVisible(true));
    }

    // Variables
    private javax.swing.JButton btnBack;
    private javax.swing.JButton btnReset;
    private javax.swing.JToggleButton btnShowHide;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPasswordField txtConfirmPass;
    private javax.swing.JTextField txtEmail;
    private javax.swing.JPasswordField txtNewPass;
}

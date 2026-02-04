package gui;

import java.awt.*;
import java.sql.ResultSet;
import java.util.Properties;
import java.util.Random;
import javax.swing.*;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import modle.MySQL2;

public class AdminLogin extends JFrame {

    private String sentCode = null;
    private String adminEmail = null; // මේකේ ඇත්ත Email එක තියාගන්නවා

    private JTextField txtEmail;
    private JTextField txtCode;
    private JButton btnSendCode;
    private JButton btnVerify;
    private JButton btnBack;

    public AdminLogin() {
        initComponents();
    }

    private void initComponents() {
        // === FRAME SETTINGS ===
        setTitle("Admin Email Verification Login");
        setUndecorated(false);
        setSize(500, 420);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // === MAIN PANEL ===
        JPanel panel = new JPanel();
        panel.setLayout(null);
        panel.setBackground(new Color(35, 45, 65));
        add(panel);

        // === TITLE ===
        JLabel lblTitle = new JLabel("Admin Email Verification", SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblTitle.setForeground(Color.WHITE);
        lblTitle.setBounds(0, 20, 500, 40);
        panel.add(lblTitle);

        // === FIELD SETTINGS ===
        int fieldWidth = 300;
        int fieldHeight = 35;
        int xPos = (500 - fieldWidth) / 2;

        // === EMAIL LABEL ===
        JLabel lblEmail = new JLabel("Admin Email (Auto Loaded):");
        lblEmail.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        lblEmail.setForeground(Color.WHITE);
        lblEmail.setBounds(xPos, 80, fieldWidth, 25);
        panel.add(lblEmail);

        // === EMAIL TEXT FIELD ===
        txtEmail = new JTextField();
        txtEmail.setFont(new Font("Segoe UI", Font.BOLD, 15));
        txtEmail.setBounds(xPos, 105, fieldWidth, fieldHeight);
        txtEmail.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        txtEmail.setEditable(false); 
        txtEmail.setBackground(Color.WHITE);
        txtEmail.setForeground(Color.BLACK);
        panel.add(txtEmail);

        // === SEND CODE BUTTON ===
        btnSendCode = new JButton("Get Admin Email & Send Code");
        btnSendCode.setBounds(xPos, 155, fieldWidth, fieldHeight);
        styleButton(btnSendCode);
        panel.add(btnSendCode);

        // === CODE LABEL ===
        JLabel lblCode = new JLabel("Verification Code:");
        lblCode.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        lblCode.setForeground(Color.WHITE);
        lblCode.setBounds(xPos, 205, fieldWidth, 25);
        panel.add(lblCode);

        // === CODE TEXT FIELD ===
        txtCode = new JTextField();
        txtCode.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtCode.setBounds(xPos, 230, fieldWidth, fieldHeight);
        txtCode.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        panel.add(txtCode);

        // === VERIFY BUTTON ===
        btnVerify = new JButton("Verify & Login");
        btnVerify.setBounds(xPos, 280, fieldWidth, fieldHeight);
        styleButton(btnVerify);
        panel.add(btnVerify);

        // === BACK BUTTON ===
        btnBack = new JButton("← Back");
        btnBack.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnBack.setBackground(new Color(70, 80, 100));
        btnBack.setForeground(Color.WHITE);
        btnBack.setFocusPainted(false);
        btnBack.setBorderPainted(false);
        btnBack.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        int btnWidth = 100;
        int btnHeight = 35;
        int btnX = 20;
        int bottomMargin = 20;

        btnBack.setBounds(btnX, panel.getHeight() - btnHeight - bottomMargin, btnWidth, btnHeight);

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                btnBack.setBounds(btnX, panel.getHeight() - btnHeight - bottomMargin, btnWidth, btnHeight);
            }
        });

        panel.add(btnBack);

        // === BUTTON ACTIONS ===
        btnSendCode.addActionListener(e -> sendCodeAction());
        btnVerify.addActionListener(e -> verifyCodeAction());
        btnBack.addActionListener(e -> backAction());
    }

    // === STYLE BUTTONS ===
    private void styleButton(JButton btn) {
        btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btn.setBackground(new Color(72, 136, 247));
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    // === SEND CODE ACTION (MODIFIED FOR MASKING) ===
    private void sendCodeAction() {

        JDialog loadingDialog = createLoadingDialog();

        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    ResultSet rs = MySQL2.executesearch(
                            "SELECT * FROM employee "
                            + "INNER JOIN employee_type ON employee.employee_type_id = employee_type.id "
                            + "WHERE employee_type.name = 'Admin' LIMIT 1"
                    );

                    if (rs.next()) {
                        adminEmail = rs.getString("email"); // නියම Email එක Variable එකට ගන්නවා
                        SessionData.userEmail = adminEmail;
                        SessionData.firstName = rs.getString("first_name");

                        // --- Email Masking Logic ---
                        String maskedEmail = maskEmail(adminEmail); // Email එක හංගන function එක call කරනවා
                        
                        SwingUtilities.invokeLater(() -> txtEmail.setText(maskedEmail)); // UI එකට හංගපු එක දානවා

                        sendVerificationCode(adminEmail); // Code එක යවන්නේ ඇත්ත Email එකට

                    } else {
                        SwingUtilities.invokeLater(()
                                -> JOptionPane.showMessageDialog(AdminLogin.this, "No Admin account found in Database!", "Error", JOptionPane.ERROR_MESSAGE)
                        );
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    SwingUtilities.invokeLater(()
                            -> JOptionPane.showMessageDialog(AdminLogin.this, "Database error: " + ex.getMessage())
                    );
                }
                return null;
            }

            @Override
            protected void done() {
                loadingDialog.dispose();
            }
        };

        worker.execute();
        loadingDialog.setVisible(true);
    }

    // === EMAIL MASKING HELPER (NEW FUNCTION) ===
    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int atIndex = email.indexOf("@");
        String localPart = email.substring(0, atIndex);
        String domainPart = email.substring(atIndex);

        // මුල් අකුරු 2ක පෙන්වා ඉතුරු ටික තරු කරන්න
        if (localPart.length() <= 2) {
            return localPart + "****" + domainPart;
        } else {
            return localPart.substring(0, 2) + "******" + domainPart;
        }
    }

    // === CREATE LOADING DIALOG ===
    private JDialog createLoadingDialog() {
        JDialog dialog = new JDialog(this, "Processing", true);
        dialog.setUndecorated(true);
        dialog.setSize(300, 80);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setLayout(null);
        panel.setBackground(new Color(255, 255, 255));
        panel.setBorder(BorderFactory.createLineBorder(new Color(72, 136, 247), 2));

        JLabel lblLoading = new JLabel("Fetching Admin Email...", SwingConstants.CENTER);
        lblLoading.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblLoading.setForeground(new Color(35, 45, 65));
        lblLoading.setBounds(0, 15, 300, 20);
        panel.add(lblLoading);

        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setBounds(20, 45, 260, 10);
        progressBar.setBackground(new Color(230, 230, 230));
        progressBar.setForeground(new Color(72, 136, 247));
        progressBar.setBorderPainted(false);
        panel.add(progressBar);

        dialog.add(panel);
        return dialog;
    }

    // === VERIFY CODE ACTION ===
    private void verifyCodeAction() {
        String enteredCode = txtCode.getText().trim();

        if (adminEmail == null) {
            JOptionPane.showMessageDialog(this, "Please click 'Send Code' first!", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (enteredCode.equals(sentCode)) {

            SessionData.userEmail = adminEmail;
            SessionData.userType = "Admin";

            sendLoginAlert(adminEmail);

            JOptionPane.showMessageDialog(this, "✅ Login Successful! Welcome Admin!");
            new Dashboard().setVisible(true);
            this.dispose();

        } else {
            JOptionPane.showMessageDialog(this, "❌ Invalid verification code!", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // === BACK BUTTON ACTION ===
    private void backAction() {
        new signin().setVisible(true);
        this.dispose();
    }

    // === SEND EMAIL CODE ===
    private void sendVerificationCode(String email) {
        try {
            sentCode = String.format("%06d", new Random().nextInt(999999));

            final String from = "your@gmail.com";
            final String appPassword = "app password";
            String subject = "Admin Login Verification Code";
            String messageText = "Dear Admin,\n\nYour verification code is: " + sentCode
                    + "\n\nPlease enter this code to access your dashboard.\n\n- System";

            Properties props = new Properties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "587");

            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(from, appPassword);
                }
            });

            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(email));
            message.setSubject(subject);
            message.setText(messageText);

            Transport.send(message);

            SwingUtilities.invokeLater(()
                    -> JOptionPane.showMessageDialog(this, "✅ Verification code sent to Admin Email: " + maskEmail(email)) // Message එකෙත් mask කරනවා
            );

        } catch (MessagingException e) {
            e.printStackTrace();
            SwingUtilities.invokeLater(()
                    -> JOptionPane.showMessageDialog(this, "❌ Email sending failed: " + e.getMessage())
            );
        }
    }

    // === 🔔 SECURITY ALERT METHOD ===
    private void sendLoginAlert(String adminEmail) {

        new Thread(() -> {
            try {

                String pcName = java.net.InetAddress.getLocalHost().getHostName();
                String timeStamp = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());

                final String from = "your@gmail.com";
                final String appPassword = "app password";
                String subject = "🚨 Security Alert: New Admin Login Detected";

                String body = "Dear Admin,\n\n"
                        + "A new login to your Dashboard was detected.\n\n"
                        + "📅 Time: " + timeStamp + "\n"
                        + "💻 Device: " + pcName + "\n\n"
                        + "If this was you, you can ignore this message.\n"
                        + "If this was NOT you, please reset your password immediately.\n\n"
                        + "- Isuru Mobile Security System";

                Properties props = new Properties();
                props.put("mail.smtp.auth", "true");
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.host", "smtp.gmail.com");
                props.put("mail.smtp.port", "587");

                Session session = Session.getInstance(props, new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(from, appPassword);
                    }
                });

                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(from));
                message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(adminEmail));
                message.setSubject(subject);
                message.setText(body);

                Transport.send(message);
                System.out.println("✅ Security Alert sent to Admin.");

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AdminLogin().setVisible(true));
    }
}
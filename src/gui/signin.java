package gui;

import com.formdev.flatlaf.intellijthemes.FlatDarkPurpleIJTheme;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JOptionPane;
import java.util.Timer;
import modle.MySQL2;
import gui.SessionData;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.TimerTask;

public final class signin extends javax.swing.JFrame {

    private static String employeeEmail;
    private static String employeefname;

    public static String getEmployeeEmail() {
        return employeeEmail;
    }

    public static void setEmployeeEmail(String employeeEmail) {
        signin.employeeEmail = employeeEmail;
    }

    public static String getEmployeefname() {
        return employeefname;
    }

    public static void setEmployeefname(String employeefname) {
        signin.employeefname = employeefname;
    }

    public signin() {
        initComponents();
        showDate();
        showTime();
       
    }

    public static void markAutoLeaves() {
        try {
            System.out.println("🔁 Checking and updating leaves at: " + LocalDateTime.now());

            // YOUR FIXED START DATE (first day of attendance system)
            LocalDate systemStartDate = LocalDate.of(2025, 11, 12);

            // GET LAST MARKED DATE IN DATABASE
            ResultSet rsLast = MySQL2.executesearch(
                    "SELECT MIN(attendence_date) AS first_date, MAX(attendence_date) AS last_date FROM attendence");

            LocalDate firstDate = null;
            LocalDate lastDate = null;

            if (rsLast.next()) {
                String first = rsLast.getString("first_date");
                String last = rsLast.getString("last_date");

                if (first != null) {
                    firstDate = LocalDate.parse(first);
                }
                if (last != null) {
                    lastDate = LocalDate.parse(last);
                }
            }
            rsLast.close();

            LocalDate startDay;
            if (firstDate == null) {
                startDay = systemStartDate;
            } else {
                startDay = firstDate;
            }

            LocalDate today = LocalDate.now();
            LocalDate loopDay = startDay;

            while (!loopDay.isAfter(today)) {

                ResultSet rsEmp = MySQL2.executesearch(
                        "SELECT empid, CONCAT(first_name,' ',last_name) AS emp_name, employee_type_id, barcode_no FROM employee");

                while (rsEmp.next()) {

                    String empId = rsEmp.getString("empid");
                    String empName = rsEmp.getString("emp_name").replace("'", "''");
                    int empTypeId = rsEmp.getInt("employee_type_id");
                    String barcode = rsEmp.getString("barcode_no");
                    if (barcode != null) {
                        barcode = barcode.replace("'", "''");
                    }

                    // Check if attendance exists for loopDay
                    ResultSet rsAtt = MySQL2.executesearch(
                            "SELECT 1 FROM attendence WHERE attendence_date = '" + loopDay + "' AND employee_empid = '" + empId + "'");

                    if (!rsAtt.next()) {
                        String insert = "INSERT INTO attendence "
                                + "(check_in_time, check_out_time, attendence_date, regularhours, totalworkhours, ot_hours, earlly_leave_hours, "
                                + "employee_type_id, barcode, emp_name, employee_empid, status) "
                                + "VALUES (NULL, NULL, '" + loopDay + "', 0, 0, 0, 0, "
                                + empTypeId + ", '" + barcode + "', '" + empName + "', '" + empId + "', 'Leave')";

                        int res = MySQL2.executeIUD(insert);

                        if (res > 0) {
                            System.out.println("➡ Leave marked for " + empId + " on " + loopDay);
                        } else {
                            System.out.println("❌ Insert failed for " + empId + " on " + loopDay);
                        }
                    }

                    rsAtt.close();
                }

                rsEmp.close();
                loopDay = loopDay.plusDays(1); // NEXT DAY
            }

            System.out.println("✅ Auto leave update complete.");

        } catch (Exception e) {
            System.err.println("❌ Error in markAutoLeaves(): " + e.getMessage());
            e.printStackTrace();
        }
    }

    void showDate() {
        Date d = new Date();
        SimpleDateFormat s = new SimpleDateFormat("dd/MM/yyyy");
        jLabel5.setText(s.format(d));

    }

    void showTime() {
        Timer timer = new Timer(true); // daemon timer
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Date d = new Date();
                SimpleDateFormat s = new SimpleDateFormat("hh:mm:ss a");
                String timeStr = s.format(d);

                // Swing updates must be on EDT
                javax.swing.SwingUtilities.invokeLater(() -> {
                    jLabel4.setText(timeStr);
                });
            }
        }, 0, 1000); // start immediately, repeat every 1000ms
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel7 = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        jPanel2 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jPasswordField1 = new javax.swing.JPasswordField();
        jButton1 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jToggleButton1 = new javax.swing.JToggleButton();
        jButton4 = new javax.swing.JButton();
        jLabel9 = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("SIGNIN");
        setResizable(false);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseMoved(java.awt.event.MouseEvent evt) {
                formMouseMoved(evt);
            }
        });
        getContentPane().setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel7.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/Untitled design.gif"))); // NOI18N
        jLabel7.setOpaque(true);

        jLabel1.setBackground(new java.awt.Color(204, 204, 0));
        jLabel1.setFont(new java.awt.Font("Sitka Text", 3, 48)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(255, 0, 0));
        jLabel1.setText("SIGN IN");

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(118, 118, 118)
                .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 224, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(110, 110, 110))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel7)
                .addGap(21, 21, 21))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(56, 56, 56)
                .addComponent(jLabel1)
                .addGap(31, 31, 31)
                .addComponent(jLabel7)
                .addContainerGap(26, Short.MAX_VALUE))
        );

        getContentPane().add(jPanel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 460, 580));

        jPanel2.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0), 3));

        jLabel2.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jLabel2.setText("Email");

        jLabel3.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jLabel3.setText("password");

        jTextField1.setFont(new java.awt.Font("Tahoma", 1, 13)); // NOI18N

        jPasswordField1.setFont(new java.awt.Font("Tahoma", 1, 13)); // NOI18N

        jButton1.setBackground(new java.awt.Color(0, 0, 255));
        jButton1.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jButton1.setText("SIGNIN");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jButton3.setFont(new java.awt.Font("Tahoma", 1, 18)); // NOI18N
        jButton3.setText("Forgot password ?");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jLabel4.setBackground(new java.awt.Color(255, 255, 255));
        jLabel4.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-clock-50.png"))); // NOI18N

        jLabel5.setBackground(new java.awt.Color(255, 255, 0));
        jLabel5.setFont(new java.awt.Font("Bernard MT Condensed", 1, 36)); // NOI18N
        jLabel5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-date-64.png"))); // NOI18N

        jLabel6.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jLabel8.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        jToggleButton1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons8-eye-48.png"))); // NOI18N
        jToggleButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleButton1ActionPerformed(evt);
            }
        });

        jButton4.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jButton4.setText("Go to Admin Login");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        jLabel9.setFont(new java.awt.Font("Poor Richard", 3, 14)); // NOI18N
        jLabel9.setText("Software Develop BY - Dhesitha Sithum");

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(25, 25, 25)
                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 297, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(28, 28, 28))
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(43, 43, 43)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(33, 33, 33)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel6, javax.swing.GroupLayout.PREFERRED_SIZE, 397, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 453, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 133, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(5, 5, 5)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addGroup(jPanel2Layout.createSequentialGroup()
                                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(jPasswordField1, javax.swing.GroupLayout.DEFAULT_SIZE, 453, Short.MAX_VALUE)
                                    .addComponent(jButton3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                .addGap(18, 18, 18)
                                .addComponent(jToggleButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(0, 0, Short.MAX_VALUE))))
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel2Layout.createSequentialGroup()
                                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jButton4, javax.swing.GroupLayout.PREFERRED_SIZE, 458, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 458, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(117, 117, 117))
                            .addComponent(jLabel9))))
                .addGap(13, 13, 13))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(43, 43, 43)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(33, 33, 33)
                .addComponent(jLabel6, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jToggleButton1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 45, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(jPasswordField1, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(47, 47, 47)
                .addComponent(jButton3)
                .addGap(50, 50, 50)
                .addComponent(jButton1)
                .addGap(18, 18, 18)
                .addComponent(jButton4)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 58, Short.MAX_VALUE)
                .addComponent(jLabel9)
                .addGap(17, 17, 17))
        );

        getContentPane().add(jPanel2, new org.netbeans.lib.awtextra.AbsoluteConstraints(460, 0, 770, 580));

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void formMouseMoved(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_formMouseMoved
        jLabel8.setText("Enter your Password..");
        jLabel6.setText("Enter Your Email..");
    }//GEN-LAST:event_formMouseMoved

    //signin button
    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        String email = jTextField1.getText().trim();
        String password = String.valueOf(jPasswordField1.getPassword()).trim();

        if (email.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter your Email", "warning", JOptionPane.WARNING_MESSAGE);

        } else if (!email.matches("^(?=.{1,64}@)[A-Za-z0-9\\+_-]+(\\.[A-Za-z0-9\\+_-]+)*@[^-][A-Za-z0-9\\+-]+(\\.[A-Za-z0-9\\+-]+)"
                + "*(\\.[A-Za-z]{2,})$")) {
            JOptionPane.showMessageDialog(this, "Invalid Email", "warning", JOptionPane.WARNING_MESSAGE);

        } else if (password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter your Password", "warning", JOptionPane.WARNING_MESSAGE);

        } else {

            try {
                ResultSet resultset = MySQL2.executesearch("SELECT first_name,last_name,email,employee_type_id FROM `employee` WHERE `email`='" + email + "'"
                        + "AND `password`='" + password + "'");

                if (resultset.next()) {

                    String empEmail = resultset.getString("email");
                    String fname = resultset.getString("first_name");
                    String lname = resultset.getString("last_name");
                    int employeeType = resultset.getInt("employee_type_id");

                    SessionData.userEmail = empEmail;
                    SessionData.firstName = fname;
                    SessionData.lastName = lname;

                    String roleName = "Unknown";
                    if (employeeType == 1) {
                        roleName = "Cashier";
                    } else if (employeeType == 2) {
                        roleName = "Technician";
                    } else if (employeeType == 3) {
                        roleName = "Admin";
                    }

                    sendLoginAlert(fname + " " + lname, empEmail, roleName);

                    JOptionPane.showMessageDialog(this, "Welcome " + fname + "!");
                    this.dispose();

                    switch (employeeType) {
                        case 1: // Cashier
                            SessionData.userType = "Cashier";
                            new Home(empEmail, fname, lname).setVisible(true);
                            break;
                        case 2: // Technician
                            SessionData.userType = "Technician";
                            new Home(empEmail, fname, lname).setVisible(true);
                            break;
                        case 3: // Admin
                            SessionData.userType = "Admin";
                            new Dashboard().setVisible(true);
                            break;
                        default:
                            JOptionPane.showMessageDialog(this, "Unknown employee type!", "Error", JOptionPane.ERROR_MESSAGE);
                            return;
                    }

                    setEmployeeEmail(email);
                    setEmployeefname(fname);

                } else {
                    JOptionPane.showMessageDialog(this, "Invalid Email or Password", "warning", JOptionPane.WARNING_MESSAGE);
                }

            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
            }

        }

    }//GEN-LAST:event_jButton1ActionPerformed

    private void jToggleButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleButton1ActionPerformed
        if (jToggleButton1.isSelected()) {
            // Show password
            jPasswordField1.setEchoChar((char) 0);
            jToggleButton1.setIcon(new javax.swing.ImageIcon(
                    getClass().getResource("/resources/icons8-hide-48.png")
            ));
        } else {
            // Hide password
            jPasswordField1.setEchoChar('*');
            jToggleButton1.setIcon(new javax.swing.ImageIcon(
                    getClass().getResource("/resources/icons8-eye-48.png")
            ));
        }


    }//GEN-LAST:event_jToggleButton1ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        new ForgotPassword().setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jButton3ActionPerformed

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        new AdminLogin().setVisible(true);
        this.dispose();
    }//GEN-LAST:event_jButton4ActionPerformed

    private static void scheduleDailyLeaveCheck() {
        Timer timer = new Timer(true);
        LocalTime targetTime = LocalTime.of(16, 00); // Scheduled time
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime firstRun = now.withHour(targetTime.getHour())
                .withMinute(targetTime.getMinute())
                .withSecond(0)
                .withNano(0);

        if (now.isAfter(firstRun)) {
            firstRun = firstRun.plusDays(1);
        }

        long delay = Duration.between(now, firstRun).toMillis();
        long period = Duration.ofDays(1).toMillis();

        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                markAutoLeaves();
            }
        }, delay, period);

        System.out.println("⏰ Leave auto-update scheduled. First run: " + firstRun);
    }

    // === ⭐ LOGIN ALERT EMAIL METHOD ⭐ ===
    private void sendLoginAlert(String userName, String userEmail, String userRole) {
        new Thread(() -> {
            try {
                // 1. Get Admin Email from Database
                String adminEmail = "";
                ResultSet rs = MySQL2.executesearch("SELECT email FROM employee INNER JOIN employee_type ON employee.employee_type_id = employee_type.id WHERE employee_type.name = 'Admin' LIMIT 1");

                if (rs.next()) {
                    adminEmail = rs.getString("email");
                } else {
                    adminEmail = "your@gmail.com";
                }

                // 2. Email Details
                final String from = "your@gmail.com";
                final String appPassword = "app password"; // App Password

                String timeStamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
                String subject = "🔔 Login Alert: " + userName + " (" + userRole + ")";

                String body = "Dear Admin,\n\n"
                        + "A user has successfully logged into the system.\n\n"
                        + "👤 Name: " + userName + "\n"
                        + "📧 Email: " + userEmail + "\n"
                        + "🛡️ Role: " + userRole + "\n"
                        + "📅 Time: " + timeStamp + "\n\n"
                        + "- Isuru Mobile System Auto-Notification";

                // 3. Setup Properties (TLS Fix Included)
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
                message.setRecipients(jakarta.mail.Message.RecipientType.TO, jakarta.mail.internet.InternetAddress.parse(adminEmail));
                message.setSubject(subject);
                message.setText(body);

                jakarta.mail.Transport.send(message);
                System.out.println("✅ Silent Login Alert Sent to " + adminEmail);

            } catch (Exception e) {
                e.printStackTrace();
                System.out.println("❌ Login Alert Failed: " + e.getMessage());

            }
        }
        ).start();
    }

    public static void main(String[] args) {
        FlatDarkPurpleIJTheme.setup();
        scheduleDailyLeaveCheck();

        java.awt.EventQueue.invokeLater(() -> {
            new signin().setVisible(true);
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPasswordField jPasswordField1;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JToggleButton jToggleButton1;
    // End of variables declaration//GEN-END:variables
}

package modle;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

public class MySQL2 {

    private static Connection connection;

    public static void createConnection() throws Exception {

        if (connection == null) {
            Class.forName("com.mysql.cj.jdbc.Driver");
            connection = DriverManager.getConnection("jdbc:mysql://localhost:3306/isuru_mobile", "root", "");
        }
    }

    public static ResultSet executesearch(String quqry) throws Exception {
        createConnection();
        return connection.createStatement().executeQuery(quqry);
    }

    public static Integer executeIUD(String quqry) throws Exception {
        createConnection();
        return connection.createStatement().executeUpdate(quqry);
    }
   
    public static String convertBytesToHex(byte[] bytes) {
    StringBuilder sb = new StringBuilder(bytes.length * 2);
    for (byte b : bytes) {
        sb.append(String.format("%02X", b));
    }
    return sb.toString();
}

    public static byte[] convertHexToBytes(String hex) {
    int len = hex.length();
    byte[] data = new byte[len / 2];

    for (int i = 0; i < len; i += 2) {
        data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                + Character.digit(hex.charAt(i + 1), 16));
    }

    return data;
}


}

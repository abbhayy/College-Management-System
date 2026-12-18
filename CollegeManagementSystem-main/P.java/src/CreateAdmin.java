import java.io.Console;
import java.sql.SQLException;
import java.util.Arrays;

/** Local operator command. Requires a terminal; never accepts passwords as command-line arguments. */
public final class CreateAdmin {
    public static void main(String[] args) throws Exception {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Launch from a terminal with an interactive console.");
        }
        String username = console.readLine("Username (1–25 characters): ");
        if (username == null || username.isBlank() || username.length() > 25) {
            throw new IllegalArgumentException("Invalid username.");
        }
        char[] password = console.readPassword("New password (at least 12 characters): ");
        char[] confirmation = console.readPassword("Confirm new password: ");
        try {
            if (password == null || password.length < 12 || !Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException("Passwords must match and contain at least 12 characters.");
            }
            String hash = Auth.hash(password);
            conn.transaction(db -> {
                int count = conn.update(db, "update login set password = ? where username = ?", hash, username);
                if (count > 1) throw new SQLException("Resolve duplicate usernames before creating an account.");
                if (count == 0) conn.update(db, "insert into login (username, password) values (?, ?)", username, hash);
            });
            System.out.println("Account credential stored as a password hash.");
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
    }
}

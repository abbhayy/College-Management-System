import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;

/** Requires a display; CI runs this under Xvfb. No login credentials are entered. */
public final class GuiSmokeTest {
    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("A display is required.");
        SwingUtilities.invokeAndWait(() -> {
            Login frame = new Login();
            try {
                if (!frame.isShowing()) throw new AssertionError("Login window did not open.");
                System.out.println("PASS Swing login window displayed");
            } finally { frame.dispose(); }
        });
    }
}

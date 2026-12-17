package helpdesk;

import helpdesk.core.HelpdeskController;
import helpdesk.core.HelpdeskSyncTest;
import helpdesk.ui.HelpdeskFrame;

import javax.swing.SwingUtilities;

/** Starts the graphical application or the automatic synchronization test. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--test".equals(args[0])) {
            HelpdeskSyncTest.main(new String[0]);
            return;
        }

        HelpdeskController controller = new HelpdeskController();

        // Swing components must be created on the Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> {
            HelpdeskFrame frame = new HelpdeskFrame(controller);
            frame.setVisible(true);
        });
    }
}

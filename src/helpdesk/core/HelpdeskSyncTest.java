package helpdesk.core;

import helpdesk.model.Request;
import helpdesk.model.RequestType;

import java.util.ArrayList;
import java.util.List;

/** Tests queue capacity, rejection, completion and FIFO service order. */
public final class HelpdeskSyncTest {
    private HelpdeskSyncTest() {
    }

    public static void main(String[] args) throws Exception {
        HelpdeskController controller = new HelpdeskController();
        controller.setServiceDurationMillis(500);

        // Test the same assistant worker used by the graphical application.
        Thread assistant = new Thread(
                new AssistantWorker(controller), "TestAssistant");
        assistant.start();

        // Start one request and wait until the assistant is serving it.
        controller.submitRequest(request(1));
        long startDeadline = System.currentTimeMillis() + 2000;
        while (controller.getCurrentRequest() == null
                && System.currentTimeMillis() < startDeadline) {
            Thread.sleep(5);
        }

        // Three requests fill the waiting chairs; the next two are rejected.
        for (int i = 2; i <= 6; i++) {
            controller.submitRequest(request(i));
        }

        // Wait until the four accepted requests have completed.
        long finishDeadline = System.currentTimeMillis() + 5000;
        while (controller.getCounters().get("completed") < 4
                && System.currentTimeMillis() < finishDeadline) {
            Thread.sleep(10);
        }

        controller.shutdown();
        assistant.join(2000);

        // Read the events produced by the real assistant worker.
        List<String> servedOrder = new ArrayList<>();
        UiEvent event;
        while ((event = controller.pollUiEvent()) != null) {
            if (event.getType() == UiEvent.UiEventType.STUDENT_CALLED) {
                servedOrder.add(event.getStudentName());
            }
        }

        var counts = controller.getCounters();
        boolean pass = counts.get("totalArrivals") == 6
                && counts.get("accepted") == 4
                && counts.get("rejected") == 2
                && counts.get("completed") == 4
                && counts.get("queueSize") == 0
                && servedOrder.equals(List.of(
                        "Student-1", "Student-2", "Student-3", "Student-4"))
                && !assistant.isAlive();

        System.out.println("Arrivals: " + counts.get("totalArrivals"));
        System.out.println("Accepted: " + counts.get("accepted"));
        System.out.println("Rejected: " + counts.get("rejected"));
        System.out.println("Completed: " + counts.get("completed"));
        System.out.println("FIFO: " + servedOrder);
        System.out.println(pass ? "TEST PASSED" : "TEST FAILED");

        if (!pass) {
            System.exit(1);
        }
    }

    private static Request request(int number) {
        return new Request(
                "S" + number,
                "Student-" + number,
                RequestType.ATTENDANCE);
    }
}

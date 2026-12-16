
package helpdesk.core;

import helpdesk.model.Request;

/**
 * Simulates an individual student arriving at the helpdesk.
 *
 * Each student runs on a separate thread.
 */
public final class StudentWorker implements Runnable {

    private final HelpdeskController controller;
    private final Request request;
    private final int simulatedServiceDurationMillis;

    public StudentWorker(
            HelpdeskController controller,
            Request request,
            int simulatedServiceDurationMillis) {

        this.controller = controller;
        this.request = request;
        this.simulatedServiceDurationMillis = simulatedServiceDurationMillis;
    }

    @Override
    public void run() {

        // 1. Announce student arrival.
        controller.publishEvent(
                UiEvent.studentArrived(
                        request.getStudentId(),
                        request.getStudentName(),
                        request.getRequestType()));

        // 2. Submit request to the helpdesk.
        boolean accepted = controller.submitRequest(request);

        if (!accepted) {
            request.markRejected();
            return;
        }

        // 3. Wait until the assistant calls this student.
        boolean called = request.awaitCalled();

        if (!called) {
            return;
        }

        if (!controller.isRunning()) {
            return;
        }

        // 4. Student has been called.
        controller.publishEvent(
                UiEvent.serviceStarted(
                        request.getStudentId(),
                        request.getStudentName(),
                        request.getRequestType()));

        boolean interrupted = false;

        try {

            // 5. Simulate service duration.
            if (simulatedServiceDurationMillis > 0) {
                Thread.sleep(simulatedServiceDurationMillis);
            }

        } catch (InterruptedException e) {

            interrupted = true;

        } finally {

            // 6. Release the assistant's current service slot.
            if (controller.getCurrentRequest() == request) {
                controller.completeCurrentRequest();
            }

            // 7. Signal the assistant that service has ended.
            request.markCompleted();
        }

        // 8. Publish completion event.
        if (!interrupted) {
            controller.publishEvent(
                    UiEvent.serviceCompleted(
                            request.getStudentId(),
                            request.getStudentName(),
                            request.getRequestType()));
        } else {
            controller.publishEvent(
                    UiEvent.info(
                            "Service interrupted for "
                                    + request.getStudentName()));

            Thread.currentThread().interrupt();
        }
    }
}


package helpdesk.core;

import helpdesk.model.Request;

/**
 * Simulates the single assistant working at the helpdesk.
 *
 * The assistant waits for student requests using a semaphore.
 * After calling a student, it waits for that student's
 * completion signal before accepting the next request.
 */
public final class AssistantWorker implements Runnable {
    private final HelpdeskController controller;

    public AssistantWorker(HelpdeskController controller) {
        this.controller = controller;
    }

    @Override
    public void run() {

        controller.publishEvent(
                UiEvent.info("Assistant worker started — waiting for requests."));

        while (controller.isRunning()) {

            try {

                // Wait for the next student request.
                // This blocks when the queue is empty.
                Request req = controller.takeNextRequest();

                if (req == null || !controller.isRunning()) {
                    break;
                }

                controller.publishEvent(
                        UiEvent.info(
                                "WORKING → serving "
                                        + req.getStudentName()
                                        + " [" + req.getStudentId() + "]"));

                // Wait until StudentWorker completes the service.
                // StudentWorker sends this signal using markCompleted().
                boolean completed = req.awaitCompleted();

                if (!completed) {
                    break;
                }

                // The assistant can now take the next request.

                Thread.sleep(controller.getServiceDurationMillis());
                controller.completeCurrentRequest();
            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
                break;

            }
        }

        controller.publishEvent(
                UiEvent.info("Assistant worker stopped."));
    }
}

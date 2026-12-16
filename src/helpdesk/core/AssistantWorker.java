package helpdesk.core;

import helpdesk.model.Request;

/** The single consumer thread. It serves one queued student at a time. */
public final class AssistantWorker implements Runnable {
    private final HelpdeskController controller;

    public AssistantWorker(HelpdeskController controller) {
        this.controller = controller;
    }

    @Override
    public void run() {
        controller.publishEvent(UiEvent.info("Assistant is ready and waiting."));
        while (controller.isRunning()) {
            try {
                Request request = controller.takeNextRequest();
                if (request == null || !controller.isRunning()) break;

                controller.publishEvent(UiEvent.serviceStarted(
                        request.getStudentId(), request.getStudentName(), request.getRequestType()));

                Thread.sleep(controller.getServiceDurationMillis());
                controller.completeCurrentRequest();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        controller.publishEvent(UiEvent.info("Assistant stopped."));
    }
}

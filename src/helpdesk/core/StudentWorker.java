package helpdesk.core;

import helpdesk.model.Request;

/** A producer thread representing one student arrival. */
public final class StudentWorker implements Runnable {
    private final HelpdeskController controller;
    private final Request request;

    public StudentWorker(HelpdeskController controller, Request request) {
        this.controller = controller;
        this.request = request;
    }

    @Override
    public void run() {
        controller.publishEvent(UiEvent.studentArrived(
                request.getStudentId(), request.getStudentName(), request.getRequestType()));
        controller.submitRequest(request);
    }
}

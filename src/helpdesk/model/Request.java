package helpdesk.model;

import java.util.concurrent.atomic.AtomicLong;

/** Data for one student request. */
public final class Request {
    private static final AtomicLong NEXT_ID = new AtomicLong(1);

    private final String requestId;
    private final String studentId;
    private final String studentName;
    private final RequestType requestType;
    private final long arrivalTimeMillis;

    private volatile RequestStatus status = RequestStatus.WAITING;
    private volatile long serviceStartTimeMillis;
    private volatile long completionTimeMillis;

    public Request(String studentId, String studentName, RequestType requestType) {
        this.requestId = "REQ-" + NEXT_ID.getAndIncrement();
        this.studentId = studentId;
        this.studentName = studentName;
        this.requestType = requestType;
        this.arrivalTimeMillis = System.currentTimeMillis();
    }

    public String getRequestId() { return requestId; }
    public String getStudentId() { return studentId; }
    public String getStudentName() { return studentName; }
    public RequestType getRequestType() { return requestType; }
    public long getArrivalTimeMillis() { return arrivalTimeMillis; }
    public RequestStatus getStatus() { return status; }
    public long getServiceStartTimeMillis() { return serviceStartTimeMillis; }
    public long getCompletionTimeMillis() { return completionTimeMillis; }

    public void setStatus(RequestStatus newStatus) { status = newStatus; }

    public void markCalled() {
        serviceStartTimeMillis = System.currentTimeMillis();
        status = RequestStatus.SERVING;
    }

    public void markCompleted() {
        completionTimeMillis = System.currentTimeMillis();
        status = RequestStatus.COMPLETED;
    }

    public void markRejected() {
        completionTimeMillis = System.currentTimeMillis();
        status = RequestStatus.REJECTED;
    }

    public long getWaitingDurationMillis() {
        long start = serviceStartTimeMillis;
        return (start > 0 ? start : System.currentTimeMillis()) - arrivalTimeMillis;
    }

    public long getServiceDurationMillis() {
        return status == RequestStatus.COMPLETED
                ? completionTimeMillis - serviceStartTimeMillis : 0;
    }

    @Override
    public String toString() {
        return requestId + " - " + studentName + " (" + requestType.getDisplayName() + ")";
    }
}

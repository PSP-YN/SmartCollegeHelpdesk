package helpdesk.core;

import helpdesk.model.Request;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/** Coordinates student producers and the single assistant consumer. */
public final class HelpdeskController {
    public static final int MAX_WAITING = 3;

    // Free chairs, waiting requests, and exclusive access to the queue.
    private final Semaphore emptySlots = new Semaphore(MAX_WAITING);
    private final Semaphore waitingRequests = new Semaphore(0);
    private final Semaphore mutex = new Semaphore(1);

    private final ArrayDeque<Request> waitingQueue = new ArrayDeque<>();
    private final LinkedBlockingQueue<UiEvent> uiEvents = new LinkedBlockingQueue<>();
    private final List<String> history =
            Collections.synchronizedList(new ArrayList<>());

    private final AtomicInteger arrivals = new AtomicInteger();
    private final AtomicInteger accepted = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();

    private volatile boolean running = true;
    private volatile Request currentRequest;
    private volatile String assistantStatus = "SLEEPING";
    private volatile int serviceDurationMillis = 2000;

    /** Student producer: reserve a chair, then add the request to the queue. */
    public boolean submitRequest(Request request) {
        arrivals.incrementAndGet();

        if (!running || !emptySlots.tryAcquire()) {
            rejectRequest(request);
            return false;
        }

        boolean added = false;
        try {
            mutex.acquire();
            try {
                // Do not accept a request if shutdown started while we waited.
                if (running) {
                    waitingQueue.addLast(request);
                    accepted.incrementAndGet();
                    added = true;
                }
            } finally {
                mutex.release();
            }
        } catch (InterruptedException e) {
            emptySlots.release();
            Thread.currentThread().interrupt();
            return false;
        }

        if (!added) {
            emptySlots.release();
            rejectRequest(request);
            return false;
        }

        publishEvent(UiEvent.requestAccepted(
                request.getStudentId(), request.getStudentName(), request.getRequestType()));
        waitingRequests.release();
        return true;
    }

    private void rejectRequest(Request request) {
        rejected.incrementAndGet();
        request.markRejected();
        publishEvent(UiEvent.requestRejected(
                request.getStudentId(), request.getStudentName(), request.getRequestType()));
    }

    /** Assistant consumer: wait for a request and remove the oldest one. */
    public Request takeNextRequest() throws InterruptedException {
        waitingRequests.acquire();
        if (!running) return null;

        mutex.acquire();
        Request request;
        try {
            request = waitingQueue.pollFirst();
        } finally {
            mutex.release();
        }

        if (request != null) {
            emptySlots.release();
            currentRequest = request;
            assistantStatus = "SERVING";
            request.markCalled();
            publishEvent(UiEvent.studentCalled(
                    request.getStudentId(), request.getStudentName(), request.getRequestType()));
        }
        return request;
    }

    /** Record service completion and update the assistant state. */
    public void completeCurrentRequest() {
        Request finished = currentRequest;
        if (finished != null) {
            finished.markCompleted();
            completed.incrementAndGet();
            currentRequest = null;
        }

        boolean queueIsEmpty = getQueueSnapshot().isEmpty();
        assistantStatus = queueIsEmpty ? "SLEEPING" : "IDLE";
        publishEvent(queueIsEmpty ? UiEvent.assistantSleeping() : UiEvent.assistantIdle());

        if (finished != null) {
            publishEvent(UiEvent.serviceCompleted(
                    finished.getStudentId(), finished.getStudentName(),
                    finished.getRequestType()));
        }
    }

    /** Return a safe copy so the UI cannot change the real queue. */
    public List<Request> getQueueSnapshot() {
        try {
            mutex.acquire();
            try {
                return Collections.unmodifiableList(new ArrayList<>(waitingQueue));
            } finally {
                mutex.release();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    public UiEvent pollUiEvent() {
        return uiEvents.poll();
    }

    public void publishEvent(UiEvent event) {
        uiEvents.offer(event);
        history.add(event.getMessage());
    }

    public int getSemaphorePermits() {
        return waitingRequests.availablePermits();
    }

    public int getEmptySlots() {
        return emptySlots.availablePermits();
    }

    public boolean isLockHeld() {
        return mutex.availablePermits() == 0;
    }

    public Request getCurrentRequest() {
        return currentRequest;
    }

    public String getAssistantStatus() {
        return assistantStatus;
    }

    public Map<String, Integer> getCounters() {
        return Map.of(
                "totalArrivals", arrivals.get(),
                "accepted", accepted.get(),
                "rejected", rejected.get(),
                "completed", completed.get(),
                "queueSize", getQueueSnapshot().size());
    }

    public List<String> getActivityHistory() {
        synchronized (history) {
            return new ArrayList<>(history);
        }
    }

    /** Wake the assistant so it can stop waiting and exit. */
    public void shutdown() {
        running = false;
        publishEvent(UiEvent.shutdown());
        waitingRequests.release();
    }

    public boolean isRunning() {
        return running;
    }

    public int getServiceDurationMillis() {
        return serviceDurationMillis;
    }

    public void setServiceDurationMillis(int millis) {
        serviceDurationMillis = Math.max(500, Math.min(5000, millis));
    }

    /** Add several students gradually without freezing the Swing interface. */
    public void generateBurst(int count, Runnable spawnAction) {
        Thread burst = new Thread(() -> {
            for (int i = 0; i < count && running; i++) {
                spawnAction.run();
                if (i + 1 < count) {
                    try {
                        Thread.sleep(250);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }, "BurstArrivalThread");
        burst.setDaemon(true);
        burst.start();
    }
}

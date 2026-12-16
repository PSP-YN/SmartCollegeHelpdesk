# Smart College Helpdesk — Project Plan

**Course:** Operating Systems, III Semester
**Implementation:** Java 17 and Java Swing
**Problem model:** Sleeping Assistant / Producer–Consumer

## 1. Objective

Simulate a college helpdesk with one assistant and three waiting chairs. Student threads arrive independently and submit requests. The assistant serves accepted requests in the order they arrived.

- One student can be in service.
- Up to three additional students can wait.
- A new arrival is rejected when all waiting chairs are occupied.
- The assistant blocks when there is no waiting request.

## 2. Interface retained

The original Swing interface remains in place with three tabs:

1. **Dashboard:** assistant status, counters, waiting-chair cards, activity feed, add/burst/reset/stop controls, and service-speed slider.
2. **Sync Monitor:** mutex state, semaphore permits, queue occupancy, assistant state, and explanations of the OS concepts.
3. **History:** request details, status filters, outcomes, and average waiting/service times.

The simplification is in the synchronization and worker logic. The dashboard layout and visual design are not replaced.

## 3. Operating-system concepts

| Concept | Implementation |
|---|---|
| Multithreading | StudentWorker and AssistantWorker run as Java threads |
| Producer–Consumer | Students produce requests; assistant consumes them |
| Bounded buffer | ArrayDeque stores a maximum of three waiting requests |
| Counting semaphore | emptySlots starts at 3; waitingRequests starts at 0 |
| Binary semaphore / mutex | mutex starts at 1 and protects the queue |
| Critical section | Queue insertion, removal, and snapshots |
| Mutual exclusion | Only one thread accesses the queue at a time |
| Blocking | Assistant blocks on waitingRequests.acquire() |
| FIFO | addLast() and pollFirst() preserve arrival order |
| Race condition prevention | mutex and emptySlots protect shared queue state |
| UI thread safety | UiEvent messages are drained by a Swing Timer on the EDT |

## 4. Semaphore design

### Initial values

- **emptySlots = 3:** all three waiting chairs are free.
- **waitingRequests = 0:** no requests are waiting.
- **mutex = 1:** the shared queue is unlocked.

### Producer: student thread

1. Increment total arrivals.
2. Try to acquire emptySlots.
3. If no permit is available, mark the request rejected.
4. Acquire mutex.
5. Add the request to the back of the queue using addLast().
6. Release mutex in a finally block.
7. Publish the accepted event and release waitingRequests.

### Consumer: assistant thread

1. Acquire waitingRequests; block if the value is zero.
2. Acquire mutex.
3. Remove the oldest request using pollFirst().
4. Release mutex in a finally block.
5. Release emptySlots because a waiting chair is now free.
6. Simulate service and mark the request completed.
7. Repeat until shutdown.

## 5. Architecture

- **Main:** starts the Swing application or the automatic test.
- **HelpdeskController:** owns the queue, three semaphores, counters, status, and event queue.
- **StudentWorker:** represents one arriving student.
- **AssistantWorker:** represents the single assistant.
- **Request / RequestType / RequestStatus:** store request data and lifecycle state.
- **UiEvent:** carries messages from worker threads to the interface.
- **HelpdeskFrame:** creates the original three-tab window and coordinates shutdown.
- **DashboardPanel:** displays the helpdesk dashboard and controls.
- **SyncMonitorPanel:** displays semaphore and queue state.
- **HistoryPanel:** displays request history and timing summaries.
- **HelpdeskSyncTest:** checks queue capacity, rejection, completion, and FIFO order without opening the GUI.

## 6. Test cases

| Test | Expected result |
|---|---|
| Empty queue | Assistant blocks on waitingRequests |
| One arrival | Assistant wakes and serves the student |
| Three waiting students | All three waiting places are occupied |
| Further arrivals | Requests are rejected |
| Multiple accepted requests | Assistant serves them in FIFO order |
| Queue becomes empty | Assistant returns to waiting |
| Shutdown | Semaphore release wakes a blocked assistant |

## 7. Run

Linux:
```bash
./run.sh
./run.sh --test
```

Windows:
```bat
run.bat
run.bat --test
```

## 8. Scope and limitations

This is a classroom simulation, not a production college helpdesk. It uses in-memory data and has no database, login, network connection, or real student records. The waiting queue is limited to three requests; the student being served is outside that limit.

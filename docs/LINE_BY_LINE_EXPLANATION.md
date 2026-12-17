# Smart College Helpdesk — Complete Code Explanation

This guide matches the current source code. The original three-tab Swing interface is retained. The backend is simplified to the Operating Systems concepts used in the III-semester syllabus: threads, Producer–Consumer, bounded buffer, semaphores, mutual exclusion, critical sections, blocking, FIFO order and race-condition prevention.

## 1. Project in one minute

- A **student thread** creates and submits one request. It is a producer.
- The **assistant thread** removes and serves requests. It is the consumer.
- The waiting line is an **ArrayDeque** used as a FIFO queue.
- There are **three waiting chairs**. The student currently being served is not counted as waiting.
- Three semaphores coordinate the system:
  - `emptySlots = 3`: number of free waiting chairs.
  - `waitingRequests = 0`: number of waiting requests available to the assistant.
  - `mutex = 1`: binary semaphore used as a lock for the shared queue.
- The assistant blocks on `waitingRequests.acquire()` when no one is waiting. It does not continuously check the queue.
- The GUI is updated on Swing's Event Dispatch Thread (EDT), not directly by worker threads.

## 2. Folder and class structure

| File | Purpose |
|---|---|
| `Main.java` | Program entry point; opens the Swing interface or runs the test. |
| `HelpdeskController.java` | Main logic: queue, semaphores, counters, events and shutdown. |
| `StudentWorker.java` | One producer thread for each student. |
| `AssistantWorker.java` | One consumer thread that serves requests. |
| `HelpdeskSyncTest.java` | Runs a repeatable console test without opening the GUI. |
| `UiEvent.java` | Defines messages sent from background threads to the GUI. |
| `Request.java` | Stores one student's request and its timestamps/status. |
| `RequestType.java` | Defines the five request categories. |
| `RequestStatus.java` | Defines request states. |
| `HelpdeskFrame.java` | Creates the window, tabs, event timer and worker lifecycle. |
| `DashboardPanel.java` | Original dashboard, waiting chairs, counters and buttons. |
| `SyncMonitorPanel.java` | Original synchronization monitor, now describing semaphores accurately. |
| `HistoryPanel.java` | Original request history, filters and timing summaries. |

## 3. Main.java — application entry point (28 lines)

- **Line 1:** Places this class in the `helpdesk` package.
- **Lines 3–4:** Import the controller and main Swing window.
- **Line 6:** Imports `SwingUtilities`, used to create the interface on the EDT.
- **Lines 8–9:** Class comment; comments are documentation and are not executed.
- **Line 10:** Declares the public `Main` class.
- **Lines 12–13:** Private constructor prevents creating unnecessary Main objects.
- **Line 15:** Java starts the program by calling `main`.
- **Line 16:** Checks whether the user supplied the `--test` argument.
- **Lines 17–18:** Runs the console synchronization test and returns without opening the GUI.
- **Line 21:** Creates one controller shared by the window and its worker threads.
- **Line 24:** Schedules GUI creation on the Swing Event Dispatch Thread.
- **Line 25:** Creates the frame and passes the shared controller to it.
- **Line 26:** Makes the window visible.
- **Lines 27–28:** Close the lambda and main class.

## 4. HelpdeskController.java — main OS logic (225 lines)

### Imports and shared data — lines 1–36

- **Line 1:** Declares the `helpdesk.core` package.
- **Line 3:** Imports the Request class.
- **Lines 5–9:** Import queue, list, collection and map utilities.
- **Line 10:** Imports `LinkedBlockingQueue` for safe transfer of UI events from worker threads to the GUI.
- **Line 11:** Imports `Semaphore`, the main synchronization tool in this implementation.
- **Line 12:** Imports `AtomicInteger` so concurrent student threads can safely update counters.
- **Line 14:** Describes the controller as the coordinator between producers and the consumer.
- **Line 15:** Declares the controller class.
- **Line 16:** Sets the waiting capacity to three.
- **Line 18:** Explains the three semaphore roles.
- **Line 19:** Creates `emptySlots` with three permits. Each permit represents one free waiting chair.
- **Line 20:** Creates `waitingRequests` with zero permits because the queue is initially empty.
- **Line 21:** Creates `mutex` with one permit. Only one thread can hold it at a time.
- **Line 23:** Creates the shared FIFO queue. `ArrayDeque` itself is not thread-safe, so the mutex protects it.
- **Line 24:** Creates a thread-safe queue for UI events.
- **Lines 25–26:** Creates a synchronized activity-history list.
- **Lines 28–31:** Create atomic counters for arrivals, accepted, rejected and completed requests.
- **Line 33:** `running` indicates whether the helpdesk is active. `volatile` makes changes visible across threads.
- **Line 34:** Stores the request currently being served.
- **Line 35:** Stores the assistant's visible state.
- **Line 36:** Sets the default simulated service time to 2,000 milliseconds.

### Producer — submitRequest() — lines 38–76

- **Line 38:** Comment identifies the student side as the producer.
- **Line 39:** Declares the method that accepts a student request.
- **Line 40:** Increments the total arrival count safely.
- **Line 42:** Checks that the system is running and immediately tries to reserve a free chair. `tryAcquire()` does not wait if no permit is available.
- **Lines 43–44:** Rejects the request and returns when the system is stopped or all waiting chairs are occupied.
- **Line 47:** Creates a flag to record whether the request was inserted.
- **Line 48:** Starts exception handling because semaphore acquisition can be interrupted.
- **Line 49:** Acquires the mutex. The queue's critical section begins.
- **Line 50:** Starts a nested try/finally block to guarantee mutex release.
- **Line 51:** Explains why the running flag is checked again: shutdown might begin while this producer is waiting for the mutex.
- **Line 52:** Accepts the request only if the system is still running.
- **Line 53:** Adds the request at the back of the queue. This is the producer's FIFO operation.
- **Line 54:** Increments the accepted count.
- **Line 55:** Records that insertion succeeded.
- **Line 56:** Ends the running check.
- **Lines 57–59:** Always release the mutex, even if queue work fails. This is the end of the critical section.
- **Line 60:** Handles interruption while acquiring the mutex.
- **Line 61:** Returns the reserved chair permit because no request was inserted.
- **Line 62:** Restores the thread's interrupt status.
- **Line 63:** Returns failure.
- **Line 64:** Ends the catch block.
- **Lines 66–70:** If shutdown started before insertion, return the reserved chair, reject the request and stop this producer.
- **Lines 72–73:** Publish an accepted event for the GUI and history.
- **Line 74:** Releases one `waitingRequests` permit. This notifies the assistant that a request is available.
- **Line 75:** Returns `true` to show successful admission.
- **Line 76:** Ends the producer method.

### Rejection helper — lines 78–83

- **Line 78:** Declares a small helper for rejected requests.
- **Line 79:** Increments the rejection counter.
- **Line 80:** Changes the request status to REJECTED and records its end time.
- **Lines 81–82:** Creates and publishes a rejection event.
- **Line 83:** Ends the helper.

### Consumer — takeNextRequest() — lines 85–107

- **Line 85:** Identifies the assistant as the consumer.
- **Line 86:** Declares the method that returns the next request.
- **Line 87:** Acquires one waiting-request permit. If the count is zero, the assistant blocks here.
- **Line 88:** Exits if shutdown has started.
- **Line 90:** Acquires the mutex before accessing the shared queue.
- **Line 91:** Declares the local variable that will hold the request.
- **Line 92:** Starts the protected queue operation.
- **Line 93:** Removes the oldest request from the front using `pollFirst()`.
- **Lines 94–96:** Releases the mutex in a finally block.
- **Lines 98–99:** If a request was obtained, return one free-chair permit because a waiting place is now available.
- **Line 100:** Stores the request as the current request.
- **Line 101:** Changes the assistant state to SERVING.
- **Line 102:** Records the service start time and changes the request status.
- **Lines 103–104:** Publishes a student-called event for the interface and history.
- **Line 105:** Ends the request check.
- **Line 106:** Returns the selected request.
- **Line 107:** Ends the consumer method.

### Completing a request — lines 109–127

- **Line 109:** Introduces service completion.
- **Line 110:** Declares the completion method.
- **Line 111:** Copies the current request into a local variable.
- **Line 112:** Checks that a request is actually being served.
- **Line 113:** Records the completion time and marks the request COMPLETED.
- **Line 114:** Increments the completed counter.
- **Line 115:** Clears the current-request reference.
- **Line 116:** Ends the condition.
- **Line 118:** Gets a protected snapshot of the waiting queue and checks whether it is empty.
- **Line 119:** Sets the assistant to SLEEPING if no one is waiting; otherwise it is IDLE and ready for the next request.
- **Line 120:** Publishes the corresponding assistant-state event.
- **Lines 122–126:** Publishes a service-completed event for the request that just finished.
- **Line 127:** Ends the method.

### Safe queue snapshot — lines 129–142

- **Line 129:** Explains that the UI receives a copy, not the live queue.
- **Line 130:** Declares the snapshot method.
- **Line 131:** Starts interruption handling.
- **Line 132:** Acquires mutex before reading the queue.
- **Line 133:** Starts a try/finally block.
- **Line 134:** Copies the queue into a new list and makes that list unmodifiable.
- **Lines 135–137:** Releases mutex even if copying fails.
- **Line 138:** Catches interruption.
- **Line 139:** Restores the interrupt flag.
- **Line 140:** Returns an empty list if the snapshot could not be read.
- **Line 141:** Ends the catch block.
- **Line 142:** Ends the method.

### Events, telemetry and counters — lines 144–186

- **Lines 144–146:** `pollUiEvent()` retrieves the next event without blocking the GUI timer.
- **Lines 148–151:** `publishEvent()` places an event in the UI queue and records its message in history.
- **Lines 153–155:** Returns the number of pending request permits.
- **Lines 157–159:** Returns the number of free waiting-chair permits.
- **Lines 161–163:** Reports whether the mutex is currently held. Zero available permits means locked.
- **Lines 165–167:** Returns the student currently being served.
- **Lines 169–171:** Returns the assistant state.
- **Lines 173–180:** Creates a read-only snapshot of the five displayed counters.
- **Lines 182–186:** Copies activity history while synchronizing on the list.

### Shutdown, service speed and burst arrivals — lines 188–225

- **Line 188:** Explains that shutdown must wake a blocked assistant.
- **Line 189:** Declares shutdown.
- **Line 190:** Sets the running flag to false.
- **Line 191:** Publishes a shutdown event.
- **Line 192:** Releases a waiting-request permit so the assistant wakes and can exit.
- **Line 193:** Ends shutdown.
- **Lines 195–197:** Returns whether the controller is still running.
- **Lines 199–201:** Gets the configured service duration.
- **Lines 203–205:** Sets service duration and limits it to 500–5,000 milliseconds.
- **Line 207:** Explains that burst generation runs away from the Swing event thread.
- **Line 208:** Declares the burst method.
- **Line 209:** Creates a separate burst thread.
- **Line 210:** Repeats for the requested number of students while the controller is running.
- **Line 211:** Calls the supplied action to add one student.
- **Line 212:** Waits only when another student remains to be created.
- **Lines 213–214:** Starts a try block and pauses the burst thread for 250 milliseconds.
- **Lines 215–218:** Handles interruption and stops the burst cleanly.
- **Lines 219–220:** Ends the loop and its condition.
- **Line 221:** Gives the burst thread a readable name.
- **Line 222:** Makes the burst thread a daemon.
- **Line 223:** Starts the burst thread.
- **Line 224:** Ends the method.
- **Line 225:** Ends the controller class.

## 5. StudentWorker.java — producer thread (21 lines)

- **Line 1:** Declares the core package.
- **Line 3:** Imports the Request data class.
- **Line 5:** Explains the class role.
- **Line 6:** Declares the StudentWorker class implementing Runnable.
- **Lines 7–8:** Store the shared controller and this student's request.
- **Line 10:** Constructor receives the controller and request.
- **Lines 11–12:** Saves both values in the object.
- **Line 13:** Ends the constructor.
- **Line 15:** Java calls this method when the student thread starts.
- **Lines 16–17:** Publishes the student's arrival event.
- **Line 18:** Submits the request to the controller. The controller decides whether to accept or reject it.
- **Line 19:** Ends the method.
- **Line 21:** Ends the class.

## 6. AssistantWorker.java — consumer thread (33 lines)

- **Lines 1–3:** Package and Request import.
- **Line 5:** Describes the single assistant consumer.
- **Line 6:** Declares the class implementing Runnable.
- **Line 7:** Stores the shared controller.
- **Line 9:** Constructor receives the controller.
- **Line 10:** Saves it.
- **Line 13:** Entry point for the assistant thread.
- **Line 14:** Publishes the ready/waiting message.
- **Line 15:** Keeps serving while the controller is running.
- **Line 16:** Starts interruption handling.
- **Line 17:** Calls the controller's blocking consumer method.
- **Line 18:** Exits if shutdown has started or no request is returned.
- **Lines 20–21:** Publishes the service-started event.
- **Line 23:** Sleeps for the configured service duration. This simulates helping a student; it does not block the Swing UI.
- **Line 24:** Records completion in the controller.
- **Lines 25–28:** Handles interruption and exits the loop safely.
- **Line 29:** Ends the loop.
- **Line 31:** Publishes the assistant-stopped message.
- **Line 33:** Ends the class.

## 7. Request.java — request data (67 lines)

- **Line 1:** Declares the model package.
- **Line 3:** Imports AtomicLong for unique request numbering.
- **Line 5:** Describes one request object.
- **Line 6:** Declares the Request class.
- **Line 7:** Creates a shared atomic counter for request IDs.
- **Lines 9–13:** Store request ID, student ID, student name, category and arrival time.
- **Lines 15–17:** Store request status and the service-start/completion timestamps. Volatile makes status and timestamps visible across threads.
- **Line 19:** Constructor receives student ID, name and request category.
- **Line 20:** Creates a unique ID using an atomic increment.
- **Lines 21–23:** Save the student's details and category.
- **Line 24:** Records the arrival time in milliseconds.
- **Lines 27–34:** Getter methods return the request's stored values.
- **Line 36:** Allows the request status to be updated.
- **Lines 38–41:** Records the time the assistant calls the student and sets SERVING.
- **Lines 43–46:** Records completion time and sets COMPLETED.
- **Lines 48–51:** Records rejection time and sets REJECTED.
- **Lines 53–56:** Calculates how long the student waited. If service has not started, it calculates time up to the current moment.
- **Lines 58–61:** Calculates service duration only after completion.
- **Lines 63–65:** Builds a readable string containing request ID, student and request category.
- **Line 67:** Ends the class.

## 8. Operating-system concepts — viva explanation

### Thread
A thread is a path of execution inside a process. In this project, each student arrival runs in its own thread and the assistant runs in one separate thread.

### Producer–Consumer
Students are producers because they add requests to a shared queue. The assistant is the consumer because it removes and serves those requests.

### Bounded buffer
A bounded buffer is a queue with a fixed maximum capacity. Here the waiting queue has three places.

### Semaphore
A semaphore is a counter used to control access to a resource or signal that work is available. `acquire()` takes a permit and blocks if no permit is available. `release()` adds a permit.

### Binary semaphore / mutex
A binary semaphore starts with one permit. The thread that acquires it enters the critical section. Other threads must wait until it is released.

### Critical section
A critical section is the part of a program that accesses shared data. Queue insertion, removal and snapshot copying are protected by mutex.

### Mutual exclusion
Mutual exclusion means only one thread can execute the protected queue operation at a time.

### Race condition
A race condition occurs when the result depends on the unpredictable timing of threads. The mutex prevents concurrent modifications of the ArrayDeque; emptySlots reserves queue capacity.

### Blocking and busy-waiting
The assistant blocks on waitingRequests.acquire() when there are no requests. It does not waste CPU by repeatedly checking the queue.

### FIFO
FIFO means First In, First Out. addLast() adds at the back and pollFirst() removes from the front, so the oldest accepted request is served first.

### AtomicInteger
AtomicInteger safely updates counters when multiple student threads arrive concurrently.

### volatile
volatile makes the latest value of a field visible to other threads. It is used for shared status fields such as running and currentRequest.

### Event Dispatch Thread
Swing components should be changed on the EDT. Worker threads publish UiEvent objects; the Swing Timer in HelpdeskFrame drains the event queue and updates the panels on the EDT.

## 9. Original user interface — what each tab demonstrates

- **Dashboard:** add one student, generate five students, change service speed, reset, stop, view counters, see three waiting chairs and read activity messages.
- **Sync Monitor:** see the mutex state, pending-request/free-chair permits, queue occupancy and assistant state. The explanation cards describe the actual semaphores used by the code.
- **History:** see request IDs, student details, request category, arrival/call/completion times, waiting duration, service duration and completed/rejected filters.

The layout, tab order, controls, cards and general visual styling are retained. Only the synchronization descriptions were corrected to match the simpler implementation.

## 10. How to run and demonstrate

### Linux / Fedora

```bash
cd /home/psp/projects/SmartCollegeHelpdesk
./run.sh
```

### Automatic test

```bash
./run.sh --test
```

Expected output:

```text
Arrivals: 6
Accepted: 4
Rejected: 2
Completed: 4
FIFO: [Student-1, Student-2, Student-3, Student-4]
TEST PASSED
```

### GUI demonstration

1. Launch the application and show the assistant sleeping with an empty queue.
2. Click **Add Student**. Show the assistant waking and serving the request.
3. Click **Generate 5 Students** while a student is being served.
4. Show three waiting places filling and the extra requests being rejected.
5. Show that accepted students are served in FIFO order.
6. Open **Sync Monitor** and explain emptySlots, waitingRequests and mutex.
7. Open **History** and show completed and rejected requests.
8. Use **Reset** to start a fresh simulation or **Stop** to exit.

## 11. Important values to memorise

| Name | Initial value | Meaning |
|---|---:|---|
| MAX_WAITING | 3 | Maximum number of students waiting |
| emptySlots | 3 | Three waiting chairs are initially free |
| waitingRequests | 0 | No requests are initially waiting |
| mutex | 1 | Queue is initially available for one thread |
| serviceDurationMillis | 2000 | Default simulated service time |

**One-line explanation for faculty:** The project demonstrates the Producer–Consumer problem using a bounded FIFO queue and three semaphores: one for free waiting places, one for pending requests and one for mutual exclusion.

## 12. Remaining model and event files

### RequestType.java (48 lines)

- **Lines 1–3:** Package declaration and import of Random.
- **Lines 5–10:** Document and declare the enum for request categories.
- **Lines 12–16:** Define the five supported helpdesk categories and their display names.
- **Line 20:** Stores the human-readable name for each category.
- **Line 23:** Creates one Random object used to select a category in the simulation.
- **Lines 25–27:** Enum constructor saves the display name.
- **Lines 34–36:** Getter returns the display name for the GUI and history.
- **Lines 44–47:** randomType() gets the enum values and selects one using a random array index.

### RequestStatus.java (36 lines)

- **Lines 1–2:** Package declaration.
- **Lines 3–13:** Document and declare the request lifecycle enum.
- **Lines 15–18:** Define WAITING, SERVING, COMPLETED and REJECTED states.
- **Line 22:** Stores the display text for each state.
- **Lines 24–26:** Constructor stores that display text.
- **Lines 33–35:** Getter returns the readable state label.

### UiEvent.java (260 lines)

- **Lines 1–4:** Package and imports for request status and request category.
- **Lines 6–20:** Explain why worker threads publish events instead of changing Swing components directly.
- **Lines 27–60:** Define the event types: arrival, accepted, rejected, called, service started, service completed, assistant sleeping/idle, reset, shutdown and information.
- **Lines 68–74:** Store the event type, message, optional student details, request status and timestamp.
- **Lines 82–103:** Constructor receives the event data and stores it in final fields.
- **Lines 105–114:** Getter methods expose event values to the GUI without allowing the event to be modified.
- **Lines 120–146:** Factory methods create arrival and accepted-request events with readable messages.
- **Lines 154–164:** Factory method creates a rejected-request event.
- **Lines 166–176:** Factory method creates the event raised when the assistant removes a student from the queue.
- **Lines 178–188:** Factory method creates the service-started event.
- **Lines 190–200:** Factory method creates the service-completed event.
- **Lines 204–220:** Factory methods describe sleeping and idle assistant states.
- **Lines 224–243:** Factory methods create shutdown, reset and generic information events.
- **Lines 249–259:** toString() formats the event timestamp, type and message for readable logs.

## 13. HelpdeskSyncTest.java — automatic integration test (83 lines)

- **Lines 1–7:** Package and imports for request data and a list used to collect service order.
- **Lines 9–12:** Declare the test class and prevent unnecessary object construction.
- **Line 14:** Entry point for the test program.
- **Line 15:** Create a fresh controller so the test starts with an empty queue and clean counters.
- **Line 16:** Set simulated service time to 500 milliseconds to keep the test short.
- **Lines 18–20:** Create the same AssistantWorker class used by the GUI, but name this test thread TestAssistant.
- **Line 21:** Start the assistant thread.
- **Lines 23–24:** Submit the first student request.
- **Lines 25–29:** Wait for the assistant to begin serving that first request. The deadline prevents an infinite wait if something fails.
- **Lines 31–34:** Submit five more students. Three can occupy the waiting chairs and two should be rejected.
- **Lines 36–41:** Wait for all four accepted requests to finish, with a five-second timeout.
- **Lines 43–44:** Shut down the controller and wait for the assistant thread to exit.
- **Lines 46–53:** Read queued UI events and collect the student names from STUDENT_CALLED events. This checks the actual service order produced by AssistantWorker.
- **Line 55:** Read the final counters and queue size.
- **Lines 56–63:** Verify six arrivals, four accepted, two rejected, four completed, an empty queue, correct FIFO order and a stopped assistant thread.
- **Lines 65–70:** Print the measured values and PASS/FAIL result.
- **Lines 72–74:** Return a non-zero exit code if any check failed.
- **Lines 77–82:** Helper method creates a predictable attendance request for a numbered student.
- **Line 83:** Ends the test class.

## 14. Swing interface code — how to read the retained UI

The UI files are intentionally retained instead of being collapsed into a new, plain window. They contain layout, colors, fonts, borders, labels and helper methods; these are presentation code, not additional OS synchronization algorithms.

### HelpdeskFrame.java (196 lines)

- **Lines 1–27:** Imports Swing/AWT classes and declares the main window class.
- **Lines 29–57:** Defines the frame, color palette, three panels, assistant thread, Swing timer and student numbering.
- **Lines 61–95:** Constructor sets the window size, creates Dashboard/Sync Monitor/History, adds the tabs and header, starts the UI timer and assistant, and registers the close handler.
- **Lines 101–112:** Builds the three original tabs in their original order.
- **Lines 114–134:** Builds the title/header and displays the concepts used by the project.
- **Lines 136–146:** Drains worker events on the EDT and refreshes the dashboard chairs and monitor telemetry.
- **Lines 148–152:** Creates and starts the one assistant thread.
- **Lines 155–165:** Creates a request and starts one StudentWorker thread when Add Student is clicked.
- **Lines 167–169:** Starts the staggered burst of student arrivals.
- **Lines 172–180:** Stops the Swing timer, signals shutdown, waits briefly for the assistant and closes the application.
- **Lines 183–196:** Reset shuts down the old controller and creates a fresh frame with a new controller. A stopped controller is not reused.

### DashboardPanel.java (676 lines)

- **Lines 1–74:** Imports Swing/AWT and declares the dashboard's controller, frame, assistant labels, three waiting-chair slots, counters, activity feed, buttons and service-speed slider.
- **Lines 75–94:** Constructor receives the controller/frame, sets the panel layout and assembles the dashboard sections.
- **Lines 96–153:** Builds the upper status area and central queue/counter layout.
- **Lines 154–209:** Builds the action buttons and service-speed slider.
- **Lines 210–242:** Builds the activity feed and its scroll pane.
- **Lines 243–281:** Builds the assistant status card and its visual border.
- **Lines 282–319:** onEvent() responds to arrival, accepted, rejected, called, started, completed and assistant-state events. It updates the labels, queue chairs, counters and activity feed.
- **Lines 320–370:** Resets dashboard values and changes assistant state/accent styling.
- **Lines 371–392:** Refreshes the waiting-chair cards and displayed counters from the controller's current data.
- **Lines 393–438:** Formats activity messages and selects readable feed colors.
- **Lines 439–443:** Updates the waiting-time display on occupied chairs during each Swing timer tick.
- **Lines 445–467:** Connects Add Student, Generate 5 Students, service speed, Reset and Stop buttons to the frame/controller methods.
- **Lines 469–592:** Helper methods create cards, labels, buttons and hover styles. These methods affect appearance, not the queue algorithm.
- **Lines 593–676:** ChairSlot is a small Swing panel representing one waiting chair. It displays the student/category and elapsed waiting time, and repaints itself when occupied or cleared.

### SyncMonitorPanel.java (312 lines)

- **Lines 1–40:** Imports UI classes and declares the controller, mutex label, semaphore-permit label, queue occupancy, assistant state and event counters.
- **Lines 42–52:** Constructor sets the panel style and adds telemetry, concept explanation and event-count sections.
- **Lines 55–78:** Builds four status cards for mutex, permits, queue occupancy and assistant state.
- **Lines 80–139:** Builds the three explanation cards for the mutex semaphore, counting semaphores and bounded FIFO queue.
- **Lines 141–155:** Displays how many accepted-request permits were released and assistant permits acquired.
- **Lines 158–187:** onEvent() updates monitor values and assistant-state chips when relevant events arrive.
- **Lines 189–198:** Periodic refresh and reset methods.
- **Lines 200–213:** Reads current mutex state, waiting-request permits, free-chair permits and queue size from the controller.
- **Lines 215–312:** Helper methods create status chips, number labels, explanation cards and the queue progress bar.

### HistoryPanel.java (346 lines)

- **Lines 1–28:** Imports Swing table, sorting and time-formatting classes.
- **Lines 29–68:** Declares the history table columns, completed/rejected filters, summary labels and average-time accumulators.
- **Lines 70–90:** Constructor creates a non-editable table and assembles the history screen.
- **Lines 92–130:** Builds the All/Completed/Rejected filter toolbar.
- **Lines 131–158:** Builds the scrollable request table and summary bar.
- **Lines 160–177:** Receives UiEvent objects and resets the history view when required.
- **Lines 179–225:** Adds new request rows, updates their status and records completion timing.
- **Lines 226–242:** Calculates summary values and applies the selected filter.
- **Lines 244–268:** Styles the table and its rows.
- **Lines 269–313:** Formats times and builds the filter/summary controls.
- **Lines 314–346:** Custom table renderer displays status values with the appropriate visual treatment.


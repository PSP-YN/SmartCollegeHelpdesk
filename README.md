# Smart College Helpdesk — Operating Systems Mini-Project

A Java Swing simulation of the **Sleeping Assistant / Producer–Consumer problem**. The original three-tab interface is retained:

- **Dashboard:** assistant status, counters, three waiting chairs, activity feed, and controls.
- **Sync Monitor:** live semaphore permits, mutex state, queue occupancy, and OS concept explanations.
- **History:** request list, outcomes, and waiting/service-time summaries.

## How it works

- Each student is a **producer thread** that submits one help request.
- One assistant is the **consumer thread** that serves accepted requests.
- The waiting queue is **FIFO** and holds at most three students.
- The student currently being served is not counted in the three waiting places.
- New requests are rejected when all three waiting places are occupied.

## Operating-system concepts

| Concept | Where it is used |
|---|---|
| Thread | StudentWorker and AssistantWorker |
| Producer–Consumer | Students add requests; assistant removes and serves them |
| Bounded buffer | ArrayDeque with a maximum of three waiting requests |
| Counting semaphore | emptySlots counts free chairs; waitingRequests counts queued requests |
| Binary semaphore / mutex | mutex protects the shared queue |
| Critical section | Queue insertion and removal while holding mutex |
| Mutual exclusion | Only one thread changes the queue at a time |
| Blocking | Assistant waits with waitingRequests.acquire() |
| FIFO scheduling | addLast() inserts; pollFirst() removes |
| Race condition prevention | Semaphore mutex protects the queue and capacity check |
| Swing thread safety | Worker events are consumed on the Event Dispatch Thread |

## Requirements

- JDK 17 or newer (the JDK is required; a JRE alone is not enough because the launcher compiles the source).
- Fedora, Ubuntu, Windows, or macOS.
- No external Java libraries or database setup.

## Get the project on your laptop

```bash
git clone https://github.com/PSP-YN/SmartCollegeHelpdesk.git
cd SmartCollegeHelpdesk
```

If Git is not installed, download the repository as a ZIP from GitHub and extract it.

## Run on Fedora / Linux

Install the JDK if needed:

```bash
# Fedora
sudo dnf install java-17-openjdk-devel

# Ubuntu / Debian
sudo apt install openjdk-17-jdk
```

Then compile and launch the application:

```bash
chmod +x run.sh
./run.sh
```

The launcher compiles all Java files into `out/` and starts the Swing application. You do not need to open an IDE or configure a database.

## Run on Windows

Install JDK 17 or newer, open Command Prompt in the extracted `SmartCollegeHelpdesk` folder, and run `run.bat`. It compiles every Java source file before launching the application.

## Run the automatic test

```bash
./run.sh --test
```

Expected result:

```text
Arrivals: 6
Accepted: 4
Rejected: 2
Completed: 4
FIFO: [Student-1, Student-2, Student-3, Student-4]
TEST PASSED
```

The test starts one student being served, then submits five more. Three are accepted into the waiting queue and two are rejected. It verifies the final counts and FIFO order.

## Demonstration steps

1. Start the application. Show that the assistant is sleeping when no request exists.
2. Click **Add Student** once and wait for the assistant to serve that student.
3. Click **Generate 5 Students**.
4. Show three students waiting and two rejected.
5. Watch the assistant serve accepted requests in arrival order.
6. Open **Sync Monitor** and explain the three semaphores.
7. Open **History** and show completed and rejected requests.
8. Use **Reset** to restart or **Stop** to close the application.

## Project structure

```text
SmartCollegeHelpdesk/
├── src/helpdesk/Main.java
├── src/helpdesk/core/
│   ├── HelpdeskController.java
│   ├── StudentWorker.java
│   ├── AssistantWorker.java
│   ├── HelpdeskSyncTest.java
│   └── UiEvent.java
├── src/helpdesk/model/
│   ├── Request.java
│   ├── RequestType.java
│   └── RequestStatus.java
├── src/helpdesk/ui/
│   ├── HelpdeskFrame.java
│   ├── DashboardPanel.java
│   ├── SyncMonitorPanel.java
│   └── HistoryPanel.java
├── docs/
│   ├── PROJECT_PLAN.md
│   └── LINE_BY_LINE_EXPLANATION.md
├── run.sh
└── run.bat
```

## Semaphore values to remember

| Semaphore | Initial permits | Purpose |
|---|---:|---|
| emptySlots | 3 | Reserves free waiting chairs |
| waitingRequests | 0 | Counts requests waiting for the assistant |
| mutex | 1 | Allows one thread at a time into the queue critical section |

### Producer steps

1. Try to acquire one empty chair.
2. If no chair is free, reject the request.
3. Acquire mutex.
4. Add the request at the back of the queue.
5. Release mutex.
6. Release one waitingRequests permit.

### Consumer steps

1. Acquire waitingRequests. The assistant blocks if there are no requests.
2. Acquire mutex.
3. Remove the oldest request from the front.
4. Release mutex.
5. Release one emptySlots permit.
6. Serve the student and record completion.

## Scope

This is an educational operating-system simulation. It does not connect to a live college database, authenticate students, or perform real administrative services. Requests exist only while the application is running.

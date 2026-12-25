> A process is a running program with its own memory. A thread is a line of work inside a process, and all its threads share the memory. The operating system switches between them so quickly that they seem to run at the same time.

## Program, process, thread

A recipe in a book is a **program**. It does nothing by itself. When you start cooking, with your pots and your ingredients on your table, that’s a **process**. If a friend helps you at the same table, there are now two **threads**: two people work on one meal with the same ingredients.

If the neighbour cooks the same recipe in his own kitchen, that’s a second process. He can’t take your salt by accident. But if you want to give him some, you must go to his door.

::dia 360x250 Process 1 has code, data and heap shared by two threads, each with its own stack. Process 2 has its own separate memory | Threads share the kitchen. Processes have walls between them.
group 6 6 216 206 | Process 1
box 18 34 192 38 | code, data | shared
box 18 78 192 38 | heap | shared | on
box 18 124 92 76 | Thread 1 | own stack;own registers
box 118 124 92 76 | Thread 2 | own stack;own registers
group 234 6 120 206 | Process 2
box 244 34 100 82 | its own | code, data;and heap
box 244 124 100 76 | Thread 1 | own stack
line 228 14 228 206 | | no
text 180 238 | one can’t touch the memory of the other | m
::

| | Process | Thread |
|---|---|---|
| Memory | Its own | Shares the heap of its process, but has its own stack |
| Creating one | Slow, needs a lot | Fast |
| Switching | Expensive | Cheaper |
| Talking to each other | Needs help from the system: pipes, sockets | Simply through shared variables |
| If one crashes | Others go on | The whole process may die |
| Main danger | – | Race conditions |

Look at a browser. Chrome starts several processes for its tabs. If one page crashes, the others survive. Inside each process, several threads work: one draws, one runs JavaScript, one loads data.

## The life of a process

::dia 360x206 New goes to Ready, Ready to Running, Running back to Ready when its time is over, Running to Waiting for input, Waiting back to Ready, Running to Finished | Ready means: I could work, but the processor is busy.
box 6 20 70 40 | New
box 104 20 84 40 | Ready | | on
box 260 20 94 40 | Running | | ok
box 148 160 100 40 | Waiting | | no
box 266 94 88 34 | Finished
arrow 76 40 101 40
arrow 188 34 257 34
text 222 24 | chosen | m
arrow 260 48 191 48
text 224 66 | time over | m
arrow 272 60 214 157
text 236 152 | needs input | m l
arrow 180 160 146 63
text 100 120 | input is here | m
arrow 312 60 312 91
::

The step from **waiting** goes to **ready** and not directly to running. When the data from the disk has arrived, the process must stand in the queue again.

## Context switch

One processor core can do only one thing at a time. So the system lets each thread run for a few milliseconds, then stops it, saves its state, loads the state of the next one, and goes on. That’s a **context switch**.

What must be saved? The registers, the place in the code (program counter), and the pointer to the stack. For a process, the memory map changes too, and after that the caches are full of wrong data. That’s why switching between processes costs more than between threads.

Switching is pure loss: during this time nobody does useful work. A server with ten thousand threads spends a lot of its time on it.

### Concurrency and parallelism

**Concurrency** means that several tasks are *in progress* at the same time. One cook can prepare soup and salad by switching between them. **Parallelism** means that they’re *really worked on* at the same moment. For that you need two cooks, so two cores.

## Scheduling: who is next?

| Method | The rule | Good | Bad |
|---|---|---|---|
| FCFS, first come, first served | In order of arrival | Simple, fair | One long job makes all short ones wait |
| SJF, shortest job first | The shortest next | Shortest average waiting time | Long jobs may never run. And who knows the length in advance? |
| Round robin | Each gets a small time slice, then the next | Everybody makes progress | If the slice is too small, there’s too much switching |
| Priority | The most important first | Urgent things are fast | Unimportant jobs may starve |

**Starvation** means that a job waits for ever because others are always preferred. The cure is **aging**: the longer it waits, the higher its priority becomes.

Work out one example. Three jobs arrive at the same time and need 24, 3 and 3 milliseconds.

- FCFS in this order: they wait 0, 24 and 27. The average is **17**.
- SJF: first the two short ones. They wait 0, 3 and 6. The average is **3**.

::mine
My app has two **processes** of the same program: app node 1 and app node 2. They don’t share memory, and that’s why the cache and the counters of the rate limiter must be in Redis. Inside each one, Tomcat uses many **threads**, and they share one `SnowflakeIdGenerator`. That’s why its method is `synchronized`.
::

::care
“A thread is a lightweight process” is a sentence that everyone says. Add the reason: it’s light because it shares the memory of its process, so there’s less to create and less to switch.
::

::try Calculate the waiting times
Three jobs arrive together, in this order: A needs 8 milliseconds, B needs 4, and C needs 2. Calculate the average waiting time for FCFS, for SJF, and for round robin with a slice of 2.
---
**FCFS:** A waits 0, B waits 8, C waits 12. The average is 20 / 3, about **6.7**.

**SJF:** the order is C, B, A. They wait 0, 2 and 6. The average is 8 / 3, about **2.7**.

**Round robin:** the processor does A, B, C, A, B, A, A. So C is finished at 6, B at 10 and A at 14. The waiting time is the finishing time minus the job’s own work: A 14 − 8 = 6, B 10 − 4 = 6, C 6 − 2 = 4. The average is 16 / 3, about **5.3**.

SJF wins, but nobody knows in advance how long a job takes. Round robin is the fair compromise.
::

::recap
- Process: own memory. Thread: shares the heap, has its own stack.
- States: new, ready, running, waiting, finished.
- Context switch: save one state, load another. It’s pure cost.
- Concurrency: in progress together. Parallelism: at the same moment.
- FCFS, SJF, round robin, priority. Starvation is cured by aging.
::

? b10* What is the difference between a process and a thread?
= A process is a running program with its own memory. Threads run inside a process and share its memory. So threads are lighter and can share data easily, but they need locks.
When I start a program, the operating system creates a process. It gets its own memory, and no other process can read it. That is safe, but if two processes want to exchange data, they need help from the system, such as a socket or a pipe.

A process has at least one thread. All threads of a process share the code and the heap. Each one has its own stack and its own position in the code. Creating a thread and switching to another one is cheaper, because the memory stays the same.

The sharing is also the danger. If two threads change the same data, I need a lock. And if one thread breaks the memory, the whole process can die.

An example is a browser: several processes for the tabs, so that one bad page doesn’t kill the others, and several threads inside each one.
+ What does each thread have for itself? :: Its stack, its registers and its program counter. The heap, the code and open files are shared.
+ When would you use processes and not threads? :: When safety is more important than speed, or when the work runs on several machines. My project runs two app processes, and they share data through Redis.
~ own memory, shared heap, own stack, lighter, locks
% 75

? s20* What is a context switch?
= It’s the moment when the processor stops one process or thread, saves its state, and loads the state of another one.
A core can run only one thread at a time. To make many programs run “at the same time”, the operating system gives each one a small slice of time. When the slice is over, or when the thread waits for input, it switches.

It saves the registers, the program counter and the stack pointer, and it loads those of the next thread. If the next thread belongs to another process, the memory map changes too, and the processor caches lose their value.

This costs a few microseconds in which no useful work is done. So too many threads make a program slower. That is one reason for thread pools.
~ save state, load state, registers, program counter, cost
% 50

? s21 What is the difference between concurrency and parallelism?
= Concurrency means that several tasks are in progress and take turns. Parallelism means that they run at the very same moment on several cores.
One cook who makes soup and salad, and switches between them, works concurrently. Two cooks who work at the same time work in parallel.

On a computer with one core, I can have concurrency but no parallelism. The system switches so fast that it looks simultaneous.

Concurrency helps when tasks wait a lot, for example for a database. While one waits, another works. Parallelism helps when there is a lot to calculate.
~ take turns, same moment, cores
% 40

? s22 Which CPU scheduling algorithms do you know?
= First come, first served, shortest job first, round robin and priority scheduling. Round robin gives each process a small slice of time, so nobody waits too long.
**FCFS** takes them in order of arrival. It’s simple, but one long job blocks many short ones. That is the convoy effect.

**Shortest job first** has the lowest average waiting time. But we don’t know the length of a job in advance, and long jobs may starve.

**Round robin** gives each one a small time slice, for example 10 milliseconds, then goes to the next. It’s fair and good for programs with users. If the slice is too small, too much time is lost with switching.

**Priority** takes the most important first. Unimportant ones may starve. The solution is aging: the priority grows with the waiting time.

Real systems mix these ideas, with several queues for different priorities.
~ FCFS, SJF, round robin, time slice, starvation, aging
% 75

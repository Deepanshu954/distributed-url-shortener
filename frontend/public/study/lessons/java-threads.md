> A thread is one line of work inside a program, and several threads can work at the same time. They share the heap, so two threads can change the same data and break it. `synchronized` lets only one thread at a time into a piece of code.

## Why more than one thread?

Two reasons. A computer has several cores, so real work can be done in parallel. And programs wait a lot: for a database, for the network, for a disk. While one thread waits, another can work. A web server gives each request its own thread, so a slow request doesn’t stop the others.

## Starting a thread

```java run
Runnable task = () -> System.out.println(
        "working in " + Thread.currentThread().getName());

Thread worker = new Thread(task, "worker-1");
worker.start();
worker.join();

System.out.println("main goes on");
```
```out
working in worker-1
main goes on
```

- `start()` creates a new thread, which then calls `run()`.
- `join()` waits until this thread has finished.

A popular trick question: what happens if you call `run()` and not `start()`? Then **no new thread** is created. The code runs in the current thread, like any normal method.

There are three ways to describe the work: extend `Thread`, implement `Runnable`, or implement `Callable`. Prefer the interfaces, because your class can then still extend something else.

| | Runnable | Callable |
|---|---|---|
| Method | `run()` | `call()` |
| Returns | Nothing | A value |
| Checked exceptions | Not allowed | Allowed |
| You get | – | A `Future`, which will hold the result |

## The race condition

Here is the most important experiment of this chapter. Two threads each add one, a hundred thousand times. You expect 200000.

```java run
class Counter {
    int unsafe = 0;
    int safe = 0;

    void addUnsafe() {
        unsafe++;
    }

    synchronized void addSafe() {
        safe++;
    }
}

Counter counter = new Counter();
Runnable task = () -> {
    for (int i = 0; i < 100_000; i++) {
        counter.addUnsafe();
        counter.addSafe();
    }
};

Thread first = new Thread(task);
Thread second = new Thread(task);
first.start();
second.start();
first.join();
second.join();

System.out.println("safe:   " + counter.safe);
System.out.println("unsafe is complete: " + (counter.unsafe == 200_000));
```
```out
safe:   200000
unsafe is complete: false
```

The unsafe counter loses numbers, and each run gives a different result. Why? `unsafe++` looks like one step, but it’s three: **read, add, write**.

::dia 360x236 Time runs downwards. Both threads read 5, both calculate 6, both write 6. One addition is lost | Two additions, but the counter went up by only one.
text 88 16 | Thread A | 
text 180 16 | counter | m
text 272 16 | Thread B |
box 20 28 136 32 | reads 5
box 204 66 136 32 | reads 5
box 20 104 136 32 | writes 6 | | on
box 204 142 136 32 | writes 6 | | no
text 180 50 | 5
text 180 88 | 5
text 180 126 | 6
text 180 164 | 6
text 180 208 | it should be 7 | m
::

When the result depends on who is faster, it’s called a **race condition**. It’s the worst kind of bug, because the program works in your test and fails on a busy server.

## synchronized: one at a time

Every object in Java has a lock. A thread that enters a `synchronized` method takes the lock of that object. Others that want the same lock must wait outside, until the first one leaves.

```java
// the lock is this object
synchronized void add() {
    count++;
}

void addToo() {
    // or only a small part, with a lock you choose
    synchronized (lock) {
        count++;
    }
}
```

It gives you two things. **Mutual exclusion:** only one thread is inside. And **visibility:** the next thread sees all changes that the last one made.

Keep the locked part small. All other threads are waiting outside.

### volatile: only visibility

Each core has its own cache. A thread may therefore not see that another one has changed a variable. `volatile` says: always read and write this in main memory.

But it does **not** make `count++` safe, because that is still three steps. Use `volatile` for a simple flag, such as `running = false`.

| | synchronized | volatile | AtomicInteger |
|---|---|---|---|
| One thread at a time? | Yes | No | Not needed, one step in hardware |
| Others see the change? | Yes | Yes | Yes |
| Good for | Several steps together | A flag | A counter |

An `AtomicInteger` with `incrementAndGet()` is the simplest answer for a counter. It has no lock at all.

## Thread pools

Creating a thread is expensive: each one needs about a megabyte for its stack. With ten thousand requests, ten thousand threads would be a problem. A **thread pool** has a fixed number of threads that take one task after the other from a queue.

```java run
ExecutorService pool = Executors.newFixedThreadPool(2);

Future<Integer> total = pool.submit(() -> {
    int sum = 0;
    for (int number = 1; number <= 100; number++) {
        sum += number;
    }
    return sum;
});

System.out.println("result: " + total.get());
pool.shutdown();
```
```out
result: 5050
```

`submit` returns at once and gives you a `Future`. `get()` waits until the result is there. Never forget `shutdown()`. Otherwise the pool keeps the program alive.

Since Java 21 there are also **virtual threads**. They’re so light that you can have a million of them. The JVM puts them on a few real threads and takes them off while they wait.

## The life of a thread

New → Runnable → (Blocked, Waiting or Timed waiting) → Terminated.

- **New:** created, but `start()` hasn’t been called yet.
- **Runnable:** it’s working or ready to work.
- **Blocked:** it waits for a lock.
- **Waiting:** it waits for another thread, for example after `join()` or `wait()`.
- **Terminated:** finished. It can’t be started again.

::mine
- `nextId()` is `synchronized`. Two requests at the same moment must not get the same sequence number.
- `NodeIdProvider` has `volatile` fields for the node number. One thread renews it, and others only read it. Nobody adds to it, so visibility is enough.
- When Kafka is off, `InProcessEventPublisher` uses an `ExecutorService` with **daemon threads** to save clicks in the background.
::

::care
“synchronized makes the program faster” is wrong. It makes it **correct**, and usually a little slower. The speed comes from the parts that don’t need a lock.
::

::try The last seats
Two threads sell tickets with this method. There are 100 seats, and each thread tries 80 times. Sometimes more than 100 tickets are sold. Why? Repair it.

```java
void sell() {
    if (seats > 0) {
        seats--;
        sold++;
    }
}
```
---
Checking and selling are separate steps. When one seat is left, both threads can see “1 is more than 0” before either of them subtracts. Then both sell the same seat. This is called **check-then-act**, and it’s a race condition.

One lock must cover the check **and** the change.

```java run
class TicketOffice {
    private int seats = 100;
    private int sold = 0;

    synchronized void sell() {
        if (seats > 0) {
            seats--;
            sold++;
        }
    }

    synchronized String report() {
        return "sold " + sold + ", left " + seats;
    }
}

TicketOffice office = new TicketOffice();
Runnable seller = () -> {
    for (int i = 0; i < 80; i++) {
        office.sell();
    }
};

Thread first = new Thread(seller);
Thread second = new Thread(seller);
first.start();
second.start();
first.join();
second.join();

System.out.println(office.report());
```
```out
sold 100, left 0
```

Two atomic counters wouldn’t help here, because the gap between the check and the subtraction would still be there.
::

::recap
- `start()` makes a new thread. `run()` doesn’t.
- Race condition: read, add, write of two threads get mixed.
- `synchronized`: one thread at a time, and changes are visible.
- `volatile`: only visibility, good for a flag.
- Thread pool: a few threads, many tasks. `Callable` gives a `Future`.
::

? j25* What does synchronized do?
= It lets only one thread at a time run a method or a block that uses the same lock. It protects shared data, and the next thread sees all changes.
Every object has a built-in lock. If a method is `synchronized`, a thread must take the lock of the object before it enters. Other threads wait until the first one leaves. For a static method, the lock belongs to the class.

This prevents race conditions. `count++` is really three steps: read, add, write. If two threads do them at the same time, both can read 5 and both write 6. With the lock, one thread finishes all three steps before the other one starts.

It also gives visibility: a thread that enters sees everything the last one has changed.

I keep the locked part small, because the others are waiting. In my project, `nextId()` is synchronized, so two requests never get the same ID.
+ What is the difference between a synchronized method and a block? :: The method locks the whole method with the lock of the object. A block locks only a few lines, and I can choose the lock object.
+ Can two threads run two different synchronized methods of the same object at the same time? :: No, because both need the same lock.
~ lock, one thread at a time, race condition, visibility
% 75

? j71* What is a race condition?
= It’s a bug where the result depends on which thread is faster. It happens when several threads change shared data without protection.
The usual example is a counter. Thread A reads 5. Before it writes, thread B also reads 5. Both add one and both write 6. Two additions happened, but the counter went up by one.

These bugs are hard to find, because the code works most of the time. It fails only under load, and never in the debugger.

There are several solutions. I can put a lock around the steps with `synchronized`. For a single number I can use `AtomicInteger`. For a map I use `ConcurrentHashMap` with `merge`. The best solution is often to share nothing, or to share only immutable objects.

It also happens between servers. In my project, the counter of the rate limiter is in Redis, and a Lua script makes the read, the check and the write one single step.
~ shared data, read, add, write, faster, lock
% 75

? j24 What is the difference between Runnable and Callable?
= Both describe a task for a thread. Runnable returns nothing. Callable returns a value and may throw a checked exception.
`Runnable` has the method `run()`. It has no result, and I can’t throw a checked exception from it. I can give it to a `Thread` or to a thread pool.

`Callable` has the method `call()`. It returns a value. I give it to an `ExecutorService` with `submit()`, and I get a `Future`. Later, `future.get()` waits for the result. If the task threw an exception, `get()` throws an `ExecutionException` with the original one inside.
+ What is a Future? :: A box for a result that isn’t there yet. I can wait for it, ask whether it’s done, or cancel it. `CompletableFuture` can also start a next step when the result arrives.
~ run, call, returns a value, Future
% 45

? j48 What is the difference between volatile and synchronized?
= `volatile` makes sure that all threads see the newest value of one variable. `synchronized` does that too, and it also lets only one thread at a time into the code.
Threads may keep a copy of a variable in the cache of their core. With `volatile`, each read and write goes to main memory, so a change is visible at once.

But `volatile` has no lock. `count++` is still three steps, so two threads can still lose a number. I use it for a simple flag that one thread sets and others read, such as `running = false`.

If several steps belong together, I need `synchronized` or another lock. For a single counter, `AtomicInteger` is the best choice.
~ visible, main memory, no lock, flag
% 50

? j49* How do you create a thread? Why use a thread pool?
= I give a Runnable to a Thread and call `start()`. In real programs I use a thread pool, because creating threads is expensive and too many of them use up the memory.
There are three ways: extend `Thread`, implement `Runnable`, or implement `Callable` and use an executor. I prefer `Runnable` or `Callable`, because my class can still extend another class, and the task is separate from the thread.

In a server I don’t create a thread for each task. Each one needs memory for its stack, and the operating system has to switch between them. A thread pool has a fixed number of threads. They take tasks from a queue, one after another. So the threads are used again, and there is an upper limit.

In Java: `ExecutorService pool = Executors.newFixedThreadPool(10)`, then `pool.submit(task)`, and `pool.shutdown()` at the end.
+ What happens if you call run() directly? :: No new thread starts. The code runs in the current thread, like a normal method.
+ How many threads should a pool have? :: For pure calculation, about as many as there are cores. If the tasks wait a lot, for example for a database, more.
~ start, Runnable, pool, queue, reuse, limit
% 75

? j72 What is the difference between sleep() and wait()?
= `sleep()` pauses the current thread for a time and keeps its locks. `wait()` gives the lock back and waits until another thread calls `notify()`.
`Thread.sleep(1000)` is a static method of `Thread`. The thread does nothing for one second. If it holds a lock, it keeps it, so others still can’t enter.

`wait()` is a method of `Object`. It can only be called inside a `synchronized` block. The thread releases the lock and goes to sleep. Another thread can enter, change something, and call `notify()` or `notifyAll()`. Then the first one wakes up and takes the lock again.

`wait()` is for cooperation between threads, for example when a consumer waits for data. Today I’d use a `BlockingQueue`, which does this for me.
~ keeps the lock, releases the lock, notify, synchronized
% 50

? j26 What is a daemon thread?
= A background thread that doesn’t keep the program running. When only daemon threads are left, the JVM exits.
Normal threads keep the JVM alive. The program ends only when all of them have finished. A daemon thread is a helper, such as the garbage collector. When the last normal thread ends, the JVM stops and doesn’t wait for daemons.

I set it before the start: `thread.setDaemon(true)`.

A daemon can be stopped in the middle of its work, so it shouldn’t do something that must be finished. In my project, the threads that save clicks in the background are daemon threads. Before the shutdown, the app saves what is still in the queue, so nothing is lost on a normal stop.
~ background, JVM exits, setDaemon
% 40

> A deadlock is a situation in which two or more threads wait for each other for ever. Each holds something that another one needs. It can happen only if four conditions are true at the same time, so breaking one of them prevents it.

## A picture from the table

Asha and Ravi eat together, but there is only one fork and one knife. Both need both. Asha takes the fork. Ravi takes the knife. Asha waits for the knife. Ravi waits for the fork. Both are polite and don’t take anything away from the other. They’ll sit there for ever.

::dia 360x196 Thread A holds lock 1 and waits for lock 2. Thread B holds lock 2 and waits for lock 1. The arrows form a circle | Follow the arrows. They form a circle, and nobody can go on.
box 6 70 96 50 | Thread A
box 258 70 96 50 | Thread B
box 130 8 100 46 | Lock 1 | | on
box 130 138 100 46 | Lock 2 | | on
arrow 130 36 70 67
text 62 40 | held by | m
arrow 300 70 233 36 | 
text 306 40 | waits for | m
arrow 60 120 127 156
text 58 160 | waits for | m
arrow 233 160 300 123
text 306 160 | held by | m
::

## The same in Java

```java
void first() {
    synchronized (fork) {
        synchronized (knife) {
            eat();
        }
    }
}

void second() {
    synchronized (knife) {        // the other way round!
        synchronized (fork) {
            eat();
        }
    }
}
```

If one thread calls `first()` and another calls `second()` at the same moment, each may get its first lock and then wait for ever. The nasty part: usually it goes well. It fails perhaps once a week, on a busy server.

## The four conditions

A deadlock needs **all four** (they’re called the Coffman conditions).

| Condition | Meaning | At the table |
|---|---|---|
| Mutual exclusion | Only one can use the thing at a time | One fork can’t be shared |
| Hold and wait | You keep what you have while you wait for more | Asha keeps the fork |
| No preemption | Nobody can take it away from you | They’re polite |
| Circular wait | The waiting forms a circle | Asha → Ravi → Asha |

## How to prevent it

Break one condition, and it can’t happen.

**Break the circle: always take the locks in the same order.** This is the usual solution. If everybody must take the fork first, Ravi waits for the fork *before* he has the knife. Asha gets both, eats, and puts them back.

```java run
class Table {
    private final Object fork = new Object();
    private final Object knife = new Object();

    void eat(String name) {
        // everybody: first the fork
        synchronized (fork) {
            synchronized (knife) {      // then the knife
                System.out.println(name + " has eaten");
            }
        }
    }
}

Table table = new Table();
Thread asha = new Thread(() -> table.eat("Asha"));
Thread ravi = new Thread(() -> table.eat("Ravi"));

asha.start();
asha.join();
ravi.start();
ravi.join();
```
```out
Asha has eaten
Ravi has eaten
```

**Break hold and wait:** take all locks at once, or none.

**Break no preemption:** give up after some time. In Java, `lock.tryLock(1, TimeUnit.SECONDS)` returns `false` if it doesn’t work. Then you release what you have and try again later.

**Break mutual exclusion:** share only things that never change. Then no lock is needed at all.

There are two more strategies that books mention. **Avoidance**: the system checks before each step whether it is safe (the banker’s algorithm). **Detection**: let it happen, find it, and stop one of them. Databases do this. PostgreSQL finds the circle and cancels one transaction with the error “deadlock detected”. Your program must then repeat it.

## Mutex and semaphore

Both control who may enter.

A **mutex** is the key to a toilet in a café. There’s one key. Whoever has it is inside, and only he can give it back.

A **semaphore** is a car park with a counter. 50 places, and each car that enters makes the number smaller. At zero the next car waits. Any car that leaves makes it bigger.

| | Mutex | Semaphore |
|---|---|---|
| How many may enter? | One | A number that you choose |
| Who may release it? | Only the one who took it | Anybody |
| Typical use | Protect a piece of code | Limit something, such as 10 database connections |

In Java, `synchronized` and `ReentrantLock` are mutexes, and there is a class `Semaphore`.

### Critical section

The piece of code that only one thread may enter at a time is called the **critical section**. Keep it as short as possible.

::mine
The bean `SnowflakeIdGenerator` uses only one lock, and it never waits for a second one while it holds it. So a deadlock can’t happen there: “hold and wait” is impossible. For the lock in Redis, there’s another protection. It ends by itself after two seconds, so a crashed node can’t block the others. That breaks “no preemption”.
::

::care
**Deadlock**, **starvation** and **livelock** are different. In a deadlock, nobody can move. In starvation, one waits for ever while others go on. In a livelock, both keep moving but make no progress, like two people in a corridor who always step to the same side.
::

::try A transfer that hangs
When can this method end in a deadlock? Repair it without a time limit.

```java
void transfer(Account from, Account to, int amount) {
    synchronized (from) {
        synchronized (to) {
            from.balance -= amount;
            to.balance += amount;
        }
    }
}
```
---
When one thread transfers from A to B, and another one from B to A at the same moment. The first holds A and waits for B. The second holds B and waits for A.

The repair is a fixed order. Always lock the account with the smaller number first, whoever sends and whoever receives.

```java run
class Account {
    final int id;
    int balance = 1000;

    Account(int id) {
        this.id = id;
    }
}

static void transfer(Account from, Account to, int amount) {
    Account first = from.id < to.id ? from : to;
    Account second = from.id < to.id ? to : from;

    synchronized (first) {
        synchronized (second) {
            from.balance -= amount;
            to.balance += amount;
        }
    }
}

Account ashaAccount = new Account(1);
Account raviAccount = new Account(2);

Thread there = new Thread(() -> {
    for (int i = 0; i < 10_000; i++) {
        transfer(ashaAccount, raviAccount, 1);
    }
});
Thread back = new Thread(() -> {
    for (int i = 0; i < 10_000; i++) {
        transfer(raviAccount, ashaAccount, 1);
    }
});

there.start();
back.start();
there.join();
back.join();

System.out.println(ashaAccount.balance + " " + raviAccount.balance);
```
```out
1000 1000
```
::

::recap
- Deadlock: threads wait for each other in a circle.
- Four conditions: mutual exclusion, hold and wait, no preemption, circular wait.
- Usual solution: take locks always in the same order.
- Mutex: one key, and only the owner gives it back. Semaphore: a counter.
- Databases detect a deadlock and cancel one transaction.
::

? b11* What is a deadlock, and how do you prevent it?
= Two or more threads wait for each other for ever, because each holds a lock that the other needs. It needs four conditions. The usual way to prevent it is to take locks always in the same order.
Thread A holds lock 1 and waits for lock 2. Thread B holds lock 2 and waits for lock 1. Neither can go on, and neither gives up its lock.

A deadlock needs four conditions at the same time:

1. **Mutual exclusion:** a resource can be used by only one.
2. **Hold and wait:** a thread keeps its locks while it waits for another one.
3. **No preemption:** nobody can take a lock away.
4. **Circular wait:** the waiting forms a circle.

If I break one of them, it can’t happen. The easiest is the circle. If all threads take the locks in the same order, there can’t be a circle. I can also use `tryLock` with a time limit and give everything back if it doesn’t work.

Databases have deadlocks too. They detect the circle and cancel one transaction, and my program must repeat it.
+ How do you find a deadlock in a running Java program? :: With a thread dump, for example `jstack`. It shows which thread waits for which lock, and it even writes “Found one Java-level deadlock”.
+ What is the difference between deadlock and starvation? :: In a deadlock, nobody in the circle can go on. In starvation, one thread waits for ever because others are always preferred.
~ mutual exclusion, hold and wait, no preemption, circular wait, same order
% 90

? b12* What is the difference between a mutex and a semaphore?
= A mutex lets one thread in, and only that thread can release it. A semaphore is a counter that lets a fixed number of threads in, and any thread can release it.
A **mutex** protects a critical section. It has an owner. The thread that locked it must unlock it. In Java, `synchronized` works like this.

A **semaphore** has a number of permits. `acquire()` takes one, and if none is left, the thread waits. `release()` gives one back. There is no owner, so another thread may do that.

I use a mutex when only one may change some data. I use a semaphore when I want to limit something, for example at most ten connections to a slow service at the same time.
+ Isn’t a semaphore with 1 the same as a mutex? :: Almost. It’s called a binary semaphore. But it still has no owner, so by mistake another thread could release it.
~ one thread, owner, counter, permits, limit
% 60

? s23 What is a critical section?
= A piece of code that uses shared data and may be run by only one thread at a time.
An example is `count++`. It reads, adds and writes. If two threads are in this piece at the same time, one addition can get lost.

I protect a critical section with a lock: `synchronized`, a `ReentrantLock`, or an atomic class. A good solution has three properties: only one thread is inside, someone who wants to enter will get in at some time, and nobody waits for ever.

I keep the section as short as possible. I don’t do slow work in it, such as a call over the network, because all the others are waiting.
~ shared data, one thread, lock, short
% 45

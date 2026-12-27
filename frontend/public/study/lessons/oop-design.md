> Good design keeps each class focused on one job and lets classes work together through small promises. The usual rules are: prefer composition over inheritance, follow SOLID, and use a known pattern when a known problem appears.

## How objects are connected

Before the rules, learn the words for relationships. Interviewers like them.

| Relationship | Meaning | Example | What happens to the part? |
|---|---|---|---|
| Inheritance | is a | A car is a vehicle | – |
| Association | knows a | A teacher knows her students | Both live on their own |
| Aggregation | has a, loosely | A team has players | If the team closes, the players still exist |
| Composition | has a, strongly | A house has rooms | If the house goes, the rooms go too |

## Composition over inheritance

Inheritance is fixed when you compile and shows the child everything the parent opens. Composition means that a class **has** another object and asks it to do the work. You can change that object at any time.

Java’s own library shows the danger. `Stack` extends `Vector`, only to reuse its code. So a `Stack` also has the methods of `Vector`, and you can insert an element in the middle of a stack.

```java run
Stack<String> plates = new Stack<>();
plates.push("first");
plates.push("second");
// a stack should never allow this
plates.add(0, "sneaked in at the bottom");

System.out.println(plates);
```
```out
[sneaked in at the bottom, first, second]
```

With composition, you hold a list inside and offer only `push` and `pop`.

```java run
class PlateStack {
    // has a list
    private final List<String> plates = new ArrayList<>();

    void push(String plate) {
        plates.add(plate);
    }

    String pop() {
        return plates.remove(plates.size() - 1);
    }
}

PlateStack stack = new PlateStack();
stack.push("first");
stack.push("second");

System.out.println(stack.pop());
```
```out
second
```

## SOLID, with the mistake each rule prevents

**S: Single responsibility.** A class has one reason to change. An `Invoice` class that calculates the total, prints it and saves it to the database has three reasons. Split it into three.

**O: Open for extension, closed for modification.** You add a new behaviour by writing a new class, not by editing an old one. This is what polymorphism gave you with `Payment`.

**L: Liskov substitution.** A child must work everywhere its parent works. The famous wrong example is `Square extends Rectangle`. Code that sets the width to 5 and the height to 4 expects an area of 20. A square changes both sides together, so the area is 16, and the caller gets a surprise.

**I: Interface segregation.** Many small interfaces are better than one big one. If `Worker` has `work()` and `eat()`, a robot must write an empty `eat()`. Split it into `Workable` and `Eatable`.

**D: Dependency inversion.** Depend on an interface, not on a concrete class. `OrderService` should need a `MessageSender`, not an `EmailSender`. Then you can swap it and test it. Spring’s dependency injection is built on this rule.

::dia 360x178 Without the rule OrderService depends on EmailSender, with the rule both depend on the MessageSender interface | The D in SOLID: the arrow of the detail turns round and points at the promise.
text 90 18 | Before | m
box 10 30 160 40 | OrderService
box 10 120 160 40 | EmailSender | | no
arrow 90 70 90 117
text 270 18 | After | m
box 190 30 160 40 | OrderService
box 190 76 160 34 | MessageSender | | on
box 190 134 160 34 | EmailSender
arrow 270 70 270 75
arrow 270 134 270 113
::

## Coupling and cohesion

- **Coupling** is how much classes depend on each other. You want it **low**.
- **Cohesion** is how well the parts of one class belong together. You want it **high**.

SOLID, composition and interfaces all serve this one goal: low coupling, high cohesion.

## Three patterns worth knowing

A design pattern is a known solution for a problem that comes back again and again.

**Singleton: only one object.** The constructor is private, and one method gives everybody the same object.

```java run
class Settings {
    private static final Settings INSTANCE = new Settings();

    private Settings() {
    }

    static Settings getInstance() {
        return INSTANCE;
    }
}

System.out.println(Settings.getInstance() == Settings.getInstance());
```
```out
true
```

The JVM creates `INSTANCE` once, when the class is used for the first time, so this version is safe with many threads.

**Factory: one place that decides which class to create.** The caller says what it needs and gets back the interface type. When a new type appears, only the factory changes.

**Strategy: an algorithm you can swap.** The class holds an interface and calls it. Which class is behind it can change. `EventPublisher` with Kafka or in memory is exactly this.

::mine
Three real design decisions:

- **Dependency inversion:** the services depend on the interfaces in the package `contracts`, not on Redis or Kafka classes.
- **Strategy:** `EventPublisher`, `UrlCache` and `RateLimiter` each have more than one version, and settings choose between them.
- **Singleton:** Spring creates one object of each service by default. `SnowflakeIdGenerator` depends on that, because two generators with the same node number could give the same ID.
::

::care
Don’t say “I know all 23 design patterns”. The next question will be about the one you don’t know. Name two or three that you really used, and say which problem each one solved.
::

::try Which rule is broken?
Name the SOLID rule for each case, and say how you’d repair it.

1. `UserService` saves users, sends mails and creates PDF files.
2. For each new payment type, someone adds another `else if` in `PaymentService`.
3. `Penguin extends Bird`, and its `fly()` throws an exception.
4. The interface `Machine` has `print()`, `scan()` and `fax()`. A simple printer writes two empty methods.
5. `ReportService` contains the line `new MySqlDatabase()`.
---
1. **Single responsibility.** Split it into three classes.
2. **Open-closed.** Make a `Payment` interface, and write one new class for each type.
3. **Liskov substitution.** Code that works with a `Bird` breaks with a penguin. Put `fly()` into its own interface `CanFly`.
4. **Interface segregation.** Make three small interfaces.
5. **Dependency inversion.** Ask for a `Database` interface in the constructor.
::

::recap
- “Has a” is composition, and it’s usually safer than inheritance.
- Low coupling and high cohesion are the goal.
- SOLID: one job, extend without editing, children keep promises, small interfaces, depend on interfaces.
- Singleton: one object. Factory: one place that creates. Strategy: an algorithm you can swap.
::

? j58* What is composition, and why is it often better than inheritance?
= Composition means a class has another object and uses it, instead of extending it. It’s more flexible, because the inner object is hidden and can be swapped.
With inheritance, the child gets everything that the parent offers, wanted or not, and the relationship is fixed when I compile. If the parent changes, the child may break.

With composition, my class holds another object in a private field and offers only the methods I choose. I can also swap the inner object, for example for a test.

Java’s `Stack` is a known mistake. It extends `Vector`, so I can insert an element in the middle of a stack. If `Stack` had a list inside, only `push` and `pop` would be possible.

My rule: if “is a” is always true, inheritance is fine. If the relationship is “has a”, or I only want to reuse code, I use composition.
+ What is the difference between aggregation and composition? :: In composition the part can’t live without the whole, like the rooms of a house. In aggregation it can, like the players of a team.
~ has a, flexible, private field, swap
% 60

? j59 What are the SOLID principles?
= Five design rules: single responsibility, open-closed, Liskov substitution, interface segregation and dependency inversion. Together they make code easier to change.
- **Single responsibility:** a class has one reason to change. Calculating an invoice and printing it are two jobs, so they are two classes.
- **Open-closed:** open for extension, closed for modification. I add a new payment type as a new class and don’t edit the old ones.
- **Liskov substitution:** a child must work wherever the parent works. A square that extends rectangle breaks this, because setting the width also changes the height.
- **Interface segregation:** small interfaces are better than one big one, so that no class has to write empty methods.
- **Dependency inversion:** depend on an interface, not on a concrete class.

I use the last one most. In my project, the services depend on the interfaces `UrlCache` and `EventPublisher`. The Redis and Kafka classes are details behind them, so I can run the app without Kafka just by changing a setting.
+ Which one do people break most often? :: Single responsibility. A service class slowly collects jobs until nobody dares to change it.
~ single responsibility, open, closed, substitute, interface, dependency
% 90

? j60 What is the singleton pattern? How do you write it?
= A singleton is a class that has only one object in the whole program. The constructor is private, and a static method returns the one object.
I use a singleton for something that must exist only once, such as shared settings.

I make the constructor private, so nobody outside can call `new`. I keep the one object in a `private static final` field, and a static method `getInstance()` returns it. The JVM creates it once, when the class is first used, so this simple version is already safe with many threads.

There is a lazy version, which creates the object only at the first call. Then two threads could both see “no object yet” and create two. That version needs double-checked locking with a `volatile` field. An `enum` with one value is the shortest safe way.

In Spring I don’t write this by hand. Spring’s beans are singletons by default, which means one object for each application context.
+ What are the disadvantages? :: It is global state, so it hides dependencies and makes tests harder. Dependency injection is usually cleaner.
~ private constructor, static, one object, thread-safe
% 70

? j61 What do coupling and cohesion mean?
= Coupling is how much one class depends on others, and it should be low. Cohesion is how well the parts of one class belong together, and it should be high.
If coupling is high, a change in one class forces changes in many others. I lower it by using interfaces and private fields.

If cohesion is low, a class does many unrelated jobs, and its name becomes something like `Utils` or `Manager`. I raise it by splitting the class, so that each one has a single purpose.

An example from my project: the redirect code doesn’t know Kafka. It calls `EventPublisher`. That is low coupling. `Base58` only turns numbers into text and back. That is high cohesion.
~ depend, low, belong together, high
% 45

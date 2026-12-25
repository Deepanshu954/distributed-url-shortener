> Abstraction means showing what something does and hiding how it does it. In Java we use interfaces and abstract classes for this. The caller depends on the idea, not on the details, so the details can change.

## You already use it every day

When you brake a car, you press a pedal. You don’t think about brake fluid and discs. The pedal is the **what**. The machinery is the **how**. A new car may use a completely different braking system, and you can still drive it, because the pedal stayed the same.

In code the pedal is a method name, and the driver is the class that calls it.

```java run
interface MessageSender {
    void send(String text);
}

class EmailSender implements MessageSender {
    public void send(String text) {
        System.out.println("Email: " + text);
    }
}

class SmsSender implements MessageSender {
    public void send(String text) {
        System.out.println("SMS: " + text);
    }
}

class OrderService {
    private final MessageSender sender;

    OrderService(MessageSender sender) {
        this.sender = sender;
    }

    void placeOrder(String item) {
        sender.send("Order placed for " + item);
    }
}

new OrderService(new EmailSender()).placeOrder("a book");
new OrderService(new SmsSender()).placeOrder("a pen");
```
```out
Email: Order placed for a book
SMS: Order placed for a pen
```

`OrderService` knows one thing: a `MessageSender` can send text. It doesn’t know whether that is email or SMS. So you can add WhatsApp tomorrow, and `OrderService` doesn’t change by a single line. In tests you can pass a fake sender that sends nothing.

::dia 360x214 OrderService depends on the MessageSender interface, and EmailSender and SmsSender implement it | The service points at the idea. The details point at the idea too.
box 104 8 152 42 | OrderService
arrow 180 50 180 80 | uses
box 84 82 192 46 | MessageSender | interface: send(text) | on
arrow 90 168 140 131
arrow 270 168 220 131
box 14 170 152 38 | EmailSender
box 194 170 152 38 | SmsSender
::

## The two tools: interface and abstract class

An **interface** is a contract. It lists what a class promises to do. An **abstract class** is an unfinished class. It has some working code and some methods that the child must complete.

```java run
abstract class Report {
    private final String title;

    // yes, it can have a constructor
    Report(String title) {
        this.title = title;
    }

    // the shared steps, written once
    final void print() {
        System.out.println("== " + title + " ==");
        System.out.println(body());
    }

    // the part each child must write
    protected abstract String body();
}

class SalesReport extends Report {
    SalesReport() {
        super("Sales");
    }

    @Override
    protected String body() {
        return "42 orders today";
    }
}

new SalesReport().print();
```
```out
== Sales ==
42 orders today
```

You can’t write `new Report("x")`, because the class is unfinished. You can only create a child that completes it.

| | Abstract class | Interface |
|---|---|---|
| Purpose | Share code between close relatives | Promise a behaviour |
| Fields | Normal fields with state | Only constants (`public static final`) |
| Constructor | Yes | No |
| Methods | Abstract and normal | Abstract. Since Java 8 also `default` and `static`, since Java 9 also `private` |
| How many can a class have? | Extends one | Implements many |
| Relationship | “is a”: a sales report *is a* report | “can do”: a robot *can* send messages |

### How to choose

Ask one question: **do I want to share code, or only a promise?** If the classes are closely related and share fields and steps, use an abstract class. If unrelated classes must offer the same behaviour, use an interface. When unsure, start with an interface, because a class can implement many of them and still extend something else.

### Why interfaces got default methods

Before Java 8, adding a method to an interface broke every class that implemented it. A `default` method has a body, so old classes keep working. Java itself needed this to add `forEach` and `stream` to collections that people had already written.

::mine
My project has a package named `contracts`. It holds four interfaces: `RateLimiter`, `UrlCache`, `EventPublisher` and `ShardRouter`. The rate-limit filter only calls `check(key, limiterName)`. One class behind it uses Redis, one uses local memory, and a third allows everything when rate limiting is switched off in the settings.

`ShardRouter` also has a real `default` method. `executeReadPrimary()` simply calls `executeWrite()`, because the primary database is where writes go. Classes that need something else can override it.
::

::care
Don’t mix up abstraction and encapsulation. **Abstraction** hides complexity, and you design it by choosing which methods to offer. **Encapsulation** hides data, and you do it by making fields private. Abstraction is about the outside view. Encapsulation is about protecting the inside.
::

::try Interface or abstract class?
Decide for each case, and give the reason in one sentence.

1. A bird, an aeroplane and a drone can all fly.
2. A savings account and a current account share the balance and the code for deposits.
3. All reports print the same header and footer, but each one has its own middle part.
4. Your class already extends `Employee` and should now also be sortable.
5. You want to be able to replace the email sender by a fake one in tests.
---
1. **Interface.** They have nothing in common except an ability.
2. **Abstract class.** Close relatives share a field and code.
3. **Abstract class.** The shared steps are written once, and the child fills in one part.
4. **Interface.** A class can extend only one class, but it can implement many interfaces. Here it’s `Comparable`.
5. **Interface.** The caller needs only the promise “it can send”.
::

::recap
- Abstraction shows what and hides how.
- An interface is a promise. An abstract class is an unfinished class with shared code.
- A class extends one abstract class, but implements many interfaces.
- An abstract class can have a constructor and normal fields.
- `default` methods let an interface grow without breaking old classes.
::

? j03* What is abstraction?
= Abstraction is showing only what something does and hiding how it does it. In Java we do it with interfaces and abstract classes.
Abstraction means that the caller sees a simple operation and not the details behind it. When I press the brake in a car, I don’t need to know how the braking system works. If the system changes, I still press the same pedal.

In Java I use an interface or an abstract class for this. Suppose `OrderService` needs to notify a customer. It depends on an interface `MessageSender` with one method, `send()`. `EmailSender` and `SmsSender` implement it. `OrderService` doesn’t know which one it has, so I can add WhatsApp later without changing it.

In my project, the filter calls `RateLimiter.check()`. It doesn’t know whether the counter is in Redis or in local memory. I can even switch rate limiting off with one setting, and then a version that allows every request takes its place.

So the benefits are three: simpler calling code, freedom to change the details, and easy testing.
+ How is it different from encapsulation? :: Abstraction hides complexity by offering a simple method. Encapsulation hides data by making fields private. One is about the outside view, and the other protects the inside.
+ Can you have abstraction without an interface? :: Yes. Any well-named method is a small abstraction. Interfaces and abstract classes make it a formal contract.
~ what, how, interface, abstract class, contract
% 75

? j07* What is the difference between an abstract class and an interface?
= An abstract class can have state, constructors and finished methods, and a class can extend only one. An interface is a contract, and a class can implement many.
An abstract class is a partly finished class. It can have normal fields, a constructor, finished methods and abstract methods. I use it when closely related classes share code. For example, an abstract `Report` prints the title and calls `body()`, and each child writes only its own `body()`.

An interface is a promise of behaviour. It has no constructor and no normal fields, only constants. Before Java 8 it had only abstract methods. Since Java 8 it can also have `default` and `static` methods.

The biggest practical difference is that a class can extend only one class but implement many interfaces. So I choose like this: if I want to share **code** among relatives, I use an abstract class. If I want unrelated classes to offer the same **behaviour**, I use an interface.

In my project I mostly use interfaces. `UrlCache` is implemented by a Redis version and by a version that caches nothing. They share a promise, but no code.
+ Now that interfaces have default methods, why do we need abstract classes? :: Because an interface still can’t have instance fields or a constructor. If the shared code needs state, I need an abstract class.
+ Can an interface extend another interface? :: Yes, and it can extend more than one.
+ Can an abstract class have no abstract methods? :: Yes. Then `abstract` only means that nobody can create it directly.
~ state, constructor, extends one, implements many, default methods
% 90

? j08 Can an abstract class have a constructor?
= Yes. You can’t create the abstract class directly, but its constructor runs when a child object is created, to set up the shared fields.
It sounds strange, because we can’t write `new Report()`. But a child object contains the fields of its parent, and someone must fill them. That is the job of the abstract class’s constructor.

When I write `new SalesReport()`, the child’s constructor first calls `super("Sales")`. That runs the constructor of `Report`, which sets the title. After that, the rest of the child’s constructor runs. So constructors run from parent to child.
+ Can the constructor be private? :: It can, but then only classes nested inside it could extend it. Normally it’s `protected` or default.
~ super, shared fields, parent first
% 40

? j54 What is a default method, and why was it added?
= A default method is a method with a body inside an interface. Java 8 added it so that an interface can get new methods without breaking the classes that already implement it.
Before Java 8, an interface had only abstract methods. If you added one, every class that implemented the interface stopped compiling. For a library like the Java collections, that would break programs all over the world.

A `default` method has a body, so existing classes simply inherit it. They can also override it. That is how Java added `forEach()` to `Iterable`, and `stream()` to `Collection`.

There is one catch. If a class implements two interfaces that have the same default method, Java doesn’t guess. The class must override the method. Inside, it can choose one with `FirstInterface.super.method()`.

In my project, `ShardRouter` has the default method `executeReadPrimary()`, which calls `executeWrite()`.
~ body, Java 8, existing classes, override
% 60

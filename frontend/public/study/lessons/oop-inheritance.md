> Inheritance means a class takes the fields and methods of another class, and can add new ones or change the old ones. In Java we write `extends`. It should model an “is a” relationship: a car is a vehicle.

## Why it exists

Suppose you have `Car`, `Bike` and `Truck`. All three have a registration number, a speed and a method to brake. Without inheritance you write the same code three times, and you fix the same bug three times.

With inheritance you write the common part once, in a **parent class** (also called superclass or base class). Each **child class** (subclass) receives it and adds only what is special.

```java run
class Vehicle {
    protected final String number;
    private int speed = 40;

    Vehicle(String number) {
        this.number = number;
        System.out.println("Vehicle part ready");
    }

    void brake() {
        speed -= 10;
        System.out.println(number + " slows to " + speed);
    }
}

class Truck extends Vehicle {
    private final int loadInTonnes;

    Truck(String number, int loadInTonnes) {
        // must be the first line
        super(number);
        this.loadInTonnes = loadInTonnes;
        System.out.println("Truck part ready");
    }

    @Override
    void brake() {
        System.out.println("Heavy load: " + loadInTonnes + " tonnes");
        // reuse the parent's version
        super.brake();
    }
}

Truck truck = new Truck("UP16 1234", 9);
truck.brake();
```
```out
Vehicle part ready
Truck part ready
Heavy load: 9 tonnes
UP16 1234 slows to 30
```

Read the output slowly. It shows two rules that interviewers ask about.

1. **Constructors run from parent to child.** The vehicle part must exist before the truck part can use it.
2. **`super.brake()` runs the parent’s version.** The child adds something and reuses the rest.

::dia 360x210 A Truck object contains the Vehicle part with number and speed, and its own part with the load | One object on the heap. The parent’s fields are inside it, even the private ones.
group 40 6 280 196 | one Truck object
box 60 38 240 66 | from Vehicle | number, speed (speed is private)
box 60 118 240 66 | added by Truck | loadInTonnes;brake() is replaced | on
::

## What is inherited, and what is not

| Member of the parent | Does the child get it? |
|---|---|
| `public` and `protected` methods and fields | Yes, and it can use them directly |
| `private` fields | They exist inside the object, but the child’s code can’t touch them. It uses the parent’s methods |
| Constructors | No. The child calls one with `super(...)` |
| `static` methods | Can be called through the child, but they can’t be overridden |
| `final` methods | Yes, but the child can’t change them |

If you don’t write `super(...)`, Java adds `super()` for you. If the parent has no constructor without parameters, the program doesn’t compile. This is a popular “what is wrong here?” question.

## Types of inheritance

- **Single:** one child, one parent. `Truck extends Vehicle`.
- **Multilevel:** a chain. `Truck` extends `Vehicle`, which extends `Machine`.
- **Hierarchical:** many children of one parent. `Car` and `Truck` both extend `Vehicle`.
- **Multiple:** one child with two parent classes. **Java doesn’t allow this with classes.** It allows it with interfaces.

### Why not two parents? The diamond problem

Imagine that `Printer` and `Scanner` both extend `Machine` and both change `start()`. Now `Copier` wants to extend both. When you call `copier.start()`, which version should run? The compiler can’t know.

::dia 360x208 Copier inherits start from both Printer and Scanner, which both come from Machine | The lines form a diamond. Java avoids the question by allowing only one parent class.
box 118 6 124 40 | Machine | start()
box 14 84 134 42 | Printer | its own start()
box 212 84 134 42 | Scanner | its own start()
box 118 162 124 40 | Copier | start() = ? | no
arrow 80 84 136 49
arrow 280 84 224 49
arrow 146 162 90 129 | | no
arrow 214 162 270 129 | | no
::

With interfaces the problem is smaller, because an interface has no state. If two interfaces bring the same `default` method, Java refuses to compile until your class writes its own version.

```java run
interface Printer {
    default String start() {
        return "printer ready";
    }
}

interface Scanner {
    default String start() {
        return "scanner ready";
    }
}

class Copier implements Printer, Scanner {
    @Override
    public String start() {
        return Printer.super.start() + " and " + Scanner.super.start();
    }
}

System.out.println(new Copier().start());
```
```out
printer ready and scanner ready
```

## When not to use it

Use inheritance only when “is a” is really true, for the whole life of the object. A car **is a** vehicle: good. A car **has an** engine: that isn’t inheritance. Give the car a field of type `Engine`. That is called **composition**.

Inheritance also ties the child tightly to the parent. If someone changes the parent, all children may break. That is why experienced developers say “prefer composition over inheritance”. You’ll see it in the lesson on design rules.

::mine
`RateLimitFilter extends OncePerRequestFilter`. Spring’s parent class makes sure that the filter runs only once for each request. I wrote only the part that is special: the check of the limit.

There is a multilevel chain as well. `ClockMovedBackwardsException` extends `InfraUnavailableException`, which extends `RuntimeException`. So a handler that catches the middle type also catches the clock error, and both become a 503 answer.
::

::care
“Inheritance is for code reuse” is only half right. If you want only reuse, composition is safer. Say: inheritance is for an “is a” relationship, and it gives reuse and polymorphism as a result.
::

::try In which order?
What does this print? Follow the calls with your finger.

```java
class Machine {
    Machine() {
        System.out.print("machine ");
    }
}

class Printer extends Machine {
    Printer() {
        System.out.print("printer ");
    }

    Printer(String brand) {
        this();
        System.out.print(brand + " ");
    }
}

class ColourPrinter extends Printer {
    ColourPrinter() {
        super("HP");
        System.out.print("colour");
    }
}

new ColourPrinter();
```
---
**machine printer HP colour**

1. `new ColourPrinter()` first calls `super("HP")`.
2. That constructor first calls `this()`, the one without parameters.
3. That one has no `super(...)`, so Java adds `super()`. It goes up to `Machine` and prints “machine”.
4. Then everything finishes on the way back: “printer”, “HP”, “colour”.

The rule: first go up to the very top, and then print on the way down.
::

::recap
- `extends` gives a class the fields and methods of its parent.
- Constructors run from parent to child, through `super(...)`.
- Private fields are inside the object, but only the parent’s code can use them.
- Java allows one parent class and many interfaces, because of the diamond problem.
- “Is a” means inheritance. “Has a” means composition.
::

? j04* What is inheritance?
= Inheritance lets a class take the fields and methods of another class and add or change behaviour. It models an “is a” relationship, and in Java we write `extends`.
Inheritance means that a child class gets the fields and methods of a parent class. The child can use them, add its own, and override methods to change them.

For example, `Truck` extends `Vehicle`. The number and the braking code are written once in `Vehicle`. `Truck` adds a load, and it overrides `brake()` to do something extra before it calls `super.brake()`.

There are two benefits. Common code is written once, and I can use polymorphism: a method that accepts a `Vehicle` also accepts a `Truck`.

I use it only when “is a” is really true. If the relationship is “has a”, such as a car and its engine, I use composition.

In my project, `RateLimitFilter` extends Spring’s `OncePerRequestFilter`. The parent makes sure that it runs once per request, and I wrote only the limit check.
+ Are private members inherited? :: They exist inside the child object, but the child’s code can’t access them directly. It must use the parent’s public or protected methods.
+ Are constructors inherited? :: No. The child calls the parent’s constructor with `super(...)`, and the parent’s part is built first.
+ How do you stop a class from being extended? :: Mark it `final`, as `String` is.
~ extends, is a, parent, child, super, override
% 75

? j09* Why can’t a class extend two classes in Java?
= Because of the diamond problem. If both parents have the same method, Java couldn’t know which one the child should get. So a class has one parent, but it can implement many interfaces.
Suppose `Printer` and `Scanner` are classes, and both have a method `start()`. If `Copier` could extend both, then `copier.start()` would be unclear. It gets worse with fields, because the object might contain the data of a common parent twice. This is called the diamond problem, because the drawing of the classes looks like a diamond.

C++ allows it and gives special rules to handle it. Java’s designers chose a simpler language, so a class can extend only one class.

We still get the useful part through interfaces. A class can implement many of them. Since Java 8 interfaces can have default methods, so two interfaces can bring the same method. Then Java doesn’t guess. The class must override it, and it can call one of them with `Printer.super.start()`.
+ So does Java support multiple inheritance? :: Not of classes. It supports multiple inheritance of type, through interfaces.
~ diamond problem, ambiguity, interfaces, default method
% 60

? j12 What do constructor, this and super mean?
= A constructor sets up a new object. `this` is the current object, and `super` refers to the parent’s part of it.
A **constructor** has the same name as the class and no return type. It runs once, when `new` creates the object, and it puts the fields into a valid state. If I write no constructor, Java adds an empty one without parameters. As soon as I write one myself, Java stops adding it.

**`this`** means the current object. I use it when a parameter has the same name as a field: `this.name = name`. I can also call another constructor of the same class with `this(...)`.

**`super`** means the parent part. `super(...)` calls the parent’s constructor, and `super.method()` calls the parent’s version of a method I have overridden.

`this(...)` and `super(...)` must each be the first statement in a constructor, so I can use only one of them. (Java 25 relaxes this a little, but interviewers expect the classic rule.) In my project, `SnowflakeIdGenerator` has several constructors, and they pass the work on with `this(...)`, so the fields are set in one place only.
+ Can a constructor be private? :: Yes. The singleton pattern uses it, so that nobody outside can create a second object.
+ Can a constructor be overridden? :: No, because it isn’t inherited. It can be overloaded.
~ new, no return type, current object, parent
% 60

? j55 What are the types of inheritance, and which does Java support?
= Single, multilevel, hierarchical, multiple and hybrid. Java supports the first three with classes. Multiple inheritance works only with interfaces.
- **Single:** `Truck extends Vehicle`.
- **Multilevel:** a chain, such as `Truck` → `Vehicle` → `Machine`.
- **Hierarchical:** several children of one parent, such as `Car` and `Truck` from `Vehicle`.
- **Multiple:** one class with two parents. Java doesn’t allow it with classes because of the diamond problem.
- **Hybrid:** a mix of these. In Java it’s possible only when the multiple part uses interfaces.

My project has a multilevel example. `ClockMovedBackwardsException` extends `InfraUnavailableException`, which extends `RuntimeException`.
~ single, multilevel, hierarchical, multiple
% 40

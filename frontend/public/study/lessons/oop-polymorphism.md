> Polymorphism means “many forms”: the same method call does different things, depending on the object that receives it. Overloading is decided by the compiler, before the program runs. Overriding is decided at run time, from the real type of the object.

## Why it exists

Without polymorphism, code that handles many types becomes a long chain of `if`.

```java
if (type.equals("card")) {
    chargeCard();
} else if (type.equals("upi")) {
    sendUpiRequest();
// and so on, forever
} else if (type.equals("wallet")) {
    useWallet();
}
```

Each new type means that you open old, working code and change it. With polymorphism the chain disappears. You write `payment.pay()`, and the object itself knows what to do. A new type is a new class, and the old code stays closed.

## The two kinds

| | Overloading | Overriding |
|---|---|---|
| What is it? | Same method name, different parameters | A child gives its own version of the parent’s method |
| Where? | Usually in the same class | In parent and child |
| Parameters | Must be different | Must be the same |
| Who decides? | The compiler, from the types of the arguments | The JVM, from the real object |
| Other names | Compile-time or static polymorphism | Run-time or dynamic polymorphism |

### Overloading

```java run
class Printer {
    void print(int number) {
        System.out.println("whole number " + number);
    }

    void print(double number) {
        System.out.println("decimal " + number);
    }

    void print(String text, int times) {
        System.out.println(text.repeat(times));
    }
}

Printer printer = new Printer();
printer.print(5);
printer.print(5.0);
printer.print("ab", 3);
```
```out
whole number 5
decimal 5.0
ababab
```

The compiler looks at the arguments and picks the method. Only the parameters count. Two methods that differ **only in return type** don’t compile, because a call like `print(5);` wouldn’t say which one you want.

### Overriding

```java run
class Animal {
    void sound() {
        System.out.println("some sound");
    }
}

class Dog extends Animal {
    @Override
    void sound() {
        System.out.println("Bark");
    }

    void fetch() {
        System.out.println("Got the ball");
    }
}

// the variable says Animal, the object is a Dog
Animal pet = new Dog();
pet.sound();

// does not compile: Animal has no fetch()
// pet.fetch();

if (pet instanceof Dog dog) {
    dog.fetch();
}
```
```out
Bark
Got the ball
```

This small program holds the most important idea of the lesson. There are **two types** in the line `Animal pet = new Dog();`.

- The type of the **variable** is `Animal`. The compiler uses it to decide *what you may call*. That is why `pet.fetch()` doesn’t compile.
- The type of the **object** is `Dog`. The JVM uses it at run time to decide *which version runs*. That is why `sound()` prints “Bark”.

::dia 360x206 The compiler checks the variable type Animal, then at run time the JVM follows the reference to the Dog object and runs its sound method | First the compiler checks that the call is allowed. Then the object decides what runs.
box 8 14 140 52 | Compiler | sees: Animal pet
box 186 14 166 52 | sound() in Animal? | yes, so it compiles | ok
arrow 148 40 183 40
box 8 128 140 52 | JVM, running | sees: a Dog object
box 186 128 166 52 | Dog’s sound() | prints Bark | on
arrow 148 154 183 154
arrow 276 66 276 124 | later
::

Choosing the method from the real object is called **dynamic method dispatch**. Treating a `Dog` as an `Animal` is called **upcasting**, and it’s always safe. Going back to `Dog` is **downcasting**. It can fail with a `ClassCastException`, so check with `instanceof` first.

## The rules of overriding

- Same name and same parameters.
- The return type is the same, or a subclass of it.
- Access can’t become narrower. A `public` method can’t become `private` in the child.
- It can’t throw new or wider checked exceptions.
- Write `@Override`. If you make a spelling mistake, the compiler tells you. Without it, you have silently written a new method.

### What can’t be overridden

- **`static` methods.** They belong to the class, not to an object. The same method in the child only *hides* the parent’s one.
- **`private` methods.** The child doesn’t see them.
- **`final` methods.** That is the purpose of `final`.
- **Constructors.** They aren’t inherited.

And one more surprise: **fields are never polymorphic**. Java picks a field from the type of the variable, not from the object. Try it.

::use o06 o05

::mine
`EventPublisher` has two classes behind it. `KafkaEventPublisher` sends clicks to Kafka, and `InProcessEventPublisher` handles them inside the app. The setting `app.kafka.enabled` decides which one Spring injects. The redirect code calls `publishClick(event)` in both cases and never asks which one it has.

There is overloading too. `Base58.encode(value)` and `Base58.encode(value, length)` share a name, and the compiler chooses by the arguments.
::

::care
Students often say “overloading is run time, overriding is compile time”. It’s the other way round. Remember the reason: the compiler can see the parameters, so it settles overloading. It can’t see the real object, so overriding has to wait until the program runs.
::

::recap
- One call, different behaviour, depending on the object.
- Overloading: same name, different parameters, chosen by the compiler.
- Overriding: same signature in the child, chosen by the JVM at run time.
- The variable’s type decides what you may call. The object’s type decides what runs.
- Static, private and final methods can’t be overridden. Fields are not polymorphic.
::

? j05* What is polymorphism?
= Polymorphism means that the same method call behaves differently, depending on the object. In Java there are two kinds: overloading at compile time and overriding at run time.
The word means “many forms”. I call one method, and the result depends on the object that receives the call.

The more important kind is run-time polymorphism, through overriding. Suppose `CardPayment` and `UpiPayment` both extend `Payment` and override `pay()`. I can keep them in a `List<Payment>` and call `payment.pay()` in a loop. For each object the JVM looks at its real type and runs the right version. This is called dynamic method dispatch.

The other kind is overloading. Several methods have the same name but different parameters, and the compiler picks one from the arguments.

The benefit is that I can add a new type without changing old code. If a wallet payment is needed, I write one new class, and the loop stays the same.

In my project, the redirect code calls `EventPublisher.publishClick()`. It can be the Kafka version or the in-memory version, and a setting decides that. The calling code never changes.
+ What is dynamic method dispatch? :: It’s the way the JVM chooses an overridden method at run time, from the real type of the object and not from the type of the variable.
+ What is upcasting? :: Storing a child object in a parent variable, such as `Animal pet = new Dog()`. It’s always safe and needs no cast.
~ many forms, overriding, run time, compile time, dynamic method dispatch
% 75

? j06* What is the difference between overloading and overriding?
= Overloading is the same method name with different parameters, chosen by the compiler. Overriding is a child class giving its own version of a parent method with the same signature, chosen at run time.
**Overloading** happens usually in one class. The name is the same, but the number, type or order of the parameters is different. The compiler decides which one to call by looking at the arguments. The return type alone isn’t enough to overload.

**Overriding** needs inheritance. The child writes a method with the same name and the same parameters as the parent, and changes the behaviour. The JVM decides at run time, from the real object.

Overriding has more rules. The access can’t be narrower, the return type must be the same or a subclass, and the method can’t throw wider checked exceptions. I always write `@Override`, so that the compiler catches a spelling mistake.

From my project: `Base58.encode(value)` and `encode(value, length)` are overloaded. `RateLimitFilter` overrides a method of Spring’s `OncePerRequestFilter`.
+ Can you overload the main method? :: Yes, but the JVM starts the one with `String[] args`. The others are ordinary methods.
+ Can the return type be different when you override? :: Yes, if it is a subclass of the original one. That is called a covariant return type.
~ parameters, signature, compiler, run time, @Override
% 75

? j56* Can you override a static, private or final method?
= No. Static methods belong to the class, private methods aren’t visible to the child, and final methods are closed on purpose.
**Static:** a static method belongs to the class, so there is no object whose type could decide. If the child has the same static method, it *hides* the parent’s one. Which one runs depends on the type of the variable or class name I use, and the compiler decides it.

**Private:** the child can’t see a private method. If I write a method with the same name, it’s simply a new method.

**Final:** the word exists to stop overriding. The compiler gives an error.

Constructors can’t be overridden either, because they aren’t inherited.

If I put `@Override` on any of these, the compiler refuses. That is one more reason to always write it.
+ What is method hiding? :: When a child declares a static method with the same signature as the parent’s static method. The call is chosen by the type of the reference, not by the object.
~ belongs to the class, hiding, not visible, final
% 50

? j57 What is the difference between upcasting and downcasting?
= Upcasting stores a child object in a parent variable and is always safe. Downcasting goes back to the child type and can fail at run time, so I check with `instanceof` first.
`Animal pet = new Dog();` is upcasting. Every dog is an animal, so Java does it without a cast. After that, I can call only the methods of `Animal`, but an overridden method still runs the `Dog` version.

To call `fetch()`, which only `Dog` has, I need the `Dog` type again: `Dog dog = (Dog) pet;`. That is downcasting. If the object is really a `Cat`, the program throws a `ClassCastException`.

So I check first. In modern Java one line does both: `if (pet instanceof Dog dog) { dog.fetch(); }`.

If I need many downcasts, my design is probably wrong. The method should be in the parent and overridden in the children.
~ parent variable, safe, ClassCastException, instanceof
% 50

> `static` means that something belongs to the class and not to one object. `final` means that it can’t be changed again. `this` is the current object, and `super` is its parent part. These four words appear in almost every Java interview.

## static: one for all

Every student has an own name. But the number of all students is not a property of one student. It belongs to the class.

```java run
class Student {
    // one for the whole class
    static int count = 0;
    final String name;               // one for each object

    Student(String name) {
        this.name = name;
        count++;
    }

    static String report() {
        return count + " students";
    }
}

new Student("Asha");
new Student("Ravi");

System.out.println(Student.report());
```
```out
2 students
```

::dia 360x176 The class Student holds count 2 once. Two objects each hold their own name | One count, two names.
box 100 8 160 50 | class Student | static count = 2 | on
box 20 116 140 48 | object | name = Asha
box 200 116 140 48 | object | name = Ravi
arrow 90 116 142 61
arrow 270 116 218 61
::

You call a static method with the class name, `Student.report()`, and no object is needed. That’s why a static method **can’t use instance fields**. If it said `name`, whose name should that be? There is no `this` inside a static method.

This also answers a classic question: **why is `main` static?** Because the JVM must call it before any object exists.

Other uses of `static`:

- **Constants:** `static final double TAX = 0.18;`
- **Helper methods** that need no state: `Math.max(a, b)`.
- **A static block** runs once, when the class is loaded. Use it for a complicated start value.
- **A static nested class** is a class inside a class that doesn’t need an object of the outer one.

## final: this far and no further

| `final` on | Meaning |
|---|---|
| A variable | It gets a value once. No second assignment |
| A method | A child class can’t override it |
| A class | Nobody can extend it. `String` is the famous example |

There is a trap with objects. `final` fixes the **reference**, not the object.

```java run
final List<String> names = new ArrayList<>();
names.add("Asha");
names.add("Ravi");

System.out.println(names);

// this line would not compile
// names = new ArrayList<>();
```
```out
[Asha, Ravi]
```

The variable must keep pointing to this list. But the list itself can change. If the content must not change either, use `List.of(...)`.

## final, finally, finalize

They sound alike and have nothing to do with each other. Interviewers love this question because it’s quick.

| Word | What it is | Example |
|---|---|---|
| `final` | A keyword that forbids change | `final int MAX = 10;` |
| `finally` | A block that runs after `try`, with or without an exception | Closing a file |
| `finalize()` | An old method that the garbage collector called before removing an object. Deprecated since Java 9 | Don’t use it |

## this and super

```java run
class Person {
    String name = "person";

    void greet() {
        System.out.println("Hello from Person");
    }
}

class Teacher extends Person {
    String name = "teacher";

    void greet() {
        super.greet();
        System.out.println(this.name + " extends " + super.name);
    }
}

new Teacher().greet();
```
```out
Hello from Person
teacher extends person
```

`this` means “the object I am in”. You need it when a parameter hides a field: `this.name = name`. `super` reaches the parent’s version when the child has its own.

`this(...)` calls another constructor of the same class. `super(...)` calls a constructor of the parent. Each must be the first statement.

## Two small traps with operators

`i++` uses the value first and adds later. `++i` adds first.

::use o08 o10

In `i++ + ++i`, Java goes from left to right. `i++` gives 5, and `i` becomes 6. Then `++i` makes 7 and gives 7. The sum is 12.

::care
“A static method can’t be overridden” is true, and many add “because it’s final”. That’s wrong. The reason is that it belongs to the class, so there is no object whose type could decide.
::

::recap
- `static`: one for the class. No `this` inside a static method.
- `main` is static, because no object exists yet.
- `final` variable: one assignment. The object behind it may still change.
- `final` method: no overriding. `final` class: no child.
- `finally` is a block. `finalize()` is an old, deprecated method.
::

? j11* What does static mean in Java?
= A static member belongs to the class, not to an object. All objects share it, and I can use it without creating one.
A normal field exists once for each object. A static field exists once for the whole class. So if I want to count how many students were created, I use a static counter. Each constructor adds one to the same variable.

A static method is called with the class name, such as `Math.max(3, 5)`. It has no `this`, because no object is involved. So it can’t use instance fields or instance methods directly.

`main` is static for this reason: the JVM starts the program before any object exists.

In my project, the Base58 alphabet is `static final`. There is one copy for the whole program, and nobody can change it.
+ Can a static method be overridden? :: No. A child class can have the same static method, but it only hides the parent’s one.
+ What is a static block? :: Code that runs once, when the class is loaded. In my `Base58` class it fills the table that turns characters back into numbers.
+ Is a static variable thread-safe? :: No. All threads share it, so changing it needs protection.
~ class, shared, no this, main
% 60

? j10* What is the difference between final, finally and finalize?
= `final` forbids change. `finally` is a block that runs after try, with or without an exception. `finalize` was a clean-up method called by the garbage collector, and it’s deprecated.
**final** is a keyword for variables, methods and classes. A final variable can be assigned only once. A final method can’t be overridden. A final class can’t be extended, for example `String`.

**finally** belongs to exception handling. The code in this block runs whether or not an exception happened. I use it to close files or to release a lock. Today, try-with-resources often does this for me.

**finalize()** was a method of `Object`. The garbage collector could call it before it removed an object. But nobody knew when, or if at all. So it was unreliable, and it has been deprecated since Java 9.
+ If a list is final, can I add elements? :: Yes. Final fixes the variable, not the object. I can’t assign a new list, but I can change the existing one.
~ assigned once, overridden, block, deprecated
% 60

? j64 Why is the main method public static void?
= `public` so that the JVM can call it from outside, `static` so that no object is needed, and `void` because it returns nothing to the JVM.
When I start a program, the JVM loads my class and looks for `public static void main(String[] args)`.

- `public`: the JVM is outside my class, so it needs access.
- `static`: at this moment no object exists. If `main` weren’t static, the JVM would first have to create an object, and it wouldn’t know which arguments the constructor needs.
- `void`: the JVM doesn’t use a return value. If I want to give a result code, I call `System.exit(1)`.
- `String[] args`: the words that I write after the program name.

Newer Java versions, from 25 on, also allow a shorter `main` without `public`, `static` and `args`. It was made for beginners.
~ JVM, no object, access, arguments
% 45

> Java code is compiled to bytecode, and the JVM runs that bytecode on any machine. The JVM also manages memory: method calls live on the stack, objects live on the heap, and the garbage collector frees objects that nobody can reach any more.

## From your file to a running program

::dia 360x258 Main.java is compiled by javac into Main.class with bytecode, and a JVM on Windows, Linux or Mac runs it | Write once, run anywhere. The bytecode is the same, only the JVM is different.
box 110 6 140 42 | Main.java | your source code
arrow 180 48 180 76 | javac
box 110 80 140 42 | Main.class | bytecode | on
arrow 140 122 62 158
arrow 180 122 180 158
arrow 220 122 298 158
box 6 162 108 42 | JVM | for Windows
box 126 162 108 42 | JVM | for Linux
box 246 162 108 42 | JVM | for macOS
text 180 232 | each JVM turns bytecode into | m
text 180 250 | machine code for its own computer | m
::

A C++ compiler produces machine code for one kind of computer. `javac` produces **bytecode**, a language for an imaginary machine. Every real computer has a program that plays this machine: the **JVM**. That’s why the same `.class` file runs on Windows and on Linux.

At first the JVM reads the bytecode one instruction at a time and carries it out. This is called interpreting, and it’s slow. So it watches which methods run often, the “hot” ones, and compiles them to machine code while the program is running. This part is the **JIT compiler** (just in time). It explains why a Java server gets faster after some minutes. You can see this in every load test.

### JDK, JRE, JVM

| | What it is | Who needs it |
|---|---|---|
| JVM | The machine that runs bytecode | Everybody, as part of the JRE |
| JRE | JVM plus the standard library | Someone who only runs programs |
| JDK | JRE plus tools: `javac`, debugger, `jar` | You, the developer |

Think of a box in a box: the JDK contains the JRE, and the JRE contains the JVM. Since Java 11 you normally download only the JDK.

## Where things live in memory

Two areas matter in an interview.

- **The stack.** Each thread has its own. Every method call puts a block, a *frame*, on top. It holds the parameters and local variables. When the method returns, its frame disappears at once.
- **The heap.** There is one for the whole program. Every object is here, whoever created it.

```java run
class Student {
    String name;

    Student(String name) {
        this.name = name;
    }
}

// the number itself is on the stack
int marks = 90;
Student student = new Student("Asha");
Student sameOne = student;

sameOne.name = "Neha";
System.out.println(student.name + " " + marks);
```
```out
Neha 90
```

::dia 360x170 The stack frame of main holds marks 90 and two references that point to one Student object on the heap | Two variables, one object.
group 6 6 140 156 | Stack: main
box 18 34 116 34 | marks = 90
box 18 74 116 34 | student
box 18 114 116 34 | sameOne
group 206 6 148 156 | Heap
box 220 68 120 46 | Student | name: Neha | on
arrow 134 91 217 88
arrow 134 131 217 98
::

| | Stack | Heap |
|---|---|---|
| Holds | Local variables, references, method calls | All objects and arrays |
| Belongs to | One thread | All threads together |
| Freed | When the method returns | By the garbage collector |
| When it’s full | `StackOverflowError`, usually endless recursion | `OutOfMemoryError` |

## Java is always pass by value

This question has confused people for thirty years. The rule is simple: **Java copies the value of the variable.** For an `int`, the value is the number. For an object, the value is the **reference**, the address.

So a method can change the object that the address points to. But it can’t make your variable point somewhere else.

```java run
class Student {
    String name = "Asha";
}

static void rename(Student student) {
    // changes the shared object
    student.name = "Ravi";
}

static void replace(Student student) {
    // changes only the local copy
    student = new Student();
    student.name = "Karan";
}

Student student = new Student();
rename(student);
System.out.println(student.name);

replace(student);
System.out.println(student.name);
```
```out
Ravi
Ravi
```

If Java passed by reference, the second line would print Karan.

::use o09

## Garbage collection

In C you must free memory yourself. Forget it, and memory runs out. Free it twice, and the program crashes. In Java the **garbage collector** does this work.

An object is garbage when nobody can **reach** it. The collector starts from the *roots*, such as local variables and static fields, and follows all references. What it can’t reach is removed. So two objects that point only to each other are garbage too.

Most objects die young: a string for one request, a list inside one method. So the heap is split into generations.

- **Young generation:** new objects start here. It’s cleaned often and very quickly.
- **Old generation:** objects that survived several cleanings move here. It’s cleaned rarely, and that takes longer.

You can call `System.gc()`, but it’s only a request. The JVM may ignore it. And there can still be a **memory leak** in Java: if a static list keeps growing, its objects are always reachable, so they are never freed.

::care
Don’t say “objects are passed by reference”. Say: “Java is always pass by value. For objects, the value is a copy of the reference.” This one sentence shows that you understand memory.
::

::recap
- `javac` makes bytecode, the JVM runs it, the JIT compiles hot methods.
- JDK contains JRE contains JVM.
- Stack: one for each thread, local variables. Heap: shared, all objects.
- Pass by value, always. For objects the reference is copied.
- Garbage is what can’t be reached from the roots.
::

? j27* What is the difference between JDK, JRE and JVM?
= The JVM runs bytecode. The JRE is the JVM plus the standard library. The JDK is the JRE plus development tools such as the compiler.
The **JVM**, Java Virtual Machine, is the program that loads and runs bytecode. It also manages memory and collects garbage. There is a different JVM for each operating system, and that is why the same `.class` file can run everywhere.

The **JRE**, Java Runtime Environment, is the JVM together with the standard library, such as the collections and the input and output classes. It is enough to run a program.

The **JDK**, Java Development Kit, adds the tools for developers: the compiler `javac`, the debugger, and `jar`. I need it to write programs.

So the JDK contains the JRE, and the JRE contains the JVM.
+ Is the JVM platform independent? :: No. The bytecode is platform independent. The JVM is written for each platform.
+ What is the JIT compiler? :: A part of the JVM. It compiles methods that run often into machine code while the program is running, so they become faster.
~ bytecode, standard library, compiler, platform independent
% 60

? j43* What is the difference between stack and heap memory?
= The stack holds method calls and local variables, and each thread has its own. The heap holds all objects and is shared by all threads.
When I call a method, the JVM puts a frame on the stack. It holds the parameters and local variables. When the method returns, the frame is removed, so stack memory is very fast and needs no cleaning.

Objects are created on the heap with `new`. A local variable holds only a reference to the object. The object stays on the heap as long as somebody can reach it, even after the method has returned. After that, the garbage collector removes it.

If I call methods without end, for example in a wrong recursion, I get a `StackOverflowError`. If I create too many objects that stay reachable, I get an `OutOfMemoryError`.

Because the heap is shared, two threads can change the same object at the same time. Local variables don’t have this problem.
+ Where are static variables stored? :: They belong to the class, not to an object. In modern JVMs they’re on the heap, together with the object that represents the class.
~ frame, local variables, objects, shared, garbage collector
% 60

? j42* Is Java pass by value or pass by reference?
= Always pass by value. For a primitive the number is copied. For an object the reference is copied, so both variables point to the same object.
When I call a method, Java copies the value of my variable into the parameter.

For an `int`, the copy is the number. If the method changes it, my variable stays the same.

For an object, my variable holds a reference, and the reference is copied. So the method can reach the same object and change its fields, and I’ll see the change. But if the method assigns a new object to its parameter, only its own copy changes. My variable still points to the old object.

A good proof is a swap method. If I write `swap(a, b)` and exchange the two parameters inside, nothing changes outside. With real pass by reference, it would work.
~ copy, value, reference, same object
% 60

? j28* What is garbage collection?
= It’s the automatic freeing of memory. The JVM finds objects that can’t be reached any more and removes them from the heap.
The garbage collector starts from the roots, such as local variables, static fields and running threads. It follows all references from there. Every object it can reach is alive. The rest is garbage and is removed.

It uses the fact that most objects live only for a short time. New objects go into the young generation, which is cleaned often and quickly. Objects that survive several rounds move to the old generation.

I can’t force it. `System.gc()` is only a suggestion.

It also doesn’t protect me from every leak. If I put objects into a static list and never remove them, they stay reachable, and the memory fills up.
+ Which collector does Java use? :: Since Java 9 the default is G1. It splits the heap into regions and tries to keep the pauses short.
+ When is an object ready for collection? :: When no living thread can reach it, for example after I set the last reference to null or the method has ended.
~ reachable, roots, heap, young generation, automatic
% 60

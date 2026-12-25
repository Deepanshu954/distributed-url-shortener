> An exception is an object that says “something went wrong”. It stops the normal flow and travels up through the calling methods until somebody catches it. Checked exceptions must be handled or declared, and the compiler enforces that. Unchecked ones come from RuntimeException.

## Why exceptions exist

In old languages, a function returned a special number for an error, such as −1. The caller had to check it every time, and often forgot. An exception can’t be ignored by accident. If nobody handles it, the program stops and shows where it happened.

```java run
static int parseMarks(String text) {
    return Integer.parseInt(text);
}

try {
    int marks = parseMarks("ninety");
    System.out.println("Marks: " + marks);
} catch (NumberFormatException error) {
    System.out.println("Not a number: " + error.getMessage());
} finally {
    System.out.println("Done checking");
}
```
```out
Not a number: For input string: "ninety"
Done checking
```

Follow the flow. `parseInt` throws. `parseMarks` doesn’t catch it, so the exception goes up to the `try`. The line with “Marks” is skipped. `catch` runs, and then `finally` runs, as always.

## The family tree

::dia 360x282 Throwable has two children: Error and Exception. Under Exception are RuntimeException with unchecked children, and checked ones such as IOException | The question “checked or unchecked?” means: does it come from RuntimeException?
box 120 6 120 36 | Throwable
arrow 150 42 90 68
arrow 210 42 262 68
box 14 72 140 46 | Error | don’t catch | no
box 196 72 140 46 | Exception
text 84 142 | OutOfMemoryError | c
text 84 162 | StackOverflowError | c
arrow 236 118 150 184
arrow 280 118 290 184
box 62 188 150 46 | RuntimeException | unchecked | on
box 226 188 128 46 | IOException | checked | ok
text 118 256 | NullPointerException | c
text 118 274 | IllegalArgument… | c
text 290 256 | SQLException | c
::

- **Error:** the JVM itself has a serious problem, such as no memory. You normally can’t repair this, so don’t catch it.
- **Checked exception:** a problem that can happen even in a perfect program. The file is missing, the network is down. The compiler forces you to think about it: catch it or declare it with `throws`.
- **Unchecked exception:** usually a mistake in the code. You used `null`, or an index that doesn’t exist. The compiler doesn’t force you. The right answer is to fix the code, not to catch it.

## throw and throws

One letter, two very different things.

```java run
static void setAge(int age) throws IOException {
    if (age < 0) {
        throw new IllegalArgumentException("Age can't be negative: " + age);
    }
    if (age > 150) {
        throw new IOException("Can't save this age");
    }
    System.out.println("Age saved: " + age);
}

try {
    setAge(21);
    setAge(-4);
} catch (IllegalArgumentException | IOException error) {
    System.out.println(error.getClass().getSimpleName() + ": " + error.getMessage());
}
```
```out
Age saved: 21
IllegalArgumentException: Age can't be negative: -4
```

| | throw | throws |
|---|---|---|
| What it does | Throws one exception now | Warns that the method may throw |
| Where | Inside the method | In the first line of the method |
| Followed by | An object: `new IOException("…")` | A class name: `IOException` |
| How many | One | Several, separated by commas |

## Does finally always run?

Almost. It runs after a normal end, after an exception, and even when `try` has a `return`.

::use o04

`return 1` first calculates the value. Before the method really ends, `finally` runs. Then the 1 is returned.

It does **not** run if the JVM stops, for example with `System.exit(0)` or a power cut. And never put a `return` into `finally`. It would replace the real result, and it would swallow the exception without a trace.

## Closing things: try-with-resources

Files and database connections must be closed, even after an error. In the old days you did this in `finally`, and it was long and easy to get wrong. Since Java 7 you write the resource in brackets, and Java closes it for you.

```java run
class Door implements AutoCloseable {
    void enter() {
        System.out.println("inside");
        throw new IllegalStateException("something broke");
    }

    @Override
    public void close() {
        System.out.println("door closed");
    }
}

try (Door door = new Door()) {
    door.enter();
} catch (IllegalStateException error) {
    System.out.println("caught: " + error.getMessage());
}
```
```out
inside
door closed
caught: something broke
```

Look at the order. The door is closed **before** the `catch` block runs. This works for every class that implements `AutoCloseable`.

## Your own exceptions

Write your own class when the caller should react to this problem in a special way.

::mine
My project has `NotFoundException`, `ValidationException`, `UnauthorizedException` and others. All extend `RuntimeException`, so they’re unchecked. The services throw them where the problem happens. One class, `GlobalExceptionHandler`, turns each type into the right HTTP answer: 404, 400, and so on. So no controller needs a `try` block.
::

::care
An empty `catch` block is the worst thing you can write. The program goes on with wrong data, and nobody knows why. At least log the error. And catch the specific type. `catch (Exception e)` also catches the mistakes that you should see.
::

::recap
- Throwable has two children: Error and Exception.
- Checked: catch or declare. Unchecked: from RuntimeException, usually a mistake in the code.
- `throw` throws now. `throws` warns.
- `finally` runs even after `return`, but not after `System.exit`.
- try-with-resources closes everything that is `AutoCloseable`.
::

? j21* What is the difference between checked and unchecked exceptions?
= Checked exceptions must be caught or declared, and the compiler checks it. Unchecked exceptions extend RuntimeException, and the compiler doesn’t force me to handle them.
A **checked** exception describes a problem outside my program, such as a missing file or a broken connection. `IOException` and `SQLException` are examples. The compiler doesn’t accept my code until I catch the exception or write `throws`.

An **unchecked** exception extends `RuntimeException`. It usually means a mistake in the code: `NullPointerException`, `IllegalArgumentException`, `ArrayIndexOutOfBoundsException`. I should fix the code and not catch it.

Many modern frameworks, Spring too, use mostly unchecked exceptions. The reason is that checked ones must be declared in every method on the way up, even if nobody there can do anything.

In my project, `NotFoundException` is unchecked. A service throws it, and one central handler turns it into a 404 answer.
+ Is Error checked or unchecked? :: Unchecked. The compiler doesn’t force me to handle it. But it isn’t meant to be caught at all.
~ compiler, catch or declare, RuntimeException, mistake
% 75

? j22 What is the difference between an Exception and an Error?
= An exception is a problem that a program can handle. An error is a serious problem of the JVM, such as OutOfMemoryError, and normally I don’t catch it.
Both extend `Throwable`.

An **exception** is something I can react to. If a file is missing, I can use a default or tell the user.

An **error** means that the environment itself is broken. After an `OutOfMemoryError`, even my catch block might not have enough memory to run. A `StackOverflowError` usually means endless recursion. Here I must fix the code, not catch the error.
+ What is the difference between OutOfMemoryError and StackOverflowError? :: The first means that the heap is full of objects that can’t be removed. The second means that too many method calls are open at the same time.
~ Throwable, handle, JVM, don’t catch
% 40

? j23* What is the difference between throw and throws?
= `throw` is used inside a method to throw one exception now. `throws` stands in the first line of the method and says which exceptions may come out of it.
With `throw` I create the problem: `throw new IllegalArgumentException("Age can't be negative")`. The method stops at this line, and the exception goes to the caller. After `throw` comes an object.

With `throws` I only warn: `void readFile() throws IOException`. The method may throw this, and the caller must catch it or declare it too. After `throws` come class names, and there can be several.

For unchecked exceptions, `throws` isn’t necessary.
~ inside, object, first line, class name, caller
% 40

? j44* Does the finally block always run?
= Almost always: after a normal end, after an exception, and even when try has a return. It doesn’t run if the JVM stops, for example with `System.exit()`.
If `try` has a `return`, the value is calculated first. Then `finally` runs, and only after that the method returns. So `finally` is a safe place to release a lock or close a file.

There are few cases in which it doesn’t run: `System.exit()`, a crash of the JVM, a power cut, or an endless loop inside `try`.

I must not write `return` inside `finally`. It replaces the result of `try`, and it also swallows an exception. The error is lost.
+ Can try exist without catch? :: Yes, with `finally`, or as try-with-resources.
+ What if both try and finally throw an exception? :: The one from `finally` wins, and the first one is lost. With try-with-resources it’s better: the first one wins, and the other is attached as “suppressed”.
~ return, System.exit, release, swallow
% 60

? j45 What is try-with-resources?
= A form of try that closes resources automatically. I open them in brackets after `try`, and Java calls `close()` at the end, even after an exception.
```java
try (BufferedReader reader = new BufferedReader(new FileReader("marks.txt"))) {
    System.out.println(reader.readLine());
}
```

The class must implement `AutoCloseable`. If I open several resources, they are closed in the opposite order. `close()` runs before a `catch` block of the same `try`.

Before Java 7, I had to do this in `finally`, with a check for null and often another `try` inside. It was long, and people forgot it. Then connections stayed open until the program had none left.
~ AutoCloseable, close, automatically, opposite order
% 45

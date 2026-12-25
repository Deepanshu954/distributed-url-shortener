> A String in Java is immutable: once it’s created, its characters never change. Every method that seems to change it gives back a new String. That makes strings safe to share, and it lets Java keep equal literals only once, in the string pool.

## See it with your own eyes

::use o07

`concat` doesn’t change `text`. It creates a new String and returns it. The code ignores the result, so nothing happens. This is the most common string mistake. You must write `text = text.concat(" World");`.

Then the variable points to a **new** object. The old “Hello” hasn’t changed. It’s just not used any more.

## The string pool

Programs use the same texts again and again. Java saves memory: when you write a literal such as `"java"`, it looks in a special area of the heap, the **string pool**. If the text is already there, you get the same object.

`new String("java")` ignores this. It always creates a fresh object outside the pool.

::dia 360x206 Variables a and b point to the same java object in the pool. Variable c points to a separate object outside the pool | a == b is true. a == c is false. But equals() is true for all three.
box 6 28 96 38 | a = "java" | | 
box 6 84 96 38 | b = "java" | |
box 6 146 104 38 | c = new…
group 186 6 168 192 | Heap
group 200 32 140 84 | String pool
box 216 62 108 40 | "java" | | on
box 216 142 108 42 | "java" | own object | no
arrow 102 47 213 76
arrow 102 103 213 88
arrow 110 165 213 163
::

::use o01

So **never compare text with `==`**. It asks “is it the same object?”, and you want to know “is it the same text?”. Use `equals`.

## Why did they make it immutable?

Learn the reasons. This is asked more often than the definition.

1. **The pool only works because of it.** Many variables share one object. If one of them could change the text, all the others would change too.
2. **Security.** A file name or a database address is checked first and used later. If it could change in between, the check would be worthless.
3. **Threads.** Something that never changes can be read by a hundred threads without any lock.
4. **Hash keys.** A String is the most common key in a `HashMap`. Its hash code is calculated once and remembered. If the key could change, you’d never find your entry again.

How does Java enforce it? The class is `final`, so nobody can extend it and add a method that changes things. The characters are in a `private final` field, and no method gives you access to it.

## Joining many strings

Because a String can’t change, each `+` in a loop creates a new object and copies all the old characters.

```java run
static long joinWithPlus(int times) {
    long start = System.nanoTime();
    String text = "";

    for (int i = 0; i < times; i++) {
        text += "x";
    }
    return (System.nanoTime() - start) / 1_000_000;
}

static long joinWithBuilder(int times) {
    long start = System.nanoTime();
    StringBuilder text = new StringBuilder();

    for (int i = 0; i < times; i++) {
        text.append("x");
    }
    return (System.nanoTime() - start) / 1_000_000;
}

long slow = joinWithPlus(100_000);
long fast = joinWithBuilder(100_000);

System.out.println("builder is much faster: " + (slow > fast * 10));
```
```out
builder is much faster: true
```

With `+`, step 100,000 copies 99,999 characters. All steps together copy about five billion. That is O(n²). A `StringBuilder` has an array with free space at the end and simply puts the next character there. That is O(n).

| | String | StringBuilder | StringBuffer |
|---|---|---|---|
| Can it change? | No | Yes | Yes |
| Safe with many threads? | Yes, because it never changes | No | Yes, its methods are synchronized |
| Speed when joining often | Slow | Fast | A little slower |
| Use it for | Normal text | Building text in a loop | Almost never today |

For one single line, such as `"Hello " + name`, the `+` is fine. The compiler makes it efficient by itself.

## Plus means two things

::use o02

Java reads from left to right. `1 + 2` are two numbers, so the result is 3. Then a String appears, and from there on every `+` means “join”.

::care
“String is immutable, so I can’t write `name = "x"` twice” is wrong. The **variable** can point to a new String as often as you like. Only the **object** can’t change.
::

::recap
- A String never changes. Methods return a new one.
- Literals are shared in the pool. `new String` makes an extra object.
- Compare text with `equals`, not with `==`.
- Immutable because of the pool, security, threads and hash keys.
- Many joins: StringBuilder.
::

? j13* Why is String immutable in Java?
= So that strings can be shared safely. The string pool, security, thread safety and use as HashMap keys all depend on it.
Immutable means that the characters of a String never change after it’s created. Methods such as `toUpperCase()` return a new String.

There are four reasons.

1. **The string pool.** Java keeps equal literals only once, and many variables share that object. If one could change it, all would see the change.
2. **Security.** Strings hold user names, file paths and addresses. After a check, nobody can change the value.
3. **Thread safety.** Many threads can read the same String without a lock.
4. **Hashing.** The hash code is calculated once and stored. So a String is a fast and safe key for a HashMap.

Java enforces it with a `final` class and a private final field.
+ How do you write your own immutable class? :: Make the class final, make all fields private and final, set them in the constructor, give no setters, and copy lists on the way in and out. In modern Java a `record` does most of this.
+ Then why does `text = text + "a"` work? :: The variable gets a reference to a new object. The old object doesn’t change.
~ never changes, string pool, security, threads, hash code
% 75

? j14* What is the difference between String, StringBuilder and StringBuffer?
= A String can’t change. StringBuilder can change and is fast, but it isn’t safe with several threads. StringBuffer is the same with synchronized methods, so it’s safe but slower.
If I join strings with `+` in a loop, each step creates a new String and copies all the characters so far. For a hundred thousand steps this becomes very slow, because the work grows with the square of the length.

A `StringBuilder` holds the characters in an array that it can change. `append` puts the new text at the end. Only at the end I call `toString()`.

`StringBuffer` is older and has the same methods, but they are `synchronized`. So two threads can’t break it. In practice a buffer like this is almost always used inside one method, by one thread. Then the locks only cost time, so I use `StringBuilder`.
+ Does the compiler help with +? :: For one expression, yes. It joins all parts in one step. But in a loop it does that again in every round, so a StringBuilder is still better.
~ immutable, mutable, append, synchronized, loop
% 60

? j62 How many objects does new String("java") create?
= Up to two. One in the string pool for the literal, if it isn’t there yet, and always one new object on the heap.
The literal `"java"` is loaded into the string pool the first time the program uses it. If another part of the program has already used the same literal, it’s there, and no new one is created.

Then `new String(...)` always creates another object outside the pool, with the same characters.

So the answer is one or two, depending on whether the literal was already in the pool. In an interview I say it exactly like this.

I never need `new String("...")` in real code. If I want the shared object from the pool, I can call `intern()`.
~ literal, string pool, heap, one or two
% 40

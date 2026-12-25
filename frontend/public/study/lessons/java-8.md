> Java 8 let us pass behaviour as a value. A lambda is a short function without a name. Streams use lambdas to filter, change and collect data in a chain, without writing loops. Optional says clearly that a result may be missing.

## Lambda: a function as a value

Say you want to sort names by length. Before Java 8 you had to write a whole class for one line of logic.

```java run
List<String> names = new ArrayList<>(List.of("Karan", "Asha", "Jo"));

// the old way: an anonymous class
names.sort(new Comparator<String>() {
    @Override
    public int compare(String first, String second) {
        return Integer.compare(first.length(), second.length());
    }
});
System.out.println(names);

// the new way: only the part that matters
names.sort((first, second) -> Integer.compare(second.length(), first.length()));
System.out.println(names);
```
```out
[Jo, Asha, Karan]
[Karan, Asha, Jo]
```

On the left of the arrow are the parameters, on the right is the result. The compiler knows from `Comparator` that there are two strings and that an `int` must come back.

### Functional interface

A lambda needs a target: an interface with **exactly one abstract method**. That’s a **functional interface**. `Comparator`, `Runnable` and `Callable` are examples. Java 8 brought four that you should know:

| Interface | Takes | Gives back | Think of it as |
|---|---|---|---|
| `Predicate<T>` | T | true or false | A test |
| `Function<T, R>` | T | R | A change from one thing into another |
| `Consumer<T>` | T | nothing | An action |
| `Supplier<T>` | nothing | T | A source |

If a lambda only calls one method, you can write a **method reference**: `String::length` means the same as `text -> text.length()`.

## Streams: an assembly line

A stream isn’t a collection. It’s an assembly line. The elements go through stations one after another, and at the end something comes out.

```java run
record Student(String name, String branch, int marks) {
}

List<Student> students = List.of(
        new Student("Asha", "CSE", 91),
        new Student("Ravi", "ECE", 64),
        new Student("Neha", "CSE", 78),
        new Student("Karan", "CSE", 55));

List<String> result = students.stream()
        .filter(student -> student.branch().equals("CSE"))
        .filter(student -> student.marks() > 60)
        .sorted(Comparator.comparing(Student::marks).reversed())
        .map(Student::name)
        .toList();

System.out.println(result);
```
```out
[Asha, Neha]
```

::dia 360x250 Four students enter. The filter for CSE leaves three, the filter for marks leaves two, map turns students into names, toList collects Asha and Neha | Read a stream like a sentence: take students, keep CSE, keep good marks, take the names.
box 98 6 164 36 | stream() | 4 students
arrow 180 42 180 62
box 98 66 164 36 | filter: CSE | 3 are left | on
arrow 180 102 180 122
box 98 126 164 36 | filter: marks > 60 | 2 are left | on
arrow 180 162 180 182
box 98 186 164 36 | map: name | students become text | on
text 180 244 | toList(): [Asha, Neha] | c
::

In Java 8 itself, the last line is `.collect(Collectors.toList())`. The short `.toList()` came with Java 16. Know both, because older projects use the long one.

There are two kinds of operations.

- **Intermediate:** `filter`, `map`, `sorted`, `distinct`, `limit`. They return a stream, so you can add the next one. They are **lazy**. Nothing happens yet.
- **Terminal:** `toList`, `forEach`, `count`, `reduce`, `collect`. They start the line and give a result.

See the laziness:

```java run
Stream<Integer> line = Stream.of(1, 2, 3, 4).filter(number -> {
    System.out.println("testing " + number);
    return number % 2 == 0;
});

System.out.println("nothing tested yet");
System.out.println("first even: " + line.findFirst().get());
```
```out
nothing tested yet
testing 1
testing 2
first even: 2
```

3 and 4 were never tested. The line stopped as soon as the answer was known. And a stream can be used only **once**. A second use throws an `IllegalStateException`.

### Grouping: the most useful collector

```java run
record Student(String name, String branch) {
}

List<Student> students = List.of(new Student("Asha", "CSE"),
        new Student("Ravi", "ECE"), new Student("Neha", "CSE"));

Map<String, Long> perBranch = students.stream()
        .collect(Collectors.groupingBy(Student::branch, TreeMap::new,
                Collectors.counting()));

System.out.println(perBranch);
```
```out
{CSE=2, ECE=1}
```

It’s the `GROUP BY` of Java. Counting words or characters works in the same way, and interviewers ask for it.

## Optional: maybe a value

If a method returns `null`, the caller often forgets to check, and the program crashes. `Optional` puts the warning into the type. It says: there may be nothing in here.

```java run
static Optional<String> findCity(String student) {
    return student.equals("Asha") ? Optional.of("Delhi") : Optional.empty();
}

System.out.println(findCity("Asha").orElse("unknown"));
System.out.println(findCity("Ravi").orElse("unknown"));
System.out.println(findCity("Asha").map(String::toUpperCase).get());
```
```out
Delhi
unknown
DELHI
```

Use it as a **return type**. Don’t use it for fields or parameters. And don’t call `get()` without a check. That is the same mistake as before, only with another exception.

## What else came with Java 8

- **`default` and `static` methods in interfaces.** `forEach` and `stream()` were added in this way.
- **A new date and time library**, `java.time`: `LocalDate`, `LocalDateTime`, `Duration`. The objects are immutable. The old `Date` could be changed and was confusing.

And since then? Name two or three: `var` (Java 10), text blocks (15), `record` (16), pattern matching for `instanceof` (16), sealed classes (17) and virtual threads (21). My project runs on Java 21.

::mine
In my project, the statistics service turns database rows into answer objects with `stream().map(...).toList()`. The repository returns `Optional<Url>`, because a short code may not exist. And `ShardRouter.executeRead(key, operation)` takes a `Supplier`: you hand over the database call as a value, and the router decides on which database it runs. That’s a really good example of a lambda.
::

::care
Streams aren’t automatically faster than loops. For small lists a loop is often even a little faster. Say that you use streams because the code says *what* it does, not *how*.
::

::try Two streams that they really ask for
Write both with a stream.

1. From a list of words, take those with more than four letters, without duplicates, in capital letters, sorted.
2. Count how often each letter appears in “banana”.
---
```java run
List<String> words = List.of("mango", "fig", "banana", "apple", "mango", "kiwi");

List<String> longWords = words.stream()
        .filter(word -> word.length() > 4)
        .distinct()
        .map(String::toUpperCase)
        .sorted()
        .toList();

Map<Character, Long> counts = "banana".chars()
        .mapToObj(code -> (char) code)
        .collect(Collectors.groupingBy(letter -> letter, TreeMap::new,
                Collectors.counting()));

System.out.println(longWords);
System.out.println(counts);
```
```out
[APPLE, BANANA, MANGO]
{a=3, b=1, n=2}
```

In the second one, `chars()` gives numbers. So `mapToObj` turns each number back into a letter. Many candidates forget this step.
::

::recap
- Lambda: a function without a name. It needs a functional interface.
- Predicate tests, Function changes, Consumer acts, Supplier gives.
- Stream: intermediate operations are lazy, the terminal one starts the work.
- A stream can be used only once.
- Optional: a return type for “maybe nothing”.
::

? j29* What are the main features of Java 8?
= Lambdas and functional interfaces, streams, Optional, default methods in interfaces, method references, and the new date and time classes.
The big idea is that I can pass behaviour as a value.

- **Lambda expressions** are short functions without a name, such as `student -> student.marks() > 60`.
- **Functional interfaces** are interfaces with exactly one abstract method. A lambda needs one as its type. Examples are `Predicate`, `Function`, `Consumer` and `Supplier`.
- **Streams** process a collection as a chain: filter, change, collect. The code says what I want and not how to loop.
- **Optional** is a return type that says that a value may be missing. It helps to avoid `NullPointerException`.
- **Default methods** let an interface have a method with a body. So old classes still work when an interface grows.
- **java.time** replaced the old and confusing `Date`.

In my project I use streams to turn database rows into answers, and `Optional` for a link that may not exist.
+ What is a method reference? :: A shorter form of a lambda that only calls one method: `Student::name` and not `student -> student.name()`.
+ What came after Java 8? :: For example `var`, records, text blocks, pattern matching, sealed classes, and virtual threads in Java 21.
~ lambda, functional interface, stream, Optional, default methods
% 75

? j68* What is a functional interface?
= An interface with exactly one abstract method. A lambda expression is an implementation of that one method.
Because there is only one abstract method, the compiler knows which method the lambda belongs to. The interface may have any number of default and static methods.

`Runnable` with `run()` and `Comparator` with `compare()` are older examples. Java 8 added a package with general ones: `Predicate` tests something, `Function` turns one value into another, `Consumer` uses a value, and `Supplier` gives one.

I can write my own and put `@FunctionalInterface` on it. The annotation isn’t necessary, but the compiler then gives an error if somebody adds a second abstract method.
+ How is a lambda different from an anonymous class? :: It is shorter, and `this` means the class around it. An anonymous class is a new class with its own `this`.
~ one abstract method, lambda, Predicate, Function
% 50

? j69* What is the difference between map and filter? And between intermediate and terminal operations?
= `filter` keeps the elements that pass a test. `map` changes each element into something else. Both are intermediate and lazy. A terminal operation such as `toList` starts the work.
`filter` takes a `Predicate`. The number of elements can get smaller, but the type stays the same.

`map` takes a `Function`. The number stays the same, but each element is changed, for example from a student to a name.

**Intermediate** operations return a new stream, so I can chain them. They only describe the work. **Terminal** operations such as `toList`, `count` or `forEach` start it and give a result. After that the stream is used up.

Because of this laziness, a stream can stop early. `findFirst` doesn’t look at more elements than necessary.
+ What is flatMap? :: It is used when each element gives a list, and I want one flat list at the end. For example, from a list of orders to a list of all their items.
+ What does reduce do? :: It combines all elements into one value, such as a sum: `reduce(0, Integer::sum)`.
~ test, change, lazy, start, stream
% 60

? j70 What is Optional, and when do you use it?
= Optional is a container that holds a value or is empty. I use it as the return type of a method that may find nothing.
Without it, a method returns `null`, and nothing in the code tells the caller. He forgets to check, and the program throws a `NullPointerException`.

With `Optional<Url>`, the type itself says that there may be no result. The caller must decide: `orElse` gives a default, `orElseThrow` throws an exception, `ifPresent` does something only if there is a value, and `map` changes the value inside.

I don’t use it for fields or parameters, and I don’t return an Optional of a list. An empty list already says “nothing found”.

In my project, the repository returns an `Optional` for a short code. If it’s empty, the service throws `NotFoundException`.
~ empty, return type, orElse, null
% 50

> The collections framework gives ready data structures. A List keeps the order and allows duplicates. A Set has no duplicates. A Map connects each key with a value. Behind each interface are several classes, and I choose one by how I use the data.

## The map of the framework

::dia 360x272 Collection has the children List, Set and Queue with their classes. Map stands alone with HashMap, LinkedHashMap and TreeMap | Map isn’t a child of Collection. That is a small trap question.
box 62 6 160 38 | Collection | | on
box 268 6 86 38 | Map | | on
arrow 100 44 60 72
arrow 142 44 142 72
arrow 184 44 224 72
box 6 76 100 38 | List
box 112 76 60 38 | Set
box 178 76 82 38 | Queue
text 56 140 | ArrayList | c
text 56 162 | LinkedList | c
text 144 140 | HashSet | c
text 144 162 | TreeSet | c
text 222 140 | ArrayDeque | c
text 222 162 | PriorityQ. | c
arrow 311 44 311 118
text 311 140 | HashMap | c
text 311 162 | TreeMap | c
text 180 204 | order, duplicates allowed → List | m
text 180 224 | no duplicates → Set | m
text 180 244 | key and value → Map | m
text 180 264 | first in, first out → Queue | m
::

## Three questions to choose

1. Do I look up something by a **key**? Then a `Map`.
2. Must each element appear **only once**? Then a `Set`.
3. Otherwise a `List`.

Then choose the class by the order you need:

| Need | Set | Map | Cost of a search |
|---|---|---|---|
| Fastest, order doesn’t matter | `HashSet` | `HashMap` | O(1) on average |
| Keep the order in which I added | `LinkedHashSet` | `LinkedHashMap` | O(1) on average |
| Always sorted | `TreeSet` | `TreeMap` | O(log n) |

```java run
List<String> words = List.of("pear", "apple", "fig", "apple");

System.out.println(new ArrayList<>(words));
System.out.println(new LinkedHashSet<>(words));
System.out.println(new TreeSet<>(words));
```
```out
[pear, apple, fig, apple]
[pear, apple, fig]
[apple, fig, pear]
```

The list keeps everything. The linked set drops the second “apple” and keeps the order. The tree set also sorts.

::use o11

`add` on a set returns `false` if the element was already there. A useful trick for finding duplicates.

## ArrayList or LinkedList?

An `ArrayList` has a normal array inside. A `LinkedList` is a chain: each element knows the one before and the one after.

::dia 360x178 ArrayList is one block of cells next to each other. LinkedList has nodes connected by arrows | In an array you can jump to a place. In a chain you must walk.
text 6 18 | ArrayList | l m
box 6 28 62 36 | A | | on
box 68 28 62 36 | B | | on
box 130 28 62 36 | C | | on
box 192 28 62 36 | D | | on
box 254 28 62 36 | free
text 6 104 | LinkedList | l m
box 6 114 56 36 | A
box 102 114 56 36 | B
box 198 114 56 36 | C
box 294 114 56 36 | D
both 65 132 99 132
both 161 132 195 132
both 257 132 291 132
::

| | ArrayList | LinkedList |
|---|---|---|
| `get(5000)` | O(1), jump there | O(n), walk there |
| Add at the end | O(1) on average | O(1) |
| Add or remove at the start | O(n), everything moves | O(1) |
| Insert in the middle | O(n), elements move | O(n), first you must walk there |
| Memory | Compact | Two extra references for each element |

What happens when the array is full? The `ArrayList` creates a bigger one, about 1.5 times the size, and copies everything. This is rare, so adding is still O(1) *on average*.

In real programs `ArrayList` wins nearly always, because modern processors read neighbouring memory very fast. For a queue, `ArrayDeque` is better than `LinkedList`.

## Sorting: Comparable and Comparator

To sort, Java must know what “smaller” means. There are two ways to say it.

```java run
record Student(String name, int marks) implements Comparable<Student> {
    @Override
    public int compareTo(Student other) {
        return Integer.compare(marks, other.marks);
    }
}

List<Student> students = new ArrayList<>(List.of(
        new Student("Ravi", 72), new Student("Asha", 91), new Student("Neha", 72)));

Collections.sort(students);
System.out.println(students.get(0).name() + " has the lowest marks");

students.sort(Comparator.comparing(Student::marks).reversed()
        .thenComparing(Student::name));

for (Student student : students) {
    System.out.println(student.name() + " " + student.marks());
}
```
```out
Ravi has the lowest marks
Asha 91
Neha 72
Ravi 72
```

- **Comparable** is inside the class and gives **one natural order**. The method is `compareTo(other)`.
- **Comparator** is outside and gives **as many orders as you like**. The method is `compare(first, second)`.

Both return a negative number if the first one is smaller, zero if they are equal, and a positive number if it’s bigger. Don’t write `marks - other.marks`. With very large numbers it overflows and gives the wrong sign.

## Changing a list while you walk through it

```java run
List<Integer> numbers = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));

try {
    for (Integer number : numbers) {
        if (number % 2 == 0) {
            numbers.remove(number);
        }
    }
} catch (ConcurrentModificationException error) {
    System.out.println("Can't change the list inside the loop");
}

List<Integer> odd = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
odd.removeIf(number -> number % 2 == 0);
System.out.println(odd);
```
```out
Can't change the list inside the loop
[1, 3, 5]
```

The loop uses an iterator. It notices that the list changed behind its back and stops with an exception. This is called **fail-fast**. Use `removeIf`, or the `remove` method of the iterator itself.

::use o12

`List.of` gives an immutable list. Copy it into an `ArrayList` if you want to change it.

::care
“LinkedList is faster for inserting” is only true at the ends, or if you already stand at the right node. To insert at position 5,000, it first has to walk 5,000 steps.
::

::recap
- List: order and duplicates. Set: no duplicates. Map: key and value.
- Hash: fast. Linked: keeps the order. Tree: sorted.
- ArrayList jumps, LinkedList walks.
- Comparable: one order, inside the class. Comparator: many orders, outside.
- Don’t change a list inside a for-each loop. Use `removeIf`.
::

? j20* What is the difference between List, Set and Map?
= A List keeps the order and allows duplicates. A Set contains each element only once. A Map stores pairs of key and value, and each key is unique.
**List:** the elements have positions, so I can ask for the third one. The same element can appear twice. I use `ArrayList` for almost everything.

**Set:** it answers the question “have I seen this already?”. `HashSet` is the fastest and has no order. `LinkedHashSet` keeps the order in which I added, and `TreeSet` is always sorted.

**Map:** I find a value by its key, for example a student by the roll number. If I put a second value with the same key, it replaces the first one. `HashMap`, `LinkedHashMap` and `TreeMap` differ in the same way as the sets.

List and Set extend `Collection`. Map doesn’t, because it works with pairs.
+ How does a HashSet find duplicates? :: Inside, it uses a HashMap. The elements are the keys. So it needs correct `equals()` and `hashCode()`.
+ How do you loop through a map? :: With `entrySet()`: `for (Map.Entry<String, Integer> entry : map.entrySet())`. Then I have key and value together.
~ order, duplicates, key, value, unique
% 60

? j19* What is the difference between ArrayList and LinkedList?
= ArrayList uses an array, so reading by index is very fast. LinkedList uses connected nodes, so adding and removing at the ends is fast, but reading by index is slow.
An `ArrayList` has an array inside. `get(i)` is O(1), because it can calculate the place directly. If I insert or remove in the middle, all elements after it must move, so that is O(n). When the array is full, it creates one that is about 1.5 times bigger and copies the elements.

A `LinkedList` is a doubly linked list. Each node has references to the one before and the one after. Adding at the start or the end is O(1). But `get(i)` is O(n), because it must walk from one end.

In practice I use `ArrayList` nearly always. It needs less memory, and its elements lie next to each other, which processors like. For a queue I use `ArrayDeque`.
+ Is inserting in the middle faster in a LinkedList? :: Not really. The insert itself is O(1), but finding the place is O(n).
~ array, index, nodes, O(1), O(n)
% 60

? j46* What is the difference between Comparable and Comparator?
= Comparable is implemented by the class itself and defines one natural order. A Comparator is a separate object, and I can write as many as I need.
`Comparable` has one method, `compareTo(other)`. If `Student` implements it by marks, then `Collections.sort(students)` sorts by marks. That’s the natural order, and a class can have only one.

`Comparator` has the method `compare(first, second)`. It stands outside the class. So I can sort the same students by name, by marks, or by marks and then by name. I can also sort objects of a class that I can’t change.

With Java 8 it’s one line: `students.sort(Comparator.comparing(Student::marks).thenComparing(Student::name))`.

Both methods return a negative number, zero or a positive number.
+ Why shouldn’t you write return a - b? :: With very large and very small numbers the subtraction overflows, and the sign is wrong. `Integer.compare(a, b)` is safe.
~ compareTo, natural order, compare, outside
% 60

? j47 What does fail-fast mean? Why do you get a ConcurrentModificationException?
= A fail-fast iterator throws an exception as soon as it notices that the collection was changed while it was walking through it.
When I remove an element inside a for-each loop, I change the list directly, and the iterator of the loop doesn’t know about it. `ArrayList` counts its changes. At the next step the iterator compares the counter with the number it remembers. They’re different, so it throws a `ConcurrentModificationException`.

The name is misleading. It can happen with only one thread.

I can use `removeIf`, or walk with the iterator and call `iterator.remove()`. If several threads really use the collection, I take a class such as `ConcurrentHashMap` or `CopyOnWriteArrayList`. Their iterators don’t throw this exception.
~ iterator, changed, counter, removeIf
% 50

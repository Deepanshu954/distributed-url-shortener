> For objects, `==` asks whether two variables point to the same object. `equals()` asks whether two objects mean the same. If a class changes `equals()`, it must change `hashCode()` too, because hash collections use both.

## Two different questions

You and your friend both have a 500-rupee note. Is it *the same note*? No. Are they *worth the same*? Yes. In Java, `==` asks the first question and `equals` the second.

For **primitives** there is only a value, so `==` compares the values, and everything is simple. For **objects** the variable holds an address, so `==` compares the addresses.

```java run
class Point {
    final int x;
    final int y;

    Point(int x, int y) {
        this.x = x;
        this.y = y;
    }
}

Point first = new Point(2, 3);
Point second = new Point(2, 3);

System.out.println(first == second);
System.out.println(first.equals(second));
```
```out
false
false
```

Are you surprised by the second line? `Point` didn’t write its own `equals`, so it uses the one from `Object`. And that one simply does `==`. If you want “same content”, **you must say what equal means**.

## Writing equals and hashCode

```java run
class Point {
    final int x;
    final int y;

    Point(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Point point)) {
            return false;
        }
        return x == point.x && y == point.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }
}

Set<Point> points = new HashSet<>();
points.add(new Point(2, 3));

System.out.println(new Point(2, 3).equals(new Point(2, 3)));
System.out.println(points.contains(new Point(2, 3)));
```
```out
true
true
```

### Why hashCode as well?

A `HashSet` doesn’t compare your object with every element. That would be slow. It first calculates the hash code, which leads to one bucket, and then uses `equals` only inside that bucket.

Now suppose you write `equals` but forget `hashCode`. Two equal points then have different hash codes, because `Object` gives every object its own number. The set looks in the wrong bucket and says “not found”, although an equal point is in the set.

::dia 360x208 With the same hash code both lead to bucket 5 and the point is found. With a different hash code the search goes to bucket 2 and finds nothing | equals() is only asked inside the bucket. In the wrong bucket nobody asks.
text 6 18 | hashCode written: | l m
box 6 28 112 40 | Point(2, 3) | search
arrow 118 48 190 48 | hash
box 194 28 160 40 | bucket 5: Point(2, 3) | | ok
text 6 112 | hashCode forgotten: | l m
box 6 122 112 40 | Point(2, 3) | search
arrow 118 142 190 142 | hash
box 194 122 160 40 | bucket 2: empty | | no
text 274 184 | the point is in bucket 5 | m
text 274 202 | but nobody looks there | m
::

This is the **contract**:

1. If `a.equals(b)` is true, both must have the **same hash code**.
2. If the hash codes are equal, the objects may still be different. That is a *collision*, and it’s allowed.

So the rule works in one direction only. Learn this sentence: **equal objects must have equal hash codes, but equal hash codes don’t mean equal objects.**

In modern Java, a `record` writes all this for you:

```java run
record Point(int x, int y) {
}

System.out.println(new Point(2, 3).equals(new Point(2, 3)));
System.out.println(new Point(2, 3));
```
```out
true
Point[x=2, y=3]
```

## Wrapper classes and a famous trap

Each primitive has a class that wraps it: `int` and `Integer`, `char` and `Character`, `double` and `Double`. You need them because collections hold only objects. There is no `List<int>`.

Java converts by itself. `Integer number = 5;` is called **autoboxing**, and `int plain = number;` is **unboxing**. It’s comfortable, but look at this:

::use o03

Java keeps the `Integer` objects from −128 to 127 ready in a cache, because small numbers are used so often. So `127` is the same object both times. `128` is outside the cache, and you get two new objects. The numbers are equal, but `==` compares addresses. **Compare wrappers with `equals`, always.**

One more danger: a wrapper can be `null`. When Java unboxes it, you get a `NullPointerException` in a line where you see no object at all.

::care
In an interview, don’t only say “`==` compares references and `equals` compares values”. Add: “…if the class overrides `equals`. Otherwise `equals` does the same as `==`.” That half-sentence separates you from most candidates.
::

::recap
- `==`: same object? `equals`: same meaning?
- Without your own `equals`, it does the same as `==`.
- Equal objects must have equal hash codes. The other direction isn’t required.
- Override both or neither. A `record` does it for you.
- `Integer` from −128 to 127 is cached. Compare wrappers with `equals`.
::

? j15* What is the difference between == and equals()?
= For objects, `==` checks if both variables point to the same object. `equals()` checks if the content is equal, but only if the class has overridden it.
With primitives, `==` compares the values, and there is no `equals()`.

With objects, a variable holds a reference. `==` compares the references, so it’s true only if both point to the very same object.

`equals()` is a method that every class gets from `Object`. The original version does the same as `==`. Classes such as `String`, `Integer` and the collections override it, so that it compares the content. If I write my own class and want this, I must override it myself.

An example: `new String("java") == new String("java")` is false, because there are two objects. With `equals()` it’s true.

To avoid a `NullPointerException`, I put the constant first: `"java".equals(language)`. Or I use `Objects.equals(a, b)`, which accepts null.
+ Why does == sometimes work for strings? :: Because equal literals share one object in the string pool. As soon as a string comes from user input or a file, it stops working.
~ same object, reference, content, override
% 60

? j16* What is the contract between equals() and hashCode()?
= If two objects are equal, they must have the same hash code. So when I override one, I override both. Otherwise HashMap and HashSet don’t work correctly.
A hash collection finds an object in two steps. First the hash code leads to a bucket. Then `equals()` finds the right object inside this bucket.

If I override only `equals()`, two equal objects have different hash codes, because `Object` gives every object its own number. Then the map looks in the wrong bucket. It says “not found”, although an equal key is there. And a set would accept the same thing twice.

The other direction isn’t required. Two different objects may have the same hash code. That is a collision. It’s correct, only a little slower.

I also use the same fields in both methods. And they shouldn’t change while the object is a key in a map.
+ What if hashCode() always returns 1? :: The map still works correctly, but all entries are in one bucket. So a search becomes slow, about O(log n) or O(n), and not O(1).
+ What else must equals() fulfil? :: An object equals itself, the order doesn’t matter, it works in chains, it always gives the same result, and it is false for null.
~ same hash code, bucket, override both, collision
% 75

? j30 What are wrapper classes and autoboxing?
= Wrapper classes such as Integer hold a primitive value as an object. Autoboxing means that Java converts between both automatically.
Collections and generics work only with objects, so I can’t write `List<int>`. I write `List<Integer>`. Each primitive has its wrapper: `int` and `Integer`, `boolean` and `Boolean`, `char` and `Character`, and so on.

When I write `numbers.add(5)`, Java turns the `int` into an `Integer`. That’s autoboxing. When I write `int first = numbers.get(0)`, it turns it back. That’s unboxing.

There are three traps. A wrapper can be null, and then unboxing throws a `NullPointerException`. `==` compares references, and it only seems to work from −128 to 127, because these are cached. And in a big loop, creating many wrapper objects costs time.
+ What are generics for? :: They tell the compiler which type a collection holds. `List<String>` accepts only strings, so I get an error when I compile and not when the program runs. I also don’t need casts.
~ object, primitive, autoboxing, null, cache
% 60

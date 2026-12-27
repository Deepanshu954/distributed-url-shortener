> A HashMap stores pairs of key and value in an array of buckets. The hash code of the key decides the bucket, and equals() finds the right entry inside it. So get and put take the same short time on average, no matter how many entries there are.

## The idea: a cloakroom

You give your jacket at a cloakroom and get number 12. When you come back, nobody searches through a thousand jackets. They go straight to hook 12.

A `HashMap` does the same. It calculates a number from the key, and this number is the place. The difference: you don’t need to remember the number, because Java can calculate it again from the key at any time.

## put, step by step

Say you call `ages.put("Asha", 21)` on a new map with 16 buckets.

1. **Hash.** Java calls `"Asha".hashCode()` and gets a large number. It mixes the upper bits into the lower ones, so that similar keys spread better.
2. **Bucket.** It cuts this number down to 0–15 with `hash & (16 - 1)`. That’s a fast way to take the remainder.
3. **Empty?** Then the pair is stored there. Finished.
4. **Not empty?** Then it compares the key with each entry in this bucket, using `equals()`. If the key is already there, the value is **replaced**. If not, the new entry is added.

`get` does steps 1 and 2 in the same way and then searches in that one bucket.

```java run
static int bucketOf(String key, int buckets) {
    int hash = key.hashCode();
    hash = hash ^ (hash >>> 16);
    return hash & (buckets - 1);
}

for (String key : List.of("Ravi", "Karan", "Priya", "Aa", "BB")) {
    System.out.println(key + " -> bucket " + bucketOf(key, 16));
}
```
```out
Ravi -> bucket 4
Karan -> bucket 7
Priya -> bucket 3
Aa -> bucket 0
BB -> bucket 0
```

Look at the last two. “Aa” and “BB” are different, but they have the same hash code. Two keys in one bucket: that is a **collision**.

::dia 360x250 An array of 16 buckets. Bucket 0 holds a chain of two entries, Aa and BB. Bucket 4 holds Ravi | The array gives the speed. The chain solves collisions.
text 44 16 | buckets | m
box 10 26 68 32 | 0 | | on
box 10 62 68 32 | 1
box 10 98 68 32 | …
box 10 134 68 32 | 4 | | on
box 10 170 68 32 | 15
box 116 22 100 40 | Aa = 1 | first entry | on
box 254 22 98 40 | BB = 2 | next entry | on
arrow 78 42 113 42
arrow 216 42 251 42
text 234 84 | same bucket: compare with equals() | m
box 116 130 100 40 | Ravi = 22
arrow 78 150 113 150
text 180 236 | more than 8 in one bucket: the chain becomes a tree | m
::

## Collisions: from a list to a tree

The entries of one bucket form a linked list. If a bucket gets more than **8** entries, and the map has at least 64 buckets, Java 8 and later turns the list into a balanced tree (a red-black tree). Then the search in this bucket needs O(log n) steps and not O(n).

This matters for safety as well. In the past, an attacker could send thousands of keys with the same hash code and make a server very slow.

## Growing

With 16 buckets and 10,000 entries, each chain would be very long. So the map grows in time.

- **Capacity** is the number of buckets. It starts at 16.
- **Load factor** is 0.75. It says how full the map may get.
- With more than 16 × 0.75 = **12** entries, the array doubles to 32, and the entries are spread again. This is called **rehashing**.

Why 0.75? It’s a compromise. A lower number wastes memory. A higher one makes longer chains.

Rehashing costs time. If you know that you’ll store 10,000 entries, give the size at the start: `new HashMap<>(14_000)`. Then it never has to grow.

## How fast is it?

| | Average | Worst case |
|---|---|---|
| `get`, `put`, `remove` | O(1) | O(log n) with trees, O(n) with a list |
| Search for a **value** | O(n) | O(n) |

## A key must not change

Here is an ugly bug.

```java run
Map<List<String>, String> rooms = new HashMap<>();
List<String> key = new ArrayList<>(List.of("block", "A"));

rooms.put(key, "Asha");
// the key changes, so its hash changes
key.add("floor 2");

System.out.println(rooms.get(key));
System.out.println(rooms.size());
```
```out
null
1
```

The entry is still in the map, but nobody can find it. It sits in the bucket of the **old** hash. So use immutable keys, such as `String`, `Integer`, an enum or a `record`.

## Several threads

`HashMap` isn’t made for several threads. If two threads put at the same time, an entry can disappear. If both make the map grow, it can be damaged.

| | HashMap | Hashtable | ConcurrentHashMap |
|---|---|---|---|
| Safe with threads? | No | Yes | Yes |
| How? | – | One lock for the whole map | Locks only one bucket for writing. Reading needs no lock |
| Speed with many threads | – | Slow, everybody waits | Fast |
| null as a key? | One is allowed | No | No |

Why does `ConcurrentHashMap` forbid `null`? If `get` returns `null`, you couldn’t know whether the key is missing or its value is `null`. With one thread you could ask `containsKey`. With many threads, the answer may be out of date before you use it.

```java run
Map<String, Integer> visits = new ConcurrentHashMap<>();
Runnable visitor = () -> {
    for (int i = 0; i < 10_000; i++) {
        visits.merge("home", 1, Integer::sum);
    }
};

Thread first = new Thread(visitor);
Thread second = new Thread(visitor);
first.start();
second.start();
first.join();
second.join();

System.out.println(visits.get("home"));
```
```out
20000
```

`merge` reads, adds and writes in **one atomic step**. If you used `get` and then `put`, both threads could read the same number, and visits would be lost, even with a `ConcurrentHashMap`.

::mine
My `RedisUrlCache` keeps a set of short codes whose edit couldn’t reach Redis. Many requests use it at the same time. So it’s a `ConcurrentHashMap.newKeySet()`, a thread-safe set that is built from a ConcurrentHashMap.
::

::care
Don’t stop at “it uses hashing”. The interviewer waits for four words: **bucket**, **collision**, **equals**, **resize**. If you say all four in the right order, you’ve answered the follow-up questions before they come.
::

::try Fill the buckets by hand
A map has 4 buckets. You put in keys with the hash codes 5, 8, 9 and 2. (Forget the mixing of the bits here.) Which bucket does each one get? Where is a collision? The next key has the hash code 13. What happens now?
---
With 4 buckets, the place is the remainder after dividing by 4.

| Hash code | 4 buckets | 8 buckets |
|---|---|---|
| 5 | 1 | 5 |
| 8 | 0 | 0 |
| 9 | 1 | 1 |
| 2 | 2 | 2 |
| 13 | – | 5 |

5 and 9 collide in bucket 1. The limit is 4 × 0.75 = 3 entries. So the map already grew to 8 buckets when the **fourth** key arrived. After that, 5 and 9 are in different buckets. But 13 goes to bucket 5 and collides with the 5.

So growing removes many collisions, but not all of them.
::

::recap
- hashCode finds the bucket, equals finds the entry.
- Collision: two keys in one bucket, stored as a list. More than 8: a tree.
- Starts with 16 buckets, grows at 75 percent, doubles each time.
- O(1) on average.
- Keys must be immutable.
- With several threads: ConcurrentHashMap, and atomic methods such as `merge`.
::

? j17* How does a HashMap work internally?
= It’s an array of buckets. The key’s hash code picks the bucket, and `equals()` finds the entry inside it. Collisions form a linked list, and a long list becomes a tree. When the map is 75 percent full, the array doubles.
**Putting a pair.** Java takes the hash code of the key, mixes its bits, and cuts it down to a bucket number. If the bucket is empty, the pair goes there. If not, the map compares the keys with `equals()`. If the same key exists, its value is replaced. If not, the new entry is added to the bucket.

**Getting a value** works in the same way: calculate the bucket, then search in it with `equals()`.

**Collisions.** Different keys can land in the same bucket. They form a linked list. Since Java 8, a bucket with more than eight entries becomes a balanced tree, if the map has at least 64 buckets.

**Growing.** A new map has 16 buckets. When it’s more than 75 percent full, so after 12 entries, the array doubles and all entries are spread again.

On average, get and put take constant time. In the worst case, when all keys land in one bucket, it’s O(log n) with a tree.
+ What happens if you put the same key twice? :: The value is replaced, and `put` returns the old value.
+ Can a HashMap have a null key? :: Yes, one. It goes into bucket 0.
+ Why is the capacity a power of two? :: Then the bucket can be calculated with a fast bit operation, `hash & (capacity - 1)`, and no slow division.
~ bucket, hash code, equals, collision, tree, 75 percent, resize
% 90

? j18* What is the difference between HashMap and ConcurrentHashMap?
= HashMap isn’t safe when several threads change it. ConcurrentHashMap is, and it stays fast, because it locks only one bucket and not the whole map.
If two threads write into a `HashMap` at the same time, an entry can get lost, or the map can be damaged while it grows.

`ConcurrentHashMap` solves it with small locks. Writing locks only the one bucket that changes. Two threads that write into different buckets don’t disturb each other. Reading needs no lock at all.

The old `Hashtable` is safe too, but it locks the whole map for every operation. With many threads they all stand in one queue. So today nobody uses it for new code.

`ConcurrentHashMap` doesn’t allow null as a key or value, because null from `get` would be unclear.

I also have to use its atomic methods. `get` and then `put` are two steps, and another thread can come between. `merge` or `computeIfAbsent` do it in one step.

In my project, I use it for the set of codes that must still be repaired in Redis.
+ What about Collections.synchronizedMap? :: It puts one lock around every method, like Hashtable. It’s safe but slow with many threads.
~ thread-safe, one bucket, no lock for reading, null, atomic
% 75

? j65 What is the difference between HashMap, LinkedHashMap and TreeMap?
= HashMap has no order and is the fastest. LinkedHashMap remembers the order in which I added the keys. TreeMap keeps the keys sorted.
**HashMap:** O(1) on average. The order looks random, and it can change when the map grows. I use it when the order doesn’t matter.

**LinkedHashMap:** a HashMap whose entries are also connected in a chain. So I get them back in the order in which I added them. It can also keep the order of last use. With this, a small LRU cache is easy to build.

**TreeMap:** a red-black tree. The keys are always sorted, and get and put need O(log n). It also has useful methods, such as “the next bigger key”.

My project uses a `TreeMap` for the hash ring. `ceilingEntry` finds the next point clockwise, and that is exactly the question of consistent hashing.
~ no order, insertion order, sorted, O(log n)
% 60

? j67 What happens if you change a key after putting it into a HashMap?
= The entry gets lost. The hash code changes, so the map looks in another bucket and doesn’t find it, although it’s still in the map.
The map calculated the bucket when I called `put`. If I change a field that is part of `hashCode()`, the key gets a new hash. `get` now looks in the bucket of the new hash and finds nothing. The entry stays in the old bucket. I can’t read it and can’t remove it, and its memory is never freed. It’s a small memory leak.

So keys should be immutable. `String`, `Integer`, enums and records are good keys. This is also one reason why `String` is immutable.
~ hash code, wrong bucket, immutable key
% 40

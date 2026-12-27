> These are the programs about arrays: reverse, search, sort, second largest, missing number and largest sum. The same three ideas return again and again: two pointers from the ends, halving a sorted array, and keeping the best value so far.

## 1. Reverse an array in place

**The task:** [1, 2, 3, 4] becomes [4, 3, 2, 1], without a second array.

**Simple:** copy it backwards into a new array. O(n) time, but O(n) extra space.

**Better:** swap the first with the last, the second with the second-last, and stop in the middle.

| left | right | swap | array |
|---|---|---|---|
| 0 | 3 | 1 ↔ 4 | [4, 2, 3, 1] |
| 1 | 2 | 2 ↔ 3 | [4, 3, 2, 1] |
| 2 | 1 | left isn’t smaller any more, stop | |

O(n) time and O(1) space. **Edges:** an empty array and one element. The loop doesn’t run, and that’s correct.

::use g04

## 2. Second largest

**The task:** in [4, 9, 9, 2, 7], the answer is 7. Not 9, because both 9s are the same value. Ask about this. It’s the point where most candidates fail.

**Simple:** sort and go back from the end. O(n log n).

**Better:** one walk with two variables.

| value | largest | second | why |
|---|---|---|---|
| 4 | 4 | – | first value |
| 9 | 9 | 4 | new largest, and the old one moves down |
| 9 | 9 | 4 | equal, ignore it |
| 2 | 9 | 4 | smaller than both |
| 7 | 9 | 7 | between them |

The rule in words: *if it’s bigger than the largest, the largest moves down. If it’s between the two, it becomes the second.*

**Edges:** [5, 5] has no second largest. Starting with 0 is a mistake, because the numbers may all be negative.

::use g07

## 3. Bubble sort

**The task:** sort an array without a library.

**The idea:** compare two neighbours and swap them if they’re in the wrong order. Walk through the array like this again and again. After the first walk, the largest value has risen to the end, like a bubble in water.

Follow [5, 1, 4, 2]:

| walk | compare | result |
|---|---|---|
| 1 | 5, 1 → swap | [1, 5, 4, 2] |
| | 5, 4 → swap | [1, 4, 5, 2] |
| | 5, 2 → swap | [1, 4, 2, **5**] |
| 2 | 1, 4 → fine | [1, 4, 2, 5] |
| | 4, 2 → swap | [1, 2, **4, 5**] |
| 3 | 1, 2 → fine | no swap in this walk, so it’s sorted |

Two improvements show that you understand it:

1. The end is already sorted, so each walk can be one shorter: `length - 1 - pass`.
2. If a whole walk had no swap, stop. For a sorted array that makes it O(n).

Normally it’s O(n²), so nobody uses it for real data. Say it, and name the better ones.

| Sort | Average | Worst | Extra space | Stable? |
|---|---|---|---|---|
| Bubble | O(n²) | O(n²) | O(1) | Yes |
| Selection | O(n²) | O(n²) | O(1) | No |
| Insertion | O(n²) | O(n²) | O(1) | Yes |
| Merge | O(n log n) | O(n log n) | O(n) | Yes |
| Quick | O(n log n) | O(n²) | O(log n) | No |

**Stable** means that equal elements keep their order. If you sort students by marks, two with the same marks stay in alphabetical order. Java uses a quicksort for `int[]` and a merge sort (TimSort) for objects.

::use g05

## 4. Binary search

**The task:** find a number in a **sorted** array.

**Simple:** look at each element. O(n).

**Better:** it’s sorted, so use that. You search a name in a phone book by opening it in the middle. Is the name earlier or later? Throw one half away and repeat.

::dia 360x196 Search 11 in 1 3 5 7 9 11 13. The middle 7 is too small, so the left half goes. The new middle is 11, found | Each look throws half away.
box 6 26 46 38 | 1
box 56 26 46 38 | 3
box 106 26 46 38 | 5
box 156 26 46 38 | 7 | | no
box 206 26 46 38 | 9 | | on
box 256 26 46 38 | 11 | | on
box 306 26 46 38 | 13 | | on
text 179 84 | middle: 7 is too small, go right | m
box 206 104 46 38 | 9
box 256 104 46 38 | 11 | | ok
box 306 104 46 38 | 13
text 279 162 | middle: 11, found | m
text 180 188 | 7 numbers, only 2 looks | m
::

| low | high | middle | value there | next |
|---|---|---|---|---|
| 0 | 6 | 3 | 7 | too small, low = 4 |
| 4 | 6 | 5 | 11 | found at 5 |

Three places where people make mistakes:

- The loop needs `low <= high`, with the equals sign. Otherwise the last single element is never checked.
- After the comparison, use `middle + 1` or `middle - 1`. Without it, the loop may never end.
- `(low + high) / 2` can overflow with very large arrays. `low + (high - low) / 2` can’t. If you mention this, you make a very good impression.

O(log n) time, O(1) space. **Edges:** an empty array, a value that isn’t there (return −1).

::use g06

## 5. The missing number

**The task:** an array has n different numbers from 0 to n. One is missing. Find it.

**Simple:** for each number from 0 to n, search it in the array. O(n²). Or put all into a set: O(n) time, but O(n) space.

**Better:** a bit of school mathematics. The sum from 0 to n is n × (n + 1) / 2. Subtract all the numbers that are there. What’s left is the missing one.

[3, 0, 1]: n is 3, so the sum should be 6. 6 − 3 − 0 − 1 = **2**.

**Edges:** the sum may be larger than an `int`, so use `long`.

::use g11

## 6. The largest sum of neighbours

**The task:** in [−2, 1, −3, 4, −1, 2, 1, −5, 4], which piece has the largest sum? It’s [4, −1, 2, 1] with 6.

**Simple:** try each start and each end. O(n²).

**What’s slow?** You add the same numbers again and again. **The idea:** walk through once and ask at each number: “Does it help me to continue the piece before, or is it better to start fresh here?” If the sum so far is negative, it only pulls you down. Start again.

| value | current piece | best |
|---|---|---|
| −2 | −2 | −2 |
| 1 | 1 (start again) | 1 |
| −3 | −2 | 1 |
| 4 | 4 (start again) | 4 |
| −1 | 3 | 4 |
| 2 | 5 | 5 |
| 1 | 6 | **6** |
| −5 | 1 | 6 |
| 4 | 5 | 6 |

This is **Kadane’s algorithm**: O(n) time, O(1) space. **Edges:** if all numbers are negative, the answer is the largest single one. So start with the first value and not with 0.

::use g09

## 7. Balanced brackets

**The task:** is `{[()]}` correct? Yes. And `(]`? No.

**Why isn’t counting enough?** `)(` has one of each and is still wrong. The order matters: **the bracket that was opened last must be closed first**. “Last in, first out” is exactly a stack.

| symbol | what to do | stack |
|---|---|---|
| `{` | put it on | { |
| `[` | put it on | { [ |
| `(` | put it on | { [ ( |
| `)` | take the top: `(` fits | { [ |
| `]` | take the top: `[` fits | { |
| `}` | take the top: `{` fits | empty → correct |

**Edges:** `((` leaves something on the stack, so it’s wrong. `))` finds an empty stack, so that’s wrong too.

::use g10

## 8. If they ask for a linked list

Two tasks come up often.

**Reverse it.** Walk through the list and turn each arrow round. You need three variables, because once you turn the arrow, you’d lose the rest of the list.

```java run
class Node {
    int value;
    Node next;

    Node(int value, Node next) {
        this.value = value;
        this.next = next;
    }
}

static Node reverse(Node head) {
    Node previous = null;
    Node current = head;

    while (current != null) {
        Node rest = current.next;     // remember the rest
        // turn the arrow round
        current.next = previous;
        previous = current;           // go one step on
        current = rest;
    }

    return previous;
}

Node list = new Node(1, new Node(2, new Node(3, null)));

for (Node node = reverse(list); node != null; node = node.next) {
    System.out.print(node.value + " ");
}
```
```out
3 2 1
```

**Does it have a loop?** Send two runners. One goes one step at a time, the other goes two. If there’s a loop, the fast one catches the slow one, like on a running track. If the fast one reaches the end, there’s no loop. O(n) time and O(1) space. It’s called Floyd’s algorithm.

::recap
- Reverse: swap the ends, move inwards.
- Second largest: two variables, and ask about duplicates.
- Bubble sort: the largest rises to the end. Stop if nothing was swapped.
- Binary search: only if sorted. `low <= high`, `middle ± 1`.
- Largest sum: continue or start again.
- Brackets: a stack.
::

? k05* What is the difference between linear search and binary search?
= Linear search looks at every element, so it’s O(n), and it works with any array. Binary search halves the array each time, so it’s O(log n), but the array must be sorted.
With a million elements, linear search needs up to a million looks. Binary search needs about 20.

But the data must be sorted first, and that costs O(n log n). So if I search only once in unsorted data, linear search is better. If I search many times, sorting first pays off. Or I use a HashSet, and then each search is O(1).

Binary search also needs direct access by index. It works with an array, but not with a linked list, because going to the middle would already take n/2 steps.
~ every element, halves, sorted, O(n), O(log n)
% 50

? k06* Which sorting algorithms do you know? Which one does Java use?
= Bubble, selection and insertion sort are simple and O(n²). Merge sort and quicksort are O(n log n). Java uses a quicksort with two pivots for primitives, and TimSort, a kind of merge sort, for objects.
**Bubble sort** swaps neighbours until nothing is left to swap. **Selection sort** looks for the smallest and puts it at the front. **Insertion sort** puts each element into the right place among the sorted ones, like cards in the hand. It’s good for small or nearly sorted data.

**Merge sort** divides the array into halves, sorts each one, and merges them. It’s always O(n log n), but it needs O(n) extra memory. It’s stable.

**Quicksort** chooses a pivot, puts smaller ones to the left and larger ones to the right, and repeats this for both sides. On average it’s O(n log n) and very fast in practice. With bad pivots it’s O(n²).

For objects, Java needs a stable sort, because equal objects should keep their order. For numbers that doesn’t matter, so it takes the faster quicksort.
+ What does stable mean? :: Equal elements keep the order they had before.
~ O(n²), merge sort, quicksort, pivot, stable
% 90

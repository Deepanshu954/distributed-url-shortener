> Before I write code, I make sure that I understand the task, and I work through one example. Then I say the simplest solution and its cost, look for what makes it slow, and improve that. I write the code, run it by hand with the example, and check the edge cases.

## They grade your thinking, not only the code

In the interview, the program is usually easy: a palindrome, a sort, a second-largest number. Many candidates know it by heart, write it in silence and say “done”. That gives the interviewer nothing. Another one speaks while working, makes a small mistake, finds it in the dry run and corrects it. The second one gets the better mark.

## Six steps

::dia 360x300 Understand, example, simple solution, better solution, code, dry run | The same six steps, whatever the problem is.
dot 24 28 | 1
text 48 26 | Understand | l
text 48 44 | say the task again in your words, ask | l m
dot 24 78 | 2
text 48 76 | One small example | l
text 48 94 | write the input and the output on paper | l m
dot 24 128 | 3
text 48 126 | The simple solution, and its cost | l
text 48 144 | “I could try all pairs. That’s n squared.” | l m
dot 24 178 | 4
text 48 176 | What makes it slow? | l
text 48 194 | improve exactly this | l m
dot 24 228 | 5
text 48 226 | Write the code | l
text 48 244 | clear names, blank lines, small methods | l m
dot 24 278 | 6
text 48 276 | Dry run and edges | l
text 48 294 | go through it by hand, line by line | l m
line 24 40 24 66
line 24 90 24 116
line 24 140 24 166
line 24 190 24 216
line 24 240 24 266
::

## A full example, told aloud

**The task:** “You get an array of numbers and a target. Find two numbers whose sum is the target, and return their positions.”

**1. Understand.** “So for 2, 7, 11, 15 and the target 9, the answer is 0 and 1, because 2 plus 7 is 9. Can I assume that there is exactly one answer? May I use the same number twice?”

**2. Example.** “I’ll take 3, 8, 5, 1 with the target 6. The answer is 2 and 3.”

**3. Simple.** “I could take each number and try it with every other one. That’s two loops, so O(n²) time and O(1) space.”

**4. Better.** “What’s slow? For each number, I search the whole array for its partner. But I know exactly which number I need: the target minus this number. If I remember the numbers I’ve already seen in a HashMap, I find the partner in O(1). So O(n) time and O(n) space.”

**5. Code.**

```java run
static int[] findPair(int[] numbers, int target) {
    Map<Integer, Integer> positionByNumber = new HashMap<>();

    for (int position = 0; position < numbers.length; position++) {
        int partner = target - numbers[position];

        if (positionByNumber.containsKey(partner)) {
            return new int[] {positionByNumber.get(partner), position};
        }

        positionByNumber.put(numbers[position], position);
    }

    return new int[0];
}

System.out.println(Arrays.toString(findPair(new int[] {3, 8, 5, 1}, 6)));
System.out.println(Arrays.toString(findPair(new int[] {3, 3}, 6)));
System.out.println(Arrays.toString(findPair(new int[] {3, 4}, 6)));
```
```out
[2, 3]
[0, 1]
[]
```

**6. Dry run.** “Target 6.

| position | number | partner needed | in the map? | map after it |
|---|---|---|---|---|
| 0 | 3 | 3 | no | 3 → 0 |
| 1 | 8 | −2 | no | 3 → 0, 8 → 1 |
| 2 | 5 | 1 | no | …, 5 → 2 |
| 3 | 1 | 5 | **yes, at 2** | return 2 and 3 |

Edge cases: two equal numbers work, because I look before I store. If there is no pair, I return an empty array.”

Notice the detail in the last sentence. If you stored first and looked afterwards, a 3 would find itself.

## Big O: how the work grows

Big O doesn’t say how many seconds a program takes. It says **how the work grows when the input grows**. If you double the input:

| Big O | Name | Doubling the input means | Example |
|---|---|---|---|
| O(1) | Constant | The same work | Read an array element, HashMap get |
| O(log n) | Logarithmic | One step more | Binary search |
| O(n) | Linear | Twice the work | One loop |
| O(n log n) | – | A little more than twice | Good sorting |
| O(n²) | Quadratic | Four times the work | Two nested loops |
| O(2ⁿ) | Exponential | Hopeless | Simple recursive Fibonacci |

Feel it with a million elements. O(log n) needs 20 steps. O(n) needs a million, that’s a few milliseconds. O(n²) needs a million times a million, and that takes many minutes.

How do you find it? Count the loops.

- One loop over n: O(n). Two loops one after another: still O(n), because constants don’t count.
- A loop inside a loop: O(n²).
- The input is halved in each round: O(log n).

**Space** is counted in the same way: how much *extra* memory do I need? Two variables are O(1). A map with all elements is O(n).

## Seven ideas that solve most easy tasks

| Idea | When you see… | Example |
|---|---|---|
| Two pointers | Both ends, a sorted array | Palindrome, reverse |
| HashMap for counting | “How often”, “first that repeats” | First unique letter, anagram |
| HashSet | “Have I seen this?” | Duplicates |
| Binary search | Sorted, “find quickly” | Search in a sorted array |
| Stack | Brackets, “the last one first” | Balanced brackets |
| Running value | Largest, sum, best so far | Second largest, largest sum |
| Sliding window | “The longest/shortest piece with…” | Longest text without repeated letters |

When you’re stuck, go through this list and ask: “Would this one help?”

## If you’re stuck

Don’t be silent. Say where you are. “I have the simple solution. The slow part is the inner search. I’m thinking about whether sorting would help.” The interviewer often gives a hint, and using a hint is a good sign, not a bad one.

::care
Don’t start with the perfect solution from memory. The next question will be “why?”, and then you need the way to it anyway. Start simple, even if you know the better one.
::

::try Name the cost
Give the time complexity of each piece. `n` is the length of the array.

```java
// 1
for (int i = 0; i < n; i++)
    for (int j = i + 1; j < n; j++) count++;

// 2
for (int i = 0; i < n; i++) count++;
for (int j = 0; j < n; j++) count++;

// 3
for (int i = 1; i < n; i = i * 2) count++;

// 4
for (int i = 0; i < n; i++) binarySearch(sorted, values[i]);

// 5
for (int i = 0; i < n; i++)
    for (int j = 0; j < 10; j++) count++;
```
---
1. **O(n²).** The inner loop gets shorter, but the sum is about n²/2, and constants don’t count.
2. **O(n).** One after the other means adding: 2n.
3. **O(log n).** `i` doubles each time.
4. **O(n log n).** n times a search that costs log n.
5. **O(n).** The inner loop always has 10 steps, however long the array is. This is the trap: two nested loops aren’t always O(n²).
::

::recap
- Understand, example, simple, better, code, dry run.
- Say the cost of the simple solution before you improve it.
- Big O: how the work grows, not how many seconds.
- Constants don’t count. Nested loops multiply.
- Two pointers, counting map, set, binary search, stack, running value, window.
::

? k01* What is time complexity? What does Big O mean?
= Big O describes how the number of steps grows when the input gets bigger. It ignores constants, so it lets me compare two solutions without a stopwatch.
Seconds depend on the computer. Big O doesn’t. It says how the work grows.

If I search for a value in an unsorted array, I may have to look at every element. With twice as many elements, it’s twice the work. That’s O(n). Two nested loops are O(n²): twice the input means four times the work. Binary search halves the array each time, so it’s O(log n). For a million elements that’s only about 20 steps.

I usually give the worst case. I drop constants and small parts, so 3n + 5 is simply O(n).

Space complexity is the same idea for extra memory. Often I can trade one for the other. A HashMap costs O(n) memory but makes the search O(1).
+ What is the difference between Big O, Omega and Theta? :: Big O is an upper limit, Omega a lower limit, and Theta means that both are the same. In daily work people say Big O for all of them.
+ What is the complexity of searching in a HashMap? :: O(1) on average. In the worst case O(log n), if one bucket has become a tree.
~ grows, input, worst case, constants, halves
% 75

? k02* How do you approach a coding problem that you haven’t seen before?
= I say it in my own words and ask questions, work through a small example, give a simple solution with its cost, improve the slow part, write the code, and test it by hand.
First I make sure that I’ve understood it. Which values can come? Can the array be empty? Are there duplicates?

Then I take a small example and solve it by hand. Often I see the idea while I do it.

I start with a solution that surely works, even if it’s slow, and I say its complexity. Then I ask what makes it slow. Usually it’s a repeated search or repeated work. A HashMap, sorting, or two pointers often solve it.

After writing the code, I go through it with my example, line by line, and I check the edge cases: empty, one element, all equal, very large numbers.

If I get stuck, I say what I’ve tried and where the problem is.
~ questions, example, simple solution, slow part, dry run, edge cases
% 60

? k03 What is recursion? When is it better than a loop?
= A method that calls itself with a smaller problem until it reaches a simple case. It’s good for trees and problems that divide themselves. A loop is better when the depth can be large.
Every recursion needs two things: a **base case**, where it stops, and a step that comes closer to it. Without the base case, it never ends, and I get a `StackOverflowError`.

An example is the factorial: 5! is 5 times 4!, and 1! is 1.

Each call needs a frame on the stack. So a recursion with depth n needs O(n) memory, where a loop needs O(1). For long lists, a loop is safer.

Recursion is the natural way for trees and folders, where each part looks like the whole. And for divide and conquer, such as merge sort.

I have to be careful with repeated work. The simple recursive Fibonacci calculates the same values again and again and needs exponential time. If I store the results, it’s O(n). That’s called memoization.
~ calls itself, base case, stack, trees, memoization
% 75

? k04 What is the difference between a stack and a queue?
= A stack takes out the last element first, like a pile of plates. A queue takes out the first element first, like people waiting for a bus.
A **stack** is LIFO, last in, first out. The operations are `push`, `pop` and `peek`. I use it for the undo function, for checking brackets, and the JVM uses one for method calls.

A **queue** is FIFO, first in, first out. The operations are `offer` and `poll`. I use it for tasks that wait, for a printer, and for breadth-first search in a graph.

In Java I use `ArrayDeque` for both. The old class `Stack` still exists, but it extends `Vector` and is slower.

All these operations are O(1).
+ What is a priority queue? :: A queue that always gives the smallest or most important element first. Inside it’s a heap, and adding and removing are O(log n).
~ LIFO, FIFO, push, pop, ArrayDeque
% 50

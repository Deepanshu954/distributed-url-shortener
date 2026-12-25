> These are the short programs about numbers and text that interviewers ask most: palindrome, Fibonacci, prime, counting letters. For each one I know the simple way, the better way, and one example that I can run through by hand.

## How to use this page

Read the thinking. Then take paper, write the program without looking, and run it through by hand. Only then open the solution. Eight minutes for each one.

## 1. Palindrome

**The task:** does a word read the same from both ends? “madam” yes, “hello” no.

**Simple:** turn the text round and compare. `new StringBuilder(text).reverse().toString().equals(text)`. It works, and it’s O(n) time, but it needs O(n) extra memory for the copy.

**Better:** you don’t need the copy. Put one finger on the first letter and one on the last. If they’re equal, move both one step to the middle. If they ever differ, it isn’t a palindrome.

::dia 360x150 The word madam with one pointer at the left m and one at the right m, moving to the middle | Compare the ends, then move inwards.
box 40 40 52 44 | m | | on
box 98 40 52 44 | a
box 156 40 52 44 | d
box 214 40 52 44 | a
box 272 40 52 44 | m | | on
arrow 66 116 66 88 | left
arrow 298 116 298 88 | right
text 182 136 | they meet in the middle: yes | m
::

**With a number**, such as 121, you can’t point at digits. Build the reversed number. `number % 10` gives the last digit, and `number / 10` removes it.

| remaining | last digit | reversed |
|---|---|---|
| 121 | 1 | 1 |
| 12 | 2 | 12 |
| 1 | 1 | 121 |
| 0 | stop | 121 = 121, yes |

**Edges:** an empty text is a palindrome. A negative number isn’t, because of the minus sign. The reversed number may be too big for an `int`, so use `long`.

**They may add:** “ignore spaces and capital letters”. Then clean the text first: `text.toLowerCase().replaceAll("[^a-z0-9]", "")`.

::use g01

## 2. Fibonacci

**The task:** 0, 1, 1, 2, 3, 5, 8… Each number is the sum of the two before it. Print the first n.

**Simple:** the definition as a recursion: `fib(n) = fib(n-1) + fib(n-2)`. It’s beautiful and terribly slow, because it calculates the same values again and again. For `fib(5)`, the value `fib(2)` is calculated three times. The time is about O(2ⁿ).

::dia 360x196 The tree of calls for fib 5 shows that fib 3 is calculated twice and fib 2 three times | The coloured calls are the same work, done again.
box 148 6 64 32 | fib(5)
box 74 58 64 32 | fib(4)
box 222 58 64 32 | fib(3) | | no
box 30 110 64 32 | fib(3) | | no
box 112 110 64 32 | fib(2) | | on
box 192 110 64 32 | fib(2) | | on
box 274 110 64 32 | fib(1)
box 6 160 64 32 | fib(2) | | on
box 78 160 64 32 | fib(1)
line 160 38 116 58
line 200 38 244 58
line 96 90 68 110
line 120 90 138 110
line 244 90 228 110
line 268 90 296 110
line 54 142 42 160
line 72 142 100 160
::

**Better:** you need only the last two numbers. Keep them in two variables and go forward. That’s O(n) time and O(1) space.

| step | print previous | next = previous + current | new previous | new current |
|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 1 |
| 2 | 1 | 2 | 1 | 2 |
| 3 | 1 | 3 | 2 | 3 |
| 4 | 2 | 5 | 3 | 5 |

**Edges:** n = 0 prints nothing. The numbers grow fast: from the 48th on, an `int` is too small, so use `long`.

::use g02

## 3. Prime number

**The task:** can the number be divided only by 1 and itself?

**Simple:** try every number from 2 to n − 1. That’s O(n).

**Better:** stop at the square root. Why is that enough? Divisors come in pairs. 36 = 2 × 18 = 3 × 12 = 4 × 9 = 6 × 6. After 6, the pairs only repeat, the other way round. So if there’s no divisor up to the root, there’s none after it. That’s O(√n). For a number near a billion, it’s about 32,000 steps and not a billion.

**Dry run with 29:** 29 % 2 = 1, % 3 = 2, % 4 = 1, % 5 = 4. The next is 6, and 6 × 6 = 36 is more than 29. Stop. It’s prime.

**Edges:** 0 and 1 aren’t prime. 2 is, and it’s the only even one. `divisor * divisor` can overflow for large numbers, so calculate with `long`.

**They may ask for all primes up to n.** Then the *sieve of Eratosthenes* is better: write down all numbers, take 2 and cross out its multiples, take the next that’s left, and so on.

::use g03

## 4. Count the vowels

**The task:** how many a, e, i, o, u are in a text?

Go through the text once. Ask for each letter if it’s one of the five. O(n) time, O(1) space.

**Edges:** capital letters. Make the text lower case first. Is an empty text allowed? Then the answer is 0.

The trick `"aeiou".indexOf(letter) >= 0` is shorter than five comparisons. `indexOf` gives the position, or −1 if the letter isn’t there.

::use g12

## 5. The first letter that appears only once

**The task:** in “swiss”, the answer is “w”.

**Simple:** compare each letter with all others. O(n²).

**What makes it slow?** For each letter you count again. So count **once** and remember it. A `HashMap` from letter to number.

Then walk through the *text* again, not through the map. The map doesn’t keep the order, and you need the **first** one.

| | s | w | i | s | s |
|---|---|---|---|---|---|
| count at the end | 3 | 1 | 1 | 3 | 3 |
| first with 1? | no | **yes** | | | |

O(n) time. The space is O(k), where k is the number of different letters. For 26 letters, that’s constant.

::use g08

This one matters most on this page. Counting with a map solves a whole family of tasks: the most frequent word, duplicates, anagrams.

## 6. Three more in a few lines

**Anagram.** Do two words have the same letters, such as “listen” and “silent”? Count up for the first word and down for the second. At the end every counter must be zero.

```java run
static boolean isAnagram(String first, String second) {
    if (first.length() != second.length()) {
        return false;
    }

    int[] counts = new int[26];

    for (int i = 0; i < first.length(); i++) {
        counts[first.charAt(i) - 'a']++;
        counts[second.charAt(i) - 'a']--;
    }

    for (int count : counts) {
        if (count != 0) {
            return false;
        }
    }

    return true;
}

System.out.println(isAnagram("listen", "silent"));
System.out.println(isAnagram("hello", "world"));
```
```out
true
false
```

`letter - 'a'` turns a letter into a number from 0 to 25. This version expects only small letters from a to z, so say that, or clean the text first. The simpler way is to sort both words and compare them, which is O(n log n).

**Swap two numbers without a third variable.**

```java run
int first = 5;
int second = 9;

first = first + second;       // 14
second = first - second;      // 14 - 9 = 5
first = first - second;       // 14 - 5 = 9

System.out.println(first + " " + second);
```
```out
9 5
```

Say as well that you’d use a third variable in real code, because it’s easier to read, and the sum may overflow.

**Factorial, with recursion.** 5! = 5 × 4 × 3 × 2 × 1.

```java run
static long factorial(int number) {
    if (number <= 1) {
        return 1;
    }

    return number * factorial(number - 1);
}

System.out.println(factorial(5));
System.out.println(factorial(20));
```
```out
120
2432902008176640000
```

20! is the largest that fits into a `long`. For more, use `BigInteger`.

::recap
- Palindrome: two pointers. For a number, build the reversed one with % and /.
- Fibonacci: keep only the last two.
- Prime: up to the square root, because divisors come in pairs.
- Counting: a map or an array with 26 places, then a second walk.
- Edges: empty, one, negative, very large.
::

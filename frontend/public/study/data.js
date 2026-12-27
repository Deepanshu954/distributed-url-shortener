/* Exercises. Lessons place them by id with ::use. */
const SQLT = {
 "emp": [
  [
   "id",
   "name",
   "dept_id",
   "salary",
   "manager_id"
  ],
  [
   "1",
   "Asha",
   "10",
   "50000",
   "NULL"
  ],
  [
   "2",
   "Ravi",
   "10",
   "60000",
   "1"
  ],
  [
   "3",
   "Neha",
   "20",
   "60000",
   "1"
  ],
  [
   "4",
   "Karan",
   "20",
   "NULL",
   "3"
  ],
  [
   "5",
   "Meera",
   "NULL",
   "45000",
   "2"
  ]
 ],
 "dept": [
  [
   "id",
   "name"
  ],
  [
   "10",
   "Engineering"
  ],
  [
   "20",
   "Sales"
  ],
  [
   "30",
   "HR"
  ]
 ]
};
const TRAPS = [
 {
  "id": "s01",
  "t": "Three ways to count",
  "sql": "SELECT COUNT(*), COUNT(salary),\n       COUNT(DISTINCT salary)\nFROM emp;",
  "r": [
   [
    "count",
    "count",
    "count"
   ],
   [
    "5",
    "4",
    "3"
   ]
  ],
  "w": "`COUNT(column)` skips NULL, so Karan isn’t counted. The different salaries are 50000, 60000 and 45000."
 },
 {
  "id": "s02",
  "t": "Average with a NULL",
  "sql": "SELECT AVG(salary) FROM emp;",
  "r": [
   [
    "avg"
   ],
   [
    "53750"
   ]
  ],
  "w": "215000 divided by 4, not 5. AVG ignores NULL. It doesn’t treat it as 0."
 },
 {
  "id": "s03",
  "t": "Not equal",
  "sql": "SELECT name FROM emp\nWHERE salary <> 60000;",
  "r": [
   [
    "name"
   ],
   [
    "Asha"
   ],
   [
    "Meera"
   ]
  ],
  "w": "Karan is missing. NULL compared with anything is unknown, and WHERE keeps only rows that are true."
 },
 {
  "id": "s04",
  "t": "Equals NULL",
  "sql": "SELECT COUNT(*) FROM emp\nWHERE manager_id = NULL;",
  "r": [
   [
    "count"
   ],
   [
    "0"
   ]
  ],
  "w": "Nothing equals NULL, not even NULL. With `IS NULL` the answer is 1."
 },
 {
  "id": "s05",
  "t": "Counting after a LEFT JOIN",
  "sql": "SELECT d.name, COUNT(*), COUNT(e.id)\nFROM dept d\nLEFT JOIN emp e ON e.dept_id = d.id\nGROUP BY d.name;",
  "r": [
   [
    "name",
    "count(*)",
    "count(e.id)"
   ],
   [
    "Engineering",
    "2",
    "2"
   ],
   [
    "Sales",
    "2",
    "2"
   ],
   [
    "HR",
    "1",
    "0"
   ]
  ],
  "w": "HR has no employees, but LEFT JOIN keeps it as one row full of NULLs. `COUNT(*)` counts that row. `COUNT(e.id)` gives the right answer, 0."
 },
 {
  "id": "s06",
  "t": "Filter in WHERE or in ON",
  "sql": "SELECT d.name, e.name\nFROM dept d\nLEFT JOIN emp e ON e.dept_id = d.id\nWHERE e.salary > 55000;",
  "r": [
   [
    "dept",
    "emp"
   ],
   [
    "Engineering",
    "Ravi"
   ],
   [
    "Sales",
    "Neha"
   ]
  ],
  "w": "WHERE runs after the join and throws away HR, so the LEFT JOIN acts like an INNER JOIN. Move the condition into ON, and HR comes back with NULL: 3 rows."
 },
 {
  "id": "s07",
  "t": "NOT IN with a NULL",
  "sql": "SELECT name FROM dept\nWHERE id NOT IN (SELECT dept_id FROM emp);",
  "r": [
   [
    "name"
   ]
  ],
  "w": "No rows, although HR has no employees. Meera’s dept_id is NULL. The test `30 <> NULL` is unknown, so the whole condition is never true. Use NOT EXISTS, or a LEFT JOIN with IS NULL."
 },
 {
  "id": "s08",
  "t": "UNION",
  "sql": "SELECT dept_id FROM emp\nUNION\nSELECT id FROM dept;",
  "r": [
   [
    "dept_id"
   ],
   [
    "10"
   ],
   [
    "20"
   ],
   [
    "30"
   ],
   [
    "NULL"
   ]
  ],
  "w": "UNION removes duplicates, and here NULL counts as one value: 4 rows. UNION ALL returns all 8. The order isn’t guaranteed."
 },
 {
  "id": "s09",
  "t": "Three kinds of ranking",
  "sql": "SELECT name, salary,\n  ROW_NUMBER() OVER (ORDER BY salary DESC),\n  RANK()       OVER (ORDER BY salary DESC),\n  DENSE_RANK() OVER (ORDER BY salary DESC)\nFROM emp WHERE salary IS NOT NULL;",
  "r": [
   [
    "name",
    "salary",
    "row_number",
    "rank",
    "dense_rank"
   ],
   [
    "Ravi",
    "60000",
    "1",
    "1",
    "1"
   ],
   [
    "Neha",
    "60000",
    "2",
    "1",
    "1"
   ],
   [
    "Asha",
    "50000",
    "3",
    "3",
    "2"
   ],
   [
    "Meera",
    "45000",
    "4",
    "4",
    "3"
   ]
  ],
  "w": "RANK leaves a gap after a tie, and DENSE_RANK doesn’t. ROW_NUMBER ignores ties, so Ravi and Neha could swap."
 },
 {
  "id": "s10",
  "t": "A table joined to itself",
  "sql": "SELECT e.name, m.name\nFROM emp e\nJOIN emp m ON e.manager_id = m.id;",
  "r": [
   [
    "employee",
    "manager"
   ],
   [
    "Ravi",
    "Asha"
   ],
   [
    "Neha",
    "Asha"
   ],
   [
    "Karan",
    "Neha"
   ],
   [
    "Meera",
    "Ravi"
   ]
  ],
  "w": "Asha has no manager, so the inner join drops her. With LEFT JOIN she appears with NULL."
 },
 {
  "id": "s11",
  "t": "HAVING on a sum",
  "sql": "SELECT dept_id, SUM(salary)\nFROM emp\nGROUP BY dept_id\nHAVING SUM(salary) > 50000;",
  "r": [
   [
    "dept_id",
    "sum"
   ],
   [
    "10",
    "110000"
   ],
   [
    "20",
    "60000"
   ]
  ],
  "w": "SUM skips Karan’s NULL. Meera’s NULL department is a group of its own with 45000, and HAVING removes it."
 },
 {
  "id": "s12",
  "t": "The top row when two are equal",
  "sql": "SELECT name FROM emp\nWHERE salary IS NOT NULL\nORDER BY salary DESC\nLIMIT 1;",
  "r": [
   [
    "name"
   ],
   [
    "Ravi or Neha"
   ]
  ],
  "w": "Only one row, and which one isn’t guaranteed. To get both, use `WHERE salary = (SELECT MAX(salary) FROM emp)`. Without IS NOT NULL, PostgreSQL would put Karan first; MySQL puts NULL last here."
 }
];
const WRITES = [
 {
  "id": "w01",
  "t": "Second-highest salary",
  "sql": "SELECT MAX(salary) FROM emp\nWHERE salary < (SELECT MAX(salary) FROM emp);",
  "r": "50000"
 },
 {
  "id": "w02",
  "t": "Nth-highest salary (here N = 2)",
  "sql": "SELECT DISTINCT salary FROM (\n  SELECT salary,\n         DENSE_RANK() OVER (ORDER BY salary DESC) AS place\n  FROM emp\n  WHERE salary IS NOT NULL\n) ranked\nWHERE place = 2;",
  "r": "50000"
 },
 {
  "id": "w03",
  "t": "Salaries that appear more than once",
  "sql": "SELECT salary, COUNT(*)\nFROM emp\nWHERE salary IS NOT NULL\nGROUP BY salary\nHAVING COUNT(*) > 1;",
  "r": "60000, 2 times"
 },
 {
  "id": "w04",
  "t": "Employees who earn more than their manager",
  "sql": "SELECT e.name\nFROM emp e\nJOIN emp m ON e.manager_id = m.id\nWHERE e.salary > m.salary;",
  "r": "Ravi, Neha"
 },
 {
  "id": "w05",
  "t": "Top earner in each department",
  "sql": "SELECT dept_id, name, salary FROM (\n  SELECT dept_id, name, salary,\n         RANK() OVER (PARTITION BY dept_id\n                      ORDER BY salary DESC) AS place\n  FROM emp\n  WHERE dept_id IS NOT NULL AND salary IS NOT NULL\n) ranked\nWHERE place = 1;",
  "r": "10 Ravi 60000, 20 Neha 60000"
 },
 {
  "id": "w06",
  "t": "Departments with no employees",
  "sql": "SELECT d.name\nFROM dept d\nLEFT JOIN emp e ON e.dept_id = d.id\nWHERE e.id IS NULL;",
  "r": "HR"
 }
];
const OUTS = [
 {
  "id": "o01",
  "code": "String a = \"java\";\nString b = \"java\";\nString c = new String(\"java\");\n\nSystem.out.println((a == b) + \" \" + (a == c) + \" \" + a.equals(c));",
  "r": "true false true",
  "w": "Both literals come from the string pool. `new` always makes a separate object."
 },
 {
  "id": "o02",
  "code": "System.out.println(1 + 2 + \"3\" + 4 + 5);",
  "r": "3345",
  "w": "Left to right: 1 + 2 is 3. After the text appears, everything is joined as text."
 },
 {
  "id": "o03",
  "code": "Integer a = 127, b = 127;\nInteger c = 128, d = 128;\n\nSystem.out.println((a == b) + \" \" + (c == d));",
  "r": "true false",
  "w": "Java reuses Integer objects from -128 to 127. Outside that range, compare with `equals()`."
 },
 {
  "id": "o04",
  "code": "static int read() {\n    try {\n        return 1;\n    } finally {\n        System.out.print(\"finally \");\n    }\n}\n\nSystem.out.println(read());",
  "r": "finally 1",
  "w": "`finally` runs before the method gives back its value."
 },
 {
  "id": "o05",
  "code": "static void show(Object value) { System.out.print(\"Object\"); }\nstatic void show(String value) { System.out.print(\"String\"); }\n\nshow(null);",
  "r": "String",
  "w": "The compiler picks the most specific version that fits."
 },
 {
  "id": "o06",
  "code": "class Parent {\n    String name = \"parent\";\n    void speak() { System.out.print(\"Parent \"); }\n}\n\nclass Child extends Parent {\n    String name = \"child\";\n    void speak() { System.out.print(\"Child \"); }\n}\n\nParent p = new Child();\np.speak();\nSystem.out.println(p.name);",
  "r": "Child parent",
  "w": "Methods follow the object. Fields follow the type of the variable."
 },
 {
  "id": "o07",
  "code": "String text = \"Hello\";\ntext.concat(\" World\");\n\nSystem.out.println(text);",
  "r": "Hello",
  "w": "Strings are immutable. The new string was made and thrown away."
 },
 {
  "id": "o08",
  "code": "int i = 5;\ni = i++ + ++i;\n\nSystem.out.println(i);",
  "r": "12",
  "w": "`i++` gives 5 and makes i 6. `++i` makes it 7 and gives 7. 5 + 7 = 12."
 },
 {
  "id": "o09",
  "code": "static void change(int number, int[] numbers) {\n    number = 99;\n    numbers[0] = 99;\n}\n\nint number = 1;\nint[] numbers = {1};\nchange(number, numbers);\n\nSystem.out.println(number + \" \" + numbers[0]);",
  "r": "1 99",
  "w": "Java passes everything by value. For the array, the value is a reference, so both point to the same array."
 },
 {
  "id": "o10",
  "code": "char letter = 'A';\nletter += 1;\n\nSystem.out.println(letter + \" \" + ('A' + 1));",
  "r": "B 66",
  "w": "`+=` casts back to char. `'A' + 1` is an int."
 },
 {
  "id": "o11",
  "code": "Set<String> names = new HashSet<>();\n\nSystem.out.println(names.add(\"a\") + \" \" + names.add(\"a\") + \" \" + names.size());",
  "r": "true false 1",
  "w": "`add()` returns false when the value is already there."
 },
 {
  "id": "o12",
  "code": "List<Integer> numbers = List.of(1, 2);\nnumbers.add(3);",
  "r": "UnsupportedOperationException",
  "w": "`List.of` makes a list that can’t be changed. It compiles, then fails when it runs."
 }
];
const PROGRAMS = [
 {
  "id": "g01",
  "t": "Palindrome, text and number",
  "idea": "Reversing the text and comparing works, but it needs extra space. Two pointers moving inwards need none.",
  "cost": "O(n) time, O(1) space",
  "dry": "madam: m = m, a = a, the pointers meet, true. For 121 the reversed number grows 1, 12, 121.",
  "code": "static boolean isPalindrome(String text) {\n    int left = 0;\n    int right = text.length() - 1;\n\n    while (left < right) {\n        if (text.charAt(left) != text.charAt(right)) {\n            return false;\n        }\n        left++;\n        right--;\n    }\n\n    return true;\n}\n\nstatic boolean isPalindrome(int number) {\n    int remaining = number;\n    long reversed = 0;\n\n    while (remaining > 0) {\n        reversed = reversed * 10 + remaining % 10;\n        remaining /= 10;\n    }\n\n    return number >= 0 && reversed == number;\n}"
 },
 {
  "id": "g02",
  "t": "Fibonacci series",
  "idea": "Plain recursion repeats the same work and takes exponential time. Keep only the last two numbers instead.",
  "cost": "O(n) time, O(1) space without the list",
  "dry": "count = 7 gives 0, 1, 1, 2, 3, 5, 8.",
  "code": "static List<Long> fibonacci(int count) {\n    List<Long> series = new ArrayList<>();\n    long previous = 0;\n    long current = 1;\n\n    for (int i = 0; i < count; i++) {\n        series.add(previous);\n\n        long next = previous + current;\n        previous = current;\n        current = next;\n    }\n\n    return series;\n}"
 },
 {
  "id": "g03",
  "t": "Prime check",
  "idea": "Dividing by every smaller number is O(n). It’s enough to stop at the square root, because factors come in pairs.",
  "cost": "O(√n) time, O(1) space",
  "dry": "29: try 2, 3, 4, 5. 6 × 6 is more than 29, so it’s prime.",
  "code": "static boolean isPrime(int number) {\n    if (number < 2) {\n        return false;\n    }\n\n    for (int divisor = 2; (long) divisor * divisor <= number; divisor++) {\n        if (number % divisor == 0) {\n            return false;\n        }\n    }\n\n    return true;\n}"
 },
 {
  "id": "g04",
  "t": "Reverse an array in place",
  "idea": "Copying backwards into a new array uses extra space. Swap the two ends and move inwards.",
  "cost": "O(n) time, O(1) space",
  "dry": "[1, 2, 3, 4]: swap 1 and 4, then 2 and 3. Result [4, 3, 2, 1].",
  "code": "static void reverse(int[] values) {\n    int left = 0;\n    int right = values.length - 1;\n\n    while (left < right) {\n        swap(values, left, right);\n        left++;\n        right--;\n    }\n}\n\nstatic void swap(int[] values, int first, int second) {\n    int saved = values[first];\n    values[first] = values[second];\n    values[second] = saved;\n}"
 },
 {
  "id": "g05",
  "t": "Bubble sort",
  "idea": "Compare neighbours and swap them if they’re in the wrong order. After each pass the largest value is at the end. Stop early if nothing was swapped.",
  "cost": "O(n²) time, O(n) if already sorted, O(1) space",
  "dry": "[5, 1, 4, 2] → [1, 4, 2, 5] → [1, 2, 4, 5], then a pass with no swap ends it.",
  "code": "static void bubbleSort(int[] values) {\n    for (int pass = 0; pass < values.length - 1; pass++) {\n        boolean swapped = false;\n\n        for (int i = 0; i < values.length - 1 - pass; i++) {\n            if (values[i] > values[i + 1]) {\n                swap(values, i, i + 1);\n                swapped = true;\n            }\n        }\n\n        if (!swapped) {\n            return;\n        }\n    }\n}"
 },
 {
  "id": "g06",
  "t": "Binary search",
  "idea": "Checking every value is O(n). If the array is sorted, look at the middle and drop half each time.",
  "cost": "O(log n) time, O(1) space",
  "dry": "[1, 3, 5, 7, 9], target 7: the middle is 5, too small. Then 7, found at index 3.",
  "code": "static int binarySearch(int[] sorted, int target) {\n    int low = 0;\n    int high = sorted.length - 1;\n\n    while (low <= high) {\n        int middle = low + (high - low) / 2;\n\n        if (sorted[middle] == target) {\n            return middle;\n        }\n\n        if (sorted[middle] < target) {\n            low = middle + 1;\n        } else {\n            high = middle - 1;\n        }\n    }\n\n    return -1;\n}"
 },
 {
  "id": "g07",
  "t": "Second largest value",
  "idea": "Sorting is O(n log n). One pass is enough if I keep the largest and the second largest. Watch for duplicates of the largest.",
  "cost": "O(n) time, O(1) space",
  "dry": "[4, 9, 9, 2, 7]: largest 9, second goes 4, then 7. Answer 7. For [5, 5] there is none.",
  "code": "static Integer secondLargest(int[] values) {\n    Integer largest = null;\n    Integer second = null;\n\n    for (int value : values) {\n        if (largest == null || value > largest) {\n            second = largest;\n            largest = value;\n        } else if (value < largest && (second == null || value > second)) {\n            second = value;\n        }\n    }\n\n    return second;\n}"
 },
 {
  "id": "g08",
  "t": "First character that appears once",
  "idea": "Comparing every pair is O(n²). Count each letter first, then find the first one with a count of 1.",
  "cost": "O(n) time, O(k) space for k different letters",
  "dry": "swiss: s = 3, w = 1, i = 1. The first with 1 is w.",
  "code": "static char firstUnique(String text) {\n    Map<Character, Integer> counts = new HashMap<>();\n\n    for (char letter : text.toCharArray()) {\n        counts.put(letter, counts.getOrDefault(letter, 0) + 1);\n    }\n\n    for (char letter : text.toCharArray()) {\n        if (counts.get(letter) == 1) {\n            return letter;\n        }\n    }\n\n    return '-';\n}"
 },
 {
  "id": "g09",
  "t": "Largest sum of a subarray",
  "idea": "Trying every start and end is O(n²). At each value, either extend the current run or start again there. This is Kadane’s algorithm.",
  "cost": "O(n) time, O(1) space",
  "dry": "[-2, 1, -3, 4, -1, 2, 1, -5, 4]: the best run is 4, -1, 2, 1, so 6. All negative: the largest single value.",
  "code": "static int largestSum(int[] values) {\n    int best = values[0];\n    int current = values[0];\n\n    for (int i = 1; i < values.length; i++) {\n        current = Math.max(values[i], current + values[i]);\n        best = Math.max(best, current);\n    }\n\n    return best;\n}"
 },
 {
  "id": "g10",
  "t": "Balanced brackets",
  "idea": "Push every opening bracket on a stack. Each closing bracket must match the one on top. The stack must be empty at the end. This version expects a text with only brackets.",
  "cost": "O(n) time, O(n) space",
  "dry": "{[()]} is balanced. (] fails at the second character. (( leaves two open.",
  "code": "static boolean isBalanced(String text) {\n    Deque<Character> open = new ArrayDeque<>();\n\n    for (char symbol : text.toCharArray()) {\n        if (symbol == '(' || symbol == '[' || symbol == '{') {\n            open.push(symbol);\n        } else if (open.isEmpty() || !matches(open.pop(), symbol)) {\n            return false;\n        }\n    }\n\n    return open.isEmpty();\n}\n\nstatic boolean matches(char opening, char closing) {\n    return (opening == '(' && closing == ')')\n            || (opening == '[' && closing == ']')\n            || (opening == '{' && closing == '}');\n}"
 },
 {
  "id": "g11",
  "t": "Missing number from 0 to n",
  "idea": "A set works but needs O(n) space. The sum from 0 to n is known, so subtract every value from it.",
  "cost": "O(n) time, O(1) space",
  "dry": "[3, 0, 1]: n = 3, the sum should be 6. 6 − 4 = 2.",
  "code": "static int missingNumber(int[] values) {\n    int size = values.length;\n    long expected = (long) size * (size + 1) / 2;\n\n    for (int value : values) {\n        expected -= value;\n    }\n\n    return (int) expected;\n}"
 },
 {
  "id": "g12",
  "t": "Count the vowels",
  "idea": "Go through the text once and check each letter against the five vowels. Make it lower case first.",
  "cost": "O(n) time, O(1) space",
  "dry": "Interview: i, e, i, e. Answer 4.",
  "code": "static int countVowels(String text) {\n    int count = 0;\n\n    for (char letter : text.toLowerCase().toCharArray()) {\n        if (\"aeiou\".indexOf(letter) >= 0) {\n            count++;\n        }\n    }\n\n    return count;\n}"
 }
];

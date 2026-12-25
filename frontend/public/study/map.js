/* The lessons of the study pages: [id, title, what it covers, minutes]. The text of each one is in lessons/<id>.md. */
const CHAPTERS = [
 {
  "id": "oop",
  "t": "OOP",
  "s": "The four pillars and the design rules behind them.",
  "lessons": [
   [
    "oop-basics",
    "What OOP is",
    "Classes, objects and the four pillars",
    20
   ],
   [
    "oop-encapsulation",
    "Encapsulation",
    "Private data and the rules that protect it",
    15
   ],
   [
    "oop-abstraction",
    "Abstraction",
    "Abstract classes and interfaces",
    20
   ],
   [
    "oop-inheritance",
    "Inheritance",
    "extends, super and the diamond problem",
    20
   ],
   [
    "oop-polymorphism",
    "Polymorphism",
    "Overloading, overriding and who decides",
    20
   ],
   [
    "oop-design",
    "Design rules",
    "Composition, SOLID and three patterns",
    20
   ]
  ]
 },
 {
  "id": "sql",
  "t": "SQL",
  "s": "Learn how a query really runs, then the traps stop being traps.",
  "lessons": [
   [
    "sql-order",
    "How a query runs",
    "The real order of the clauses, and the command families",
    15
   ],
   [
    "sql-null",
    "NULL",
    "Three-valued logic, the source of most traps",
    15
   ],
   [
    "sql-joins",
    "Joins",
    "INNER, LEFT, self join, UNION",
    20
   ],
   [
    "sql-group",
    "Grouping",
    "GROUP BY, HAVING and counting",
    15
   ],
   [
    "sql-windows",
    "Subqueries and windows",
    "Second-highest salary, ranking, top of each group",
    35
   ]
  ]
 },
 {
  "id": "java",
  "t": "Core Java",
  "s": "What happens inside, not only the definitions.",
  "lessons": [
   [
    "java-jvm",
    "JVM and memory",
    "Bytecode, stack, heap, garbage collection",
    20
   ],
   [
    "java-strings",
    "Strings",
    "Immutability, the pool, StringBuilder",
    15
   ],
   [
    "java-equality",
    "Equality",
    "== , equals, hashCode and wrapper classes",
    20
   ],
   [
    "java-keywords",
    "Keywords",
    "static, final, this, super and access",
    15
   ],
   [
    "java-exceptions",
    "Exceptions",
    "Checked, unchecked, finally, throw and throws",
    20
   ],
   [
    "java-collections",
    "Collections",
    "List, Set, Map and how to choose",
    20
   ],
   [
    "java-hashmap",
    "Inside a HashMap",
    "Buckets, collisions, resizing, thread safety",
    20
   ],
   [
    "java-8",
    "Java 8 features",
    "Lambdas, streams, Optional",
    20
   ],
   [
    "java-threads",
    "Threads",
    "Races, synchronized, volatile, thread pools",
    25
   ]
  ]
 },
 {
  "id": "spring",
  "t": "Spring Boot",
  "s": "What Spring does for you, step by step.",
  "lessons": [
   [
    "spring-core",
    "Dependency injection",
    "Beans, the container and the annotations",
    20
   ],
   [
    "spring-request",
    "The path of a request",
    "From the URL to your method and back",
    20
   ],
   [
    "spring-data",
    "Data and transactions",
    "JPA, Hibernate and @Transactional",
    20
   ]
  ]
 },
 {
  "id": "programs",
  "t": "Small programs",
  "s": "A method for the code question, then twelve programs.",
  "lessons": [
   [
    "code-method",
    "How to solve on paper",
    "Six steps, Big O and the usual patterns",
    20
   ],
   [
    "code-numbers",
    "Numbers and text",
    "Palindrome, Fibonacci, prime and friends",
    40
   ],
   [
    "code-arrays",
    "Arrays and searching",
    "Sorting, searching, second largest",
    50
   ]
  ]
 },
 {
  "id": "db",
  "t": "Databases",
  "s": "Design, safety and speed.",
  "lessons": [
   [
    "db-design",
    "Keys and normal forms",
    "How to split tables without losing data",
    25
   ],
   [
    "db-transactions",
    "Transactions",
    "ACID, isolation levels and locks",
    20
   ],
   [
    "db-indexes",
    "Indexes and NoSQL",
    "How an index finds a row, and when SQL isn’t enough",
    20
   ]
  ]
 },
 {
  "id": "os",
  "t": "Operating systems",
  "s": "Processes, locks and memory.",
  "lessons": [
   [
    "os-processes",
    "Processes and threads",
    "Memory, context switches, scheduling",
    20
   ],
   [
    "os-deadlock",
    "Locks and deadlock",
    "Four conditions, mutex, semaphore",
    15
   ],
   [
    "os-memory",
    "Virtual memory",
    "Pages, page faults, thrashing",
    15
   ]
  ]
 },
 {
  "id": "net",
  "t": "Networks",
  "s": "From typing an address to seeing the page.",
  "lessons": [
   [
    "net-layers",
    "Layers, TCP and UDP",
    "Who does what when data travels",
    20
   ],
   [
    "net-url",
    "What happens when you type a URL",
    "DNS, TCP, TLS, HTTP in order",
    20
   ],
   [
    "net-http",
    "HTTP, REST and login",
    "Methods, status codes, sessions, tokens",
    25
   ]
  ]
 },
 {
  "id": "cloud",
  "t": "Cloud and DevOps",
  "s": "Where the code runs, and how it gets there.",
  "lessons": [
   [
    "cloud-basics",
    "Cloud and scaling",
    "IaaS, PaaS, SaaS, AWS, scaling out",
    20
   ],
   [
    "cloud-delivery",
    "Containers and CI/CD",
    "Docker, Kubernetes, pipelines",
    20
   ],
   [
    "cloud-services",
    "Monolith or microservices",
    "What you gain and what you pay",
    15
   ]
  ]
 },
 {
  "id": "sdlc",
  "t": "SDLC and testing",
  "s": "How teams build, test and release software.",
  "lessons": [
   [
    "sdlc-process",
    "SDLC, Agile and Scrum",
    "Phases, roles and meetings",
    20
   ],
   [
    "sdlc-testing",
    "Testing and production",
    "Test levels, and what to do when it breaks",
    20
   ]
  ]
 },
 {
  "id": "ai",
  "t": "AI",
  "s": "How the tools work, and how to work with them.",
  "lessons": [
   [
    "ai-basics",
    "LLMs, RAG and agents",
    "How they work and why they invent things",
    25
   ],
   [
    "ai-work",
    "Working with AI code",
    "Prompts, review and what AI does to jobs",
    15
   ]
  ]
 }
];

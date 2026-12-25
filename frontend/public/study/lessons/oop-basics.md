> Object-oriented programming means building a program from objects. Each object keeps its own data together with the methods that work on that data. A class is the blueprint, and an object is one real thing made from it. OOP stands on four pillars: encapsulation, abstraction, inheritance and polymorphism.

## Why it exists

A small program works fine as a list of functions that share some variables. The trouble starts when it grows. Suppose a bank program keeps `balance` as a plain variable that any function can change. One day the balance is negative. Which function did it? You have to read all of them.

OOP fixes this by putting the data and the code that may change it in one place. Now only the `Account` class can change a balance. If the balance is wrong, the bug is inside `Account`, and you read one file instead of a hundred.

That is the whole idea: **keep data and the code responsible for it together**. The four pillars are four ways to use this one idea.

## Class and object

A class is a description. It says that every account has an owner and a balance, and that you can deposit money. An object is one real account, with its own values.

```java run
class Account {
    private final String owner;
    private int balance;

    Account(String owner, int balance) {
        this.owner = owner;
        this.balance = balance;
    }

    void deposit(int amount) {
        balance += amount;
    }

    String summary() {
        return owner + " has " + balance;
    }
}

Account ashaAccount = new Account("Asha", 500);
Account raviAccount = new Account("Ravi", 900);

ashaAccount.deposit(100);

System.out.println(ashaAccount.summary());
System.out.println(raviAccount.summary());
```
```out
Asha has 600
Ravi has 900
```

Asha’s deposit didn’t touch Ravi’s account, because each object has its own copy of the fields. Every object has three things:

- **State:** the values in its fields right now, such as Asha and 600.
- **Behaviour:** what it can do, which is its methods. All accounts share the same methods.
- **Identity:** it is *this* object and no other. Two accounts with equal values are still two accounts.

::dia 360x236 Two variables on the stack point to two Account objects on the heap, and both use the methods of one class | The variables hold references. The objects live on the heap. The methods are stored once, with the class.
group 6 6 126 152 | Stack
box 16 38 106 44 | ashaAccount | a reference
box 16 98 106 44 | raviAccount | a reference
group 184 6 170 152 | Heap
box 196 38 146 44 | Account object | Asha, 600 | on
box 196 98 146 44 | Account object | Ravi, 900 | on
arrow 122 60 194 60
arrow 122 120 194 120
box 70 180 220 48 | class Account | deposit(), summary()
::

### What happens when you write new

1. Java loads the class, if this is the first time it is used.
2. It takes memory on the heap for the fields and fills them with default values, `null` and `0`.
3. It runs the constructor, which puts the real values in.
4. It gives back a **reference**, the address of the object. Your variable stores that reference, not the object itself.

Step 4 explains a common trap. `Account copy = ashaAccount;` doesn’t copy the account. Both variables now point to the same object, so a deposit through one is visible through the other.

## The four pillars in one program

Think about paying in an app. This short program uses all four pillars. Learn to write it without help, because it answers half of all OOP questions.

```java run
// abstraction: says WHAT, not HOW
abstract class Payment {
    // encapsulation: nobody outside can change it
    private final int amount;

    Payment(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        this.amount = amount;
    }

    int getAmount() {
        return amount;
    }

    abstract String pay();
}

// inheritance: gets the amount and its check
class CardPayment extends Payment {
    CardPayment(int amount) {
        super(amount);
    }

    @Override
    String pay() {
        return "Card charged: " + getAmount();
    }
}

class UpiPayment extends Payment {
    UpiPayment(int amount) {
        super(amount);
    }

    @Override
    String pay() {
        return "UPI request sent: " + getAmount();
    }
}

List<Payment> payments = List.of(new CardPayment(500), new UpiPayment(250));

// polymorphism: one call, two behaviours
for (Payment payment : payments) {
    System.out.println(payment.pay());
}
```
```out
Card charged: 500
UPI request sent: 250
```

| Pillar | The question it answers | In the payment app | What you gain |
|---|---|---|---|
| Encapsulation | Who may change this data? | The amount is private and checked once, in the constructor | Wrong values can’t get in |
| Abstraction | What does the caller need to know? | The checkout screen only calls `pay()` | The inside can change without breaking the screen |
| Inheritance | What do these things share? | Card and UPI both get the amount from `Payment` | Common code is written once |
| Polymorphism | Which version runs? | The same `pay()` runs card code or UPI code | A new payment type needs no change in the loop |

The last cell is the strongest argument for OOP. When you add `WalletPayment`, you write one new class. The loop above stays exactly as it is.

## Is Java fully object-oriented?

No, and interviewers like this follow-up. Java has eight **primitive types** (`int`, `char`, `boolean` and others) that are not objects. It also has `static` methods, which you call without any object. So Java is called object-oriented, but not *purely* object-oriented.

::mine
`SnowflakeIdGenerator` is a good first example. Its **state** is the last timestamp and the sequence number. Its **behaviour** is `nextId()`. The whole app uses one object of it, because two objects with the same node number could create the same ID.
::

::care
Many students say the four names and stop. The interviewer then knows that you memorised a list. Give one line and one example for each pillar, and use the same example for all four. It sounds connected, and you won’t get lost.
::

::try Two variables, one object
What does this program print? Write the four answers on paper first.

```java
class Book {
    String title;
    int price;

    Book(String title, int price) {
        this.title = title;
        this.price = price;
    }
}

Book first = new Book("Java", 500);
Book second = first;
Book third = new Book("Java", 500);

second.price = 300;

System.out.println(first.price);
System.out.println(third.price);
System.out.println(first == second);
System.out.println(first == third);
```
---
**300, 500, true, false.**

`second = first` copies the reference and not the book. So both variables point to the same object, and the new price is visible through both. `third` is a book of its own. It has the same title and had the same price, but it’s a different object, so `==` gives false.

There were three variables but only two objects. Drawing the boxes and arrows makes such questions easy.
::

::recap
- A class is a blueprint. An object is one real thing, with state, behaviour and identity.
- Encapsulation decides who may change the data.
- Abstraction shows what a thing does and hides how.
- Inheritance lets a class reuse another class.
- Polymorphism lets one call run different code, depending on the object.
::

? j01* What is OOP? Name the four pillars.
= OOP is a way of building a program from objects, which keep data and the methods for it together. The four pillars are encapsulation, abstraction, inheritance and polymorphism.
Object-oriented programming organises code around objects. An object has state, which is its data, and behaviour, which is its methods. The main benefit is that the data and the code allowed to change it live in one place, so a large program stays easy to change.

It has four pillars. I’ll use a payment app for all of them.

- **Encapsulation** means the data is private and changes only through methods. The payment amount is private, and the constructor rejects zero or a negative number.
- **Abstraction** means showing what something does and hiding how. The checkout screen calls `pay()` and doesn’t know how the bank is contacted.
- **Inheritance** means a class takes the fields and methods of another class. `CardPayment` and `UpiPayment` both extend `Payment`, so the common code is written once.
- **Polymorphism** means the same call behaves differently for different objects. `payment.pay()` runs the card version or the UPI version, and Java decides that at run time.

Together they let me add a new payment type by writing one new class, without touching the old code.
+ Which pillar do you find most useful? :: Polymorphism. It lets new code fit in without changing old code. In my project the rest of the app calls `EventPublisher`, and I can switch between Kafka and an in-memory version without changing the callers.
+ Is Java 100% object-oriented? :: No. It has eight primitive types that are not objects, and static methods that run without an object.
~ objects, state, behaviour, private, extends, run time
% 90

? j50* What is the difference between a class and an object?
= A class is a blueprint that describes fields and methods. An object is a real instance of that class, with its own values in memory.
A class is a definition that I write once. It says which fields and methods its objects will have. The class itself holds no account balance or student name.

An object is created at run time with `new`. It gets its own memory on the heap, and its own copy of the instance fields. So from one `Account` class I can create a thousand accounts, each with a different owner and balance.

An object has state, behaviour and identity. State is its current values. Behaviour is its methods, which are stored once with the class and shared by all objects. Identity means that two objects are different even if their values are equal. That is why `==` on two such objects gives false.
+ Where are they stored? :: The object is on the heap. A local variable on the stack holds only a reference to it. Class information is kept in a separate area called the metaspace.
+ How many objects does `Account a;` create? :: None. It only declares a reference. An object is created when `new` runs.
~ blueprint, instance, heap, reference, new
% 60

? j51 Why do we need OOP? What is wrong with procedural code?
= In procedural code, data and functions are separate, so any function can change any data. OOP keeps them together, which makes large programs safer to change.
Procedural code is a list of steps and functions that work on shared data. For a small script that is simple and good. In a large program it becomes hard, because any function can change the shared data. When a value is wrong, I must check every function. When the shape of the data changes, I must change every function that uses it.

OOP puts the data behind methods. If a balance is wrong, the bug is inside one class. If I change how the balance is stored, only that class changes, because the other classes call its methods and never touch the field.

OOP also gives reuse through inheritance and composition, and flexibility through polymorphism. So the real benefit isn’t that programs run faster. They don’t. The benefit is that a team can change a big program without breaking it.
+ Does OOP have disadvantages? :: Yes. It needs more design, it can create too many small classes, and deep inheritance is hard to follow. For a short script, a few functions are better.
~ shared data, methods, reuse, change
% 60

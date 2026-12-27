> Dependency injection means that a class doesn’t create the objects it needs. Somebody else creates them and hands them in, usually through the constructor. In Spring, that somebody is the container. The objects it manages are called beans.

## The problem

Look at a service that creates its own helper.

```java
class OrderService {
    private final EmailSender sender = new EmailSender("smtp.company.com", 587);

    void placeOrder(String item) {
        sender.send("Order: " + item);
    }
}
```

Three things are wrong.

1. `OrderService` knows how an `EmailSender` is built. If its constructor changes, this class changes too.
2. You can’t swap it. For SMS, you must edit this class.
3. You can’t test it. Every test sends a real email.

Now turn it round. The class only says **what** it needs.

```java run
interface MessageSender {
    void send(String text);
}

class OrderService {
    private final MessageSender sender;

    OrderService(MessageSender sender) {
        this.sender = sender;
    }

    void placeOrder(String item) {
        sender.send("Order: " + item);
    }
}

// in a test, a simple fake is enough
List<String> sent = new ArrayList<>();
OrderService service = new OrderService(sent::add);

service.placeOrder("a book");
System.out.println(sent);
```
```out
[Order: a book]
```

This is dependency injection, and there is no Spring in it at all. It’s just a constructor. **Spring only does the boring part:** it creates all the objects in the right order and puts them together.

## Inversion of control

Normally your code decides when to create an object. With Spring, the framework decides. It creates your objects, connects them, and calls your methods when a request arrives. The control is turned round, so it’s called **inversion of control**, IoC. A short way to remember it: “Don’t call us, we’ll call you.”

IoC is the idea. **Dependency injection is one way to do it.**

## What Spring does at the start

::dia 360x272 Spring scans the packages for annotated classes, creates the beans in the right order, injects them through constructors, and keeps them in the application context | This happens once, when the app starts.
box 60 6 240 46 | 1. Scan | find @Service, @Repository, …
arrow 180 52 180 72
box 60 76 240 46 | 2. Order | who needs whom?
arrow 180 122 180 142
box 60 146 240 46 | 3. Create | new RedirectService(cache, …) | on
arrow 180 192 180 212
box 60 216 240 46 | 4. Keep | in the ApplicationContext | on
::

- A **bean** is an object that Spring creates and manages.
- The **ApplicationContext** is the container that holds all beans.
- **Component scan** is the search for annotated classes. It starts in the package of your main class.

## The annotations

| Annotation | For which class? | What is special? |
|---|---|---|
| `@Component` | Any class that Spring should manage | The general one |
| `@Service` | Business logic | Nothing extra. It tells the reader what the class is for |
| `@Repository` | Database access | Turns database errors into Spring’s own exceptions |
| `@RestController` | Handles HTTP requests | The return value becomes JSON |
| `@Configuration` with `@Bean` | Objects of classes you can’t annotate | You write the method that creates the object |

`@Service`, `@Repository` and `@RestController` are all special forms of `@Component`.

`@SpringBootApplication` on the main class is three annotations in one: `@Configuration`, `@ComponentScan` and `@EnableAutoConfiguration`.

### If there are two candidates

If two beans implement `EventPublisher`, Spring doesn’t know which one to inject, and the app doesn’t start. You can help it:

- `@Primary` on one class: take this one if nobody says anything else.
- `@Qualifier("name")` at the parameter: I want exactly this one.
- `@ConditionalOnProperty`: create this bean only if a setting is on.

## Scopes

By default, a bean is a **singleton**: one object for the whole application. All requests use the same `RedirectService` at the same time. So a service must **not keep data of one request in a field**. Another request would overwrite it. Keep it in local variables.

Other scopes: `prototype` gives a new object each time, and `request` one for each HTTP request.

## Spring or Spring Boot?

**Spring** is the framework with the container, web, data and so on. In the past, you needed many lines of configuration to start.

**Spring Boot** makes that easy:

- **Auto-configuration:** it looks at what is on the classpath. If there is a PostgreSQL driver, it prepares a connection pool.
- **Starters:** one dependency brings everything for a topic, in matching versions. For web apps it’s `spring-boot-starter-web`. Since Spring Boot 4, it’s called `spring-boot-starter-webmvc`.
- **A built-in server:** Tomcat is inside the JAR. You start your app with `java -jar app.jar`.

::mine
`RedirectService` shows it in one line. It gets a cache, a router, a repository and a publisher through its constructor. It doesn’t know whether Kafka is on.

`KafkaEventPublisher` has `@Primary` and `@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")`. If the setting is on, Spring creates it and prefers it. If it’s off, this bean doesn’t exist, and Spring injects `InProcessEventPublisher`. One setting, and no change in the code.
::

::care
Don’t inject into fields with `@Autowired`. It works, but the field can’t be `final`, and you can’t create the object in a test without Spring. Say that you use **constructor injection**. With only one constructor, `@Autowired` isn’t even necessary.
::

::try Three mistakes in one bean
This service works on your laptop. In production, customers find strange things in their cart. What’s wrong?

```java
@Service
public class CartService {

    @Autowired
    private PriceService prices;

    private final List<String> items = new ArrayList<>();

    public void add(String item) {
        items.add(item);
    }
}
```
---
1. **Everybody shares one cart.** The bean is a singleton, so there is only one list for all customers. This is the real bug. Keep the cart in the database, in Redis or in the session, under the ID of the customer.
2. **The list isn’t thread-safe.** Many requests change the same `ArrayList` at the same time.
3. **Field injection.** It isn’t the cause of the bug, but the field can’t be final, and the class can’t be tested without Spring. Use the constructor.

On your laptop there was only one user, so you didn’t notice it.
::

::recap
- Dependency injection: a class gets what it needs through the constructor.
- IoC is the idea, dependency injection is the technique.
- Bean: an object managed by Spring. ApplicationContext: the container.
- `@Service`, `@Repository` and `@RestController` are special `@Component`s.
- Beans are singletons, so no request data in fields.
- Spring Boot: auto-configuration, starters, built-in server.
::

? j31* What is dependency injection? What is inversion of control?
= Dependency injection means that a class gets the objects it needs from outside and doesn’t create them. Inversion of control is the general idea that the framework, and not my code, creates and connects the objects.
Suppose `OrderService` needs something that sends messages. If it writes `new EmailSender()`, it’s tied to email. I can’t change it without editing the class, and every test sends real emails.

With dependency injection, the constructor asks for a `MessageSender`, which is an interface. The class doesn’t know which version it gets. In production it’s the email version, and in a test it’s a simple fake.

In Spring, the container does this. At the start it finds my classes, creates one object of each, and passes them into the constructors. These objects are called beans.

Inversion of control is the name of the bigger idea. Normally my code is in control and creates objects. Here the framework does it.

In my project, `RedirectService` gets its cache, its router and its publisher in this way. Whether the publisher uses Kafka is decided by a setting.
+ Which types of injection are there? :: Constructor, setter and field injection. I prefer the constructor. The fields can be final, and I see at once what the class needs.
+ What if two beans depend on each other? :: That is a circular dependency. With constructors, the app doesn’t start. It usually means that the two classes should be split in another way.
~ constructor, interface, container, bean, loosely coupled
% 90

? j32* What is the difference between @Component, @Service, @Repository and @RestController?
= All four tell Spring to create and manage the object. `@Service` marks business logic, `@Repository` marks database access and translates its exceptions, and `@RestController` handles HTTP requests and returns JSON.
`@Component` is the general one. The other three are special forms of it.

`@Service` has no extra function. It tells the next developer that the business logic is here.

`@Repository` does more. Each database has its own error types. Spring turns them into its own exceptions, such as `DataIntegrityViolationException`. So my service doesn’t depend on PostgreSQL.

`@RestController` is `@Controller` plus `@ResponseBody`. The return value of a method goes directly into the answer, as JSON. With a plain `@Controller`, it would be the name of an HTML page.
+ When do you need @Bean? :: When I want Spring to manage an object of a class that isn’t mine, such as a Redis client. I write a method that creates it, in a `@Configuration` class.
~ managed, business logic, exceptions, JSON
% 60

? j73* What is the difference between Spring and Spring Boot?
= Spring is the framework. Spring Boot is built on top of it and removes the setup work, with auto-configuration, starters and a built-in server.
With Spring alone, I had to configure many things by hand: the web server, the database connection, the JSON library, and versions that fit together.

Spring Boot does three things.

- **Auto-configuration.** It sees which libraries are there and configures them with sensible defaults. I can change each of them.
- **Starters.** One dependency brings all the libraries for a topic, in versions that work together.
- **A built-in server.** Tomcat is inside my JAR, so I can start the app anywhere with `java -jar`. That’s perfect for Docker.

There are also useful extras for running it, such as health checks and metrics with Actuator.
+ What does @SpringBootApplication do? :: It joins three annotations: configuration, component scan and auto-configuration.
~ auto-configuration, starters, built-in server
% 60

? j74 What is the default scope of a Spring bean? Is it thread-safe?
= The default is singleton: one object for each application context. It isn’t automatically thread-safe. It’s safe if it has no changing fields.
Spring creates one object of each service, and all requests share it. Many threads call its methods at the same time.

That’s fine as long as the object is stateless. Local variables belong to one thread, and final fields that point to other services don’t change.

It becomes dangerous if I store data of a request in a field, for example the current user. Another request overwrites it, and a user might see the data of somebody else.

If I really need state, I use a thread-safe type or a database. In my project, `SnowflakeIdGenerator` is a singleton with state, and so its method is synchronized.
+ Which other scopes are there? :: `prototype` creates a new object each time. In web apps there are also `request` and `session`.
~ singleton, stateless, shared, fields
% 60

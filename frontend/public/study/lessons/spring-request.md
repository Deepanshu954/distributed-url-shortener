> A request first passes the filters. Then the DispatcherServlet finds the controller method that fits the URL and the HTTP method. The controller calls a service, the service uses a repository, and the result travels back and is turned into JSON.

## The whole journey

::dia 360x372 The request passes Tomcat, filters, the DispatcherServlet, the controller, the service and the repository, and reaches the database | Down with the request, up with the answer.
box 90 6 180 40 | Tomcat | takes the connection
arrow 180 46 180 64
box 90 68 180 40 | Filters | rate limiter, request ID | on
arrow 180 108 180 126
box 90 130 180 40 | DispatcherServlet | which method fits?
arrow 180 170 180 188
box 90 192 180 40 | Controller | HTTP in, HTTP out | on
arrow 180 232 180 250
box 90 254 180 40 | Service | the business rules | on
arrow 180 294 180 312
box 90 316 180 40 | Repository | reads and writes rows | on
text 40 92 | 429? | m
line 60 88 87 88
line 270 336 308 336
line 308 336 308 212
arrow 308 212 273 212
text 315 278 | back | m l
::

1. **Tomcat** accepts the connection and takes a thread from its pool.
2. **Filters** run before everything else. They’re the right place for things that concern every request: limits, security, logging. A filter can also stop the request here.
3. The **DispatcherServlet** is Spring’s front door. There is only one. It knows all the methods with `@GetMapping`, `@PostMapping` and so on, and it picks the one that fits.
4. Spring reads the JSON body and turns it into a Java object. That is done by a library called **Jackson**.
5. The **controller** calls the **service**, and the service calls the **repository**.
6. The result goes back up. Jackson turns it into JSON.
7. If an exception was thrown somewhere, a class with `@RestControllerAdvice` turns it into a proper error answer.

## Three layers, three jobs

| Layer | Its job | What does not belong here |
|---|---|---|
| Controller | Knows HTTP: paths, status codes, JSON | Business rules, SQL |
| Service | Knows the rules: may this link be edited? | HTTP, SQL |
| Repository | Knows the database | Rules |

Why this separation? You can test a service without a web server. And if you add another way to call it, for example Kafka, you use the same service again.

## A controller from my project

```java
@PostMapping({"/api/shorten", "/api/links"})
public ResponseEntity<UrlResponse> create(
        @RequestBody CreateUrlRequest request,
        @RequestHeader(value = "Idempotency-Key", required = false) String key) {

    CreationResult result = urlService.create(request, key);

    HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
    return ResponseEntity.status(status).body(result.url());
}
```

(This is slightly shortened.) Explain it line by line:

- `@PostMapping`: this method answers a POST to `/api/shorten`, and also to the older name `/api/links`.
- `@RequestBody`: take the JSON of the body and make a `CreateUrlRequest` from it.
- `@RequestHeader`: read this header. It isn’t required.
- `ResponseEntity`: the body **and** the status code. A new link gives **201 Created**. A repeated request with the same key gives **200 OK**.

### Where the values come from

| Annotation | Reads from | Example |
|---|---|---|
| `@PathVariable` | The path | `/api/links/abc1234` |
| `@RequestParam` | After the question mark | `/api/links?page=2` |
| `@RequestBody` | The JSON body | `{"longUrl": "https://…"}` |
| `@RequestHeader` | A header | `Idempotency-Key: 42` |

## Errors in one place

Without help, every controller would need its own `try` and `catch`. Spring lets you collect this in one class.

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<Map<String, String>> notFound() {
        return body(HttpStatus.NOT_FOUND, "not found");
    }
}
```

Yours translates like this:

| Exception | Status |
|---|---|
| `ValidationException` | 400 Bad Request |
| `UnauthorizedException` | 403 Forbidden |
| `NotFoundException` | 404 Not Found |
| `AliasConflictException` | 409 Conflict |
| `InfraUnavailableException` | 503 Service Unavailable |
| Everything else | 500, with only “internal error” as the text |

The last line matters. Never send the message of an unknown exception to the user. It may contain table names or paths, and that helps an attacker.

## Filter, interceptor or advice?

- **Filter:** before Spring’s front door. It sees every request, even for static files. Your rate limiter is one.
- **Interceptor:** after the front door. It already knows which controller method will run.
- **Aspect (AOP):** around any method of a bean. `@Transactional` works in this way.

::care
“The controller talks to the database” is what an interviewer hears if you skip the service. Always name the three layers, and say what each one is responsible for.
::

::try Design a small API
A library needs these functions: show all books of one author, show one book, add a book, change its shelf, and delete it. For each one, write the method, the path, where the values come from, and the status code if it works.
---
| Function | Request | Values from | Success |
|---|---|---|---|
| Books of one author | `GET /api/books?author=Rao` | `@RequestParam` | 200 |
| One book | `GET /api/books/7` | `@PathVariable` | 200, or 404 |
| Add a book | `POST /api/books` | `@RequestBody` | 201 |
| Change the shelf | `PATCH /api/books/7` | `@PathVariable` and `@RequestBody` | 200 |
| Delete it | `DELETE /api/books/7` | `@PathVariable` | 204 |

The path is always a noun, `books`. If you wrote `/addBook` or `/deleteBook`, think of the rule: the verb is in the method.
::

::recap
- Filters, DispatcherServlet, controller, service, repository, and back.
- Jackson turns JSON into objects and objects into JSON.
- The controller knows HTTP, the service knows the rules, the repository knows the database.
- `@PathVariable` for the path, `@RequestParam` for the query, `@RequestBody` for JSON.
- One `@RestControllerAdvice` turns exceptions into answers.
::

? j33* What happens when a request reaches a Spring Boot application?
= It passes the filters, then the DispatcherServlet finds the controller method. The controller calls a service, the service calls a repository, and the result comes back and is turned into JSON.
1. Tomcat accepts the connection and gives the request to a thread.
2. It goes through the filters. In my project one of them is the rate limiter. If the client has used up its limit, the answer is 429, and the request never reaches a controller.
3. The `DispatcherServlet` looks for the method that fits the path and the HTTP method.
4. Spring fills the parameters: path variables, headers, and the JSON body, which Jackson turns into an object.
5. The controller calls the service, which contains the rules. The service uses a repository to reach the database.
6. The result goes back, and Jackson turns it into JSON.
7. If something throws an exception, my `GlobalExceptionHandler` turns it into the right status code.
+ What is the difference between a filter and an interceptor? :: A filter runs before the DispatcherServlet and sees every request. An interceptor runs after it and knows which controller method will be called.
~ filter, DispatcherServlet, controller, service, repository, JSON
% 75

? j75* Why do you separate controller, service and repository?
= Each layer has one job. The controller handles HTTP, the service holds the business rules, and the repository talks to the database. So I can change and test each one alone.
The **controller** reads the request, calls one service method, and chooses the status code. It has no rules inside.

The **service** decides things. May this link be edited? Is the token right? It doesn’t know anything about HTTP, so I can also call it from a Kafka consumer or from a test.

The **repository** only reads and writes data.

If I mixed everything in the controller, I couldn’t test a rule without starting a web server. And if the table changed, I would have to edit the web code.

It’s the principle of single responsibility, applied to the whole application.
~ one job, rules, test, single responsibility
% 60

? j76 How do you handle errors in a REST API with Spring?
= The services throw specific exceptions, and one class with `@RestControllerAdvice` turns each type into the right status code and a short JSON message.
For example, a service throws `NotFoundException` when a short code doesn’t exist. It doesn’t know about HTTP. The handler has a method with `@ExceptionHandler(NotFoundException.class)`, which returns a 404.

So the controllers need no `try` blocks, and all errors have the same form.

For unknown exceptions there is a last method. It writes the full error into the log, but the client gets only a 500 with a general text. Details such as SQL or file paths could help an attacker.
~ @RestControllerAdvice, @ExceptionHandler, status code, log
% 60

? j77 What is the difference between @PathVariable, @RequestParam and @RequestBody?
= `@PathVariable` reads a part of the path. `@RequestParam` reads a value after the question mark. `@RequestBody` turns the JSON body into an object.
- `GET /api/links/abc1234` → `@PathVariable String shortCode`. I use it to say **which** resource I mean.
- `GET /api/links?page=2&size=20` → `@RequestParam int page`. I use it for filters, sorting and pages.
- `POST /api/links` with a JSON body → `@RequestBody CreateUrlRequest request`. I use it for the data that I want to create or change.
~ path, question mark, JSON body
% 40

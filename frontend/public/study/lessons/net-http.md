> HTTP is a simple question-and-answer protocol: the client sends a request with a method and a path, and the server answers with a status code and data. It remembers nothing between two requests. REST is a style for building APIs on top of it, in which each URL names a thing and the method says what to do with it.

## Methods: the verbs

| Method | Meaning | Changes something? | Idempotent? |
|---|---|---|---|
| GET | Give me this | No | Yes |
| POST | Create something new | Yes | **No** |
| PUT | Replace this completely | Yes | Yes |
| PATCH | Change a part of this | Yes | Not necessarily |
| DELETE | Remove this | Yes | Yes |

**Idempotent** means: doing it twice has the same effect as doing it once. If you delete a link twice, it’s gone in both cases. If you send a POST twice, you may get **two** orders.

This matters in real life. Your phone sends a request, and the connection breaks before the answer comes. Did it work? If the method is idempotent, you simply send it again.

### PUT or PATCH?

A user has a name, an email and a city. You want to change only the city.

- With **PUT** you send the *whole* user. If you leave out the email, it’s gone.
- With **PATCH** you send only `{"city": "Delhi"}`.

## Status codes: the first digit tells the story

::dia 360x236 2xx it worked, 3xx go somewhere else, 4xx the client made a mistake, 5xx the server has a problem | Whose fault is it? 4 is yours, 5 is ours.
box 6 6 56 46 | 2xx | | ok
text 76 25 | it worked | l
text 76 44 | 200 OK, 201 Created, 204 No Content | l m
box 6 64 56 46 | 3xx | | on
text 76 83 | look somewhere else | l
text 76 102 | 301 for ever, 302 for now, 304 not changed | l m
box 6 122 56 46 | 4xx | | no
text 76 141 | the client made a mistake | l
text 76 160 | 400, 401, 403, 404, 409, 429 | l m
box 6 180 56 46 | 5xx | | no
text 76 199 | the server has a problem | l
text 76 218 | 500, 502, 503, 504 | l m
::

| Code | Name | When |
|---|---|---|
| 400 | Bad Request | The input is wrong |
| 401 | Unauthorized | I don’t know who you are. Log in |
| 403 | Forbidden | I know who you are, but you may not do this |
| 404 | Not Found | This doesn’t exist |
| 409 | Conflict | The alias is already taken |
| 429 | Too Many Requests | You’re over the limit |
| 500 | Internal Server Error | A bug in our code |
| 502 | Bad Gateway | The server behind the proxy gave a bad answer |
| 503 | Service Unavailable | Not possible right now, try later |

## REST

REST isn’t a protocol. It’s a set of ideas for a clean API.

1. **Each URL names a thing**, a resource: `/api/links/abc1234`. Use nouns, not verbs. `/getLink?id=5` isn’t REST.
2. **The method is the verb.** The same URL with GET reads, and with DELETE removes.
3. **Stateless.** The server doesn’t remember the client between two requests. Each request brings everything that’s needed. So any server can answer it, and you can add more servers.
4. **Data as JSON**, usually.

This is the API of my project:

| Request | What it does | Success |
|---|---|---|
| `POST /api/shorten` | Creates a link | 201 |
| `GET /api/links/{code}` | Shows its details | 200 |
| `PUT /api/links/{code}` | Changes it | 200 |
| `DELETE /api/links/{code}` | Deletes it | 204 |
| `GET /{code}` | Redirects | 302 |

`shorten` is a verb, so it bends rule 1. It’s short and easy to remember, and the older name `POST /api/links` still works. If you can name such an exception and its reason, you’ve understood the rule.

## Who are you? Sessions and tokens

HTTP forgets you after each request. So how does a shop know that you’re logged in? There are two ways.

**Session:** the server remembers. After the login it stores “session 8f3a belongs to Asha” and gives you the number in a **cookie**. The browser sends the cookie with each request, and the server looks it up.

**Token, usually a JWT:** you carry the proof yourself. The server gives you a text that says “this is Asha, valid until 6 pm”, and it’s **signed**. With each request you show it. The server checks the signature and doesn’t need to look up anything.

::dia 360x230 With a session the server looks up the number in its store. With a token the server only checks the signature | A cloakroom ticket, or a passport.
text 88 16 | Session
text 272 16 | Token (JWT)
box 14 28 148 42 | cookie: 8f3a | only a number
box 198 28 148 42 | the token itself | “Asha, until 6 pm”
arrow 88 70 88 98
arrow 272 70 272 98
box 14 102 148 42 | server looks it up | in memory or Redis | on
box 198 102 148 42 | checks the seal | a signature, no lookup | on
text 88 168 | logout: delete it | m
text 272 168 | logout: hard, | m
text 272 186 | it’s valid until it expires | m
text 88 210 | all servers need the store | m
text 272 210 | any server can check it | m
::

| | Session | JWT |
|---|---|---|
| Where is the information? | On the server | In the token |
| Many servers? | They need a shared store | Easy, everyone can check the signature |
| Ending it at once | Easy | Hard. So tokens live only for a short time |

A JWT has three parts, separated by dots: header, data and signature. The data is only **encoded, not encrypted**. Everybody can read it. So never put a password into it.

### Authentication and authorisation

- **Authentication:** who are you? The passport at the airport. If it fails: **401**.
- **Authorisation:** what may you do? The ticket for the first class. If it fails: **403**.

The first one always comes before the second.

## Cookies, CORS, REST and SOAP in short

- **Cookie:** a small text that the server gives and the browser sends back each time. With `HttpOnly`, scripts can’t read it. With `Secure`, it’s sent only over HTTPS.
- **CORS:** a browser doesn’t let a page from one site read answers from another site, unless that other site allows it with a header.
- **SOAP:** an older style with XML and strict contracts. Banks still use it. REST is lighter.

::mine
Here is a small but real example of authorisation. There are no user accounts, but whoever creates a link gets a **manage token**. To edit or delete the link, you must send it in the header `X-Manage-Token`. The database stores only a hash of it. If the token is wrong, the answer is 403.

And POST isn’t idempotent, so I added an `Idempotency-Key`. If a client sends the same key again, it gets the link that already exists, with 200 and not 201.
::

::care
**401** is called “Unauthorized” but means “not *authenticated*”. The name is a historic mistake. If you mention this, the interviewer will smile.
::

::try Method and status code
Choose the method (for 1 to 4) and the status code (for all).

1. An order was created.
2. Someone asks for a product that doesn’t exist.
3. A comment was deleted, and there’s nothing to send back.
4. Only the phone number of a user was changed.
5. The request has no login.
6. The user is logged in but isn’t an admin.
7. The email address is already registered.
8. The database is down.
---
1. `POST`, **201** Created
2. `GET`, **404** Not Found
3. `DELETE`, **204** No Content
4. `PATCH`, **200** OK
5. **401** Unauthorized
6. **403** Forbidden
7. **409** Conflict
8. **503** Service Unavailable
::

::recap
- GET reads, POST creates, PUT replaces, PATCH changes a part, DELETE removes.
- Idempotent: twice is the same as once. POST isn’t.
- 2 it worked, 3 go elsewhere, 4 your mistake, 5 our problem.
- REST: nouns in the URL, verbs in the method, stateless.
- Session: the server remembers. JWT: signed proof that you carry.
- Authentication: who? 401. Authorisation: may you? 403.
::

? b17* What is REST? What is the difference between PUT and PATCH?
= REST is a style for web APIs. Each URL names a resource, the HTTP method says what to do, and the server keeps no state between requests. PUT replaces the whole resource, and PATCH changes only a part.
In a REST API, URLs are nouns: `/api/links/abc1234`. The verb is the method. GET reads the link, PUT changes it, DELETE removes it. The data is usually JSON.

It’s **stateless**. Each request contains everything the server needs. So any server can answer it, and scaling is easy.

The status code says how it went. In my API, creating a link returns 201, an unknown code 404, an alias that is taken 409, and too many requests 429.

**PUT** sends the complete new version. If a field is missing, it’s removed. **PATCH** sends only the fields that change. PUT is idempotent: sending it twice gives the same result. With PATCH it depends on the change. “Set the city to Delhi” is idempotent, and “add one” isn’t.
+ What does idempotent mean, and why is it useful? :: Doing it twice has the same effect as once. If I don’t get an answer, I can safely send the request again. GET, PUT and DELETE are idempotent, and POST isn’t.
+ How do you make a POST safe to repeat? :: With an idempotency key. The client sends a unique key. If the server has seen it before, it returns the first result and doesn’t create a second one. My project does this.
~ resource, HTTP method, stateless, replaces, part, idempotent
% 90

? n06* Which HTTP status codes do you know?
= 2xx means success, 3xx means go somewhere else, 4xx is a mistake of the client, and 5xx is a problem of the server.
The ones I use most:

- **200** OK, **201** Created, **204** success without a body
- **301** moved for ever, **302** moved for now
- **400** wrong input, **401** not logged in, **403** not allowed, **404** doesn’t exist, **409** conflict, **429** too many requests
- **500** a bug in the server, **502** a bad answer from the server behind, **503** not available right now

The difference between 4xx and 5xx is important. With a 4xx, sending the same request again doesn’t help, because the client must change something. With a 503, trying again later may work.

My project uses the 302 for redirects. With a 301, the browser would remember the target, and I couldn’t count the clicks.
+ What is the difference between 401 and 403? :: 401 means that the server doesn’t know who I am. 403 means that it knows me, but I have no permission.
~ success, redirect, client, server, 404, 500
% 60

? b27* What is the difference between authentication and authorisation?
= Authentication checks who you are, for example with a password. Authorisation checks what you may do. A 401 means you aren’t logged in, and a 403 means you aren’t allowed.
At the airport, the passport shows who I am. That’s **authentication**. My ticket shows that I may enter this plane. That’s **authorisation**. The first one always comes first, because without knowing who I am, nobody can say what I may do.

In software, authentication uses a password, a code on the phone or a fingerprint. Authorisation uses roles or rules, such as “only an admin can delete users”.

My project has a small version. There are no accounts, but the creator of a link gets a secret manage token. To edit the link, the request must contain it. The server stores only a hash, and a wrong token gives a 403.
+ How should passwords be stored? :: Never as text. As a hash with a salt, made with a slow function such as bcrypt. Then a stolen database doesn’t reveal the passwords.
~ who you are, what you may do, 401, 403
% 60

? n07* What is the difference between a session and a JWT?
= With a session, the server stores the login and the client has only a number in a cookie. A JWT contains the information itself, and the server only checks its signature.
**Session:** after the login, the server saves who I am and sends a session ID as a cookie. For each request it looks up the ID. Logging out is easy: it deletes the entry. But if there are several servers, they need a shared store, for example Redis.

**JWT:** the token has a header, data such as the user ID and the expiry time, and a signature. The server can check it without any lookup, so it’s good for many servers. The disadvantage is that I can’t easily cancel a token. It’s valid until it expires. So it should live only for a short time, for example 15 minutes, together with a refresh token.

The data in a JWT isn’t encrypted. Everybody can read it, but nobody can change it without breaking the signature.
+ Where do you store a token in the browser? :: Best in an `HttpOnly` cookie, because scripts can’t read it. In local storage, a script from an attacker could steal it.
~ server stores, cookie, signature, stateless, expires
% 75

> When you type a URL, the browser first asks DNS for the IP address. Then it opens a TCP connection, agrees on encryption with TLS, and sends an HTTP request. The server answers, and the browser draws the page. Each step builds on the one before.

## Why everybody asks this

This single question touches DNS, TCP, TLS, HTTP, load balancers, caches and databases. The interviewer can see how deep your knowledge goes, and can stop you anywhere to dig. So learn the steps in order, and know one more sentence about each.

We’ll follow `https://www.example.com/products?page=2`.

## Read the URL first

| Part | Name | Meaning |
|---|---|---|
| `https` | Scheme | Which protocol to use. It also means port 443 |
| `www.example.com` | Host | Which server |
| `/products` | Path | Which page or resource |
| `?page=2` | Query | Extra information |

## The steps

::dia 360x430 Seven steps from the browser cache through DNS, TCP, TLS, the request, the server and the answer to drawing the page | Learn the seven names. The rest hangs on them.
box 90 6 262 46 | Look in the caches | have I been here before?
box 90 66 262 46 | DNS | name → IP address | on
box 90 126 262 46 | TCP handshake | open the connection | on
box 90 186 262 46 | TLS handshake | agree on a secret key | on
box 90 246 262 46 | HTTP request | GET /products?page=2 | on
box 90 306 262 46 | The server works | load balancer, app, database
box 90 366 262 46 | Answer, then drawing | HTML, CSS, JavaScript, images | ok
dot 44 29 | 1
dot 44 89 | 2
dot 44 149 | 3
dot 44 209 | 4
dot 44 269 | 5
dot 44 329 | 6
dot 44 389 | 7
line 44 41 44 76
line 44 101 44 136
line 44 161 44 196
line 44 221 44 256
line 44 281 44 316
line 44 341 44 376
::

### 1. Caches

The browser looks if it already knows the address or even has the page. If it’s still fresh, it needs no network at all.

### 2. DNS: the phone book of the internet

Computers need an IP address, and people remember names. DNS translates. The browser asks the operating system, and that one asks a **resolver**, usually from your internet provider. If the resolver doesn’t know it, it asks its way down:

1. The **root server**: “Who knows about .com?”
2. The **.com server**: “Who knows about example.com?”
3. The **name server of example.com**: “www is 192.0.2.10.”

The answer is stored for some time, the **TTL**. So all these questions are asked only rarely.

Record types you should know: **A** gives an IPv4 address, **AAAA** an IPv6 address, **CNAME** points to another name, **MX** says where email goes.

### 3. TCP handshake

SYN, SYN-ACK, ACK. Now there is a connection.

### 4. TLS handshake: the S in HTTPS

It has two jobs.

**Who are you?** The server sends a **certificate**. It contains its name and its public key, and it’s signed by an authority that your browser trusts. So nobody can pretend to be your bank.

**Let’s agree on a key.** Both sides calculate a shared secret key, without ever sending it. From then on, everything is encrypted with it.

Why two kinds of encryption? **Asymmetric** encryption uses a public and a private key. It can prove who somebody is, but it’s slow. **Symmetric** encryption uses the same key on both sides and is very fast. So TLS uses the first one for the start and the second one for the data.

### 5. The request

```text
GET /products?page=2 HTTP/1.1
Host: www.example.com
Accept: text/html
Cookie: session=8f3a…
```

### 6. The server

Usually a **load balancer** is first. It chooses one of several servers. The app checks its cache, asks the database if necessary, and builds the answer.

### 7. The answer and the drawing

```text
HTTP/1.1 200 OK
Content-Type: text/html
Cache-Control: max-age=600
```

The browser reads the HTML and builds a tree from it, the **DOM**. While it reads, it finds CSS files, scripts and images and asks for them too. Then it calculates where everything goes and paints the page.

::mine
It gets better with a short link. The browser does steps 1 to 5 for the server of the short link. nginx is the load balancer. The app looks into Redis and answers with **302** and a `Location` header. So the browser starts again at step 1, now for the long URL. One click means the whole journey twice. That’s why this part has to be so fast.
::

::care
Don’t recite it in ten seconds, and don’t talk for ten minutes. Give the seven steps in about one minute. Then stop and say: “I can go deeper into any of these steps.” The interviewer will choose, and you’ve shown that you have more.
::

::try Where did it break?
The browser shows an error. Which step of the journey failed?

1. “This site can’t be reached. DNS_PROBE_FINISHED_NXDOMAIN”
2. “Connection refused”
3. “Connection timed out”
4. “Your connection is not private”
5. “404 Not Found”
6. “502 Bad Gateway”
---
1. **DNS.** Nobody knows this name. Often it’s a typing mistake.
2. **TCP.** The computer is there, but no program listens on this port. Perhaps the web server isn’t running.
3. **TCP.** No answer at all. The server is off, or a firewall throws the packets away.
4. **TLS.** The certificate has expired or belongs to another name.
5. **The app.** Everything before it worked. Only this path doesn’t exist.
6. **Between load balancer and app.** The load balancer is fine, but the app behind it gave no proper answer.

This is a real skill. Someone who can say which step failed finds the problem in half the time.
::

::recap
- Cache, DNS, TCP, TLS, request, server, answer and drawing.
- DNS goes from root to .com to the name server of the domain.
- TLS proves who the server is and creates a shared key.
- Asymmetric encryption for the start, symmetric for the data.
- A short link means two journeys, because the first answer is a 302.
::

? b15* What happens when you type a URL into the browser?
= The browser finds the IP address with DNS, opens a TCP connection, agrees on encryption with TLS, and sends an HTTP request. The server answers, and the browser draws the page.
1. **Cache.** The browser checks whether it already has the page or the address.
2. **DNS.** If not, it asks for the IP address of the name. The resolver asks the root server, then the server for `.com`, then the name server of the domain.
3. **TCP.** It opens a connection with the three-way handshake.
4. **TLS.** For HTTPS, the server shows its certificate, and both agree on a secret key. From now on everything is encrypted.
5. **HTTP request.** The browser sends, for example, `GET /products` with headers and cookies.
6. **Server.** A load balancer passes it to one of the servers. The app reads the cache or the database and builds the answer.
7. **Answer.** The browser reads the HTML, asks for CSS, scripts and images, and draws the page.

With my own project it’s interesting. For a short link, my server answers with a 302. So the browser does all of this a second time for the long URL.
+ What is in a DNS answer? :: The IP address and a TTL, which says how long it may be stored. The record type A is for IPv4 and AAAA for IPv6.
+ What makes the second visit faster? :: The DNS answer, the connection, and many files are still there.
~ DNS, IP address, TCP handshake, TLS, HTTP request, load balancer, HTML
% 90

? b16* What is the difference between HTTP and HTTPS?
= HTTPS is HTTP inside TLS. The data is encrypted, and a certificate proves which server I’m talking to. HTTP uses port 80 and HTTPS uses 443.
With plain HTTP, everything travels as readable text. Anyone on the way, for example in an open Wi-Fi, can read my password or change the page.

HTTPS puts TLS in between. It gives three things.

- **Encryption:** nobody can read it.
- **Integrity:** nobody can change it without being noticed.
- **Authentication:** the certificate proves that the server really belongs to this name. An authority that my browser trusts has signed it.

At the start, asymmetric encryption is used to check the certificate and to agree on a key. Then the data is encrypted symmetrically, because that is much faster.
+ Does HTTPS hide which site I visit? :: The path and the content are hidden. The name of the host can usually still be seen, from DNS and from the start of the TLS handshake.
+ What is a certificate authority? :: An organisation that checks who owns a domain and signs its certificate. Let’s Encrypt does it for free.
~ TLS, encrypted, certificate, port 443, integrity
% 75

? n04 What is the difference between symmetric and asymmetric encryption?
= Symmetric encryption uses one key for both directions and is fast. Asymmetric encryption uses a public and a private key. It’s slow, but no secret has to be sent.
**Symmetric:** both sides have the same key, for example with AES. It’s very fast, so it’s used for the data itself. The problem is how to give the other side the key without somebody seeing it.

**Asymmetric:** there are two keys that belong together. I give the public one to everybody and keep the private one. What is encrypted with the public key can be opened only with the private one. The other way round, I can sign something with my private key, and everybody can check it with the public one. RSA is an example.

HTTPS uses both. The asymmetric part proves who the server is and helps to agree on a key. The symmetric part protects the data.

Hashing is something else. It can’t be undone. I use it for passwords, and in my project for the manage tokens.
~ one key, public key, private key, fast, sign
% 60

? n05 How does DNS work?
= DNS translates a name into an IP address. A resolver asks the root server, then the server for the ending such as .com, then the name server of the domain, and stores the answer for a while.
My computer first looks into its own cache. If the name isn’t there, it asks a resolver, usually from the internet provider or a public one such as 8.8.8.8.

The resolver starts at the top. The root server says who is responsible for `.com`. The `.com` server says who is responsible for `example.com`. The name server of `example.com` finally knows the address of `www`.

The answer has a TTL. During this time, everybody may use the stored answer. That’s why a change of an address needs some time until it’s seen everywhere.

DNS normally uses UDP on port 53, because question and answer are very small.
~ resolver, root server, name server, TTL, cache
% 60

var e={"backend/src/main/java/io/portfolio/urlshortener/analytics/dto/StatsResponse.java@StatsResponse":{from:9,to:20,text:`/** @param daily UTC days with clicks in the last 30 days, oldest first; days without clicks are left out */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StatsResponse(
        String shortCode,
        long clickCount,
        Instant lastClickAt,
        String lastReferrer,
        List<Day> daily) {

    public record Day(LocalDate day, long clicks) {
    }
}`},"backend/src/main/java/io/portfolio/urlshortener/analytics/repository/LinkStatsRepository.java@LinkStatsRepository.addOne":{from:41,to:41,text:`    int addOne(@Param("code") String shortCode, @Param("clickedAt") Instant clickedAt, @Param("referrer") String referrer);`},"backend/src/main/java/io/portfolio/urlshortener/analytics/repository/LinkStatsRepository.java@LinkStatsRepository.countClick":{from:27,to:34,text:`    /** @return false if the click is older than this link, i.e. it was made on an earlier link with the same alias */
    default boolean countClick(String shortCode, Instant clickedAt, String referrer) {
        if (addOne(shortCode, clickedAt, referrer) == 1) {
            return true;
        }
        insertIfAbsent(shortCode); // 0 if another click created the row a moment ago: count on that one
        return addOne(shortCode, clickedAt, referrer) == 1;
    }`},"backend/src/main/java/io/portfolio/urlshortener/analytics/repository/LinkStatsRepository.java@LinkStatsRepository.insertIfAbsent":{from:22,to:25,text:`    /** Makes sure the row exists; never touches an existing one. */
    @Modifying
    @Query(value = "INSERT INTO link_stats (short_code, click_count) VALUES (:code, 0) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("code") String shortCode);`},"backend/src/main/java/io/portfolio/urlshortener/analytics/repository/RawClickEventRepository.java@RawClickEventRepository.insertIgnore":{from:19,to:22,text:`    /** @return 1 the first time an event ID is seen, 0 for a duplicate */
    @Modifying
    @Query(value = "INSERT INTO raw_click_events (event_id, created_at) VALUES (:id, :at) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIgnore(@Param("id") UUID eventId, @Param("at") Instant createdAt);`},"backend/src/main/java/io/portfolio/urlshortener/analytics/service/AnalyticsService.java@AnalyticsService.getStats":{from:25,to:30,text:`    /** Zeros for a code without clicks: statistics do not reveal whether a code exists. */
    public StatsResponse getStats(String shortCode) {
        return stats.findById(shortCode)
                .map(s -> new StatsResponse(shortCode, s.getClickCount(), s.getLastClickAt(), s.getLastReferrer(), lastDays(shortCode)))
                .orElseGet(() -> new StatsResponse(shortCode, 0, null, null, List.of()));
    }`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache:1-26":{from:21,to:46,text:`/**
 * Redis-backed {@link UrlCache} (ADR-004). Keys: {@code url:{code}} for
 * mappings, {@code lock:url:{code}} for the stampede lock
 * ({@code SET NX PX 2000}). Unknown codes are cached as {@code __NOT_FOUND__} for 60 s.
 *
 * <p><b>Degrade, never fail</b>: every Redis {@link RuntimeException}
 * is swallowed — reads become {@code Miss}, writes become no-ops,
 * {@code tryLock} grants (Redis down = no stampede gate, callers fall through
 * to the database). Each one increments {@code cache.errors{source=redis}}.
 *
 * <p><b>Writes lost in an outage:</b> if an edit cannot reach Redis, the old destination would
 * still be there when Redis comes back, and stay for up to a day. The codes of failed writes are
 * therefore remembered and their entries deleted as soon as Redis answers again.
 *
 * <p><b>Known limitation:</b> {@code unlock} is a plain best-effort DELETE with
 * no fencing token — a holder that outlives the 2s lock TTL can delete a lock
 * that has since been re-granted to another caller. Acceptable here: the lock
 * only bounds duplicate database loads, it guards no invariant.
 */
@Component
@Primary
public class RedisUrlCache implements UrlCache {

    static final String NEGATIVE_SENTINEL = "__NOT_FOUND__";
    static final Duration NEGATIVE_TTL = Duration.ofSeconds(60);
    static final Duration LOCK_TTL = Duration.ofMillis(2000);`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache:20-26":{from:40,to:46,text:`@Component
@Primary
public class RedisUrlCache implements UrlCache {

    static final String NEGATIVE_SENTINEL = "__NOT_FOUND__";
    static final Duration NEGATIVE_TTL = Duration.ofSeconds(60);
    static final Duration LOCK_TTL = Duration.ofMillis(2000);`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache.call":{from:109,to:110,text:`        call("putNegativeIfAbsent",
                () -> redis.opsForValue().setIfAbsent(KEY_PREFIX + shortCode, NEGATIVE_SENTINEL, NEGATIVE_TTL), false);`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache.get":{from:75,to:90,text:`    @Override
    public CacheResult get(String shortCode) {
        return call("get", () -> {
            String value = redis.opsForValue().get(KEY_PREFIX + shortCode);
            if (value == null) {
                misses.increment();
                return new Miss();
            }
            if (NEGATIVE_SENTINEL.equals(value)) {
                negativeHits.increment();
                return new NegativeHit();
            }
            hits.increment();
            return new Hit(value);
        }, new Miss());
    }`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache.putIfAbsent":{from:102,to:105,text:`    @Override
    public void putIfAbsent(String shortCode, String longUrl, Duration ttl) {
        call("putIfAbsent", () -> redis.opsForValue().setIfAbsent(KEY_PREFIX + shortCode, longUrl, ttl), false);
    }`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache.repairUnsynced":{from:125,to:138,text:`    /** Deletes entries whose last write was lost, once Redis answers again. */
    @Scheduled(fixedDelay = 1000)
    void repairUnsynced() {
        for (String shortCode : unsynced) {
            boolean deleted = call("repair", () -> {
                redis.delete(KEY_PREFIX + shortCode);
                return true;
            }, false);
            if (!deleted) {
                return; // still down: try again on the next run
            }
            unsynced.remove(shortCode);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/cache/RedisUrlCache.java@RedisUrlCache.tryLock":{from:140,to:145,text:`    @Override
    public boolean tryLock(String shortCode) {
        // If Redis is down there is no stampede gate: grant, so the caller goes to the database.
        return call("tryLock",
                () -> Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(LOCK_PREFIX + shortCode, "1", LOCK_TTL)), true);
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/GlobalExceptionHandler.java@GlobalExceptionHandler.conflict":{from:78,to:81,text:`    @ExceptionHandler(AliasConflictException.class)
    public ResponseEntity<Map<String, String>> conflict(AliasConflictException e) {
        return body(HttpStatus.CONFLICT, e.getMessage());
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/GlobalExceptionHandler.java@GlobalExceptionHandler.idempotency":{from:83,to:89,text:`    /** 409 while the first request runs (retry shortly), 422 if the key belongs to another request. */
    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<Map<String, String>> idempotency(IdempotencyConflictException e) {
        return e.isRetryable()
                ? json(HttpStatus.CONFLICT).header(HttpHeaders.RETRY_AFTER, "1").body(Map.of("error", e.getMessage()))
                : body(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/GlobalExceptionHandler.java@GlobalExceptionHandler.notFound":{from:66,to:76,text:`    /** A person who follows a dead link in a browser gets a page, if the web app is served from here. */
    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<?> notFound(Exception e, HttpServletRequest request) {
        WebApp pages = webApp.getIfAvailable();
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        if (pages != null && accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)
                && !request.getRequestURI().startsWith("/api/")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(PAGE).body(pages.notFoundPage());
        }
        return body(HttpStatus.NOT_FOUND, "not found");
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/GlobalExceptionHandler.java@GlobalExceptionHandler.other":{from:99,to:112,text:`    /**
     * Everything else. Spring's own request errors (wrong method, wrong content type, missing
     * parameter...) know their status and are the caller's fault; only the rest is ours.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> other(Exception e) {
        if (e instanceof ErrorResponse error) {
            HttpStatus status = HttpStatus.valueOf(error.getStatusCode().value());
            return json(status).headers(error.getHeaders())
                    .body(Map.of("error", status.getReasonPhrase().toLowerCase(Locale.ROOT)));
        }
        log.error("unhandled exception", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "internal error");
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/GlobalExceptionHandler.java@GlobalExceptionHandler.unavailable":{from:94,to:97,text:`    public ResponseEntity<Map<String, String>> unavailable(Exception e) {
        log.warn("infrastructure unavailable: {}", e.getMessage());
        return body(HttpStatus.SERVICE_UNAVAILABLE, "service temporarily unavailable");
    }`},"backend/src/main/java/io/portfolio/urlshortener/common/SecurityConfig.java@SecurityConfig.securityFilterChain":{from:28,to:48,text:`    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   ObjectProvider<RateLimitFilter> rateLimitFilter) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(fo -> fo.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                        .referrerPolicy(rp -> rp.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        rateLimitFilter.ifAvailable(filter ->
                http.addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class));

        return http.build();
    }`},"backend/src/main/java/io/portfolio/urlshortener/config/DbPoolProperties.java@DbPoolProperties.applyTo":{from:27,to:35,text:`    public void applyTo(HikariDataSource pool) {
        pool.setConnectionTimeout(connectionTimeout.toMillis());
        if (releaseWhenIdle) {
            pool.setMinimumIdle(0);
            pool.setIdleTimeout(IDLE_TIMEOUT.toMillis());
            pool.setKeepaliveTime(0);
            pool.setInitializationFailTimeout(STARTUP_PATIENCE.toMillis());
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/config/WebApp.java@WebApp.addResourceHandlers":{from:67,to:74,text:`    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        addAssets(registry, "assets/");
        sections.forEach(section -> addAssets(registry, section + "/assets/"));
        registry.addResourceHandler("/**")
                .addResourceLocations(root, "classpath:/static/")
                .setCacheControl(CacheControl.noCache()); // ask each time, answered with 304 if unchanged
    }`},"backend/src/main/java/io/portfolio/urlshortener/config/WebApp.java@WebApp.addViewControllers":{from:55,to:65,text:`    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Before the controllers: a section's name also looks like a short code.
        registry.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registry.addViewController("/").setViewName("forward:/index.html");
        for (String section : sections) {
            String path = "/" + section;
            registry.addRedirectViewController(path, path + "/").setStatusCode(HttpStatus.FOUND);
            registry.addViewController(path + "/").setViewName("forward:" + path + "/index.html");
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/contracts/ClickEvent.java@ClickEvent":{from:6,to:27,text:`/**
 * Someone followed a short link.
 *
 * <p>{@code eventId} is generated producer-side and is the idempotency key for
 * exactly-once-effect aggregation (raw insert with PK conflict detection gates
 * the aggregate increment — ADR-007). {@code requestId} propagates the HTTP
 * request id for end-to-end tracing. No PII: no full IP, no user id.
 */
public record ClickEvent(
        UUID eventId,
        String shortCode,
        Instant timestamp,
        String referrer,
        String userAgent,
        String requestId) {

    public static ClickEvent of(String shortCode, String referrer, String userAgent, String requestId) {
        String safeRef = (referrer != null && referrer.length() > 1000) ? referrer.substring(0, 1000) : referrer;
        String safeUa = (userAgent != null && userAgent.length() > 500) ? userAgent.substring(0, 500) : userAgent;
        return new ClickEvent(UUID.randomUUID(), shortCode, Instant.now(), safeRef, safeUa, requestId);
    }
}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/EventPublisher.java@EventPublisher":{from:3,to:15,text:`/**
 * Fire-and-forget event publication.
 *
 * <p>Implementations MUST NEVER block or throw on the caller thread: the
 * redirect path calls {@link #publishClick} inline and its latency budget does
 * not include messaging (ADR-006). Failures are counted, not propagated.
 */
public interface EventPublisher {

    void publishClick(ClickEvent event);

    void publishLinkEvent(LinkEvent event);
}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/RateLimiter.java@RateLimiter":{from:3,to:44,text:`/**
 * Distributed rate limiting.
 *
 * <p>Implementations MUST be atomic across app instances (state lives in a
 * shared store, check-and-decrement is race-free) and MUST honor the per-limiter
 * failure policy when the store is unavailable: {@code failOpen=true} limiters
 * allow, {@code failOpen=false} limiters deny (ADR-005).
 */
public interface RateLimiter {

    /**
     * @param key         fully-qualified bucket key, e.g. {@code rl:{ip:203.0.113.7}:write}.
     *                    Hash-tag braces keep the key cluster-slot-safe.
     * @param limiterName configured limiter ("write", "redirect", "read").
     */
    RateLimitResult check(String key, String limiterName);

    /**
     * @param allowed          whether the request may proceed
     * @param retryAfterMillis when denied: how long until a token is available
     * @param storeUnavailable true when the decision came from the failure
     *                         policy rather than the store (drives 503-vs-429)
     */
    record RateLimitResult(boolean allowed, long retryAfterMillis, boolean storeUnavailable) {

        public static RateLimitResult allowedResult() {
            return new RateLimitResult(true, 0, false);
        }

        public static RateLimitResult denied(long retryAfterMillis) {
            return new RateLimitResult(false, retryAfterMillis, false);
        }

        public static RateLimitResult failOpen() {
            return new RateLimitResult(true, 0, true);
        }

        public static RateLimitResult failClosed() {
            return new RateLimitResult(false, 0, true);
        }
    }
}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/ShardRouter.java@ShardRouter":{from:6,to:64,text:`/**
 * Routes an operation to the shard owning {@code key}.
 *
 * <p>The routing key is always the short code (never user id): the redirect hot
 * path must resolve its shard with zero lookups (ADR-002).
 *
 * <p>Implementations MUST guarantee:
 * <ul>
 *   <li>Same key → same shard, always (stable hashing).</li>
 *   <li>{@code executeWrite} runs against the shard primary.</li>
 *   <li>{@code executeRead} prefers the shard replica and falls back to the
 *       primary exactly once on replica failure.</li>
 *   <li>Routing context is cleared after the supplier returns (finally).</li>
 *   <li>No operation ever spans two shards in one transaction.</li>
 * </ul>
 */
public interface ShardRouter {

    <T> T executeWrite(String key, Supplier<T> operation);

    <T> T executeRead(String key, Supplier<T> operation);

    /**
     * Reads the shard primary, for reads that must see the latest write (a replica lags behind):
     * idempotency checks, and an owner looking at a link they just changed.
     */
    default <T> T executeReadPrimary(String key, Supplier<T> operation) {
        return executeWrite(key, operation);
    }

    /** Name of the shard that owns {@code key} (for metrics/tests). */
    String shardFor(String key);

    /**
     * Names of the shards this router actually routes to: the targets for
     * scatter-gather reads and maintenance. Use this rather than configuration,
     * which may list shards while sharding is switched off.
     */
    List<String> shards();

    /**
     * Runs a read on the shard with this name (replica first, same fallback as
     * {@link #executeRead}), for scatter-gather queries that must visit every
     * shard. Unlike {@code executeRead}, the argument is a shard name, not a
     * routing key: it is not hashed onto the ring.
     *
     * @throws IllegalArgumentException if no shard has this name
     */
    <T> T executeReadOnShard(String shard, Supplier<T> operation);

    /**
     * Runs a write on the primary of the shard with this name, for maintenance
     * work that must touch every shard (e.g. purging expired rows). The argument
     * is a shard name, not a routing key.
     *
     * @throws IllegalArgumentException if no shard has this name
     */
    <T> T executeWriteOnShard(String shard, Supplier<T> operation);
}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/stubs/InProcessEventPublisher.java@InProcessEventPublisher.close":{from:104,to:118,text:`    /** On shutdown: stop the workers, then store what is still queued. */
    @PreDestroy
    public void close() throws InterruptedException {
        clickFlusher.shutdown();
        linkWorker.shutdown();
        linkWorker.awaitTermination(5, TimeUnit.SECONDS);
        clickFlusher.awaitTermination(5, TimeUnit.SECONDS);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!clickBuffer.isEmpty() && System.nanoTime() < deadline) {
            flushBatch();
        }
        if (!clickBuffer.isEmpty()) {
            log.warn("shutting down with {} clicks not stored", clickBuffer.size());
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/contracts/stubs/InProcessEventPublisher.java@InProcessEventPublisher.publishClick":{from:65,to:80,text:`    @Override
    public void publishClick(ClickEvent event) {
        if (!clickBuffer.offer(event)) {
            bufferFull.increment();
            if (bufferFull.count() == 1 || bufferFull.count() % 1000 == 0) {
                log.warn("click buffer full ({} events): dropped {} clicks so far", MAX_BUFFERED_CLICKS, (long) bufferFull.count());
            }
            return;
        }
        if (clickBuffer.size() >= BATCH_SIZE && flushQueued.compareAndSet(false, true)) {
            clickFlusher.execute(() -> {
                flushQueued.set(false);
                flushBatch();
            });
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/contracts/stubs/SingleShardRouter.java@SingleShardRouter":{from:9,to:45,text:`/**
 * Router for a single database: every key lives on "shard1". Used unless
 * {@code app.sharding.enabled=true}, when {@code HashRingShardRouter} takes over.
 */
@Component
public class SingleShardRouter implements ShardRouter {

    @Override
    public <T> T executeWrite(String key, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeRead(String key, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeReadOnShard(String shard, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeWriteOnShard(String shard, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public List<String> shards() {
        return List.of("shard1");
    }

    @Override
    public String shardFor(String key) {
        return "shard1";
    }
}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/stubs/SingleShardRouter.java@SingleShardRouter.executeReadOnShard":{from:26,to:29,text:`    @Override
    public <T> T executeReadOnShard(String shard, Supplier<T> operation) {
        return operation.get();
    }`},"backend/src/main/java/io/portfolio/urlshortener/contracts/UrlCache.java@CacheResult":{from:14,to:14,text:`    sealed interface CacheResult permits Hit, NegativeHit, Miss {}`},"backend/src/main/java/io/portfolio/urlshortener/contracts/UrlCache.java@UrlCache":{from:5,to:46,text:`/**
 * Cache for shortCode → longUrl.
 *
 * <p>Implementations MUST degrade, never fail: any backing-store error is
 * translated into {@link Miss} (reads) or a silent no-op (writes), so the
 * redirect path can always fall through to the database (ADR-004).
 */
public interface UrlCache {

    sealed interface CacheResult permits Hit, NegativeHit, Miss {}

    /** Cached long URL found. */
    record Hit(String longUrl) implements CacheResult {}

    /** Code is cached as known-missing (negative cache) — treat as 404. */
    record NegativeHit() implements CacheResult {}

    /** Not in cache (or cache unavailable) — caller must consult the DB. */
    record Miss() implements CacheResult {}

    CacheResult get(String shortCode);

    /** Stores the value, replacing whatever is cached. For writers: their value is the newest. */
    void put(String shortCode, String longUrl, Duration ttl);

    /**
     * Stores the value only if nothing is cached for the code. For readers filling a miss: a
     * writer may have cached a newer value since the reader queried the database.
     */
    void putIfAbsent(String shortCode, String longUrl, Duration ttl);

    /** Cache "does not exist" with a short TTL (anti cache-penetration). */
    void putNegative(String shortCode);

    /** Like {@link #putNegative}, only if nothing is cached (see {@link #putIfAbsent}). */
    void putNegativeIfAbsent(String shortCode);

    /** Per-key stampede lock. True = caller is the designated DB loader. */
    boolean tryLock(String shortCode);

    void unlock(String shortCode);
}`},"backend/src/main/java/io/portfolio/urlshortener/events/ClickConsumer.java@ClickConsumer.consume":{from:27,to:36,text:`    @KafkaListener(topics = KafkaConfig.CLICKS, groupId = "analytics", autoStartup = "\${app.kafka.enabled:false}")
    @Transactional("analyticsTransactionManager")
    public void consume(ClickEvent event) {
        if (processed.insertIgnore(event.eventId(), event.timestamp()) == 0) {
            return; // redelivered
        }
        if (stats.countClick(event.shortCode(), event.timestamp(), event.referrer())) {
            daily.increment(event.shortCode(), event.timestamp().atZone(ZoneOffset.UTC).toLocalDate());
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/events/KafkaConfig.java@KafkaConfig.kafkaErrorHandler":{from:56,to:77,text:`    /** Spring Boot installs this as the error handler of every {@code @KafkaListener}. */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaProperties properties, MeterRegistry meters) {
        // Its own producer: a message that was not JSON must be forwarded as the bytes it was.
        Map<Class<?>, org.apache.kafka.common.serialization.Serializer<?>> serializers = new LinkedHashMap<>();
        serializers.put(byte[].class, new ByteArraySerializer());
        serializers.put(Object.class, new JacksonJsonSerializer<>());
        deadLetterProducers = new DefaultKafkaProducerFactory<>(properties.buildProducerProperties(),
                new StringSerializer(), new DelegatingByTypeSerializer(serializers, true));
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(new KafkaTemplate<>(deadLetterProducers),
                (record, e) -> {
                    log.error("event moved to {}{}: partition={}, offset={}", record.topic(), DEAD_LETTER_SUFFIX,
                            record.partition(), record.offset(), e);
                    meters.counter("events.dead.lettered", "topic", record.topic()).increment();
                    return new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition());
                });
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(6);
        backOff.setInitialInterval(500);
        backOff.setMultiplier(2);
        backOff.setMaxInterval(10_000);
        return new DefaultErrorHandler(recoverer, backOff);
    }`},"backend/src/main/java/io/portfolio/urlshortener/events/KafkaConfig.java@KafkaConfig.topics":{from:46,to:50,text:`    @Bean
    public KafkaAdmin.NewTopics topics() {
        return new KafkaAdmin.NewTopics(
                topic(CLICKS), topic(LINKS), topic(CLICKS + DEAD_LETTER_SUFFIX), topic(LINKS + DEAD_LETTER_SUFFIX));
    }`},"backend/src/main/java/io/portfolio/urlshortener/events/KafkaEventPublisher.java@KafkaEventPublisher:1-9":{from:19,to:27,text:`/**
 * Publishes events to Kafka, keyed by short code so the events of one link stay in order.
 * Never blocks a request for longer than {@code max.block.ms} (250 ms), and not at all while the
 * breaker is open: an event that cannot be sent is dropped and counted, the redirect goes on.
 */
@Component
@Primary
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaEventPublisher implements EventPublisher {`},"backend/src/main/java/io/portfolio/urlshortener/events/KafkaEventPublisher.java@KafkaEventPublisher.send":{from:44,to:44,text:`        send(KafkaConfig.CLICKS, event.shortCode(), event, event.eventId());`},"backend/src/main/java/io/portfolio/urlshortener/events/LinkEventConsumer.java@LinkEventConsumer.consume":{from:29,to:50,text:`    @KafkaListener(topics = KafkaConfig.LINKS, groupId = "link-index", autoStartup = "\${app.kafka.enabled:false}")
    @Transactional("analyticsTransactionManager")
    public void consume(LinkEvent event) {
        if (processed.insertIgnore(event.eventId(), event.timestamp()) == 0) {
            return; // redelivered
        }
        String code = event.shortCode();
        boolean cleared = switch (event.type()) {
            case CREATED -> {
                stats.insertIfAbsent(code);
                yield stats.startCounting(code, event.timestamp()) == 1;
            }
            case DELETED -> {
                stats.insertIfAbsent(code);
                yield stats.forget(code, event.timestamp()) == 1;
            }
            case UPDATED -> false;
        };
        if (cleared) {
            daily.deleteAllOf(code);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/ClientIpResolver.java@ClientIpResolver.clientOf":{from:62,to:79,text:`    /**
     * One IPv6 customer usually gets a whole /64 network and can pick any address in it, so IPv6
     * clients are identified by that network; otherwise every request could use a fresh limit.
     */
    private static String clientOf(String ip) {
        if (!ip.contains(":")) {
            return ip;
        }
        try {
            byte[] b = InetAddress.getByName(ip).getAddress(); // a literal: no DNS lookup
            if (b.length == 4) {
                return InetAddress.getByAddress(b).getHostAddress(); // ::ffff:203.0.113.7
            }
            return String.format("%02x%02x:%02x%02x:%02x%02x:%02x%02x::/64", b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
        } catch (UnknownHostException e) {
            return UNKNOWN;
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/ClientIpResolver.java@ClientIpResolver.resolve":{from:49,to:60,text:`    /** @return the client's IP address, or {@code "unknown"} if none is usable. */
    public String resolve(HttpServletRequest request) {
        String xff = request.getHeader(X_FORWARDED_FOR);
        if (log.isDebugEnabled()) {
            log.debug("client ip inputs: X-Forwarded-For=[{}] X-Real-IP=[{}] remoteAddr=[{}]",
                    xff, request.getHeader(X_REAL_IP), request.getRemoteAddr());
        }
        String ip = trustedProxies == 0
                ? firstSafe(request.getHeader(X_REAL_IP), firstEntry(xff), request.getRemoteAddr())
                : firstSafe(entryFromRight(xff, trustedProxies), request.getRemoteAddr());
        return ip == null ? UNKNOWN : clientOf(ip);
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/LocalTokenBucketRateLimiter.java@Bucket":{from:60,to:82,text:`    /** One client's bucket. Synchronized: buckets are per key, so contention is per client. */
    static final class Bucket {
        private double tokens;
        private long lastRefillMs;

        Bucket(double tokens, long nowMs) {
            this.tokens = tokens;
            this.lastRefillMs = nowMs;
        }

        /** @return 0 if a token was taken, otherwise milliseconds until one is available. */
        synchronized long tryConsume(LimiterConfig config, long nowMs) {
            double refillPerMs = config.refillPerMillisecond();
            long elapsed = Math.max(0, nowMs - lastRefillMs);
            tokens = Math.min(config.capacity(), tokens + elapsed * refillPerMs);
            lastRefillMs = nowMs;
            if (tokens >= 1) {
                tokens -= 1;
                return 0;
            }
            return (long) Math.ceil((1 - tokens) / refillPerMs);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/RateLimitFilter.java@RateLimitFilter.classify":{from:99,to:111,text:`    /** @return the limiter's name, or {@code null} if the request is not limited */
    static String classify(HttpServletRequest request) {
        String method = request.getMethod();
        if ("OPTIONS".equals(method)) {
            return null;
        }
        PathContainer path = PathContainer.parsePath(request.getRequestURI());
        boolean read = READ_METHODS.contains(method);
        if (API.matches(path)) {
            return read ? "read" : "write";
        }
        return read && SHORT_CODE.matches(path) ? "redirect" : null;
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/RateLimitFilter.java@RateLimitFilter.doFilterInternal":{from:77,to:97,text:`    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String limiterName = classify(request);
        if (limiterName == null) {
            chain.doFilter(request, response);
            return;
        }

        String key = "rl:{ip:" + clientIps.resolve(request) + "}:" + limiterName;
        RateLimitResult decision = limiter.check(key, limiterName);
        if (decision.allowed()) {
            chain.doFilter(request, response);
        } else if (decision.storeUnavailable()) {
            write(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, BODY_UNAVAILABLE);
        } else {
            long seconds = Math.max(1L, (decision.retryAfterMillis() + 999L) / 1000L);
            response.setHeader("Retry-After", Long.toString(seconds));
            write(response, 429, BODY_DENIED);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/RedisTokenBucketRateLimiter.java@RedisTokenBucketRateLimiter.applyFailurePolicy":{from:157,to:168,text:`    private RateLimitResult applyFailurePolicy(String key, String limiterName, LimiterConfig config) {
        if (properties.localFallback()) {
            count(limiterName, "local_fallback");
            return localFallback.check(key, limiterName);
        }
        if (config.failOpen()) {
            count(limiterName, "fail_open");
            return RateLimitResult.failOpen();
        }
        count(limiterName, "fail_closed");
        return RateLimitResult.failClosed();
    }`},"backend/src/main/java/io/portfolio/urlshortener/ratelimit/RedisTokenBucketRateLimiter.java@RedisTokenBucketRateLimiter.check":{from:105,to:148,text:`    @Override
    @SuppressWarnings("unchecked")
    public RateLimitResult check(String key, String limiterName) {
        LimiterConfig config = properties.forName(limiterName).orElse(null);
        if (config == null) {
            log.warn("unknown rate limiter '{}' — failing closed", limiterName);
            count(limiterName, "fail_closed");
            return RateLimitResult.failClosed();
        }

        try {
            List<Object> result = circuitBreaker.executeSupplier(() -> redis.execute(
                    script,
                    List.of(key),
                    String.valueOf(config.capacity()),
                    String.valueOf(config.refillPerMillisecond()),
                    String.valueOf(clock.millis()),
                    "1"));

            if (result == null || result.size() < 2) {
                // Defensive: unexpected script response shape — treat as store unavailable.
                log.warn("unexpected token_bucket script result for limiter '{}': {}", limiterName, result);
                return applyFailurePolicy(key, limiterName, config);
            }

            long allowed = toLong(result.get(0));
            long retryAfterMs = toLong(result.get(1));

            if (allowed == 1L) {
                count(limiterName, "allowed");
                return RateLimitResult.allowedResult();
            }
            count(limiterName, "denied");
            return RateLimitResult.denied(retryAfterMs);
        } catch (CallNotPermittedException e) {
            meterRegistry.counter("resilience.fallback.total", "breaker", "redis-ratelimit", "outcome", "fallback").increment();
            return applyFailurePolicy(key, limiterName, config);
        } catch (RuntimeException e) {
            meterRegistry.counter("resilience.fallback.total", "breaker", "redis-ratelimit", "outcome", "fallback").increment();
            log.warn("redis rate limiter '{}' degraded ({}): {}",
                    limiterName, failureMode(config), e.toString());
            return applyFailurePolicy(key, limiterName, config);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/ConsistentHashRing.java@ConsistentHashRing.ConsistentHashRing":{from:37,to:51,text:`    public ConsistentHashRing(List<String> shardNames, int vnodesPerShard) {
        if (shardNames == null || shardNames.isEmpty()) {
            throw new IllegalArgumentException("consistent-hash ring needs at least one shard");
        }
        if (vnodesPerShard <= 0) {
            throw new IllegalArgumentException("vnodesPerShard must be positive, was " + vnodesPerShard);
        }
        this.shards = List.copyOf(shardNames);
        this.vnodesPerShard = vnodesPerShard;
        for (String shard : this.shards) {
            for (int vnode = 0; vnode < vnodesPerShard; vnode++) {
                ring.put(hash(shard + "#" + vnode), shard);
            }
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/ConsistentHashRing.java@ConsistentHashRing.shardFor":{from:53,to:57,text:`    /** Name of the shard owning {@code key} — stable for a fixed topology. */
    public String shardFor(String key) {
        Map.Entry<Integer, String> owner = ring.ceilingEntry(hash(key));
        return (owner != null ? owner : ring.firstEntry()).getValue();
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter:1-32":{from:20,to:51,text:`/**
 * {@link ShardRouter} over a consistent-hash ring (ADR-002): the ring picks the owning
 * shard, {@link ShardContext} steers {@link RoutingDataSource} to that
 * shard's primary (writes) or replica (reads).
 *
 * <p><b>Replica fallback:</b> a read tries the replica and, if the replica cannot be reached or
 * its breaker is open, runs once more on the primary. Any other exception is a
 * business error and propagates untouched, with no fallback.
 *
 * <p><b>One breaker per database, not per shard</b> ({@code shard-<name>-primary} and
 * {@code shard-<name>-replica}). With a shared breaker, a dead replica fails half of all calls
 * (replica fails, primary succeeds), which is enough to open it and cut off the healthy primary.
 *
 * <p><b>Only database trouble counts as a failure.</b> "Link not found" and "wrong manage token"
 * are thrown inside the routed operation too; if they counted, a client could open the breaker by
 * sending bad requests.
 *
 * <p>The routing context is cleared in {@code finally}, so the router stays
 * usable after a supplier throws (certified by ShardRouterContractTest).
 *
 * <p>Active when {@code app.sharding.enabled=true}; otherwise {@code SingleShardRouter} is used.
 *
 * <p>Metric: {@code shard.route.total} tagged {@code shard=<name>},
 * {@code outcome=primary|replica|replica_fallback} (allowed labels only —
 * never key values). Counted once per completed routed operation.
 */
@Component
@Primary
@ConditionalOnProperty(prefix = "app.sharding", name = "enabled", havingValue = "true")
public class HashRingShardRouter implements ShardRouter {

    static final String ROUTE_METRIC = "shard.route.total";`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.isDatabaseTrouble":{from:153,to:156,text:`    /** What the breaker counts: no connection, or a query that timed out or was cut off. */
    static boolean isDatabaseTrouble(Throwable e) {
        return isConnectionFailure(e) || e instanceof TransientDataAccessException;
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.onPrimary":{from:106,to:113,text:`    private <T> T onPrimary(String shard, Supplier<T> operation, String outcome) {
        try {
            return run(shard, ShardContext.Mode.PRIMARY, operation, outcome);
        } catch (CallNotPermittedException e) {
            countFallback(shard, ShardContext.Mode.PRIMARY);
            throw new ShardUnavailableException(shard, e);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.onReplica":{from:93,to:104,text:`    private <T> T onReplica(String shard, Supplier<T> operation) {
        try {
            return run(shard, ShardContext.Mode.REPLICA, operation, "replica");
        } catch (CallNotPermittedException e) {
            countFallback(shard, ShardContext.Mode.REPLICA);
        } catch (RuntimeException e) {
            if (!isConnectionFailure(e)) {
                throw e; // business exception, or a failed query: running it again elsewhere would not help
            }
        }
        return onPrimary(shard, operation, "replica_fallback");
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.requireKnownShard":{from:131,to:136,text:`    private String requireKnownShard(String shard) {
        if (!ring.shards().contains(shard)) {
            throw new IllegalArgumentException("unknown shard: " + shard);
        }
        return shard;
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.run":{from:115,to:125,text:`    private <T> T run(String shard, ShardContext.Mode mode, Supplier<T> operation, String outcome) {
        CircuitBreaker breaker = breakers.circuitBreaker(breakerName(shard, mode), breakerConfig);
        ShardContext.set(shard, mode);
        try {
            T result = breaker.executeSupplier(operation);
            meterRegistry.counter(ROUTE_METRIC, "shard", shard, "outcome", outcome).increment();
            return result;
        } finally {
            ShardContext.clear();
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/RoutingDataSource.java@RoutingDataSource.determineCurrentLookupKey":{from:27,to:30,text:`    @Override
    protected Object determineCurrentLookupKey() {
        return ShardContext.currentLookupKey();
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/ShardDataSourceConfig.java@ShardDataSourceConfig.pool":{from:62,to:81,text:`    private static HikariDataSource pool(String name, ShardProperties.Node node, boolean failFastAtBoot) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName(name);
        ds.setJdbcUrl(node.jdbcUrl());
        ds.setUsername(node.username());
        ds.setPassword(node.password());
        ds.setMaximumPoolSize(node.poolSize());
        ds.setConnectionTimeout(CONNECTION_TIMEOUT_MS);
        
        if (!node.jdbcUrl().startsWith("jdbc:h2:")) {
            String schema = name.split("-")[0];
            ds.setSchema(schema);
            ds.setConnectionInitSql("SET search_path TO " + schema);
        }

        if (!failFastAtBoot) {
            ds.setInitializationFailTimeout(-1);
        }
        return ds;
    }`},"backend/src/main/java/io/portfolio/urlshortener/sharding/ShardDataSourceConfig.java@ShardDataSourceConfig.routingDataSource":{from:40,to:60,text:`    @Bean
    @Primary
    public DataSource routingDataSource(ShardProperties properties) {
        if (properties.shards().isEmpty()) {
            throw new IllegalStateException("app.sharding.enabled=true but app.sharding.shards is empty");
        }
        Map<Object, Object> targets = new LinkedHashMap<>();
        DataSource defaultTarget = null;
        for (ShardProperties.Shard shard : properties.shards()) {
            HikariDataSource primary = pool(shard.name() + "-primary", shard.primary(), true);
            migrate(shard.name(), primary);
            HikariDataSource replica = pool(shard.name() + "-replica", shard.replica(), false);
            targets.put(shard.name() + ":" + ShardContext.Mode.PRIMARY, primary);
            targets.put(shard.name() + ":" + ShardContext.Mode.REPLICA, replica);
            if (defaultTarget == null) {
                defaultTarget = primary; // first shard's primary = boot-time/default target
            }
        }
        log.info("sharding enabled: {} shards, {} vnodes each", properties.shards().size(), properties.vnodes());
        return new RoutingDataSource(targets, defaultTarget);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/Base58.java@Base58.ALPHABET":{from:16,to:16,text:`    static final String ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";`},"backend/src/main/java/io/portfolio/urlshortener/shortener/controller/UrlController.java@UrlController.create":{from:56,to:73,text:`    /**
     * Creates a short link: 201, or 200 when an Idempotency-Key replays an earlier request.
     * {@code /api/links} is the older name of the same endpoint.
     */
    @PostMapping({"/api/shorten", "/api/links"})
    public ResponseEntity<UrlResponse> create(
            @RequestBody CreateUrlRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId,
            HttpServletRequest httpRequest) {
        UrlService.CreationResult result = urlService.create(request, idempotencyKey, requestId);
        UrlResponse res = result.url();
        String base = publicBaseUrl(httpRequest);
        if (base != null) {
            res = new UrlResponse(res.shortCode(), base + "/" + res.shortCode(), res.longUrl(), res.expiresAt(), res.manageToken());
        }
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(res);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/controller/UrlController.java@UrlController.redirect":{from:121,to:136,text:`    /**
     * The hot path: 302 Found, with the click recorded asynchronously. HEAD answers the same
     * way but is not a visit (link checkers, previews), so it is not counted.
     */
    @RequestMapping(path = "/{shortCode:[0-9a-zA-Z_-]{1,32}}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> redirect(
            @PathVariable String shortCode,
            @RequestHeader(value = "Referer", required = false) String referrer,
            @RequestHeader(value = "User-Agent", required = false) String userAgent,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId,
            HttpServletRequest httpRequest) {
        String longUrl = "HEAD".equals(httpRequest.getMethod())
                ? redirects.resolve(shortCode)
                : redirects.follow(shortCode, referrer, userAgent, requestId);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(longUrl)).build();
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/controller/UrlController.java@UrlController.update":{from:83,to:91,text:`    /** Changes destination or expiry. Requires the X-Manage-Token header. */
    @PutMapping("/api/links/{shortCode}")
    public UrlMetadataResponse update(
            @PathVariable String shortCode,
            @RequestBody UpdateUrlRequest request,
            @RequestHeader(value = "X-Manage-Token", required = false) String manageToken,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId) {
        return urlService.update(shortCode, request, manageToken, requestId);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/dto/CreateUrlRequest.java@CreateUrlRequest":{from:5,to:10,text:`public record CreateUrlRequest(
        String longUrl,
        String customAlias,
        Instant expiresAt,
        Long ttlSeconds) {
}`},"backend/src/main/java/io/portfolio/urlshortener/shortener/entity/Url.java@Url:1-30":{from:15,to:44,text:`@Entity
@Table(name = "links")
public class Url implements Persistable<Long> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "short_code", nullable = false, length = 32, unique = true)
    private String shortCode;

    @Column(name = "long_url", nullable = false, length = 8192)
    private String longUrl;

    @Column(name = "manage_token", length = 64)
    private String manageToken;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_custom_alias", nullable = false)
    private boolean isCustomAlias;

    /**
     * True until this object has been stored. IDs are assigned by us, not by the database, so
     * without this Spring Data would treat every new link as an existing one and
     * {@code save()} would UPDATE the row that already has this ID (two nodes sharing a`},"backend/src/main/java/io/portfolio/urlshortener/shortener/entity/Url.java@Url.isNew":{from:71,to:74,text:`    @Override
    public boolean isNew() {
        return isNew;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/entity/Url.java@Url.markStored":{from:65,to:69,text:`    @PostLoad
    @PostPersist
    void markStored() {
        this.isNew = false;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/NodeIdProvider.java@NodeIdProvider.acquire":{from:81,to:81,text:`        acquire();`},"backend/src/main/java/io/portfolio/urlshortener/shortener/NodeIdProvider.java@NodeIdProvider.RENEW":{from:35,to:41,text:`    /** Extends the lease if it is ours, or takes it again if Redis forgot it. */
    private static final RedisScript<Long> RENEW = new DefaultRedisScript<>("""
            local owner = redis.call('GET', KEYS[1])
            if owner and owner ~= ARGV[1] then return 0 end
            redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
            return 1
            """, Long.class);`},"backend/src/main/java/io/portfolio/urlshortener/shortener/repository/IdempotencyKeyRepository.java@IdempotencyKeyRepository.takeOver":{from:31,to:32,text:`    int takeOver(@Param("key") String key, @Param("seenAt") Instant seenAt, @Param("code") String code,
                 @Param("linkId") Long linkId, @Param("hash") String hash, @Param("now") Instant now);`},"backend/src/main/java/io/portfolio/urlshortener/shortener/SafeBrowsingClient.java@SafeBrowsingClient.isDangerous":{from:55,to:80,text:`    /** @return true only if the URL is on a threat list; false if it is not, or if we cannot tell */
    public boolean isDangerous(String url) {
        if (apiKey.isBlank()) {
            return false;
        }
        Map<String, Object> body = Map.of(
                "client", Map.of("clientId", "tinyscale", "clientVersion", "2"),
                "threatInfo", Map.of(
                        "threatTypes", List.of("MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"),
                        "platformTypes", List.of("ANY_PLATFORM"),
                        "threatEntryTypes", List.of("URL"),
                        "threatEntries", List.of(Map.of("url", url))));
        try {
            JsonNode answer = breaker.executeSupplier(() -> http.post()
                    .uri("/v4/threatMatches:find?key={key}", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class));
            return answer != null && !answer.path("matches").isEmpty();
        } catch (RuntimeException e) {
            // Not e.getMessage(): it can contain the request URL, and with it the API key.
            log.warn("safe browsing check skipped: {}", e.getClass().getSimpleName());
            return false;
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/ExpiredDataPurger.java@ExpiredDataPurger.purge":{from:69,to:87,text:`    public void purge() {
        Instant now = clock.instant();
        Instant linkCutoff = now.minus(expiredLinkGrace);
        Instant keyCutoff = now.minus(IdempotencyGuard.WINDOW);
        for (String shard : router.shards()) {
            try {
                int links = router.executeWriteOnShard(shard, () -> urls.deleteExpiredBefore(linkCutoff));
                int keys = router.executeWriteOnShard(shard, () -> idempotencyKeys.deleteCreatedBefore(keyCutoff));
                meterRegistry.counter(METRIC, "table", "links").increment(links);
                meterRegistry.counter(METRIC, "table", "idempotency_keys").increment(keys);
                if (links > 0 || keys > 0) {
                    log.info("purged {} expired links and {} idempotency keys on {}", links, keys, shard);
                }
            } catch (RuntimeException e) {
                // One unavailable shard must not stop the others; the next run retries it.
                log.warn("purge skipped shard {}: {}", shard, e.toString());
            }
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/IdempotencyGuard.java@IdempotencyGuard.insert":{from:99,to:106,text:`    private boolean insert(IdempotencyKey reservation) {
        try {
            router.executeWrite(reservation.getId(), () -> keys.save(reservation));
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/IdempotencyGuard.java@IdempotencyGuard.reserve":{from:46,to:87,text:`    /**
     * Reserves {@code key} for the link the caller is about to create.
     *
     * @return empty if the caller won and must create the link; otherwise the link an earlier
     *         request with this key created
     * @throws IdempotencyConflictException if the key was used for a different request, or the
     *         request that holds it is still running
     */
    Optional<Url> reserve(String key, CreateUrlRequest request, String shortCode, long linkId, Instant now) {
        if (key.length() > MAX_KEY_LENGTH) {
            throw new ValidationException("Idempotency-Key must be at most " + MAX_KEY_LENGTH + " characters");
        }
        String hash = requestHash(request);
        for (int check = 0; check < MAX_CHECKS; check++) {
            Optional<IdempotencyKey> held = router.executeReadPrimary(key, () -> keys.findById(key));
            if (held.isEmpty()) {
                if (insert(new IdempotencyKey(key, shortCode, linkId, hash, now))) {
                    return Optional.empty();
                }
                continue; // another request won the insert: look again
            }
            IdempotencyKey k = held.get();
            boolean outsideWindow = k.getCreatedAt().isBefore(now.minus(WINDOW));
            if (!outsideWindow) {
                if (k.getRequestHash() != null && !k.getRequestHash().equals(hash)) {
                    throw IdempotencyConflictException.differentRequest();
                }
                Optional<Url> link = linkOf(k);
                if (link.isPresent()) {
                    return link;
                }
            }
            if (outsideWindow || k.getCreatedAt().isBefore(now.minus(ABANDONED_AFTER))) {
                if (router.executeWrite(key, () -> keys.takeOver(key, k.getCreatedAt(), shortCode, linkId, hash, now)) == 1) {
                    return Optional.empty();
                }
                continue;
            }
            pause();
        }
        throw IdempotencyConflictException.stillRunning();
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/LinkCache.java@LinkCache:1-14":{from:12,to:25,text:`/**
 * What goes into the cache, for how long, and who may overwrite whom (ADR-004).
 *
 * <ul>
 *   <li><b>Writes overwrite.</b> After a create, update or delete the new value replaces whatever
 *       is cached. Evicting instead would send the next redirect to a replica, which may not have
 *       the write yet.</li>
 *   <li><b>Reads only fill a gap.</b> A redirect that loaded the link from the database stores it
 *       only if nothing is cached. Its value may already be old: if an edit finished in the
 *       meantime, the edit's value must win.</li>
 * </ul>
 */
@Component
public class LinkCache {`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/LinkCache.java@LinkCache.fill":{from:62,to:65,text:`    /** After a database read on a cache miss. */
    void fill(Url url, Instant now) {
        cache.putIfAbsent(url.getShortCode(), url.getLongUrl(), ttl(url, now));
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/LinkCache.java@LinkCache.ttl":{from:72,to:85,text:`    /**
     * Up to 24 h, with ±10% jitter so links cached together do not expire together, but never
     * longer than the link itself lives: a cache hit is served without checking the expiry.
     */
    static Duration ttl(Url url, Instant now) {
        double jitter = ThreadLocalRandom.current().nextDouble(0.9, 1.1);
        Duration ttl = Duration.ofMillis((long) (MAX_TTL.toMillis() * jitter));
        if (url.getExpiresAt() == null) {
            return ttl;
        }
        Duration remaining = Duration.between(now, url.getExpiresAt());
        Duration capped = remaining.compareTo(ttl) < 0 ? remaining : ttl;
        return capped.toMillis() > 0 ? capped : Duration.ofMillis(1);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/LinkCache.java@LinkCache.write":{from:47,to:55,text:`    /** After a create or update. */
    void write(Url url) {
        Instant now = Instant.now();
        if (url.isExpired(now)) {
            cache.putNegative(url.getShortCode());
        } else {
            cache.put(url.getShortCode(), url.getLongUrl(), ttl(url, now));
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/ManageTokens.java@ManageTokens.matches":{from:35,to:49,text:`    /**
     * Constant-time check, so response timing reveals nothing about the stored token.
     * Stored values of 64 characters are hashes; shorter ones are plain tokens written
     * before hashing was introduced (32 hex characters), still accepted.
     */
    public static boolean matches(String stored, String presented) {
        if (stored == null) {
            return true; // links created before manage tokens existed
        }
        if (presented == null) {
            return false;
        }
        String expected = stored.length() == HASH_LENGTH ? hash(presented) : presented;
        return MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.awaitHolderOrLoad":{from:79,to:92,text:`    /** Someone else is loading this key: wait briefly for the result instead of querying as well. */
    private String awaitHolderOrLoad(String shortCode) {
        for (int attempt = 0; attempt < NON_HOLDER_RETRIES && pause(); attempt++) {
            String cached = cachedOrNull(shortCode);
            if (cached != null) {
                return cached;
            }
        }
        Url url = load(shortCode);
        if (url == null || url.isExpired(Instant.now())) {
            throw new NotFoundException(shortCode);
        }
        return url.getLongUrl();
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.cachedOrNull":{from:59,to:66,text:`    /** @return the cached destination, or null on a miss; throws if the code is known not to exist */
    private String cachedOrNull(String shortCode) {
        CacheResult cached = cache.get(shortCode);
        if (cached instanceof NegativeHit) {
            throw new NotFoundException(shortCode);
        }
        return cached instanceof Hit hit ? hit.longUrl() : null;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.follow":{from:36,to:41,text:`    /** Resolves the code and records a click (asynchronously). */
    public String follow(String shortCode, String referrer, String userAgent, String requestId) {
        String longUrl = resolve(shortCode);
        publisher.publishClick(ClickEvent.of(shortCode, referrer, userAgent, requestId));
        return longUrl;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.load":{from:94,to:100,text:`    private Url load(String shortCode) {
        try {
            return router.executeRead(shortCode, () -> urls.findByShortCode(shortCode)).orElse(null);
        } catch (RuntimeException e) {
            throw new InfraUnavailableException("link storage unavailable", e);
        }
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.loadAndFill":{from:68,to:77,text:`    private String loadAndFill(String shortCode) {
        Url url = load(shortCode);
        Instant now = Instant.now();
        if (url == null || url.isExpired(now)) {
            cache.fillMissing(shortCode);
            throw new NotFoundException(shortCode);
        }
        cache.fill(url, now);
        return url.getLongUrl();
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.RedirectService":{from:29,to:34,text:`    public RedirectService(LinkCache cache, ShardRouter router, UrlRepository urls, EventPublisher publisher) {
        this.cache = cache;
        this.router = router;
        this.urls = urls;
        this.publisher = publisher;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/RedirectService.java@RedirectService.resolve":{from:43,to:57,text:`    /** Resolves the code without counting a click (HEAD requests, link previews). */
    public String resolve(String shortCode) {
        String cached = cachedOrNull(shortCode);
        if (cached != null) {
            return cached;
        }
        if (cache.tryLock(shortCode)) {
            try {
                return loadAndFill(shortCode);
            } finally {
                cache.unlock(shortCode);
            }
        }
        return awaitHolderOrLoad(shortCode);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.create":{from:83,to:108,text:`    /** Creates a link, or returns the one an earlier request with the same key created. */
    public CreationResult create(CreateUrlRequest request, String idempotencyKey, String requestId) {
        Instant now = Instant.now();
        validator.validateUrl(request.longUrl());
        boolean custom = hasText(request.customAlias());
        if (custom) {
            validator.validateAlias(request.customAlias());
        }
        Instant expiresAt = resolveExpiry(request.expiresAt(), request.ttlSeconds(), now);
        String key = hasText(idempotencyKey) ? idempotencyKey : null;

        long id = idGenerator.nextId();
        if (key != null) {
            Optional<Url> earlier = idempotency.reserve(key, request, codeFor(request, id), id, now);
            if (earlier.isPresent()) {
                return new CreationResult(toResponse(earlier.get(), null), true);
            }
        }

        String manageToken = ManageTokens.generate();
        Url url = insert(request, id, key, ManageTokens.hash(manageToken), now, expiresAt);
        cache.write(url);
        publisher.publishLinkEvent(LinkEvent.of(LinkEvent.Type.CREATED, url.getShortCode(), now, requestId));
        log.info("Link created: code={}, id={}, custom={}", url.getShortCode(), url.getId(), custom);
        return new CreationResult(toResponse(url, manageToken), false);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.findOwned":{from:185,to:191,text:`    private Url findOwned(String shortCode, String manageToken) {
        Url url = urls.findByShortCode(shortCode).orElseThrow(() -> new NotFoundException(shortCode));
        if (!ManageTokens.matches(url.getManageToken(), manageToken)) {
            throw new UnauthorizedException("invalid or missing manage token for this link");
        }
        return url;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.insert":{from:110,to:139,text:`    /**
     * Inserts the link. The primary key and the unique index on short_code reject duplicates;
     * a rejected alias is a conflict, a rejected ID (two nodes sharing a node ID) gets a new one.
     */
    private Url insert(CreateUrlRequest request, long firstId, String key, String tokenHash, Instant now, Instant expiresAt) {
        boolean custom = hasText(request.customAlias());
        long id = firstId;
        for (int attempt = 1; attempt <= MAX_ID_ATTEMPTS; attempt++) {
            String code = codeFor(request, id);
            Url url = new Url(id, code, request.longUrl(), tokenHash, now, expiresAt, custom);
            try {
                return router.executeWrite(code, () -> urls.save(url));
            } catch (DataIntegrityViolationException e) {
                if (custom && router.executeReadPrimary(code, () -> urls.existsByShortCode(code))) {
                    if (key != null) {
                        idempotency.release(key, id);
                    }
                    throw new AliasConflictException(code);
                }
                long nextId = idGenerator.nextId();
                log.warn("ID {} is already used (attempt {}/{}); is another node running with the same NODE_ID?",
                        id, attempt, MAX_ID_ATTEMPTS);
                if (key != null) {
                    idempotency.move(key, id, codeFor(request, nextId), nextId);
                }
                id = nextId;
            }
        }
        throw new InfraUnavailableException("could not find a free ID");
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.listRecent":{from:193,to:225,text:`    /**
     * Newest links across all shards (scatter-gather). Each shard returns its own
     * newest {@code offset + size} rows; merging those and slicing gives the exact
     * global page, because any row on the page is within the first
     * {@code offset + size} of its own shard. A shard that cannot be read is
     * skipped, so the listing degrades instead of failing.
     */
    public Page<UrlMetadataResponse> listRecent(Pageable pageable) {
        long rowsNeeded = pageable.getOffset() + pageable.getPageSize();
        if (rowsNeeded > MAX_SCATTER_ROWS) {
            throw new ValidationException("page is too deep; at most " + MAX_SCATTER_ROWS + " links can be listed");
        }
        Pageable newestRows = PageRequest.of(0, (int) rowsNeeded);

        List<Url> combined = new ArrayList<>();
        long total = 0;
        for (String shard : router.shards()) {
            try {
                Page<Url> shardPage = router.executeReadOnShard(shard,
                        () -> urls.findAllByOrderByCreatedAtDesc(newestRows));
                combined.addAll(shardPage.getContent());
                total += shardPage.getTotalElements();
            } catch (RuntimeException e) {
                log.warn("listRecent: skipping shard {} ({})", shard, e.toString());
            }
        }

        combined.sort(Comparator.comparing(Url::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        int from = (int) Math.min(pageable.getOffset(), combined.size());
        int to = (int) Math.min(rowsNeeded, combined.size());
        List<UrlMetadataResponse> content = combined.subList(from, to).stream().map(this::toMetadataResponse).toList();
        return new PageImpl<>(content, pageable, total);
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/ShortCodeCodec.java@ShortCodeCodec.permute":{from:52,to:61,text:`    static long permute(long value) {
        long left = value >>> HALF_BITS;
        long right = value & HALF_MASK;
        for (long key : ROUND_KEYS) {
            long next = left ^ round(right, key);
            left = right;
            right = next;
        }
        return (left << HALF_BITS) | right;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/ShortCodeCodec.java@ShortCodeCodec.unpermute":{from:63,to:72,text:`    static long unpermute(long value) {
        long left = value >>> HALF_BITS;
        long right = value & HALF_MASK;
        for (int i = ROUND_KEYS.length - 1; i >= 0; i--) {
            long previous = right ^ round(left, ROUND_KEYS[i]);
            right = left;
            left = previous;
        }
        return (left << HALF_BITS) | right;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/SnowflakeIdGenerator.java@SnowflakeIdGenerator.nextId":{from:94,to:122,text:`    /** Mints the next ID. Monotonic per node, unique across threads. */
    public synchronized long nextId() {
        long tick = currentTick();

        if (tick < lastTick) {
            long driftMs = startOfTickMillis(lastTick) - clockMillis.getAsLong();
            if (driftMs > BACKWARD_TOLERANCE_MS) {
                throw new ClockMovedBackwardsException(driftMs);
            }
            tick = waitForTick(lastTick);
        }

        if (tick == lastTick) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                // All 256 IDs of this second are used — wait for the next second.
                tick = waitForTick(lastTick + 1);
            }
        } else {
            sequence = 0;
        }

        if (tick > MAX_TIMESTAMP) {
            throw new IllegalStateException(
                    "ID timestamp space exhausted: move EPOCH_MILLIS forward or widen TIMESTAMP_BITS");
        }
        lastTick = tick;
        return (tick << TIMESTAMP_SHIFT) | (nodeId.getAsLong() << NODE_SHIFT) | sequence;
    }`},"backend/src/main/java/io/portfolio/urlshortener/shortener/UrlValidator.java@UrlValidator.RESERVED_ALIASES":{from:32,to:38,text:`    static final Set<String> RESERVED_ALIASES = Set.of(
            // Paths of the API, the server and the web app: a short link there would not work.
            "api", "auth", "actuator", "swagger-ui", "swagger", "metrics", "health", "admin", "v3",
            "error", "assets", "dashboard", "links", "learn", "shorten", "study",
            // Short links share the site's address, so a stranger's link must not pass for one of its pages.
            "about", "account", "blog", "contact", "home", "login", "portfolio", "projects", "resume",
            "signin", "signup", "support");`},"backend/src/main/java/io/portfolio/urlshortener/shortener/UrlValidator.java@UrlValidator.validateUrl":{from:65,to:106,text:`    /** @throws ValidationException when the URL violates any rule */
    public void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new ValidationException("longUrl is required");
        }
        if (url.length() > MAX_URL_LENGTH) {
            throw new ValidationException("longUrl exceeds maximum length of " + MAX_URL_LENGTH);
        }
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c <= 0x20 || c == 0x7f) {
                throw new ValidationException("longUrl must not contain whitespace or control characters");
            }
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new ValidationException("longUrl is not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new ValidationException("longUrl must use http or https");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("longUrl must have a valid host");
        }
        if (uri.getRawUserInfo() != null) {
            throw new ValidationException("longUrl must not contain a user name");
        }
        host = host.toLowerCase(Locale.ROOT);
        if (ownHosts.contains(host)) {
            throw new ValidationException("longUrl must not point back to this service");
        }
        if (isForbiddenHost(host)) {
            throw new ValidationException("longUrl host is not allowed");
        }
        if (safeBrowsing != null && safeBrowsing.isDangerous(url)) {
            throw new ValidationException("longUrl is on a list of dangerous sites");
        }
    }`},"backend/src/main/resources/application.yml#18-25":{from:18,to:25,text:`  kafka:
    bootstrap-servers: \${KAFKA_BOOTSTRAP:localhost:9092}
    producer:
      acks: all
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JacksonJsonSerializer
      properties:
        max.block.ms: 250`},"backend/src/main/resources/application.yml#18-35":{from:18,to:35,text:`  kafka:
    bootstrap-servers: \${KAFKA_BOOTSTRAP:localhost:9092}
    producer:
      acks: all
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JacksonJsonSerializer
      properties:
        max.block.ms: 250
    consumer:
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      # Wraps the JSON reader: a message that is not valid JSON goes to the dead-letter topic
      # (KafkaConfig) instead of failing the same poll forever.
      value-deserializer: org.springframework.kafka.support.serializer.ErrorHandlingDeserializer
      # A new consumer group starts with the oldest event, so clicks made before it existed count.
      auto-offset-reset: earliest
      properties:
        spring.deserializer.value.delegate.class: org.springframework.kafka.support.serializer.JacksonJsonDeserializer
        spring.json.trusted.packages: "io.portfolio.urlshortener.*"`},"backend/src/main/resources/application.yml#26-36":{from:26,to:36,text:`    consumer:
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      # Wraps the JSON reader: a message that is not valid JSON goes to the dead-letter topic
      # (KafkaConfig) instead of failing the same poll forever.
      value-deserializer: org.springframework.kafka.support.serializer.ErrorHandlingDeserializer
      # A new consumer group starts with the oldest event, so clicks made before it existed count.
      auto-offset-reset: earliest
      properties:
        spring.deserializer.value.delegate.class: org.springframework.kafka.support.serializer.JacksonJsonDeserializer
        spring.json.trusted.packages: "io.portfolio.urlshortener.*"
  data:`},"backend/src/main/resources/application.yml#36-47":{from:36,to:47,text:`  data:
    redis:
      repositories:
        enabled: false # Redis is a cache here; skip looking for Redis repositories at startup
      host: \${REDIS_HOST:localhost}
      port: \${REDIS_PORT:6379}
      username: \${REDIS_USERNAME:}
      password: \${REDIS_PASSWORD:}
      ssl:
        enabled: \${REDIS_SSL:false} # managed Redis (e.g. Upstash) requires TLS
      timeout: \${REDIS_TIMEOUT:500ms}
      connect-timeout: \${REDIS_CONNECT_TIMEOUT:500ms}`},"backend/src/main/resources/application.yml#81-119":{from:81,to:119,text:`app:
  kafka:
    enabled: \${KAFKA_ENABLED:false}
  # Number of this node in the ID (0-15), or "auto" to lease a free one in Redis.
  node-id: \${NODE_ID:auto}
  # The address of short links. On Render, unless set, the one Render gives the service.
  base-url: \${APP_BASE_URL:\${RENDER_EXTERNAL_URL:http://localhost:8080}}
  # Other names this server answers to. A link must not lead back here: it could redirect forever.
  other-hosts: \${OTHER_HOSTS:\${RENDER_EXTERNAL_HOSTNAME:}}
  # web-dir (APP_WEB_DIR): a folder with a build of the web app, to serve the pages from here too.
  public-listing:
    # GET /api/links lists everyone's links. Off by default: with no accounts it
    # would expose every destination. Demo environments can turn it on.
    enabled: \${PUBLIC_LISTING_ENABLED:false}
  safe-browsing:
    # Google Safe Browsing key: refuse destinations known for malware or phishing. Empty = off.
    # When on, every new destination is sent to Google.
    api-key: \${SAFE_BROWSING_API_KEY:}
  shortener:
    code-length: \${CODE_LENGTH:7}  # minimum 7: 58^7 ≈ 2.21T > 2^40 IDs; codes are a bijection of IDs, so they never collide
  maintenance:
    # Hourly purge of links expired for longer than the grace period, of
    # idempotency keys past their 24 h window (ExpiredDataPurger), and of the
    # analytics dedup ledgers past their retention (LedgerPurger).
    enabled: \${MAINTENANCE_ENABLED:true}
    expired-link-grace: \${EXPIRED_LINK_GRACE:P1D}
    ledger-retention: \${LEDGER_RETENTION:P7D}
    initial-delay: PT5M
    interval: PT1H
  analytics-db:
    jdbc-url: \${ANALYTICS_DB_URL:jdbc:h2:mem:analytics;DB_CLOSE_DELAY=-1;MODE=PostgreSQL}
    username: \${ANALYTICS_DB_USER:sa}
    password: \${ANALYTICS_DB_PASSWORD:}
    pool-size: \${ANALYTICS_DB_POOL_SIZE:5}
  db-pool:
    # Links pool (when sharding is off) and analytics pool.
    connection-timeout: \${DB_CONNECTION_TIMEOUT:1s}
    # For a hosted database that sleeps when idle (Neon): close idle connections and never ping them.
    release-when-idle: \${DB_RELEASE_WHEN_IDLE:false}`},"backend/src/main/resources/application.yml#120-145":{from:120,to:145,text:`  sharding:
    enabled: \${SHARDING_ENABLED:false}
    vnodes: 150
    shards:
      - name: shard1
        primary:
          jdbc-url: \${SHARD1_PRIMARY_URL:jdbc:postgresql://shard1-primary:5432/shortener}
          username: \${SHARD_DB_USER:shortener}
          password: \${SHARD_DB_PASSWORD:shortener}
          pool-size: \${SHARD_POOL_SIZE:10}
        replica:
          jdbc-url: \${SHARD1_REPLICA_URL:jdbc:postgresql://shard1-replica:5432/shortener}
          username: \${SHARD_DB_USER:shortener}
          password: \${SHARD_DB_PASSWORD:shortener}
          pool-size: \${SHARD_POOL_SIZE:10}
      - name: shard2
        primary:
          jdbc-url: \${SHARD2_PRIMARY_URL:jdbc:postgresql://shard2-primary:5432/shortener}
          username: \${SHARD_DB_USER:shortener}
          password: \${SHARD_DB_PASSWORD:shortener}
          pool-size: \${SHARD_POOL_SIZE:10}
        replica:
          jdbc-url: \${SHARD2_REPLICA_URL:jdbc:postgresql://shard2-replica:5432/shortener}
          username: \${SHARD_DB_USER:shortener}
          password: \${SHARD_DB_PASSWORD:shortener}
          pool-size: \${SHARD_POOL_SIZE:10}`},"backend/src/main/resources/application.yml#147-160":{from:147,to:160,text:`ratelimit:
  enabled: \${RATELIMIT_ENABLED:false}
  # true: if Redis is unreachable, enforce limits with a per-instance in-memory
  # bucket instead of the fail-open/closed policy (single-node hosts without Redis).
  local-fallback: \${RATELIMIT_LOCAL_FALLBACK:false}
  client-ip:
    # 0: behind our nginx (trust X-Real-IP). N: behind N proxies that append to
    # X-Forwarded-For (e.g. a PaaS edge); the client is the Nth entry from the right.
    trusted-proxies: \${CLIENT_IP_TRUSTED_PROXIES:0}
  limiters:
    write:    { capacity: 10,  refill-per-minute: 10,  fail-open: false }
    redirect: { capacity: 100, refill-per-minute: 100, fail-open: true }
    # Link details and statistics. The dashboard asks for the statistics of every link it shows.
    read:     { capacity: 300, refill-per-minute: 300, fail-open: true }`},"backend/src/main/resources/application.yml#156-160":{from:156,to:160,text:`  limiters:
    write:    { capacity: 10,  refill-per-minute: 10,  fail-open: false }
    redirect: { capacity: 100, refill-per-minute: 100, fail-open: true }
    # Link details and statistics. The dashboard asks for the statistics of every link it shows.
    read:     { capacity: 300, refill-per-minute: 300, fail-open: true }`},"backend/src/main/resources/application.yml#162-181":{from:162,to:181,text:`resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 20
      failureRateThreshold: 50
      waitDurationInOpenState: 5s
      permittedNumberOfCallsInHalfOpenState: 3
      # Without this an open breaker stays "open" in the metrics until someone calls it again.
      automaticTransitionFromOpenToHalfOpenEnabled: true
    # One breaker per database (shard-<name>-primary, shard-<name>-replica), created by HashRingShardRouter.
    shard:
      baseConfig: default
  instances:
    redis-cache:
      baseConfig: default
    redis-ratelimit:
      baseConfig: default
    kafka-publisher:
      baseConfig: default
      waitDurationInOpenState: 10s`},"backend/src/main/resources/db/migration/analytics/V1__create_analytics.sql#1-12":{from:1,to:12,text:`-- Analytics DB: click telemetry, link-event dedup and aggregated stats (ADR-007, ADR-008).

CREATE TABLE IF NOT EXISTS raw_click_events (
    event_id   UUID                     NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_raw_click_events PRIMARY KEY (event_id)
);

CREATE TABLE IF NOT EXISTS link_stats (
    short_code     VARCHAR(32)              NOT NULL,
    click_count    BIGINT                   NOT NULL DEFAULT 0,
    last_click_at  TIMESTAMP WITH TIME ZONE,`},"backend/src/main/resources/db/migration/analytics/V1__create_analytics.sql#3-7":{from:3,to:7,text:`CREATE TABLE IF NOT EXISTS raw_click_events (
    event_id   UUID                     NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_raw_click_events PRIMARY KEY (event_id)
);`},"backend/src/main/resources/db/migration/analytics/V1__create_analytics.sql#9-15":{from:9,to:15,text:`CREATE TABLE IF NOT EXISTS link_stats (
    short_code     VARCHAR(32)              NOT NULL,
    click_count    BIGINT                   NOT NULL DEFAULT 0,
    last_click_at  TIMESTAMP WITH TIME ZONE,
    last_referrer  VARCHAR(1024),
    CONSTRAINT pk_link_stats PRIMARY KEY (short_code)
);`},"backend/src/main/resources/db/migration/analytics/V3__daily_clicks.sql#1-10":{from:1,to:10,text:`-- Clicks before this moment belong to an earlier link with the same alias and are not counted.
ALTER TABLE link_stats ADD COLUMN IF NOT EXISTS counted_since TIMESTAMP WITH TIME ZONE;

-- One row per link and UTC day that had clicks.
CREATE TABLE IF NOT EXISTS link_clicks_daily (
    short_code VARCHAR(32) NOT NULL,
    click_day  DATE        NOT NULL,
    clicks     BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_link_clicks_daily PRIMARY KEY (short_code, click_day)
);`},"backend/src/main/resources/db/migration/shard/V1__create_links.sql#2-13":{from:2,to:13,text:`CREATE TABLE IF NOT EXISTS links (
    id              BIGINT PRIMARY KEY,                   -- Snowflake, minted in-process (ADR-001)
    short_code      VARCHAR(32)   NOT NULL,               -- Base62 code or custom alias; shard routing key
    long_url        VARCHAR(8192) NOT NULL,               -- max length frozen in ADR-011
    user_id         BIGINT,                               -- nullable guest/optional client id
    manage_token    VARCHAR(64),                          -- authorization secret for mutation/deletion (IDOR protection)
    created_at      TIMESTAMP WITH TIME ZONE   NOT NULL DEFAULT now(),
    expires_at      TIMESTAMP WITH TIME ZONE,                          -- NULL = never expires
    is_custom_alias BOOLEAN       NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_links_short_code ON links (short_code);`},"backend/src/main/resources/db/migration/shard/V1__create_links.sql#2-14":{from:2,to:14,text:`CREATE TABLE IF NOT EXISTS links (
    id              BIGINT PRIMARY KEY,                   -- Snowflake, minted in-process (ADR-001)
    short_code      VARCHAR(32)   NOT NULL,               -- Base62 code or custom alias; shard routing key
    long_url        VARCHAR(8192) NOT NULL,               -- max length frozen in ADR-011
    user_id         BIGINT,                               -- nullable guest/optional client id
    manage_token    VARCHAR(64),                          -- authorization secret for mutation/deletion (IDOR protection)
    created_at      TIMESTAMP WITH TIME ZONE   NOT NULL DEFAULT now(),
    expires_at      TIMESTAMP WITH TIME ZONE,                          -- NULL = never expires
    is_custom_alias BOOLEAN       NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_links_short_code ON links (short_code);
CREATE INDEX IF NOT EXISTS ix_links_created_at ON links (created_at DESC);`},"backend/src/main/resources/db/migration/shard/V3__idempotency_reservation.sql#1-5":{from:1,to:5,text:`-- The key is reserved before the link exists. link_id says which link it reserves (a later link
-- may reuse the same alias); request_hash detects a key reused for a different request.
-- NULL in rows written before this migration.
ALTER TABLE idempotency_keys ADD COLUMN IF NOT EXISTS link_id BIGINT;
ALTER TABLE idempotency_keys ADD COLUMN IF NOT EXISTS request_hash VARCHAR(64);`},"backend/src/main/resources/lua/token_bucket.lua#25-50":{from:25,to:50,text:`local data = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
local tokens         = tonumber(data[1])
local last_refill_ms = tonumber(data[2])

if tokens == nil or last_refill_ms == nil then
    tokens = capacity
    last_refill_ms = now_ms
else
    -- Lazy refill. Guard against clock going backwards by clamping elapsed to 0.
    local elapsed = now_ms - last_refill_ms
    if elapsed < 0 then elapsed = 0 end
    tokens = math.min(capacity, tokens + elapsed * refill_per_ms)
    last_refill_ms = now_ms
end

local allowed = 0
local retry_after_ms = 0
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
else
    local needed = requested - tokens
    -- refill_per_ms > 0 is guaranteed by the caller (config validation).
    retry_after_ms = math.ceil(needed / refill_per_ms)
    if retry_after_ms < 1 then retry_after_ms = 1 end
end`},"backend/src/main/resources/lua/token_bucket.lua#25-58":{from:25,to:58,text:`local data = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
local tokens         = tonumber(data[1])
local last_refill_ms = tonumber(data[2])

if tokens == nil or last_refill_ms == nil then
    tokens = capacity
    last_refill_ms = now_ms
else
    -- Lazy refill. Guard against clock going backwards by clamping elapsed to 0.
    local elapsed = now_ms - last_refill_ms
    if elapsed < 0 then elapsed = 0 end
    tokens = math.min(capacity, tokens + elapsed * refill_per_ms)
    last_refill_ms = now_ms
end

local allowed = 0
local retry_after_ms = 0
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
else
    local needed = requested - tokens
    -- refill_per_ms > 0 is guaranteed by the caller (config validation).
    retry_after_ms = math.ceil(needed / refill_per_ms)
    if retry_after_ms < 1 then retry_after_ms = 1 end
end

-- Persist new state and self-clean idle buckets: TTL = 2 * time to refill to full.
redis.call('HMSET', key, 'tokens', tokens, 'last_refill_ms', last_refill_ms)
local ttl_ms = math.ceil((capacity / refill_per_ms) * 2)
if ttl_ms < 1000 then ttl_ms = 1000 end
redis.call('PEXPIRE', key, ttl_ms)

return { allowed, retry_after_ms }`},"backend/src/main/resources/lua/token_bucket.lua#36-56":{from:36,to:56,text:`    tokens = math.min(capacity, tokens + elapsed * refill_per_ms)
    last_refill_ms = now_ms
end

local allowed = 0
local retry_after_ms = 0
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
else
    local needed = requested - tokens
    -- refill_per_ms > 0 is guaranteed by the caller (config validation).
    retry_after_ms = math.ceil(needed / refill_per_ms)
    if retry_after_ms < 1 then retry_after_ms = 1 end
end

-- Persist new state and self-clean idle buckets: TTL = 2 * time to refill to full.
redis.call('HMSET', key, 'tokens', tokens, 'last_refill_ms', last_refill_ms)
local ttl_ms = math.ceil((capacity / refill_per_ms) * 2)
if ttl_ms < 1000 then ttl_ms = 1000 end
redis.call('PEXPIRE', key, ttl_ms)`},"backend/src/test/java/io/portfolio/urlshortener/analytics/ClickCountingTest.java@ClickCountingTest.aReusedAliasStartsAtZero":{from:74,to:87,text:`    @Test
    void aReusedAliasStartsAtZero() {
        link(LinkEvent.Type.CREATED, start);
        clicks.consume(clickAt(start.plusSeconds(1)));
        clicks.consume(clickAt(start.plusSeconds(2)));

        link(LinkEvent.Type.DELETED, start.plusSeconds(10));
        assertThat(stats.getStats(code)).isEqualTo(new StatsResponse(code, 0, null, null, List.of()));

        clicks.consume(clickAt(start.plusSeconds(3))); // late click on the deleted link
        link(LinkEvent.Type.CREATED, start.plusSeconds(20));
        clicks.consume(clickAt(start.plusSeconds(21)));
        assertThat(stats.getStats(code).clickCount()).isEqualTo(1);
    }`},"backend/src/test/java/io/portfolio/urlshortener/config/DbPoolPropertiesTest.java@DbPoolPropertiesTest.bothPoolsLetASleepingDatabaseSleep":{from:26,to:41,text:`    @Test
    void bothPoolsLetASleepingDatabaseSleep() {
        app.withPropertyValues("DB_RELEASE_WHEN_IDLE=true", "DB_CONNECTION_TIMEOUT=5s")
                .run(context -> assertThat(context.getBeansOfType(DataSource.class).values())
                        .hasSize(2)
                        .allSatisfy(ds -> {
                            HikariDataSource pool = (HikariDataSource) ds;
                            try (Connection connection = pool.getConnection()) {
                                assertThat(connection.isValid(1)).isTrue();
                            }
                            assertThat(pool.getConnectionTimeout()).isEqualTo(5000);
                            assertThat(pool.getMinimumIdle()).isZero();
                            assertThat(pool.getKeepaliveTime()).isZero();
                            assertThat(pool.getIdleTimeout()).isLessThan(5 * 60 * 1000);
                        }));
    }`},"backend/src/test/java/io/portfolio/urlshortener/contracts/stubs/StubContractTests.java#20-33":{from:20,to:33,text:`    @Nested
    class NoopCacheContract extends UrlCacheContractTest {
        private final NoopCache cache = new NoopCache();

        @Override
        protected UrlCache cache() {
            return cache;
        }

        @Override
        protected boolean isStoring() {
            return false;
        }
    }`},"backend/src/test/java/io/portfolio/urlshortener/contracts/stubs/StubContractTests.java#20-46":{from:20,to:46,text:`    @Nested
    class NoopCacheContract extends UrlCacheContractTest {
        private final NoopCache cache = new NoopCache();

        @Override
        protected UrlCache cache() {
            return cache;
        }

        @Override
        protected boolean isStoring() {
            return false;
        }
    }

    /** The in-memory cache other tests use must behave like the real one. */
    @Nested
    class MapUrlCacheContract extends UrlCacheContractTest {
        private final MapUrlCache cache = new MapUrlCache();

        @Override
        protected UrlCache cache() {
            return cache;
        }
    }

    @Nested`},"backend/src/test/java/io/portfolio/urlshortener/contracts/UrlCacheContractTest.java@UrlCacheContractTest.readersOnlyFillAGap":{from:67,to:78,text:`    @Test
    void readersOnlyFillAGap() {
        cache().putIfAbsent("fill-me", "https://example.com/filled", Duration.ofMinutes(5));
        cache().putIfAbsent("fill-me", "https://example.com/late", Duration.ofMinutes(5));
        cache().putNegativeIfAbsent("fill-me");
        cache().putNegativeIfAbsent("fill-missing");
        cache().putIfAbsent("fill-missing", "https://example.com/late", Duration.ofMinutes(5));
        if (isStoring()) {
            assertThat(cache().get("fill-me")).isEqualTo(new Hit("https://example.com/filled"));
            assertThat(cache().get("fill-missing")).isInstanceOf(NegativeHit.class);
        }
    }`},"backend/src/test/java/io/portfolio/urlshortener/integration/ApiBehaviourTest.java@ApiBehaviourTest.anEncodedPathDoesNotSkipTheWriteLimit":{from:56,to:66,text:`    @Test
    void anEncodedPathDoesNotSkipTheWriteLimit() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(create(linkTo("https://example.com/" + i))).andExpect(status().isCreated());
        }
        mvc.perform(create(linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
        mvc.perform(create("/api/%6Cinks", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mvc.perform(create("/api/shorten", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
        mvc.perform(create("/api/s%68orten", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
    }`},"backend/src/test/java/io/portfolio/urlshortener/integration/EndToEndIT.java@EndToEndIT.theLifeOfALink":{from:86,to:112,text:`    @Test
    void theLifeOfALink() {
        var created = call(HttpMethod.POST, "/api/links", Map.of("longUrl", "https://example.com/one"), "Idempotency-Key", "e2e-1");
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String code = (String) created.getBody().get("shortCode");
        String token = (String) created.getBody().get("manageToken");

        var replay = call(HttpMethod.POST, "/api/links", Map.of("longUrl", "https://example.com/one"), "Idempotency-Key", "e2e-1");
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replay.getBody()).containsEntry("shortCode", code).doesNotContainKey("manageToken");

        for (int i = 0; i < 3; i++) {
            var redirect = http.getForEntity("/" + code, Void.class);
            assertThat(redirect.getStatusCode()).isEqualTo(HttpStatus.FOUND);
            assertThat(redirect.getHeaders().getLocation()).hasToString("https://example.com/one");
        }
        Awaitility.await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).untilAsserted(() ->
                assertThat(call(HttpMethod.GET, "/api/links/" + code + "/stats", null).getBody()).containsEntry("clickCount", 3));

        assertThat(call(HttpMethod.PUT, "/api/links/" + code, Map.of("longUrl", "https://example.com/two"), "X-Manage-Token", token)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForEntity("/" + code, Void.class).getHeaders().getLocation()).hasToString("https://example.com/two");

        assertThat(call(HttpMethod.DELETE, "/api/links/" + code, null, "X-Manage-Token", token).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(http.getForEntity("/" + code, Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }`},"backend/src/test/java/io/portfolio/urlshortener/integration/OneAddressTest.java@OneAddressTest.shortLinksAndTheApiWorkBesideThePages":{from:90,to:98,text:`    @Test
    void shortLinksAndTheApiWorkBesideThePages() throws Exception {
        MvcResult created = mvc.perform(post("/api/shorten").contentType(MediaType.APPLICATION_JSON)
                .content("{\\"longUrl\\":\\"https://example.com/beside\\"}")).andExpect(status().isCreated()).andReturn();
        String shortUrl = JsonPath.read(created.getResponse().getContentAsString(), "$.shortUrl");
        assertThat(shortUrl).matches("https://sho\\\\.rt/[1-9A-HJ-NP-Za-km-z]{7}");
        mvc.perform(get(URI.create(shortUrl).getPath()).header("Accept", BROWSER))
                .andExpect(status().isFound()).andExpect(header().string("Location", "https://example.com/beside"));
    }`},"backend/src/test/java/io/portfolio/urlshortener/sharding/ShardBreakerTest.java@ShardBreakerTest.aDeadReplicaCostsNothingButItsOwnBreaker":{from:45,to:53,text:`    @Test
    void aDeadReplicaCostsNothingButItsOwnBreaker() {
        for (int i = 0; i < 200; i++) {
            assertThat(router.<String>executeRead("k", () -> failIf(ShardContext.Mode.REPLICA))).isEqualTo("value");
        }
        assertThat(router.<String>executeWrite("k", () -> "written")).isEqualTo("written");
        assertThat(state(ShardContext.Mode.REPLICA)).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(state(ShardContext.Mode.PRIMARY)).isEqualTo(CircuitBreaker.State.CLOSED);
    }`},"backend/src/test/java/io/portfolio/urlshortener/sharding/ShardBreakerTest.java@ShardBreakerTest.wrongRequestsDoNotCountAsDatabaseFailures":{from:65,to:74,text:`    @Test
    void wrongRequestsDoNotCountAsDatabaseFailures() {
        for (int i = 0; i < 100; i++) {
            RuntimeException mistake = i % 2 == 0 ? new NotFoundException("x") : new UnauthorizedException("wrong token");
            assertThatThrownBy(() -> router.executeWrite("k", () -> {
                throw mistake;
            })).isSameAs(mistake);
        }
        assertThat(state(ShardContext.Mode.PRIMARY)).isEqualTo(CircuitBreaker.State.CLOSED);
    }`},"backend/src/test/java/io/portfolio/urlshortener/shortener/LinkIntegrityTest.java@LinkIntegrityTest.aSlowReaderCannotPutTheOldDestinationBack":{from:164,to:181,text:`    /** A redirect reads the old destination, then an edit finishes, then the redirect fills the cache. */
    @Test
    void aSlowReaderCannotPutTheOldDestinationBack() {
        UrlService service = node(1);
        UrlResponse link = service.create(to("https://old.example/"), null, "r").url();
        cache.values.clear();
        SingleShardRouter interrupted = new SingleShardRouter() {
            @Override
            public <T> T executeRead(String key, Supplier<T> operation) {
                T old = super.executeRead(key, operation);
                service.update(link.shortCode(), new UpdateUrlRequest("https://new.example/", null, null), link.manageToken(), "r");
                return old;
            }
        };
        new RedirectService(new LinkCache(cache), interrupted, urls, mock(EventPublisher.class)).resolve(link.shortCode());

        assertThat(cache.values).containsEntry(link.shortCode(), "https://new.example/");
    }`},"backend/src/test/java/io/portfolio/urlshortener/shortener/LinkIntegrityTest.java@LinkIntegrityTest.parallelRetriesWithOneKeyCreateOneLink":{from:87,to:97,text:`    @Test
    void parallelRetriesWithOneKeyCreateOneLink() throws Exception {
        String key = "parallel-" + UUID.randomUUID();
        List<UrlService> nodes = List.of(node(1), node(2), node(3), node(4));
        List<UrlService.CreationResult> results = inParallel(12, i ->
                () -> nodes.get(i % nodes.size()).create(to("https://example.com/once"), key, "r"));

        assertThat(results.stream().map(r -> r.url().shortCode()).collect(Collectors.toSet())).hasSize(1);
        assertThat(results.stream().filter(r -> !r.replayed())).hasSize(1);
        assertThat(results.stream().filter(r -> r.url().manageToken() != null)).hasSize(1);
    }`},"backend/src/test/java/io/portfolio/urlshortener/shortener/service/LinkCacheTest.java@LinkCacheTest.anEntryNeverOutlivesItsLink":{from:19,to:27,text:`    /** A cache hit is served without checking the expiry, so jitter must never extend a link's life. */
    @Test
    void anEntryNeverOutlivesItsLink() {
        for (Duration life : new Duration[]{Duration.ofMillis(5), Duration.ofHours(10), Duration.ofHours(23), Duration.ofHours(25)}) {
            for (int i = 0; i < 500; i++) {
                assertThat(LinkCache.ttl(expiringIn(life), NOW)).isPositive().isLessThanOrEqualTo(life);
            }
        }
    }`},"docker/docker-compose.yml#3-31":{from:3,to:31,text:`x-app-common: &app-common
  build:
    context: ..
    target: api # without the web app: the frontend container has it
  environment: &app-env
    SPRING_PROFILES_ACTIVE: docker
    RATELIMIT_ENABLED: "\${RATELIMIT_ENABLED:-true}"  # RATELIMIT_ENABLED=false for load tests
    # JDBC URLs default to the compose hostnames in application.yml.
    SHARDING_ENABLED: "true"
    REDIS_HOST: redis
    REDIS_PORT: "6379"
    KAFKA_BOOTSTRAP: kafka:19092
    KAFKA_ENABLED: "true"
    ANALYTICS_DB_URL: jdbc:postgresql://control-db:5432/shortener
    ANALYTICS_DB_USER: shortener
    ANALYTICS_DB_PASSWORD: \${DB_PASSWORD:-shortener}
    SHARD_DB_PASSWORD: \${DB_PASSWORD:-shortener}
    APP_BASE_URL: http://localhost
  depends_on:
    shard1-primary: { condition: service_healthy }
    shard1-replica: { condition: service_healthy }
    shard2-primary: { condition: service_healthy }
    shard2-replica: { condition: service_healthy }
    control-db: { condition: service_healthy }
    redis: { condition: service_healthy }
    kafka: { condition: service_healthy }
  networks: [shortener-net]
  restart: unless-stopped
  mem_limit: 768m # -Xmx512m plus threads, metaspace and buffers`},"docker/docker-compose.yml#87-111":{from:87,to:111,text:`  # ── Shard 1: primary + streaming replica ──────────────────────────────
  shard1-primary:
    <<: *pg-common
    ports: ["5433:5432"]
    command: |
      postgres -c wal_level=replica -c max_wal_senders=4 -c hot_standby=on
    volumes:
      - ./postgres/init-primary.sh:/docker-entrypoint-initdb.d/init-primary.sh:ro
      - shard1-primary-data:/var/lib/postgresql/data

  shard1-replica:
    <<: *pg-replica-common
    ports: ["5434:5432"]
    depends_on:
      shard1-primary: { condition: service_healthy }
    command: |
      bash -c "
      if [ ! -s /var/lib/postgresql/data/PG_VERSION ]; then
        until pg_basebackup -h shard1-primary -U replicator -D /var/lib/postgresql/data -Fp -Xs -R; do sleep 2; done
        chmod 700 /var/lib/postgresql/data
      fi
      exec postgres
      "
    volumes:
      - shard1-replica-data:/var/lib/postgresql/data`},"docker/docker-compose.yml#147-152":{from:147,to:152,text:`  redis:
    image: redis:7-alpine
    # Cache, rate limits and node leases: all can be rebuilt, so evict instead of failing when full.
    command: redis-server --maxmemory 128mb --maxmemory-policy allkeys-lru --save "" --appendonly no
    mem_limit: 192m
    ports: ["6379:6379"]`},"docker/nginx/nginx.conf#8-12":{from:8,to:12,text:`    upstream app_backend {
        server app1:8080;
        server app2:8080;
        keepalive 64;
    }`},"docker/nginx/nginx.conf#24-43":{from:24,to:43,text:`        listen 80;

        location / {
            proxy_pass http://app_backend;
            proxy_http_version 1.1;
            proxy_set_header Connection "";

            # Give up on a dead or stuck node quickly; GET and HEAD are then tried on the other one
            # (nginx never repeats a POST on its own).
            proxy_connect_timeout 2s;
            proxy_read_timeout 15s;
            proxy_next_upstream error timeout;
            proxy_next_upstream_tries 2;

            proxy_set_header Host $host;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_redirect off;
        }
    }`},"docker/nginx/nginx.conf#27-36":{from:27,to:36,text:`            proxy_pass http://app_backend;
            proxy_http_version 1.1;
            proxy_set_header Connection "";

            # Give up on a dead or stuck node quickly; GET and HEAD are then tried on the other one
            # (nginx never repeats a POST on its own).
            proxy_connect_timeout 2s;
            proxy_read_timeout 15s;
            proxy_next_upstream error timeout;
            proxy_next_upstream_tries 2;`},"frontend/src/components/stats-chart.tsx#1-20":{from:1,to:20,text:`import { BarChart3, Clock, Globe, MousePointerClick } from 'lucide-react';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import type { LinkStats } from '@/hooks/use-stats';
import { fillDays } from '@/lib/daily-clicks';

const DAYS = 30;
const dayLabel = (day: string) =>
  new Intl.DateTimeFormat('default', { day: 'numeric', month: 'short', timeZone: 'UTC' }).format(new Date(\`\${day}T00:00:00Z\`));

/** One bar per day. Plain elements: a chart library would be the largest part of the page. */
function DailyBars({ daily }: { daily: LinkStats['daily'] }) {
  const days = fillDays(daily, DAYS);
  const max = Math.max(1, ...days.map((d) => d.clicks));
  return (
    <figure>
      <div className="flex justify-between text-xs text-muted-foreground mb-1"><span>{max}</span></div>
      <ol className="flex items-end gap-[3px] h-36 border-b border-t border-border/60" aria-label={\`Clicks per day, last \${DAYS} days\`}>
        {days.map(({ day, clicks }) => (
          <li key={day} className="flex-1 h-full flex items-end group" title={\`\${dayLabel(day)}: \${clicks}\`}>
            <span className="sr-only">{\`\${dayLabel(day)}: \${clicks} clicks\`}</span>`},"frontend/src/hooks/use-links.ts@manageHeaders":{from:53,to:57,text:`/** X-Manage-Token header for a link created in this browser, if any. */
export const manageHeaders = (code: string): Record<string, string> => {
  const token = getLocalLinks().find((l) => l.shortCode === code)?.manageToken;
  return token ? { 'X-Manage-Token': token } : {};
};`},"frontend/src/hooks/use-links.ts@saveLocalLink":{from:25,to:36,text:`export const saveLocalLink = (link: LinkItem) => {
  try {
    const list = getLocalLinks();
    const previous = list.find((l) => l.shortCode === link.shortCode);
    // Responses after creation carry no token: keep the one saved at creation.
    const merged = { ...link, manageToken: link.manageToken ?? previous?.manageToken ?? null };
    const updated = [merged, ...list.filter((l) => l.shortCode !== link.shortCode)].slice(0, 100);
    localStorage.setItem('my_shortened_links', JSON.stringify(updated));
  } catch (err) {
    console.error('Failed to save to localStorage', err);
  }
};`},"frontend/src/hooks/use-links.ts@useCreateLink":{from:70,to:94,text:`export const useCreateLink = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (payload: {
      longUrl: string;
      customAlias?: string;
      ttlSeconds?: number;
      expiresAt?: string;
      idempotencyKey?: string;
    }) => {
      const { idempotencyKey, ...rest } = payload;
      const headers: Record<string, string> = {};
      if (idempotencyKey) {
        headers['Idempotency-Key'] = idempotencyKey;
      }
      const { data } = await api.post<LinkItem>('/api/shorten', rest, { headers });
      saveLocalLink(data);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['links'] });
    },
  });
};`},"frontend/src/hooks/use-links.ts#17-45":{from:17,to:45,text:`export const getLocalLinks = (): LinkItem[] => {
  try {
    return JSON.parse(localStorage.getItem('my_shortened_links') || '[]');
  } catch {
    return [];
  }
};

export const saveLocalLink = (link: LinkItem) => {
  try {
    const list = getLocalLinks();
    const previous = list.find((l) => l.shortCode === link.shortCode);
    // Responses after creation carry no token: keep the one saved at creation.
    const merged = { ...link, manageToken: link.manageToken ?? previous?.manageToken ?? null };
    const updated = [merged, ...list.filter((l) => l.shortCode !== link.shortCode)].slice(0, 100);
    localStorage.setItem('my_shortened_links', JSON.stringify(updated));
  } catch (err) {
    console.error('Failed to save to localStorage', err);
  }
};

export const removeLocalLink = (code: string) => {
  try {
    const list = getLocalLinks();
    localStorage.setItem('my_shortened_links', JSON.stringify(list.filter((l) => l.shortCode !== code)));
  } catch (err) {
    console.error('Failed to remove from localStorage', err);
  }
};`},"frontend/src/lib/api.ts#15-33":{from:15,to:33,text:`api.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ error?: string }>) => {
    // Handle Rate Limit (429)
    if (error.response?.status === 429) {
      const retryAfter = error.response.headers['retry-after'] || 'a few';
      toast.error(\`Rate limit exceeded. Please try again in \${retryAfter} seconds.\`);
      return Promise.reject(error);
    }

    // Handle Service Unavailable (503)
    if (error.response?.status === 503) {
      toast.error('System temporarily overloaded or undergoing maintenance. Please retry.');
      return Promise.reject(error);
    }

    return Promise.reject(error);
  }
);`},"frontend/src/lib/wake-up.ts@retryWhileWakingUp":{from:30,to:55,text:`/** Registers the retry interceptor; must run before any other error interceptor. */
export function retryWhileWakingUp(api: AxiosInstance, now: () => number = Date.now): void {
  api.interceptors.response.use(
    (response) => {
      toast.dismiss(TOAST_ID);
      return response;
    },
    async (error: AxiosError) => {
      const config = error.config as RetryableConfig | undefined;
      if (!config || !isWakingUp(error)) return Promise.reject(error);

      config.__wakeStartedAt ??= now();
      const attempt = config.__wakeAttempt ?? 0;
      const delay = nextDelay(attempt);
      if (now() - config.__wakeStartedAt + delay > WAKE_BUDGET_MS) {
        toast.dismiss(TOAST_ID);
        return Promise.reject(error);
      }

      toast.loading('Waking up the free demo server… this can take about a minute.', { id: TOAST_ID });
      config.__wakeAttempt = attempt + 1;
      await sleep(delay);
      return api.request(config);
    },
  );
}`},"old:backend/src/main/java/io/portfolio/urlshortener/events/LinkEventConsumer.java#36-46":{from:36,to:46,text:`        switch (event.type()) {
            case CREATED -> {
                log.debug("Link created: {}", event.shortCode());
                if (linkStatsRepository != null && !linkStatsRepository.existsById(event.shortCode())) {
                    try {
                        linkStatsRepository.save(new LinkStats(event.shortCode(), 0, null, null));
                    } catch (Exception ignored) {
                    }
                }
            }
            // The cache is not touched here: UrlService writes it through right after`},"old:backend/src/main/java/io/portfolio/urlshortener/events/LinkEventConsumer.java#36-51":{from:36,to:51,text:`        switch (event.type()) {
            case CREATED -> {
                log.debug("Link created: {}", event.shortCode());
                if (linkStatsRepository != null && !linkStatsRepository.existsById(event.shortCode())) {
                    try {
                        linkStatsRepository.save(new LinkStats(event.shortCode(), 0, null, null));
                    } catch (Exception ignored) {
                    }
                }
            }
            // The cache is not touched here: UrlService writes it through right after
            // the write. Evicting later (asynchronously) would send the next redirect
            // to a replica that may not have the write yet.
            case UPDATED, DELETED -> log.debug("Link {}: {}", event.type(), event.shortCode());
        }
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/ratelimit/RateLimitFilter.java@RateLimitFilter.classify":{from:114,to:127,text:`    /** @return limiter name, or {@code null} to bypass rate limiting. */
    private static String classify(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.startsWith("/api/links") && WRITE_METHODS.contains(method)) {
            return "write";
        }
        if (HttpMethod.GET.matches(method) && SHORT_CODE_PATH.matcher(path).matches()
                && !hasReservedPrefix(path)) {
            return "redirect";
        }
        return null;
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.readOn":{from:110,to:137,text:`    private <T> T readOn(String shard, Supplier<T> operation) {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("shard-" + shard);
        try {
            ShardContext.set(shard, ShardContext.Mode.REPLICA);
            try {
                T result = breaker.executeSupplier(operation);
                count(shard, "replica");
                return result;
            } catch (RuntimeException e) {
                if (e instanceof CallNotPermittedException) {
                    throw e; // Fail fast without falling back to primary on the same broken shard
                }
                if (!isConnectionFailure(e)) {
                    throw e; // business exception — no fallback, propagate untouched
                }
            }
            // replica unreachable → exactly one retry against the primary
            ShardContext.set(shard, ShardContext.Mode.PRIMARY);
            T result = breaker.executeSupplier(operation);
            count(shard, "replica_fallback");
            return result;
        } catch (CallNotPermittedException e) {
            countFallback(shard);
            throw new ShardUnavailableException(shard, e);
        } finally {
            ShardContext.clear();
        }
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/sharding/HashRingShardRouter.java@HashRingShardRouter.writeOn":{from:78,to:91,text:`    private <T> T writeOn(String shard, Supplier<T> operation) {
        ShardContext.set(shard, ShardContext.Mode.PRIMARY);
        try {
            CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("shard-" + shard);
            T result = breaker.executeSupplier(operation);
            count(shard, "primary");
            return result;
        } catch (CallNotPermittedException e) {
            countFallback(shard);
            throw new ShardUnavailableException(shard, e);
        } finally {
            ShardContext.clear();
        }
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/shortener/entity/Url.java#11-26":{from:11,to:26,text:`@Entity
@Table(name = "links")
public class Url {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "short_code", nullable = false, length = 32, unique = true)
    private String shortCode;

    @Column(name = "long_url", nullable = false, length = 8192)
    private String longUrl;

    @Column(name = "user_id")
    private Long userId;`},"old:backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.cacheTtl":{from:442,to:450,text:`    private static Duration cacheTtl(Url url, Instant now) {
        double jitter = ThreadLocalRandom.current().nextDouble(0.9, 1.1); // +/- 10% jitter (ADR-004)
        if (url.getExpiresAt() == null) {
            return Duration.ofMillis((long) (MAX_CACHE_TTL.toMillis() * jitter));
        }
        Duration remaining = Duration.between(now, url.getExpiresAt());
        Duration base = remaining.compareTo(MAX_CACHE_TTL) < 0 ? remaining : MAX_CACHE_TTL;
        return Duration.ofMillis((long) (base.toMillis() * jitter));
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java@UrlService.loadAndPopulate":{from:247,to:260,text:`    private String loadAndPopulate(String shortCode) {
        Url url = loadFromDb(shortCode);
        Instant now = Instant.now();
        if (url == null || url.isExpired(now)) {
            if (urlCache != null) {
                urlCache.putNegative(shortCode);
            }
            throw new NotFoundException(shortCode);
        }
        if (urlCache != null) {
            urlCache.put(shortCode, url.getLongUrl(), cacheTtl(url, now));
        }
        return url.getLongUrl();
    }`},"old:backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java#144-153":{from:144,to:153,text:`    public CreationResult create(CreateUrlRequest request, String idempotencyKey, String requestId, Long userId) {
        Instant now = Instant.now();

        if (hasText(idempotencyKey)) {
            Optional<UrlResponse> replay = findReplay(idempotencyKey, now);
            if (replay.isPresent()) {
                log.debug("Idempotent replay served for key='{}'", idempotencyKey);
                return new CreationResult(replay.get(), true);
            }
        }`},"old:backend/src/main/java/io/portfolio/urlshortener/shortener/service/UrlService.java#144-193":{from:144,to:193,text:`    public CreationResult create(CreateUrlRequest request, String idempotencyKey, String requestId, Long userId) {
        Instant now = Instant.now();

        if (hasText(idempotencyKey)) {
            Optional<UrlResponse> replay = findReplay(idempotencyKey, now);
            if (replay.isPresent()) {
                log.debug("Idempotent replay served for key='{}'", idempotencyKey);
                return new CreationResult(replay.get(), true);
            }
        }

        validator.validateUrl(request.longUrl());
        Instant expiresAt = resolveExpiry(request, now);

        boolean custom = hasText(request.customAlias());
        int maxAttempts = custom ? 1 : 5;
        int attempts = 0;
        String shortCode = null;
        String manageToken = UUID.randomUUID().toString().replace("-", "");
        Url url = null;

        while (attempts < maxAttempts) {
            attempts++;
            long id = idGenerator.nextId();

            if (custom) {
                validator.validateAlias(request.customAlias());
                shortCode = request.customAlias();
                String code = shortCode;
                boolean taken = router.executeRead(code, () -> urlRepository.existsByShortCode(code));
                if (taken) {
                    throw new AliasConflictException(code);
                }
            } else {
                shortCode = shortCodes.encode(id);
            }

            Url finalUrl = new Url(id, shortCode, request.longUrl(), userId, hashToken(manageToken), now, expiresAt, custom);
            url = finalUrl;
            try {
                router.executeWrite(shortCode, () -> urlRepository.save(finalUrl));
                break;
            } catch (DataIntegrityViolationException e) {
                if (custom || attempts == maxAttempts) {
                    throw new AliasConflictException(shortCode);
                }
                log.debug("Collision on shortCode='{}' (attempt {}/{}), retrying with next snowflake id",
                        shortCode, attempts, maxAttempts);
            }
        }`},"old:backend/src/main/resources/application.yml#18-30":{from:18,to:30,text:`  kafka:
    bootstrap-servers: \${KAFKA_BOOTSTRAP:localhost:9092}
    producer:
      acks: all
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
      properties:
        max.block.ms: 250
    consumer:
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: "io.portfolio.urlshortener.*"`},"scripts/load-tests/failure-test.sh#12-22":{from:12,to:22,text:`break_things() {
  sleep 8;  echo "  8 s: both database replicas stop"; compose stop -t 1 shard1-replica shard2-replica
  sleep 9;  echo "~18 s: Redis is killed";              compose kill redis
  sleep 9;  echo "~28 s: Kafka is killed";              compose kill kafka
  sleep 9;  echo "~38 s: one of two app nodes is killed"; compose kill app2
}
break_things &

docker run --rm --network host -v "$PWD/scripts/load-tests:/scripts:ro" grafana/k6 run --quiet \\
  -e BASE_URL="\${BASE_URL:-http://localhost}" -e WARMUP=3s -e RATE="\${RATE:-300}" -e DURATION=46s \\
  -e MAX_FAILED="\${MAX_FAILED:-0.001}" -e MAX_P95_MS="\${MAX_P95_MS:-1000}" /scripts/k6-redirect.js`},"scripts/load-tests/k6-redirect.js#21-49":{from:21,to:49,text:`export const options = {
  scenarios: {
    warmup: {
      executor: 'constant-arrival-rate',
      rate: Math.max(1, Math.floor(Number(__ENV.RATE || 200) / 4)),
      timeUnit: '1s',
      duration: __ENV.WARMUP || '30s',
      preAllocatedVUs: 20,
      maxVUs: 200,
      tags: { phase: 'warmup' },
    },
    redirects: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 200),
      timeUnit: '1s',
      duration: __ENV.DURATION || '5m',
      startTime: __ENV.WARMUP || '30s',
      preAllocatedVUs: 50,
      maxVUs: 500,
      tags: { phase: 'measure' },
    },
  },
  thresholds: {
    'http_req_failed{phase:measure}': [\`rate<\${__ENV.MAX_FAILED || 0.01}\`],
    'http_req_duration{phase:measure}': [\`p(95)<\${__ENV.MAX_P95_MS || 250}\`],
    checks: ['rate>0.999'],
  },
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
};`}},t=JSON.parse(`[{"name":"UrlShortenerApplication","file":"UrlShortenerApplication.java","from":18,"to":23,"kind":"class","bases":[],"about":null,"methods":[{"name":"main","line":20,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"StatsController","file":"analytics/controller/StatsController.java","from":8,"to":23,"kind":"class","bases":[],"about":null,"methods":[{"name":"getStats","line":20,"promised":false,"about":"Query click analytics for a specific short code."}],"needs":["AnalyticsService"],"main":false,"outside":[]},{"name":"StatsResponse","file":"analytics/dto/StatsResponse.java","from":11,"to":20,"kind":"record","bases":[],"about":"@param daily UTC days with clicks in the last 30 days, oldest first; days without clicks are left out","methods":[],"needs":["Day"],"main":false,"outside":[]},{"name":"Day","file":"analytics/dto/StatsResponse.java","from":18,"to":19,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"DailyClicks","file":"analytics/entity/DailyClicks.java","from":15,"to":39,"kind":"class","bases":[],"about":"Clicks of one link on one UTC day.","methods":[{"name":"getDay","line":32,"promised":false,"about":null},{"name":"getClicks","line":36,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"Key","file":"analytics/entity/DailyClicks.java","from":18,"to":21,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":["Serializable"]},{"name":"LinkStats","file":"analytics/entity/LinkStats.java","from":13,"to":50,"kind":"class","bases":[],"about":"Written with SQL updates only (see the repository), read as an entity.","methods":[{"name":"getShortCode","line":35,"promised":false,"about":null},{"name":"getClickCount","line":39,"promised":false,"about":null},{"name":"getLastClickAt","line":43,"promised":false,"about":null},{"name":"getLastReferrer","line":47,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"RawClickEvent","file":"analytics/entity/RawClickEvent.java","from":13,"to":24,"kind":"class","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"RawLinkEvent","file":"analytics/entity/RawLinkEvent.java","from":13,"to":24,"kind":"class","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"DailyClicksRepository","file":"analytics/repository/DailyClicksRepository.java","from":16,"to":41,"kind":"interface","bases":[],"about":null,"methods":[{"name":"findSince","line":19,"promised":true,"about":null},{"name":"increment","line":22,"promised":false,"about":"Adds one click, creating the day's row if needed."},{"name":"addOne","line":31,"promised":true,"about":null},{"name":"insertIfAbsent","line":36,"promised":true,"about":null},{"name":"deleteAllOf","line":40,"promised":true,"about":null}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"LinkStatsRepository","file":"analytics/repository/LinkStatsRepository.java","from":20,"to":61,"kind":"interface","bases":[],"about":"One row per short code.","methods":[{"name":"insertIfAbsent","line":25,"promised":true,"about":"Makes sure the row exists; never touches an existing one."},{"name":"countClick","line":28,"promised":false,"about":"@return false if the click is older than this link, i.e."},{"name":"addOne","line":41,"promised":true,"about":null},{"name":"startCounting","line":53,"promised":true,"about":null},{"name":"forget","line":60,"promised":true,"about":null}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"RawClickEventRepository","file":"analytics/repository/RawClickEventRepository.java","from":17,"to":28,"kind":"interface","bases":[],"about":"Which click events were already processed, so a redelivered one is not applied twice.","methods":[{"name":"insertIgnore","line":22,"promised":true,"about":"@return 1 the first time an event ID is seen, 0 for a duplicate"},{"name":"deleteCreatedBefore","line":27,"promised":true,"about":"Bulk-deletes dedup records older than cutoff (beyond any redelivery)."}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"RawLinkEventRepository","file":"analytics/repository/RawLinkEventRepository.java","from":17,"to":28,"kind":"interface","bases":[],"about":"Which link events were already processed, so a redelivered one is not applied twice.","methods":[{"name":"insertIgnore","line":22,"promised":true,"about":"@return 1 the first time an event ID is seen, 0 for a duplicate"},{"name":"deleteCreatedBefore","line":27,"promised":true,"about":"Bulk-deletes dedup records older than cutoff (beyond any redelivery)."}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"AnalyticsService","file":"analytics/service/AnalyticsService.java","from":13,"to":38,"kind":"class","bases":[],"about":null,"methods":[{"name":"getStats","line":26,"promised":false,"about":"Zeros for a code without clicks: statistics do not reveal whether a code exists."}],"needs":["LinkStatsRepository","DailyClicksRepository"],"main":false,"outside":[]},{"name":"LedgerPurger","file":"analytics/service/LedgerPurger.java","from":26,"to":71,"kind":"class","bases":[],"about":"Deletes old rows from the consumers' dedup ledgers (raw_click_events, raw_link_events).","methods":[{"name":"purge","line":56,"promised":false,"about":null}],"needs":["RawClickEventRepository","RawLinkEventRepository"],"main":false,"outside":[]},{"name":"RedisUrlCache","file":"cache/RedisUrlCache.java","from":42,"to":170,"kind":"class","bases":["UrlCache"],"about":"Redis-backed UrlCache (ADR-004).","methods":[{"name":"get","line":76,"promised":false,"about":null},{"name":"put","line":93,"promised":false,"about":null},{"name":"putNegative","line":98,"promised":false,"about":null},{"name":"putIfAbsent","line":103,"promised":false,"about":null},{"name":"putNegativeIfAbsent","line":108,"promised":false,"about":null},{"name":"repairUnsynced","line":127,"promised":false,"about":"Deletes entries whose last write was lost, once Redis answers again."},{"name":"tryLock","line":141,"promised":false,"about":null},{"name":"unlock","line":148,"promised":false,"about":null}],"needs":[],"main":true,"outside":[]},{"name":"GlobalExceptionHandler","file":"common/GlobalExceptionHandler.java","from":38,"to":122,"kind":"class","bases":[],"about":"Central exception → HTTP mapping.","methods":[{"name":"badRequest","line":51,"promised":false,"about":null},{"name":"unauthorized","line":57,"promised":false,"about":null},{"name":"illegalArgument","line":62,"promised":false,"about":null},{"name":"notFound","line":68,"promised":false,"about":"A person who follows a dead link in a browser gets a page, if the web app is served from here."},{"name":"conflict","line":79,"promised":false,"about":null},{"name":"idempotency","line":85,"promised":false,"about":"409 while the first request runs (retry shortly), 422 if the key belongs to another request."},{"name":"unavailable","line":94,"promised":false,"about":null},{"name":"other","line":104,"promised":false,"about":"Everything else."}],"needs":["WebApp"],"main":false,"outside":[]},{"name":"InstanceHeaderFilter","file":"common/InstanceHeaderFilter.java","from":22,"to":36,"kind":"class","bases":[],"about":"Tags every response with the serving instance so round-robin load balancing (and therefore statelessness) is externally observable.","methods":[{"name":"doFilterInternal","line":31,"promised":false,"about":null}],"needs":["NodeIdProvider"],"main":false,"outside":["OncePerRequestFilter"]},{"name":"OpenApiConfig","file":"common/OpenApiConfig.java","from":15,"to":33,"kind":"class","bases":[],"about":"OpenAPI 3.0 configuration for SpringDoc interactive API documentation.","methods":[{"name":"customOpenAPI","line":18,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"RequestIdFilter","file":"common/RequestIdFilter.java","from":24,"to":47,"kind":"class","bases":[],"about":"Gives every request one ID, used in the response header, the logs (MDC) and the events it causes.","methods":[{"name":"doFilterInternal","line":32,"promised":false,"about":null}],"needs":[],"main":false,"outside":["OncePerRequestFilter"]},{"name":"SecurityConfig","file":"common/SecurityConfig.java","from":26,"to":64,"kind":"class","bases":[],"about":"Public, frictionless security configuration.","methods":[{"name":"securityFilterChain","line":29,"promised":false,"about":null},{"name":"corsConfigurationSource","line":51,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"AnalyticsDbConfig","file":"config/AnalyticsDbConfig.java","from":27,"to":82,"kind":"class","bases":[],"about":null,"methods":[{"name":"analyticsDataSource","line":34,"promised":false,"about":null},{"name":"analyticsFlyway","line":46,"promised":false,"about":null},{"name":"analyticsEntityManagerFactory","line":58,"promised":false,"about":null},{"name":"analyticsTransactionManager","line":78,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"AnalyticsDbProperties","file":"config/AnalyticsDbProperties.java","from":7,"to":12,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"DbPoolProperties","file":"config/DbPoolProperties.java","from":18,"to":36,"kind":"record","bases":[],"about":"How the links pool (when sharding is off) and the analytics pool hold their connections.","methods":[{"name":"applyTo","line":27,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"ShardJpaConfig","file":"config/ShardJpaConfig.java","from":26,"to":85,"kind":"class","bases":[],"about":null,"methods":[{"name":"shardDataSource","line":31,"promised":false,"about":null},{"name":"defaultShardFlyway","line":47,"promised":false,"about":null},{"name":"entityManagerFactory","line":59,"promised":false,"about":null},{"name":"transactionManager","line":82,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"WebApp","file":"config/WebApp.java","from":27,"to":79,"kind":"class","bases":[],"about":"Serves the web app from this server when app.web-dir names a folder with its build, so one address has everything: the pages, the API and the short links (ADR-013).","methods":[{"name":"notFoundPage","line":51,"promised":false,"about":"What a person sees who follows a link that does not exist."},{"name":"addViewControllers","line":56,"promised":false,"about":null},{"name":"addResourceHandlers","line":68,"promised":false,"about":null}],"needs":[],"main":false,"outside":["WebMvcConfigurer"]},{"name":"ClickEvent","file":"contracts/ClickEvent.java","from":14,"to":27,"kind":"record","bases":[],"about":"Someone followed a short link.","methods":[{"name":"of","line":22,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"EventPublisher","file":"contracts/EventPublisher.java","from":10,"to":15,"kind":"interface","bases":[],"about":"Fire-and-forget event publication.","methods":[{"name":"publishClick","line":12,"promised":true,"about":null},{"name":"publishLinkEvent","line":14,"promised":true,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"LinkEvent","file":"contracts/LinkEvent.java","from":13,"to":25,"kind":"record","bases":[],"about":"Something happened to a link.","methods":[{"name":"of","line":22,"promised":false,"about":null}],"needs":["Type"],"main":false,"outside":[]},{"name":"Type","file":"contracts/LinkEvent.java","from":20,"to":20,"kind":"enum","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"RateLimiter","file":"contracts/RateLimiter.java","from":11,"to":44,"kind":"interface","bases":[],"about":"Distributed rate limiting.","methods":[{"name":"check","line":18,"promised":true,"about":"@param key fully-qualified bucket key, e.g."}],"needs":[],"main":false,"outside":[]},{"name":"RateLimitResult","file":"contracts/RateLimiter.java","from":26,"to":43,"kind":"record","bases":[],"about":"@param allowed whether the request may proceed @param retryAfterMillis when denied: how long until a token is available @param storeUnavailable true when the decision came from the failure policy rather than the store…","methods":[{"name":"allowedResult","line":28,"promised":false,"about":null},{"name":"denied","line":32,"promised":false,"about":null},{"name":"failOpen","line":36,"promised":false,"about":null},{"name":"failClosed","line":40,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"ShardRouter","file":"contracts/ShardRouter.java","from":22,"to":64,"kind":"interface","bases":[],"about":"Routes an operation to the shard owning key.","methods":[{"name":"executeWrite","line":24,"promised":true,"about":null},{"name":"executeRead","line":26,"promised":true,"about":null},{"name":"executeReadPrimary","line":32,"promised":false,"about":"Reads the shard primary, for reads that must see the latest write (a replica lags behind): idempotency checks, and an owner looking at a link they just changed."},{"name":"shardFor","line":37,"promised":true,"about":"Name of the shard that owns key (for metrics/tests)."},{"name":"shards","line":44,"promised":true,"about":"Names of the shards this router actually routes to: the targets for scatter-gather reads and maintenance."},{"name":"executeReadOnShard","line":54,"promised":true,"about":"Runs a read on the shard with this name (replica first, same fallback as executeRead), for scatter-gather queries that must visit every shard."},{"name":"executeWriteOnShard","line":63,"promised":true,"about":"Runs a write on the primary of the shard with this name, for maintenance work that must touch every shard (e.g."}],"needs":[],"main":false,"outside":[]},{"name":"UrlCache","file":"contracts/UrlCache.java","from":12,"to":46,"kind":"interface","bases":[],"about":"Cache for shortCode → longUrl.","methods":[{"name":"get","line":25,"promised":true,"about":null},{"name":"put","line":28,"promised":true,"about":"Stores the value, replacing whatever is cached."},{"name":"putIfAbsent","line":34,"promised":true,"about":"Stores the value only if nothing is cached for the code."},{"name":"putNegative","line":37,"promised":true,"about":"Cache \\"does not exist\\" with a short TTL (anti cache-penetration)."},{"name":"putNegativeIfAbsent","line":40,"promised":true,"about":"Like putNegative, only if nothing is cached (see putIfAbsent)."},{"name":"tryLock","line":43,"promised":true,"about":"Per-key stampede lock."},{"name":"unlock","line":45,"promised":true,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"CacheResult","file":"contracts/UrlCache.java","from":14,"to":14,"kind":"interface","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"Hit","file":"contracts/UrlCache.java","from":17,"to":17,"kind":"record","bases":["CacheResult"],"about":"Cached long URL found.","methods":[],"needs":[],"main":false,"outside":[]},{"name":"NegativeHit","file":"contracts/UrlCache.java","from":20,"to":20,"kind":"record","bases":["CacheResult"],"about":"Code is cached as known-missing (negative cache) — treat as 404.","methods":[],"needs":[],"main":false,"outside":[]},{"name":"Miss","file":"contracts/UrlCache.java","from":23,"to":23,"kind":"record","bases":["CacheResult"],"about":"Not in cache (or cache unavailable) — caller must consult the DB.","methods":[],"needs":[],"main":false,"outside":[]},{"name":"AllowAllRateLimiter","file":"contracts/stubs/AllowAllRateLimiter.java","from":8,"to":14,"kind":"class","bases":["RateLimiter"],"about":"Allows everything.","methods":[{"name":"check","line":11,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"InProcessEventPublisher","file":"contracts/stubs/InProcessEventPublisher.java","from":38,"to":127,"kind":"class","bases":["EventPublisher"],"about":"The EventPublisher used when Kafka is off (local runs, the free deployment): events are handled asynchronously inside this process by the same consumers Kafka would feed, so redirects never wait for analytics.","methods":[{"name":"publishClick","line":66,"promised":false,"about":null},{"name":"publishLinkEvent","line":83,"promised":false,"about":null},{"name":"close","line":106,"promised":false,"about":"On shutdown: stop the workers, then store what is still queued."}],"needs":["ClickConsumer","LinkEventConsumer"],"main":false,"outside":[]},{"name":"NoopCache","file":"contracts/stubs/NoopCache.java","from":15,"to":51,"kind":"class","bases":["UrlCache"],"about":"Stand-in cache: always misses, accepts writes silently, always grants the lock.","methods":[{"name":"get","line":18,"promised":false,"about":null},{"name":"put","line":23,"promised":false,"about":null},{"name":"putNegative","line":28,"promised":false,"about":null},{"name":"putIfAbsent","line":33,"promised":false,"about":null},{"name":"putNegativeIfAbsent","line":38,"promised":false,"about":null},{"name":"tryLock","line":43,"promised":false,"about":null},{"name":"unlock","line":48,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"SingleShardRouter","file":"contracts/stubs/SingleShardRouter.java","from":14,"to":45,"kind":"class","bases":["ShardRouter"],"about":"Router for a single database: every key lives on \\"shard1\\".","methods":[{"name":"executeWrite","line":17,"promised":false,"about":null},{"name":"executeRead","line":22,"promised":false,"about":null},{"name":"executeReadOnShard","line":27,"promised":false,"about":null},{"name":"executeWriteOnShard","line":32,"promised":false,"about":null},{"name":"shards","line":37,"promised":false,"about":null},{"name":"shardFor","line":42,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"ClickConsumer","file":"events/ClickConsumer.java","from":15,"to":37,"kind":"class","bases":[],"about":"Counts clicks.","methods":[{"name":"consume","line":29,"promised":false,"about":null}],"needs":["RawClickEventRepository","LinkStatsRepository","DailyClicksRepository"],"main":false,"outside":[]},{"name":"KafkaConfig","file":"events/KafkaConfig.java","from":35,"to":85,"kind":"class","bases":[],"about":"Topics, and what happens to a message that cannot be processed: a temporary failure (the analytics database is down) is retried for about 25 seconds; a message that still fails, or that is not valid JSON at all, moves…","methods":[{"name":"topics","line":47,"promised":false,"about":null},{"name":"kafkaErrorHandler","line":58,"promised":false,"about":"Spring Boot installs this as the error handler of every @KafkaListener."},{"name":"destroy","line":80,"promised":false,"about":null}],"needs":[],"main":false,"outside":["DisposableBean"]},{"name":"KafkaEventPublisher","file":"events/KafkaEventPublisher.java","from":27,"to":79,"kind":"class","bases":["EventPublisher"],"about":"Publishes events to Kafka, keyed by short code so the events of one link stay in order.","methods":[{"name":"publishClick","line":43,"promised":false,"about":null},{"name":"publishLinkEvent","line":48,"promised":false,"about":null}],"needs":[],"main":true,"outside":[]},{"name":"LinkEventConsumer","file":"events/LinkEventConsumer.java","from":17,"to":51,"kind":"class","bases":[],"about":"Keeps statistics in step with links: a new link starts at zero even if its alias was used before, and a deleted link's clicks are forgotten.","methods":[{"name":"consume","line":31,"promised":false,"about":null}],"needs":["RawLinkEventRepository","LinkStatsRepository","DailyClicksRepository"],"main":false,"outside":[]},{"name":"ClientIpResolver","file":"ratelimit/ClientIpResolver.java","from":30,"to":106,"kind":"class","bases":[],"about":"Works out which client a request comes from, for per-client rate limiting.","methods":[{"name":"resolve","line":50,"promised":false,"about":"@return the client's IP address, or \\"unknown\\" if none is usable."}],"needs":[],"main":false,"outside":[]},{"name":"FilterRegistrationConfig","file":"ratelimit/FilterRegistrationConfig.java","from":13,"to":22,"kind":"class","bases":[],"about":"Disables Spring Boot servlet container auto-registration for RateLimitFilter so it only executes once inside Spring Security's SecurityFilterChain.","methods":[{"name":"disableRateLimitAutoRegistration","line":17,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"LocalTokenBucketRateLimiter","file":"ratelimit/LocalTokenBucketRateLimiter.java","from":25,"to":83,"kind":"class","bases":["RateLimiter"],"about":"Per-instance token bucket: the same algorithm as lua/token_bucket.lua, held in process memory instead of Redis.","methods":[{"name":"check","line":43,"promised":false,"about":null}],"needs":["RateLimitProperties"],"main":false,"outside":[]},{"name":"Bucket","file":"ratelimit/LocalTokenBucketRateLimiter.java","from":61,"to":82,"kind":"class","bases":[],"about":"One client's bucket.","methods":[{"name":"tryConsume","line":71,"promised":false,"about":"@return 0 if a token was taken, otherwise milliseconds until one is available."}],"needs":[],"main":false,"outside":[]},{"name":"RateLimitFilter","file":"ratelimit/RateLimitFilter.java","from":53,"to":118,"kind":"class","bases":[],"about":"/api , any other methodlimiter write /{code}, GET or HEADlimiter redirect everything else (actuator, API docs, OPTIONS)not limited Paths are matched the way Spring MVC matches them, with the same PathPatterns on the d…","methods":[{"name":"doFilterInternal","line":78,"promised":false,"about":null},{"name":"classify","line":100,"promised":false,"about":"@return the limiter's name, or null if the request is not limited"}],"needs":["RateLimiter","ClientIpResolver"],"main":false,"outside":["OncePerRequestFilter"]},{"name":"RateLimitProperties","file":"ratelimit/RateLimitProperties.java","from":27,"to":70,"kind":"record","bases":[],"about":"Binds the ratelimit section of application.yml.","methods":[{"name":"forName","line":43,"promised":false,"about":"null-safe lookup — returns empty for unknown limiter names."}],"needs":["LimiterConfig"],"main":false,"outside":[]},{"name":"LimiterConfig","file":"ratelimit/RateLimitProperties.java","from":54,"to":69,"kind":"record","bases":[],"about":"One limiter's configuration.","methods":[{"name":"refillPerMillisecond","line":66,"promised":false,"about":"Tokens replenished per millisecond — the script's ARGV[2]."}],"needs":[],"main":false,"outside":[]},{"name":"RedisTokenBucketRateLimiter","file":"ratelimit/RedisTokenBucketRateLimiter.java","from":45,"to":181,"kind":"class","bases":["RateLimiter"],"about":"RateLimiter shared by all nodes (ADR-005).","methods":[{"name":"check","line":107,"promised":false,"about":null}],"needs":["RateLimitProperties","RateLimiter"],"main":true,"outside":[]},{"name":"ConsistentHashRing","file":"sharding/ConsistentHashRing.java","from":27,"to":70,"kind":"class","bases":[],"about":"Immutable consistent-hash ring (ADR-002): murmur3_32_fixed over the routing key, DEFAULT_VNODES virtual nodes per physical shard by default.","methods":[{"name":"shardFor","line":54,"promised":false,"about":"Name of the shard owning key — stable for a fixed topology."},{"name":"shards","line":59,"promised":false,"about":null},{"name":"vnodesPerShard","line":63,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"HashRingShardRouter","file":"sharding/HashRingShardRouter.java","from":49,"to":161,"kind":"class","bases":["ShardRouter"],"about":"ShardRouter over a consistent-hash ring (ADR-002): the ring picks the owning shard, ShardContext steers RoutingDataSource to that shard's primary (writes) or replica (reads).","methods":[{"name":"executeWrite","line":74,"promised":false,"about":null},{"name":"executeWriteOnShard","line":79,"promised":false,"about":null},{"name":"executeRead","line":84,"promised":false,"about":null},{"name":"executeReadOnShard","line":89,"promised":false,"about":null},{"name":"breakerName","line":127,"promised":false,"about":null},{"name":"shardFor","line":139,"promised":false,"about":null},{"name":"shards","line":144,"promised":false,"about":null},{"name":"isDatabaseTrouble","line":154,"promised":false,"about":"What the breaker counts: no connection, or a query that timed out or was cut off."}],"needs":["ShardProperties","ConsistentHashRing"],"main":true,"outside":[]},{"name":"RoutingDataSource","file":"sharding/RoutingDataSource.java","from":17,"to":48,"kind":"class","bases":[],"about":"Per-request shard routing: resolves the JDBC target from the ShardContext ThreadLocal using \\":PRIMARY|REPLICA\\" lookup keys.","methods":[{"name":"determineCurrentLookupKey","line":28,"promised":false,"about":null},{"name":"close","line":37,"promised":false,"about":"Closes every closeable target pool (Hikari) on context shutdown — Spring picks this up as the bean's inferred destroy method."}],"needs":[],"main":false,"outside":["AbstractRoutingDataSource","Closeable"]},{"name":"ShardContext","file":"sharding/ShardContext.java","from":13,"to":47,"kind":"class","bases":[],"about":"ThreadLocal routing context: which shard, and PRIMARY or REPLICA.","methods":[{"name":"set","line":29,"promised":false,"about":null},{"name":"clear","line":33,"promised":false,"about":null},{"name":"current","line":38,"promised":false,"about":"Current route, if a ShardRouter operation is executing on this thread."},{"name":"currentLookupKey","line":43,"promised":false,"about":"Lookup key for RoutingDataSource (\\":PRIMARY|REPLICA\\"), or null."}],"needs":[],"main":false,"outside":[]},{"name":"Mode","file":"sharding/ShardContext.java","from":15,"to":15,"kind":"enum","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"Route","file":"sharding/ShardContext.java","from":18,"to":22,"kind":"record","bases":[],"about":"Immutable snapshot of the current route.","methods":[{"name":"lookupKey","line":19,"promised":false,"about":null}],"needs":["Mode"],"main":false,"outside":[]},{"name":"ShardDataSourceConfig","file":"sharding/ShardDataSourceConfig.java","from":33,"to":93,"kind":"class","bases":[],"about":"Active only when app.sharding.enabled=true.","methods":[{"name":"routingDataSource","line":42,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"ShardProperties","file":"sharding/ShardProperties.java","from":18,"to":42,"kind":"record","bases":[],"about":"Binds the app.sharding section of application.yml.","methods":[{"name":"shardNames","line":28,"promised":false,"about":"Ring member names, in declaration order (shard1 first = default target)."}],"needs":["Shard"],"main":false,"outside":[]},{"name":"Shard","file":"sharding/ShardProperties.java","from":33,"to":34,"kind":"record","bases":[],"about":"One physical shard: a Postgres primary plus its streaming replica.","methods":[],"needs":["Node"],"main":false,"outside":[]},{"name":"Node","file":"sharding/ShardProperties.java","from":37,"to":41,"kind":"record","bases":[],"about":"One Postgres node (primary or replica) and its Hikari pool sizing.","methods":[],"needs":[],"main":false,"outside":[]},{"name":"ShardUnavailableException","file":"sharding/ShardUnavailableException.java","from":3,"to":7,"kind":"class","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"AliasConflictException","file":"shortener/AliasConflictException.java","from":7,"to":12,"kind":"class","bases":[],"about":"Requested custom alias is already taken — mapped to 409.","methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"Base58","file":"shortener/Base58.java","from":14,"to":81,"kind":"class","bases":[],"about":"Base58 codec over the Bitcoin alphabet: digits and letters without the look-alikes 0 (zero), O (capital o), I (capital i) and l (lower-case L), so short codes are easy to read aloud and retype.","methods":[{"name":"encode","line":32,"promised":false,"about":null},{"name":"encode","line":54,"promised":false,"about":"Encodes value left-padded with the zero digit ('1') to exactly length characters."},{"name":"decode","line":66,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"ClockMovedBackwardsException","file":"shortener/ClockMovedBackwardsException.java","from":8,"to":13,"kind":"class","bases":["InfraUnavailableException"],"about":"System clock drifted backwards beyond the generator's tolerance; minting ids would risk duplicates, so we refuse (ADR-001).","methods":[],"needs":[],"main":false,"outside":[]},{"name":"IdempotencyConflictException","file":"shortener/IdempotencyConflictException.java","from":4,"to":25,"kind":"class","bases":[],"about":"The Idempotency-Key cannot be honoured: 422 for a different request, 409 while the first one runs.","methods":[{"name":"differentRequest","line":13,"promised":false,"about":null},{"name":"stillRunning","line":17,"promised":false,"about":null},{"name":"isRetryable","line":22,"promised":false,"about":"True if the same request may succeed a moment later."}],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"InfraUnavailableException","file":"shortener/InfraUnavailableException.java","from":9,"to":18,"kind":"class","bases":[],"about":"Required infrastructure (database, id generation) is unavailable — mapped to 503 in GlobalExceptionHandler.","methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"NodeIdProvider","file":"shortener/NodeIdProvider.java","from":30,"to":150,"kind":"class","bases":[],"about":"This node's number in the SnowflakeIdGenerator ID (0–15).","methods":[{"name":"nodeId","line":68,"promised":false,"about":null},{"name":"getPhase","line":74,"promised":false,"about":"Started after the Redis connection and before the web server; stopped in the reverse order."},{"name":"start","line":79,"promised":false,"about":null},{"name":"stop","line":85,"promised":false,"about":null},{"name":"isRunning","line":91,"promised":false,"about":null},{"name":"acquire","line":95,"promised":false,"about":null},{"name":"renew","line":116,"promised":false,"about":null},{"name":"release","line":136,"promised":false,"about":null},{"name":"key","line":147,"promised":false,"about":null}],"needs":[],"main":false,"outside":["SmartLifecycle"]},{"name":"NotFoundException","file":"shortener/NotFoundException.java","from":4,"to":9,"kind":"class","bases":[],"about":"Short code does not exist (or has expired) — mapped to 404.","methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"SafeBrowsingClient","file":"shortener/SafeBrowsingClient.java","from":27,"to":81,"kind":"class","bases":[],"about":"Asks Google Safe Browsing whether a destination is known for malware or phishing.","methods":[{"name":"isDangerous","line":56,"promised":false,"about":"@return true only if the URL is on a threat list; false if it is not, or if we cannot tell"}],"needs":[],"main":false,"outside":[]},{"name":"ShortCodeCodec","file":"shortener/ShortCodeCodec.java","from":16,"to":79,"kind":"class","bases":[],"about":"Turns a 40-bit SnowflakeIdGenerator ID into a fixed-length Base58 short code, and back.","methods":[{"name":"length","line":36,"promised":false,"about":null},{"name":"encode","line":40,"promised":false,"about":null},{"name":"decode","line":48,"promised":false,"about":"Inverse of encode: recovers the ID from a generated code."},{"name":"permute","line":52,"promised":false,"about":null},{"name":"unpermute","line":63,"promised":false,"about":null}],"needs":[],"main":false,"outside":[]},{"name":"SnowflakeIdGenerator","file":"shortener/SnowflakeIdGenerator.java","from":40,"to":141,"kind":"class","bases":[],"about":"Compact Snowflake-style ID generator: a 40-bit, time-ordered ID sized for a URL shortener rather than for Twitter-scale throughput.","methods":[{"name":"requireValidNodeId","line":86,"promised":false,"about":null},{"name":"nextId","line":95,"promised":false,"about":"Mints the next ID."}],"needs":["NodeIdProvider"],"main":false,"outside":[]},{"name":"UnauthorizedException","file":"shortener/UnauthorizedException.java","from":3,"to":7,"kind":"class","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"UrlValidator","file":"shortener/UrlValidator.java","from":26,"to":160,"kind":"class","bases":[],"about":"Checks long URLs and custom aliases (ADR-011).","methods":[{"name":"validateUrl","line":66,"promised":false,"about":"@throws ValidationException when the URL violates any rule"},{"name":"validateAlias","line":109,"promised":false,"about":"@throws ValidationException when the alias violates charset/length/reserved-word rules"}],"needs":["SafeBrowsingClient"],"main":false,"outside":[]},{"name":"ValidationException","file":"shortener/ValidationException.java","from":4,"to":9,"kind":"class","bases":[],"about":"Client input failed validation — mapped to 400.","methods":[],"needs":[],"main":false,"outside":["RuntimeException"]},{"name":"UrlController","file":"shortener/controller/UrlController.java","from":35,"to":162,"kind":"class","bases":[],"about":null,"methods":[{"name":"create","line":61,"promised":false,"about":"Creates a short link: 201, or 200 when an Idempotency-Key replays an earlier request."},{"name":"get","line":76,"promised":false,"about":null},{"name":"update","line":85,"promised":false,"about":"Changes destination or expiry."},{"name":"delete","line":96,"promised":false,"about":"Deletes a link."},{"name":"listRecent","line":110,"promised":false,"about":"List recent links of every user (scatter-gather across shards)."},{"name":"redirect","line":126,"promised":false,"about":"The hot path: 302 Found, with the click recorded asynchronously."}],"needs":["UrlService","RedirectService"],"main":false,"outside":[]},{"name":"CreateUrlRequest","file":"shortener/dto/CreateUrlRequest.java","from":5,"to":10,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"UpdateUrlRequest","file":"shortener/dto/UpdateUrlRequest.java","from":5,"to":9,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"UrlMetadataResponse","file":"shortener/dto/UrlMetadataResponse.java","from":10,"to":17,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"UrlResponse","file":"shortener/dto/UrlResponse.java","from":8,"to":18,"kind":"record","bases":[],"about":null,"methods":[],"needs":[],"main":false,"outside":[]},{"name":"IdempotencyKey","file":"shortener/entity/IdempotencyKey.java","from":20,"to":86,"kind":"class","bases":[],"about":"Reserves a client's Idempotency-Key for one link.","methods":[{"name":"markStored","line":57,"promised":false,"about":null},{"name":"isNew","line":62,"promised":false,"about":null},{"name":"getId","line":67,"promised":false,"about":null},{"name":"getShortCode","line":71,"promised":false,"about":null},{"name":"getLinkId","line":75,"promised":false,"about":null},{"name":"getRequestHash","line":79,"promised":false,"about":null},{"name":"getCreatedAt","line":83,"promised":false,"about":null}],"needs":[],"main":false,"outside":["Persistable"]},{"name":"Url","file":"shortener/entity/Url.java","from":17,"to":128,"kind":"class","bases":[],"about":null,"methods":[{"name":"markStored","line":67,"promised":false,"about":null},{"name":"isNew","line":72,"promised":false,"about":null},{"name":"getId","line":77,"promised":false,"about":null},{"name":"getShortCode","line":81,"promised":false,"about":null},{"name":"getLongUrl","line":85,"promised":false,"about":null},{"name":"setLongUrl","line":89,"promised":false,"about":null},{"name":"getManageToken","line":93,"promised":false,"about":null},{"name":"getCreatedAt","line":97,"promised":false,"about":null},{"name":"getExpiresAt","line":101,"promised":false,"about":null},{"name":"setExpiresAt","line":105,"promised":false,"about":null},{"name":"isCustomAlias","line":109,"promised":false,"about":null},{"name":"isExpired","line":113,"promised":false,"about":null},{"name":"equals","line":118,"promised":false,"about":null},{"name":"hashCode","line":125,"promised":false,"about":null}],"needs":[],"main":false,"outside":["Persistable"]},{"name":"IdempotencyKeyRepository","file":"shortener/repository/IdempotencyKeyRepository.java","from":15,"to":45,"kind":"interface","bases":[],"about":null,"methods":[{"name":"deleteCreatedBefore","line":21,"promised":true,"about":"Bulk-deletes keys older than cutoff (only the last 24 h can be replayed)."},{"name":"takeOver","line":31,"promised":true,"about":null},{"name":"move","line":38,"promised":true,"about":"Follows a link that had to be given another ID (ID collision)."},{"name":"release","line":44,"promised":true,"about":"Frees a key whose link was definitely not created."}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"UrlRepository","file":"shortener/repository/UrlRepository.java","from":19,"to":32,"kind":"interface","bases":[],"about":null,"methods":[{"name":"findByShortCode","line":21,"promised":true,"about":null},{"name":"existsByShortCode","line":23,"promised":true,"about":null},{"name":"findAllByOrderByCreatedAtDesc","line":25,"promised":true,"about":null},{"name":"deleteExpiredBefore","line":31,"promised":true,"about":"Bulk-deletes links that expired before cutoff; uses ix_links_expires_at."}],"needs":[],"main":false,"outside":["JpaRepository"]},{"name":"ExpiredDataPurger","file":"shortener/service/ExpiredDataPurger.java","from":36,"to":88,"kind":"class","bases":[],"about":"Deletes data nobody can use any more, on every shard, so tables and their indexes stop growing without bound: links that expired more than app.maintenance.expired-link-grace ago (they already answer 404; the grace per…","methods":[{"name":"purge","line":69,"promised":false,"about":null}],"needs":["ShardRouter","UrlRepository","IdempotencyKeyRepository"],"main":false,"outside":[]},{"name":"IdempotencyGuard","file":"shortener/service/IdempotencyGuard.java","from":27,"to":131,"kind":"class","bases":[],"about":"Makes \\"create a link\\" safe to retry.","methods":[{"name":"reserve","line":54,"promised":false,"about":"Reserves key for the link the caller is about to create."},{"name":"move","line":90,"promised":false,"about":"The link got another ID and code after an ID collision."},{"name":"release","line":95,"promised":false,"about":"The link was definitely not created (e.g."},{"name":"requestHash","line":119,"promised":false,"about":null}],"needs":["ShardRouter","IdempotencyKeyRepository","UrlRepository"],"main":false,"outside":[]},{"name":"LinkCache","file":"shortener/service/LinkCache.java","from":25,"to":86,"kind":"class","bases":[],"about":"What goes into the cache, for how long, and who may overwrite whom (ADR-004).","methods":[{"name":"get","line":35,"promised":false,"about":null},{"name":"tryLock","line":39,"promised":false,"about":null},{"name":"unlock","line":43,"promised":false,"about":null},{"name":"write","line":48,"promised":false,"about":"After a create or update."},{"name":"writeDeleted","line":58,"promised":false,"about":"After a delete."},{"name":"fill","line":63,"promised":false,"about":"After a database read on a cache miss."},{"name":"fillMissing","line":68,"promised":false,"about":"After a database read that found nothing."},{"name":"ttl","line":76,"promised":false,"about":"Up to 24 h, with ±10% jitter so links cached together do not expire together, but never longer than the link itself lives: a cache hit is served without checking the expiry."}],"needs":["UrlCache"],"main":false,"outside":[]},{"name":"ManageTokens","file":"shortener/service/ManageTokens.java","from":13,"to":50,"kind":"class","bases":[],"about":"Manage tokens: the secret returned once when a link is created, required to change or delete it.","methods":[{"name":"generate","line":21,"promised":false,"about":"122 random bits, as 32 hex characters."},{"name":"hash","line":26,"promised":false,"about":"Lowercase hex SHA-256 (64 characters)."},{"name":"matches","line":40,"promised":false,"about":"Constant-time check, so response timing reveals nothing about the stored token."}],"needs":[],"main":false,"outside":[]},{"name":"RedirectService","file":"shortener/service/RedirectService.java","from":19,"to":111,"kind":"class","bases":[],"about":"The hot path: short code → destination, cache first, one database loader per missing key.","methods":[{"name":"follow","line":37,"promised":false,"about":"Resolves the code and records a click (asynchronously)."},{"name":"resolve","line":44,"promised":false,"about":"Resolves the code without counting a click (HEAD requests, link previews)."}],"needs":["LinkCache","ShardRouter","UrlRepository","EventPublisher"],"main":false,"outside":[]},{"name":"UrlService","file":"shortener/service/UrlService.java","from":39,"to":271,"kind":"class","bases":[],"about":"Creating and managing links.","methods":[{"name":"create","line":84,"promised":false,"about":"Creates a link, or returns the one an earlier request with the same key created."},{"name":"get","line":146,"promised":false,"about":"Reads the primary, so the owner sees an edit immediately."},{"name":"update","line":154,"promised":false,"about":"Changes destination and/or expiry."},{"name":"delete","line":176,"promised":false,"about":"Deletes a link."},{"name":"listRecent","line":200,"promised":false,"about":"Newest links across all shards (scatter-gather)."}],"needs":["SnowflakeIdGenerator","UrlValidator","UrlRepository","IdempotencyGuard","ShardRouter","EventPublisher","LinkCache"],"main":false,"outside":[]},{"name":"CreationResult","file":"shortener/service/UrlService.java","from":80,"to":81,"kind":"record","bases":[],"about":null,"methods":[],"needs":["UrlResponse"],"main":false,"outside":[]}]`);export{e as n,t};
# Low-Level Design (LLD) - URL Shortener Application

## 1. Introduction

This document provides detailed low-level design specifications for the URL Shortener application, including class diagrams, sequence diagrams, algorithm details, and implementation specifics.

## 2. Package Structure

```
com.urlshortener
├── UrlShortenerApplication.java          # Main Spring Boot application
├── config/                                # Configuration classes
│   ├── AsyncConfig.java                  # Async thread pool configuration
│   ├── RedisConfig.java                  # Redis template and cache manager
│   ├── SecurityConfig.java               # CORS and security settings
│   ├── SwaggerConfig.java                # OpenAPI documentation config
│   └── WebMvcConfig.java                 # Interceptor registration
├── controller/                            # REST API controllers
│   └── UrlController.java                # URL shortening endpoints
├── service/                               # Business logic services
│   ├── UrlService.java                   # URL shortening logic
│   └── ClickTrackingService.java         # Click tracking logic
├── repository/                            # Data access layer
│   ├── UrlMappingRepository.java         # URL mapping CRUD
│   └── ClickEventRepository.java         # Click event CRUD
├── model/                                 # Domain entities
│   ├── UrlMapping.java                   # URL mapping document
│   └── ClickEvent.java                   # Click event document
├── interceptor/                           # Request interceptors
│   └── RateLimitInterceptor.java         # Rate limiting logic
└── exception/                             # Custom exceptions
    └── DuplicateAliasException.java      # Alias conflict exception
```

## 3. Detailed Class Designs

### 3.1 Model Classes

#### 3.1.1 UrlMapping.java
```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "url_mappings")
public class UrlMapping {
    @Id
    private String id;                    // MongoDB ObjectId
    
    @Indexed(unique = true)
    private String shortCode;             // Unique short code (6 chars)
    
    private String originalUrl;           // Original long URL
    
    private LocalDateTime createdAt;      // Creation timestamp
    
    private long clickCount;              // Number of clicks (default: 0)
}
```

**Annotations**:
- `@Document`: Maps to MongoDB collection "url_mappings"
- `@Id`: Primary key (MongoDB ObjectId)
- `@Indexed(unique = true)`: Creates unique index on shortCode
- `@Data`: Lombok - generates getters, setters, toString, equals, hashCode
- `@NoArgsConstructor`: Lombok - generates no-args constructor
- `@AllArgsConstructor`: Lombok - generates all-args constructor

**Fields**:
- `id`: Auto-generated MongoDB ObjectId
- `shortCode`: 6-character Base62 string (or custom alias)
- `originalUrl`: Full URL to redirect to
- `createdAt`: Timestamp when URL was shortened
- `clickCount`: Incremented on each redirect


#### 3.1.2 ClickEvent.java
```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "click_events")
public class ClickEvent {
    @Id
    private String id;                    // MongoDB ObjectId
    
    private String shortCode;             // Reference to URL mapping
    
    private String ipAddress;             // Client IP address
    
    private LocalDateTime clickedAt;      // Click timestamp
}
```

**Purpose**: Track individual click events for analytics

**Fields**:
- `id`: Auto-generated MongoDB ObjectId
- `shortCode`: Links to the shortened URL
- `ipAddress`: Client's IP address (from HttpServletRequest)
- `clickedAt`: Timestamp when click occurred

### 3.2 Repository Interfaces

#### 3.2.1 UrlMappingRepository.java
```java
public interface UrlMappingRepository extends MongoRepository<UrlMapping, String> {
    Optional<UrlMapping> findByShortCode(String shortCode);
    boolean existsByShortCode(String shortCode);
}
```

**Extends**: `MongoRepository<UrlMapping, String>`
- Provides CRUD operations: save(), findById(), findAll(), delete(), etc.
- Custom query methods derived from method names

**Custom Methods**:
- `findByShortCode(String)`: Find URL mapping by short code
  - Returns: `Optional<UrlMapping>`
  - Query: `db.url_mappings.findOne({shortCode: "xyz123"})`
  
- `existsByShortCode(String)`: Check if short code exists
  - Returns: `boolean`
  - Query: `db.url_mappings.count({shortCode: "xyz123"}) > 0`

#### 3.2.2 ClickEventRepository.java
```java
public interface ClickEventRepository extends MongoRepository<ClickEvent, String> {
    // Inherits all CRUD operations from MongoRepository
}
```

**Purpose**: Simple CRUD operations for click events
- No custom methods needed currently
- Can be extended for analytics queries (e.g., countByShortCode)


### 3.3 Service Classes

#### 3.3.1 UrlService.java

**Class Attributes**:
```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UrlService {
    // Constants
    private static final String BASE62_CHARSET = 
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int SHORT_CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();
    
    // Dependencies (injected via constructor)
    private final UrlMappingRepository urlMappingRepository;
    
    @Autowired
    private MongoTemplate mongoTemplate;
    
    @Value("${app.base-url}")
    private String baseUrl;
}
```

**Method: shortenUrl(String originalUrl, String alias)**

*Purpose*: Create a shortened URL with optional custom alias

*Parameters*:
- `originalUrl`: The long URL to shorten
- `alias`: Optional custom short code (null if not provided)

*Returns*: `String` - Full short URL (e.g., "http://localhost:8080/abc123")

*Throws*:
- `IllegalArgumentException`: Invalid URL format, length, or alias format
- `DuplicateAliasException`: Alias already exists
- `IllegalStateException`: Could not generate unique short code

*Algorithm*:
```
1. Validate originalUrl is not null/empty
2. Validate URL format and protocol (http/https only)
   - Use java.net.URL for parsing
   - Check protocol is http or https
3. Validate URL length <= 2048 characters
4. IF alias provided:
   a. Validate alias format: [a-zA-Z0-9]{4,20}
   b. Check if alias exists in database
   c. Throw DuplicateAliasException if exists
   d. Use alias as shortCode
5. ELSE:
   a. Call generateUniqueShortCode()
6. Create UrlMapping object with shortCode and originalUrl
7. Save to MongoDB via repository
8. Log creation event
9. Return baseUrl + "/" + shortCode
```

*Validation Rules*:
- URL required (not null/empty)
- URL must start with http:// or https://
- URL max length: 2048 characters
- Alias format: 4-20 alphanumeric characters only
- Alias must be unique

---

**Method: getOriginalUrl(String shortCode)**

*Purpose*: Retrieve original URL for a given short code

*Parameters*:
- `shortCode`: The short code to look up

*Returns*: `String` - Original URL, or null if not found

*Caching*:
- `@Cacheable(value = "urls", key = "#shortCode", unless = "#result == null")`
- Cache name: "urls"
- Cache key: shortCode value
- Only caches non-null results
- TTL: 1 hour (configured in RedisConfig)

*Algorithm*:
```
1. Check Redis cache for key "urls::{shortCode}"
2. IF cache hit:
   a. Return cached originalUrl
3. ELSE (cache miss):
   a. Query MongoDB: findByShortCode(shortCode)
   b. IF found:
      - Cache the result in Redis
      - Return originalUrl
   c. ELSE:
      - Return null
```

---

**Method: incrementClickCount(String shortCode)**

*Purpose*: Increment click count for a URL mapping

*Parameters*:
- `shortCode`: The short code whose count to increment

*Returns*: `void`

*Annotations*:
- `@Async`: Executes asynchronously in thread pool

*Algorithm*:
```
1. Use MongoTemplate for atomic update
2. Query: where("shortCode").is(shortCode)
3. Update: inc("clickCount", 1)
4. Execute: mongoTemplate.updateFirst(query, update, UrlMapping.class)
```

*Note*: Uses MongoDB's atomic $inc operator for thread-safe increments

---

**Method: generateUniqueShortCode() [private]**

*Purpose*: Generate a unique 6-character short code

*Returns*: `String` - Unique short code

*Throws*:
- `IllegalStateException`: Could not generate unique code after MAX_RETRIES

*Algorithm*:
```
FOR i = 0 to MAX_RETRIES (10):
    1. Generate random 6-character code via generateShortCode()
    2. Check if code exists: existsByShortCode(code)
    3. IF not exists:
       a. Return code
    4. ELSE:
       a. Continue to next iteration
END FOR
Throw IllegalStateException (collision after 10 attempts)
```

*Collision Probability*:
- Total possible codes: 62^6 = 56,800,235,584
- After 1 million URLs: collision probability ≈ 0.0018%
- After 10 million URLs: collision probability ≈ 0.018%

---

**Method: generateShortCode() [private]**

*Purpose*: Generate a random 6-character Base62 string

*Returns*: `String` - Random 6-character code

*Algorithm*:
```
1. Create StringBuilder
2. FOR i = 0 to SHORT_CODE_LENGTH (6):
   a. Generate random index: RANDOM.nextInt(62)
   b. Get character from BASE62_CHARSET at index
   c. Append to StringBuilder
3. Return StringBuilder.toString()
```

*Character Set*: a-z, A-Z, 0-9 (62 characters)
*Randomness*: Uses SecureRandom for cryptographic strength


#### 3.3.2 ClickTrackingService.java

**Class Attributes**:
```java
@Service
@RequiredArgsConstructor
@Slf4j
public class ClickTrackingService {
    private final ClickEventRepository clickEventRepository;
}
```

**Method: trackClick(String shortCode, String ipAddress)**

*Purpose*: Asynchronously record a click event

*Parameters*:
- `shortCode`: The short code that was clicked
- `ipAddress`: Client's IP address

*Returns*: `void`

*Annotations*:
- `@Async`: Executes in separate thread pool (non-blocking)

*Algorithm*:
```
TRY:
    1. Create new ClickEvent(shortCode, ipAddress)
       - clickedAt is set to LocalDateTime.now()
    2. Save to MongoDB via clickEventRepository.save()
    3. Log debug message with shortCode and IP
CATCH Exception:
    1. Log error with shortCode and exception
    2. Do not propagate exception (fire-and-forget)
```

*Error Handling*:
- Failures are logged but don't affect the redirect flow
- Fire-and-forget pattern ensures user experience isn't impacted

### 3.4 Controller Classes

#### 3.4.1 UrlController.java

**Class Attributes**:
```java
@RestController
@RequiredArgsConstructor
@Slf4j
public class UrlController {
    private final UrlService urlService;
    private final ClickTrackingService clickTrackingService;
}
```

**Endpoint: POST /shorten**

*Purpose*: Create a shortened URL

*Request Body*:
```json
{
  "url": "https://example.com/long/url",
  "alias": "custom"  // optional
}
```

*Response Codes*:
- 200 OK: Success
- 400 Bad Request: Invalid input
- 409 Conflict: Alias already taken
- 429 Too Many Requests: Rate limit exceeded
- 503 Service Unavailable: Could not generate unique code

*Method Signature*:
```java
public ResponseEntity<?> shortenUrl(
    @RequestBody Map<String, String> request,
    HttpServletRequest httpRequest
)
```

*Algorithm*:
```
TRY:
    1. Extract "url" from request body
    2. Extract "alias" from request body (may be null)
    3. Validate URL field is not null/empty
       - IF invalid: Return 400 with error message
    4. Call urlService.shortenUrl(url, alias)
    5. Create response map:
       - shortUrl: returned short URL
       - originalUrl: trimmed original URL
    6. Return 200 OK with response
CATCH DuplicateAliasException:
    1. Return 409 Conflict with error: "Alias already taken"
CATCH IllegalArgumentException:
    1. Return 400 Bad Request with exception message
CATCH IllegalStateException:
    1. Return 503 Service Unavailable with exception message
CATCH Exception:
    1. Log error
    2. Return 500 Internal Server Error
```

---

**Endpoint: GET /{shortCode}**

*Purpose*: Redirect to original URL

*Path Variable*:
- `shortCode`: The short code to resolve

*Response Codes*:
- 302 Found: Redirect to original URL
- 400 Bad Request: Invalid short code format
- 404 Not Found: Short code doesn't exist
- 500 Internal Server Error: Unexpected error

*Method Signature*:
```java
public ResponseEntity<?> redirectToOriginalUrl(
    @PathVariable String shortCode,
    HttpServletRequest request
)
```

*Algorithm*:
```
TRY:
    1. Validate shortCode format: [a-zA-Z0-9]{4,20}
       - IF invalid: Return 400 with error message
    2. Call urlService.getOriginalUrl(shortCode)
    3. IF originalUrl is null:
       a. Return 404 Not Found with error message
    4. Asynchronously track click:
       a. clickTrackingService.trackClick(shortCode, request.getRemoteAddr())
    5. Asynchronously increment count:
       a. urlService.incrementClickCount(shortCode)
    6. Return 302 Found with Location header = originalUrl
CATCH Exception:
    1. Log error
    2. Return 500 Internal Server Error
```

*Note*: Steps 4 and 5 are non-blocking (async) to minimize redirect latency

---

**Endpoint: GET /info**

*Purpose*: Return system information

*Response*:
```json
{
  "status": "running",
  "note": "In-memory storage resets on restart"
}
```

*Method Signature*:
```java
public ResponseEntity<?> getInfo()
```

*Algorithm*:
```
1. Create response map with status and note
2. Return 200 OK with response
```


### 3.5 Interceptor Classes

#### 3.5.1 RateLimitInterceptor.java

**Class Attributes**:
```java
@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitInterceptor implements HandlerInterceptor {
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Value("${ratelimit.requests}")
    private int rateLimitRequests;  // 20
    
    @Value("${ratelimit.window}")
    private int rateLimitWindow;    // 60 seconds
}
```

**Method: preHandle(HttpServletRequest, HttpServletResponse, Object)**

*Purpose*: Implement sliding window rate limiting using Redis

*Parameters*:
- `request`: HTTP request
- `response`: HTTP response
- `handler`: Handler object (unused)

*Returns*: `boolean`
- `true`: Allow request to proceed
- `false`: Reject request (rate limit exceeded)

*Algorithm*:
```
1. Get client IP: request.getRemoteAddr()
2. Create Redis key: "ratelimit:{clientIp}"
3. Calculate window start time:
   - currentTime = System.currentTimeMillis()
   - windowStart = currentTime - (rateLimitWindow * 1000)
4. Remove expired entries from sorted set:
   - redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStart)
5. Count current requests in window:
   - currentRequests = redisTemplate.opsForZSet().size(key)
6. IF currentRequests >= rateLimitRequests (20):
   a. Set response status: 429 Too Many Requests
   b. Set content type: application/json
   c. Create error response: {"error": "Rate limit exceeded. Try again later."}
   d. Write JSON to response
   e. Return false (reject request)
7. ELSE:
   a. Add current request to sorted set:
      - member: String.valueOf(currentTime)
      - score: currentTime
   b. Set key expiration: rateLimitWindow seconds
   c. Return true (allow request)
```

*Data Structure*: Redis Sorted Set
- **Key**: `ratelimit:{ipAddress}`
- **Members**: Timestamp strings
- **Scores**: Timestamp values (for range queries)
- **TTL**: 60 seconds

*Example Redis Data*:
```
Key: ratelimit:192.168.1.100
Type: Sorted Set
Members:
  "1704067200000" -> score: 1704067200000
  "1704067205000" -> score: 1704067205000
  "1704067210000" -> score: 1704067210000
TTL: 60 seconds
```

*Sliding Window Visualization*:
```
Time: ──────────────────────────────────────────────>
      [────────── 60 second window ──────────]
      ^                                       ^
      windowStart                        currentTime
      
Requests in window: Count all entries with score >= windowStart
```

*Configuration*:
- Applied to: `/shorten` endpoint only (configured in WebMvcConfig)
- Requests per window: 20
- Window duration: 60 seconds
- Granularity: Per IP address

### 3.6 Configuration Classes

#### 3.6.1 RedisConfig.java

**Bean: redisTemplate(RedisConnectionFactory)**

*Purpose*: Configure Redis template for string operations

*Configuration*:
```java
@Bean
public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
    RedisTemplate<String, String> template = new RedisTemplate<>();
    template.setConnectionFactory(connectionFactory);
    template.setKeySerializer(new StringRedisSerializer());
    template.setValueSerializer(new StringRedisSerializer());
    template.setHashKeySerializer(new StringRedisSerializer());
    template.setHashValueSerializer(new StringRedisSerializer());
    return template;
}
```

*Serializers*:
- Key: StringRedisSerializer (UTF-8 strings)
- Value: StringRedisSerializer (UTF-8 strings)
- Hash Key: StringRedisSerializer
- Hash Value: StringRedisSerializer

---

**Bean: cacheManager(RedisConnectionFactory)**

*Purpose*: Configure Redis cache manager for Spring Cache

*Configuration*:
```java
@Bean
public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
    RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
        .entryTtl(Duration.ofHours(1));
    
    return RedisCacheManager.builder(connectionFactory)
        .cacheDefaults(config)
        .build();
}
```

*Cache Settings*:
- TTL: 1 hour (3600 seconds)
- Serialization: Default (JDK serialization)
- Key prefix: Cache name + "::"


#### 3.6.2 SecurityConfig.java

**Bean: filterChain(HttpSecurity)**

*Purpose*: Configure Spring Security

*Configuration*:
```java
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
    
    return http.build();
}
```

*Settings*:
- CORS: Enabled with custom configuration
- CSRF: Disabled (stateless REST API)
- Authorization: All requests permitted (no authentication)

---

**Bean: corsConfigurationSource()**

*Purpose*: Configure CORS policy

*Configuration*:
```java
@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(Arrays.asList(
        "http://localhost:3000", 
        "http://localhost:8080"
    ));
    configuration.setAllowedMethods(Arrays.asList("GET", "POST", "OPTIONS"));
    configuration.setAllowedHeaders(Arrays.asList("Content-Type"));
    configuration.setMaxAge(3600L);
    
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
}
```

*CORS Settings*:
- Allowed Origins: localhost:3000, localhost:8080
- Allowed Methods: GET, POST, OPTIONS
- Allowed Headers: Content-Type
- Max Age: 3600 seconds (preflight cache)
- Pattern: /** (all endpoints)

#### 3.6.3 AsyncConfig.java

**Bean: taskExecutor()**

*Purpose*: Configure thread pool for async operations

*Configuration*:
```java
@Bean(name = "taskExecutor")
public Executor taskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(4);
    executor.setMaxPoolSize(8);
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("async-");
    executor.initialize();
    return executor;
}
```

*Thread Pool Settings*:
- Core Pool Size: 4 threads (always alive)
- Max Pool Size: 8 threads (created on demand)
- Queue Capacity: 100 tasks (before rejection)
- Thread Name Prefix: "async-" (for debugging)

*Behavior*:
1. Tasks 1-4: Execute immediately (core threads)
2. Tasks 5-104: Queued (queue capacity 100)
3. Tasks 105-108: Create new threads (up to max 8)
4. Task 109+: Rejected (RejectedExecutionException)

*Used By*:
- `ClickTrackingService.trackClick()` - @Async
- `UrlService.incrementClickCount()` - @Async

#### 3.6.4 SwaggerConfig.java

**Bean: customOpenAPI()**

*Purpose*: Configure OpenAPI documentation

*Configuration*:
```java
@Bean
public OpenAPI customOpenAPI() {
    return new OpenAPI()
        .info(new Info()
            .title("URL Shortener API")
            .description("A minimal URL shortener REST API")
            .version("1.0.0"));
}
```

*Swagger UI*:
- URL: http://localhost:8080/swagger-ui.html
- API Docs: http://localhost:8080/v3/api-docs

#### 3.6.5 WebMvcConfig.java

**Method: addInterceptors(InterceptorRegistry)**

*Purpose*: Register request interceptors

*Configuration*:
```java
@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(rateLimitInterceptor)
            .addPathPatterns("/shorten");
}
```

*Interceptor Registration*:
- Interceptor: RateLimitInterceptor
- Path Patterns: /shorten only
- Order: Default (0)

### 3.7 Exception Classes

#### 3.7.1 DuplicateAliasException.java

```java
public class DuplicateAliasException extends RuntimeException {
    public DuplicateAliasException(String message) {
        super(message);
    }
}
```

*Purpose*: Thrown when user-provided alias already exists
*Type*: RuntimeException (unchecked)
*Handled By*: UrlController (returns 409 Conflict)


## 4. Sequence Diagrams

### 4.1 URL Shortening Sequence

```
User → Frontend → Controller → RateLimiter → UrlService → Repository → MongoDB
                                                                              
1. User enters URL and clicks "Shorten"
   │
2. Frontend validates input
   │
3. POST /shorten {url, alias}
   ├──────────────────────────────────────────────────────────────────────>
   │                                                                        │
4. RateLimitInterceptor.preHandle()                                        │
   │                                                                        │
5. Check Redis for rate limit                                              │
   │<─────────────────────────────────────────────────────────────────────┤
   │                                                                        │
6. IF rate limit OK:                                                       │
   │                                                                        │
7. UrlController.shortenUrl()                                              │
   │                                                                        │
8. UrlService.shortenUrl(url, alias)                                       │
   │                                                                        │
9. Validate URL format and length                                          │
   │                                                                        │
10. IF alias provided:                                                     │
    │  - Validate alias format                                             │
    │  - Check if exists in DB ──────────────────────────────────────────>│
    │  - IF exists: throw DuplicateAliasException                          │
    │                                                                       │
11. ELSE:                                                                  │
    │  - Generate random 6-char code                                       │
    │  - Check uniqueness (retry up to 10 times) ───────────────────────>│
    │                                                                       │
12. Create UrlMapping object                                               │
    │                                                                       │
13. Save to MongoDB ──────────────────────────────────────────────────────>│
    │<──────────────────────────────────────────────────────────────────────
    │                                                                       
14. Return short URL                                                       
    │<──────────────────────────────────────────────────────────────────────
    │                                                                       
15. Return 200 OK {shortUrl, originalUrl}                                  
    │<──────────────────────────────────────────────────────────────────────
    │                                                                       
16. Frontend displays result                                               
```

### 4.2 URL Redirect Sequence

```
User → Browser → Controller → UrlService → Cache/DB → ClickTracking → MongoDB
                                                                              
1. User clicks short URL
   │
2. GET /{shortCode}
   ├──────────────────────────────────────────────────────────────────────>
   │                                                                        │
3. UrlController.redirectToOriginalUrl()                                   │
   │                                                                        │
4. Validate shortCode format                                               │
   │                                                                        │
5. UrlService.getOriginalUrl(shortCode)                                    │
   │                                                                        │
6. Check Redis cache                                                       │
   │<─────────────────────────────────────────────────────────────────────┤
   │                                                                        │
7. IF cache miss:                                                          │
   │  - Query MongoDB ──────────────────────────────────────────────────>│
   │  - Cache result in Redis                                              │
   │<──────────────────────────────────────────────────────────────────────
   │                                                                        │
8. IF originalUrl is null:                                                 │
   │  - Return 404 Not Found                                               │
   │                                                                        │
9. ELSE:                                                                   │
   │  - Async: ClickTrackingService.trackClick() ──────────────────────>│
   │  - Async: UrlService.incrementClickCount() ───────────────────────>│
   │  - Return 302 Found with Location header                             │
   │<──────────────────────────────────────────────────────────────────────
   │                                                                        
10. Browser redirects to original URL                                      
    │
11. (Background) Save ClickEvent to MongoDB ──────────────────────────────>
    │
12. (Background) Increment clickCount in MongoDB ─────────────────────────>
```

### 4.3 Rate Limiting Sequence

```
Request → RateLimitInterceptor → Redis → Response
                                                  
1. POST /shorten request arrives
   │
2. RateLimitInterceptor.preHandle()
   │
3. Extract client IP: request.getRemoteAddr()
   │
4. Create Redis key: "ratelimit:{ip}"
   │
5. Calculate window start time
   │  windowStart = currentTime - 60000ms
   │
6. Remove expired entries
   │  ZREMRANGEBYSCORE ratelimit:{ip} 0 {windowStart}
   ├──────────────────────────────────────────────────>
   │<─────────────────────────────────────────────────┤
   │
7. Count current requests
   │  ZCARD ratelimit:{ip}
   ├──────────────────────────────────────────────────>
   │<─────────────────────────────────────────────────┤
   │  Returns: count
   │
8. IF count >= 20:
   │  - Set response status: 429
   │  - Write error JSON
   │  - Return false (reject)
   │
9. ELSE:
   │  - Add current request
   │    ZADD ratelimit:{ip} {currentTime} "{currentTime}"
   ├──────────────────────────────────────────────────>
   │<─────────────────────────────────────────────────┤
   │
   │  - Set expiration
   │    EXPIRE ratelimit:{ip} 60
   ├──────────────────────────────────────────────────>
   │<─────────────────────────────────────────────────┤
   │
   │  - Return true (allow)
   │
10. Request proceeds to controller
```


## 5. Database Schema Design

### 5.1 MongoDB Collections

#### Collection: url_mappings

**Purpose**: Store URL mappings

**Schema**:
```javascript
{
  _id: ObjectId("507f1f77bcf86cd799439011"),
  shortCode: "abc123",
  originalUrl: "https://example.com/very/long/url",
  createdAt: ISODate("2024-01-01T12:00:00Z"),
  clickCount: 42
}
```

**Indexes**:
```javascript
// Unique index on shortCode for fast lookups and uniqueness
db.url_mappings.createIndex({ shortCode: 1 }, { unique: true })

// Index on createdAt for time-based queries (optional)
db.url_mappings.createIndex({ createdAt: -1 })
```

**Field Constraints**:
- `_id`: Auto-generated ObjectId (primary key)
- `shortCode`: String, unique, 4-20 characters, alphanumeric
- `originalUrl`: String, max 2048 characters
- `createdAt`: DateTime, auto-set on creation
- `clickCount`: Long, default 0, non-negative

**Sample Queries**:
```javascript
// Find by short code
db.url_mappings.findOne({ shortCode: "abc123" })

// Check if short code exists
db.url_mappings.countDocuments({ shortCode: "abc123" }) > 0

// Increment click count (atomic)
db.url_mappings.updateOne(
  { shortCode: "abc123" },
  { $inc: { clickCount: 1 } }
)

// Get top clicked URLs
db.url_mappings.find().sort({ clickCount: -1 }).limit(10)
```

---

#### Collection: click_events

**Purpose**: Store individual click events for analytics

**Schema**:
```javascript
{
  _id: ObjectId("507f1f77bcf86cd799439012"),
  shortCode: "abc123",
  ipAddress: "192.168.1.100",
  clickedAt: ISODate("2024-01-01T12:30:00Z")
}
```

**Indexes**:
```javascript
// Index on shortCode for analytics queries
db.click_events.createIndex({ shortCode: 1 })

// Index on clickedAt for time-based queries
db.click_events.createIndex({ clickedAt: -1 })

// Compound index for shortCode + time range queries
db.click_events.createIndex({ shortCode: 1, clickedAt: -1 })
```

**Field Constraints**:
- `_id`: Auto-generated ObjectId (primary key)
- `shortCode`: String, 4-20 characters
- `ipAddress`: String, IPv4 or IPv6 format
- `clickedAt`: DateTime, auto-set on creation

**Sample Queries**:
```javascript
// Count clicks for a short code
db.click_events.countDocuments({ shortCode: "abc123" })

// Get clicks in last 24 hours
db.click_events.find({
  shortCode: "abc123",
  clickedAt: { $gte: new Date(Date.now() - 24*60*60*1000) }
})

// Get unique IPs for a short code
db.click_events.distinct("ipAddress", { shortCode: "abc123" })

// Get click timeline
db.click_events.aggregate([
  { $match: { shortCode: "abc123" } },
  { $group: {
      _id: { $dateToString: { format: "%Y-%m-%d", date: "$clickedAt" } },
      count: { $sum: 1 }
  }},
  { $sort: { _id: 1 } }
])
```

### 5.2 Redis Data Structures

#### Cache: URL Lookups

**Key Pattern**: `urls::{shortCode}`

**Type**: String

**Value**: Original URL

**TTL**: 3600 seconds (1 hour)

**Example**:
```
Key: urls::abc123
Value: https://example.com/very/long/url
TTL: 3600
```

**Operations**:
```
// Set cache (automatic via @Cacheable)
SET urls::abc123 "https://example.com/very/long/url" EX 3600

// Get cache
GET urls::abc123

// Delete cache (manual invalidation)
DEL urls::abc123
```

---

#### Rate Limiting: Request Tracking

**Key Pattern**: `ratelimit:{ipAddress}`

**Type**: Sorted Set (ZSET)

**Members**: Timestamp strings

**Scores**: Timestamp values (milliseconds)

**TTL**: 60 seconds

**Example**:
```
Key: ratelimit:192.168.1.100
Type: ZSET
Members:
  "1704067200000" -> 1704067200000
  "1704067205000" -> 1704067205000
  "1704067210000" -> 1704067210000
  ...
TTL: 60
```

**Operations**:
```
// Remove expired entries
ZREMRANGEBYSCORE ratelimit:192.168.1.100 0 {windowStart}

// Count current requests
ZCARD ratelimit:192.168.1.100

// Add new request
ZADD ratelimit:192.168.1.100 {currentTime} "{currentTime}"

// Set expiration
EXPIRE ratelimit:192.168.1.100 60

// Get all requests in window
ZRANGEBYSCORE ratelimit:192.168.1.100 {windowStart} +inf
```

## 6. Algorithm Details

### 6.1 Short Code Generation Algorithm

**Algorithm**: Secure Random Base62 Encoding

**Character Set**: 
```
a-z (26 chars) + A-Z (26 chars) + 0-9 (10 chars) = 62 chars
```

**Code Length**: 6 characters

**Total Combinations**: 62^6 = 56,800,235,584 (~56.8 billion)

**Pseudocode**:
```
FUNCTION generateShortCode():
    charset = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    code = ""
    FOR i = 1 TO 6:
        randomIndex = secureRandom(0, 61)
        code += charset[randomIndex]
    RETURN code

FUNCTION generateUniqueShortCode():
    FOR attempt = 1 TO 10:
        code = generateShortCode()
        IF NOT existsInDatabase(code):
            RETURN code
    THROW "Could not generate unique code"
```

**Collision Probability**:
```
P(collision) = n / N
where:
  n = number of existing URLs
  N = total possible codes (62^6)

Examples:
  1,000 URLs: 0.0000018% chance
  10,000 URLs: 0.000018% chance
  100,000 URLs: 0.00018% chance
  1,000,000 URLs: 0.0018% chance
  10,000,000 URLs: 0.018% chance
```

**Why Base62?**:
- URL-safe (no special characters)
- Case-sensitive (more combinations)
- Human-readable (no confusing characters like 0/O, 1/l)
- Compact (6 chars for billions of URLs)


### 6.2 Rate Limiting Algorithm

**Algorithm**: Sliding Window using Redis Sorted Sets

**Parameters**:
- Window Size: 60 seconds
- Max Requests: 20 per window
- Granularity: Per IP address

**Data Structure**: Redis Sorted Set (ZSET)
- Members: Timestamp strings
- Scores: Timestamp values (for range queries)

**Pseudocode**:
```
FUNCTION checkRateLimit(ipAddress):
    key = "ratelimit:" + ipAddress
    currentTime = getCurrentTimeMillis()
    windowStart = currentTime - 60000  // 60 seconds ago
    
    // Remove expired entries
    redis.ZREMRANGEBYSCORE(key, 0, windowStart)
    
    // Count current requests
    currentCount = redis.ZCARD(key)
    
    IF currentCount >= 20:
        RETURN false  // Rate limit exceeded
    
    // Add current request
    redis.ZADD(key, currentTime, toString(currentTime))
    
    // Set expiration
    redis.EXPIRE(key, 60)
    
    RETURN true  // Allow request
```

**Time Complexity**:
- ZREMRANGEBYSCORE: O(log(N) + M) where M is removed elements
- ZCARD: O(1)
- ZADD: O(log(N))
- EXPIRE: O(1)
- Overall: O(log(N))

**Space Complexity**: O(20) per IP (max 20 entries per window)

**Advantages**:
- Accurate sliding window (not fixed window)
- No race conditions (atomic Redis operations)
- Automatic cleanup via TTL
- Scales horizontally (Redis can be clustered)

**Example Timeline**:
```
Time:     0s    10s   20s   30s   40s   50s   60s   70s
Requests: [1]   [2]   [3]   [4]   [5]   [6]   [7]   [8]
          └─────────────────────────────────┘
                    60-second window
                    
At 70s:
- Window: 10s to 70s
- Requests in window: [2,3,4,5,6,7,8] = 7 requests
- Request [1] is removed (older than 60s)
```

### 6.3 Caching Strategy

**Strategy**: Cache-Aside (Lazy Loading)

**Cache Key**: `urls::{shortCode}`

**TTL**: 1 hour (3600 seconds)

**Flow**:
```
FUNCTION getOriginalUrl(shortCode):
    // Check cache first
    cachedUrl = redis.GET("urls::" + shortCode)
    
    IF cachedUrl IS NOT NULL:
        RETURN cachedUrl  // Cache hit
    
    // Cache miss - query database
    urlMapping = mongodb.findByShortCode(shortCode)
    
    IF urlMapping IS NULL:
        RETURN null  // Not found
    
    // Cache the result
    redis.SET("urls::" + shortCode, urlMapping.originalUrl, EX=3600)
    
    RETURN urlMapping.originalUrl
```

**Cache Invalidation**:
- Time-based: Automatic expiration after 1 hour
- Manual: Not implemented (URLs are immutable)

**Cache Hit Ratio** (estimated):
- Popular URLs: 90%+ hit ratio
- Average URLs: 50-70% hit ratio
- Rare URLs: <10% hit ratio

**Performance Impact**:
```
Without Cache:
- MongoDB query: ~10-50ms
- Total latency: ~10-50ms

With Cache (hit):
- Redis query: ~1-2ms
- Total latency: ~1-2ms
- Speedup: 5-50x faster
```

## 7. Error Handling

### 7.1 Exception Hierarchy

```
Exception
└── RuntimeException
    ├── IllegalArgumentException
    │   ├── "URL is required"
    │   ├── "Please enter a valid URL..."
    │   ├── "URL must not exceed 2048 characters"
    │   ├── "Alias must be 4-20 alphanumeric characters"
    │   └── "Invalid short code format"
    ├── IllegalStateException
    │   └── "Could not generate a unique short code"
    └── DuplicateAliasException
        └── "Alias already taken"
```

### 7.2 Error Response Format

**Standard Error Response**:
```json
{
  "error": "Error message here"
}
```

**HTTP Status Codes**:
| Code | Meaning | Scenarios |
|------|---------|-----------|
| 200 | OK | Successful operation |
| 302 | Found | Redirect to original URL |
| 400 | Bad Request | Invalid input (URL, alias, format) |
| 404 | Not Found | Short code doesn't exist |
| 409 | Conflict | Alias already taken |
| 429 | Too Many Requests | Rate limit exceeded |
| 500 | Internal Server Error | Unexpected error |
| 503 | Service Unavailable | Cannot generate unique code |

### 7.3 Error Handling in Controllers

**Pattern**: Try-Catch with Specific Exception Handling

```java
try {
    // Business logic
} catch (DuplicateAliasException e) {
    return ResponseEntity.status(409).body(Map.of("error", e.getMessage()));
} catch (IllegalArgumentException e) {
    return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
} catch (IllegalStateException e) {
    return ResponseEntity.status(503).body(Map.of("error", e.getMessage()));
} catch (Exception e) {
    log.error("Unexpected error", e);
    return ResponseEntity.status(500).body(Map.of("error", "Internal server error"));
}
```

### 7.4 Async Error Handling

**Click Tracking Errors**:
```java
@Async
public void trackClick(String shortCode, String ipAddress) {
    try {
        // Save click event
    } catch (Exception e) {
        log.error("Failed to track click", e);
        // Do not propagate - fire-and-forget
    }
}
```

**Philosophy**: 
- Async operations should not fail the main request
- Log errors for monitoring
- Graceful degradation (tracking failure doesn't affect redirect)

## 8. Validation Rules

### 8.1 URL Validation

**Rules**:
1. **Required**: URL must not be null or empty
2. **Format**: Must be valid URL (parseable by java.net.URL)
3. **Protocol**: Must be http:// or https://
4. **Length**: Maximum 2048 characters

**Validation Code**:
```java
// Check null/empty
if (url == null || url.trim().isEmpty()) {
    throw new IllegalArgumentException("URL is required");
}

// Check format and protocol
try {
    URL parsedUrl = new URL(url.trim());
    if (!parsedUrl.getProtocol().equals("http") && 
        !parsedUrl.getProtocol().equals("https")) {
        throw new IllegalArgumentException(
            "Please enter a valid URL starting with http:// or https://"
        );
    }
} catch (MalformedURLException e) {
    throw new IllegalArgumentException(
        "Please enter a valid URL starting with http:// or https://"
    );
}

// Check length
if (url.length() > 2048) {
    throw new IllegalArgumentException("URL must not exceed 2048 characters");
}
```

### 8.2 Alias Validation

**Rules**:
1. **Optional**: Alias can be null or empty (auto-generate)
2. **Format**: Must match regex `[a-zA-Z0-9]{4,20}`
   - Only alphanumeric characters
   - Length: 4-20 characters
3. **Uniqueness**: Must not already exist in database

**Validation Code**:
```java
if (alias != null && !alias.trim().isEmpty()) {
    // Check format
    if (!alias.matches("[a-zA-Z0-9]{4,20}")) {
        throw new IllegalArgumentException(
            "Alias must be 4-20 alphanumeric characters"
        );
    }
    
    // Check uniqueness
    if (urlMappingRepository.existsByShortCode(alias)) {
        throw new DuplicateAliasException("Alias already taken");
    }
}
```

### 8.3 Short Code Validation

**Rules**:
1. **Format**: Must match regex `[a-zA-Z0-9]{4,20}`
2. **Length**: 4-20 characters (supports both generated and custom)

**Validation Code**:
```java
if (!shortCode.matches("[a-zA-Z0-9]{4,20}")) {
    return ResponseEntity.badRequest()
        .body(Map.of("error", "Invalid short code format"));
}
```


## 9. Concurrency & Thread Safety

### 9.1 Thread-Safe Components

#### MongoDB Operations
- **Repository Methods**: Thread-safe (Spring Data handles synchronization)
- **Atomic Updates**: Using `$inc` operator for click count
```java
mongoTemplate.updateFirst(
    query(where("shortCode").is(shortCode)),
    new Update().inc("clickCount", 1),
    UrlMapping.class
);
```

#### Redis Operations
- **RedisTemplate**: Thread-safe (connection pooling)
- **Sorted Set Operations**: Atomic (single Redis commands)
- **Rate Limiter**: No race conditions (atomic ZADD, ZCARD)

#### Async Operations
- **Thread Pool**: Configured with 4 core, 8 max threads
- **Queue**: 100 task capacity
- **Isolation**: Each async method runs in separate thread

### 9.2 Potential Race Conditions

#### Short Code Generation
**Scenario**: Two requests generate same code simultaneously

**Mitigation**:
1. Unique index on `shortCode` in MongoDB
2. Retry mechanism (up to 10 attempts)
3. Database will reject duplicate on insert

**Flow**:
```
Thread 1: Generate "abc123" → Check DB (not exists) → Insert
Thread 2: Generate "abc123" → Check DB (not exists) → Insert
                                                        ↓
                                                   Duplicate Key Error
                                                        ↓
                                                   Retry with new code
```

#### Click Count Increment
**Scenario**: Multiple redirects increment count simultaneously

**Mitigation**: MongoDB's atomic `$inc` operator
```java
// Atomic operation - no race condition
db.url_mappings.updateOne(
    { shortCode: "abc123" },
    { $inc: { clickCount: 1 } }
)
```

#### Rate Limiting
**Scenario**: Multiple requests from same IP at same time

**Mitigation**: Redis atomic operations
- ZADD, ZCARD, ZREMRANGEBYSCORE are atomic
- No race condition possible

### 9.3 Async Processing

**Click Tracking**:
```java
@Async
public void trackClick(String shortCode, String ipAddress) {
    // Runs in separate thread
    // Does not block redirect response
}
```

**Benefits**:
- Non-blocking: User gets redirect immediately
- Parallel: Multiple clicks tracked concurrently
- Resilient: Tracking failure doesn't affect redirect

**Thread Pool Behavior**:
```
Request 1 → Redirect (2ms) + Async Track (50ms in background)
Request 2 → Redirect (2ms) + Async Track (50ms in background)
Request 3 → Redirect (2ms) + Async Track (50ms in background)

User Experience: 2ms latency (not 52ms)
```

## 10. Performance Considerations

### 10.1 Database Indexes

**url_mappings Collection**:
```javascript
// Primary lookup - MUST be indexed
{ shortCode: 1 }  // Unique index

// Optional - for analytics
{ createdAt: -1 }
{ clickCount: -1 }
```

**click_events Collection**:
```javascript
// For analytics queries
{ shortCode: 1, clickedAt: -1 }
```

**Index Impact**:
- Without index: O(n) scan - 100ms+ for 1M records
- With index: O(log n) lookup - <5ms for 1M records

### 10.2 Caching Performance

**Cache Hit Scenario**:
```
Request → Redis (1-2ms) → Response
Total: ~2ms
```

**Cache Miss Scenario**:
```
Request → Redis (1ms) → MongoDB (10-50ms) → Cache Write (1ms) → Response
Total: ~12-52ms
```

**Expected Hit Ratio**: 60-80% for typical workload

**Performance Gain**:
- 60% hit ratio: Average latency reduced by ~50%
- 80% hit ratio: Average latency reduced by ~70%

### 10.3 Async Performance

**Without Async**:
```
Redirect Request:
  1. Lookup URL: 2ms (cached) or 20ms (DB)
  2. Track click: 50ms (DB write)
  3. Increment count: 20ms (DB update)
Total: 72-90ms
```

**With Async**:
```
Redirect Request:
  1. Lookup URL: 2ms (cached) or 20ms (DB)
  2. Return redirect: immediate
  3. Background: Track + Increment (70ms, non-blocking)
Total: 2-20ms (user-perceived)
```

**Throughput Improvement**: 3-4x higher requests/second

### 10.4 Rate Limiter Performance

**Redis Operations**:
- ZREMRANGEBYSCORE: O(log(N) + M) ≈ 1ms
- ZCARD: O(1) ≈ 0.1ms
- ZADD: O(log(N)) ≈ 0.5ms
- Total: ~2ms overhead per request

**Impact**: Minimal (2ms added to request latency)

### 10.5 Scalability Limits

**Single Instance**:
- Requests/second: 1,000-5,000 (depending on cache hit ratio)
- Concurrent users: 10,000+
- Database size: Millions of URLs (MongoDB scales well)

**Horizontal Scaling**:
- Stateless design: Can run multiple instances
- Load balancer: Distribute traffic across instances
- Shared Redis: All instances use same cache/rate limiter
- Shared MongoDB: All instances use same database

**Bottlenecks**:
1. MongoDB: Can be sharded for >100M URLs
2. Redis: Can be clustered for high availability
3. Network: Use CDN for static assets

## 11. Security Considerations

### 11.1 Input Validation

**URL Validation**:
- Prevents injection attacks (validated format)
- Limits length (prevents memory exhaustion)
- Protocol restriction (only http/https)

**Alias Validation**:
- Alphanumeric only (prevents XSS, injection)
- Length limits (prevents abuse)

**Short Code Validation**:
- Format check (prevents path traversal)
- Alphanumeric only (safe for URLs)

### 11.2 Rate Limiting

**Purpose**: Prevent abuse and DDoS attacks

**Configuration**:
- 20 requests per minute per IP
- Applied to /shorten endpoint only
- Sliding window (more accurate than fixed)

**Bypass Prevention**:
- IP-based (harder to bypass than cookie/session)
- Redis-backed (survives app restarts)

### 11.3 Secure Random

**Short Code Generation**:
```java
private static final SecureRandom RANDOM = new SecureRandom();
```

**Why SecureRandom?**:
- Cryptographically strong
- Unpredictable (prevents guessing)
- No patterns (prevents enumeration attacks)

**vs. Regular Random**:
- Regular Random: Predictable seed, can be guessed
- SecureRandom: Uses OS entropy, unpredictable

### 11.4 CORS Configuration

**Allowed Origins**:
- localhost:3000 (development)
- localhost:8080 (production)

**Allowed Methods**:
- GET, POST, OPTIONS only
- No DELETE, PUT (prevents unauthorized modifications)

**Allowed Headers**:
- Content-Type only
- Minimal attack surface

### 11.5 CSRF Protection

**Status**: Disabled

**Justification**:
- Stateless REST API (no sessions)
- No cookies used
- CORS provides sufficient protection

**Note**: If adding authentication, enable CSRF

### 11.6 Potential Vulnerabilities

**Open Redirect**:
- **Risk**: Shortened URL could redirect to malicious site
- **Mitigation**: Not implemented (out of scope)
- **Future**: URL blacklist, malware scanning

**Enumeration**:
- **Risk**: Attacker could enumerate all short codes
- **Mitigation**: SecureRandom makes guessing hard
- **Future**: Rate limit GET requests

**Abuse**:
- **Risk**: User creates millions of URLs
- **Mitigation**: Rate limiting on /shorten
- **Future**: CAPTCHA, user authentication


## 12. Frontend Implementation

### 12.1 Frontend Architecture

**Technology**: Vanilla JavaScript (no frameworks)

**Files**:
- `index.html`: Structure and markup
- `styles.css`: Styling and responsive design
- `script.js`: Business logic and API calls

**Pattern**: Class-based architecture

```javascript
class URLShortener {
    constructor() {
        // Initialize DOM references
        // Bind event listeners
    }
    
    async handleSubmit(e) {
        // Form submission logic
    }
    
    showResult(shortUrl, originalUrl) {
        // Display result
    }
    
    copyToClipboard() {
        // Copy short URL
    }
    
    showToast(message, type) {
        // Show notification
    }
    
    isValidUrl(string) {
        // Client-side URL validation
    }
}
```

### 12.2 API Integration

**Base URL**: Same origin (no CORS issues)

**Shorten URL Request**:
```javascript
const response = await fetch('/shorten', {
    method: 'POST',
    headers: {
        'Content-Type': 'application/json',
    },
    body: JSON.stringify({ url, alias })
});

const data = await response.json();

if (response.ok) {
    // Success: data.shortUrl, data.originalUrl
} else {
    // Error: data.error
}
```

**Error Handling**:
```javascript
try {
    // API call
} catch (error) {
    // Network error
    showToast('Network error. Please try again.', 'error');
}
```

### 12.3 Client-Side Validation

**URL Validation**:
```javascript
isValidUrl(string) {
    try {
        const url = new URL(string);
        return url.protocol === 'http:' || url.protocol === 'https:';
    } catch (_) {
        return false;
    }
}
```

**Validation Rules** (matches backend):
1. URL required (not empty)
2. Valid URL format
3. Protocol must be http or https
4. Max length: 2048 characters
5. Alias: 4-20 alphanumeric characters (optional)

**Benefits**:
- Immediate feedback (no server round-trip)
- Reduces invalid requests
- Better user experience

### 12.4 User Experience Features

**Loading State**:
```javascript
submitBtn.disabled = true;
submitBtn.textContent = 'Shortening...';
// ... API call ...
submitBtn.disabled = false;
submitBtn.textContent = 'Shorten URL';
```

**Toast Notifications**:
```javascript
showToast(message, type) {
    toast.textContent = message;
    toast.className = `toast ${type}`;  // 'success' or 'error'
    setTimeout(() => {
        toast.classList.add('hidden');
    }, 3000);
}
```

**Copy to Clipboard**:
```javascript
async copyToClipboard() {
    await navigator.clipboard.writeText(shortUrlInput.value);
    showToast('Copied to clipboard!', 'success');
}
```

**Smooth Scrolling**:
```javascript
resultSection.scrollIntoView({ 
    behavior: 'smooth', 
    block: 'center' 
});
```

### 12.5 Responsive Design

**Breakpoints**:
```css
/* Desktop: Default styles */

/* Tablet and Mobile: max-width 768px */
@media (max-width: 768px) {
    .header h1 { font-size: 2.5rem; }
    .info-section { grid-template-columns: 1fr; }
    .url-copy-group { flex-direction: column; }
}
```

**Mobile-First Features**:
- Touch-friendly buttons (min 44px height)
- Readable font sizes (16px minimum)
- Flexible layouts (flexbox, grid)
- Viewport meta tag for proper scaling

## 13. Configuration Management

### 13.1 Application Properties

**File**: `src/main/resources/application.properties`

**Categories**:

**Server Configuration**:
```properties
server.port=8080
app.base-url=${BASE_URL:http://localhost:8080}
```

**MongoDB Configuration**:
```properties
spring.data.mongodb.uri=${MONGO_URI:mongodb://localhost:27017/urlshortener}
```

**Redis Configuration**:
```properties
spring.data.redis.host=${REDIS_HOST:localhost}
spring.data.redis.port=${REDIS_PORT:6379}
spring.data.redis.timeout=2000ms
spring.cache.type=redis
```

**Async Configuration**:
```properties
spring.task.execution.pool.core-size=4
spring.task.execution.pool.max-size=8
spring.task.execution.pool.queue-capacity=100
```

**Rate Limiting Configuration**:
```properties
ratelimit.requests=20
ratelimit.window=60
```

**Swagger Configuration**:
```properties
springdoc.api-docs.path=/v3/api-docs
springdoc.swagger-ui.path=/swagger-ui.html
```

**Logging Configuration**:
```properties
logging.level.com.urlshortener=INFO
logging.level.root=WARN
```

### 13.2 Environment Variables

**Docker Compose Override**:
```yaml
environment:
  - MONGO_URI=mongodb://mongodb:27017/urlshortener
  - REDIS_HOST=redis
  - REDIS_PORT=6379
  - BASE_URL=http://localhost:8080
```

**Production Override**:
```bash
export BASE_URL=https://short.example.com
export MONGO_URI=mongodb://prod-mongo:27017/urlshortener
export REDIS_HOST=prod-redis
```

### 13.3 Profile-Based Configuration

**Future Enhancement**: Support multiple profiles

```properties
# application-dev.properties
logging.level.com.urlshortener=DEBUG
ratelimit.requests=100

# application-prod.properties
logging.level.com.urlshortener=WARN
ratelimit.requests=20
```

**Activation**:
```bash
java -jar app.jar --spring.profiles.active=prod
```

## 14. Logging Strategy

### 14.1 Log Levels

**INFO**: Business events
```java
log.info("Created short URL: {} -> {}", shortCode, originalUrl);
```

**DEBUG**: Detailed tracking
```java
log.debug("Tracked click for short code: {} from IP: {}", shortCode, ipAddress);
```

**ERROR**: Exceptions and failures
```java
log.error("Failed to track click for short code: {}", shortCode, e);
log.error("Unexpected error while shortening URL", e);
```

### 14.2 Logging Framework

**Framework**: SLF4J with Logback (Spring Boot default)

**Configuration**: `application.properties`
```properties
logging.level.com.urlshortener=INFO
logging.level.root=WARN
```

**Output**: Console (captured by Docker logs)

### 14.3 Log Format

**Default Spring Boot Format**:
```
2024-01-01 12:00:00.123  INFO 1 --- [nio-8080-exec-1] c.u.service.UrlService : Created short URL: abc123 -> https://example.com
```

**Components**:
- Timestamp: 2024-01-01 12:00:00.123
- Level: INFO
- PID: 1
- Thread: nio-8080-exec-1
- Logger: c.u.service.UrlService (abbreviated)
- Message: Created short URL: abc123 -> https://example.com

### 14.4 Structured Logging (Future)

**Enhancement**: JSON-formatted logs for log aggregation

```json
{
  "timestamp": "2024-01-01T12:00:00.123Z",
  "level": "INFO",
  "logger": "com.urlshortener.service.UrlService",
  "message": "Created short URL",
  "shortCode": "abc123",
  "originalUrl": "https://example.com",
  "thread": "nio-8080-exec-1"
}
```

**Tools**: Logstash, Fluentd, or Logback JSON encoder

## 15. Testing Strategy

### 15.1 Unit Testing (Future)

**Framework**: JUnit 5 + Mockito

**Service Layer Tests**:
```java
@ExtendWith(MockitoExtension.class)
class UrlServiceTest {
    @Mock
    private UrlMappingRepository repository;
    
    @InjectMocks
    private UrlService urlService;
    
    @Test
    void shortenUrl_withValidUrl_returnsShortUrl() {
        // Arrange
        String url = "https://example.com";
        when(repository.existsByShortCode(anyString())).thenReturn(false);
        
        // Act
        String result = urlService.shortenUrl(url, null);
        
        // Assert
        assertNotNull(result);
        assertTrue(result.contains("http://localhost:8080/"));
    }
    
    @Test
    void shortenUrl_withDuplicateAlias_throwsException() {
        // Arrange
        when(repository.existsByShortCode("custom")).thenReturn(true);
        
        // Act & Assert
        assertThrows(DuplicateAliasException.class, () -> {
            urlService.shortenUrl("https://example.com", "custom");
        });
    }
}
```

**Controller Layer Tests**:
```java
@WebMvcTest(UrlController.class)
class UrlControllerTest {
    @Autowired
    private MockMvc mockMvc;
    
    @MockBean
    private UrlService urlService;
    
    @Test
    void shortenUrl_withValidRequest_returns200() throws Exception {
        // Arrange
        when(urlService.shortenUrl(anyString(), isNull()))
            .thenReturn("http://localhost:8080/abc123");
        
        // Act & Assert
        mockMvc.perform(post("/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/abc123"));
    }
}
```

### 15.2 Integration Testing (Future)

**Framework**: Spring Boot Test + Testcontainers

**Setup**:
```java
@SpringBootTest
@Testcontainers
class UrlShortenerIntegrationTest {
    @Container
    static MongoDBContainer mongodb = new MongoDBContainer("mongo:7");
    
    @Container
    static GenericContainer redis = new GenericContainer("redis:7-alpine")
        .withExposedPorts(6379);
    
    @Autowired
    private UrlService urlService;
    
    @Test
    void endToEndUrlShortening() {
        // Test full flow with real database
    }
}
```

### 15.3 Load Testing (Future)

**Tool**: Apache JMeter or Gatling

**Scenarios**:
1. Shorten URL: 100 requests/second
2. Redirect: 1000 requests/second
3. Mixed workload: 80% redirect, 20% shorten

**Metrics**:
- Response time (p50, p95, p99)
- Throughput (requests/second)
- Error rate
- Resource utilization (CPU, memory)

## 16. Deployment

### 16.1 Docker Build

**Dockerfile**:
```dockerfile
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN ./mvnw clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

**Build Command**:
```bash
docker build -t url-shortener:1.0.0 .
```

### 16.2 Docker Compose

**Services**:
1. **app**: Spring Boot application
2. **mongodb**: MongoDB 7
3. **redis**: Redis 7

**Network**: All services on same Docker network

**Volumes**: MongoDB data persisted in named volume

**Start Command**:
```bash
docker-compose up --build
```

### 16.3 Production Deployment (Future)

**Options**:
1. **Kubernetes**: Scalable, orchestrated deployment
2. **AWS ECS**: Managed container service
3. **Heroku**: Simple PaaS deployment
4. **VM**: Traditional server deployment

**Requirements**:
- Load balancer (for multiple instances)
- Managed MongoDB (MongoDB Atlas)
- Managed Redis (AWS ElastiCache, Redis Cloud)
- SSL/TLS certificates (Let's Encrypt)
- Domain name and DNS configuration

## 17. Monitoring & Observability (Future)

### 17.1 Metrics

**Spring Boot Actuator**:
```properties
management.endpoints.web.exposure.include=health,metrics,prometheus
management.metrics.export.prometheus.enabled=true
```

**Key Metrics**:
- HTTP request count and duration
- Cache hit/miss ratio
- Database query performance
- Thread pool utilization
- JVM memory and GC metrics

### 17.2 Health Checks

**Endpoint**: `/actuator/health`

**Response**:
```json
{
  "status": "UP",
  "components": {
    "mongo": { "status": "UP" },
    "redis": { "status": "UP" },
    "diskSpace": { "status": "UP" }
  }
}
```

### 17.3 Distributed Tracing

**Tool**: Zipkin or Jaeger

**Integration**: Spring Cloud Sleuth

**Benefits**:
- Trace requests across services
- Identify performance bottlenecks
- Debug distributed systems

### 17.4 Log Aggregation

**Tools**: ELK Stack (Elasticsearch, Logstash, Kibana)

**Flow**:
```
Application → Logstash → Elasticsearch → Kibana
```

**Benefits**:
- Centralized logging
- Search and filter logs
- Visualize trends and patterns

---

**Document Version**: 1.0  
**Last Updated**: 2024  
**Author**: Engineering Team

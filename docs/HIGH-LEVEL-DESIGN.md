# High-Level Design (HLD) - URL Shortener Application

## 1. System Overview

The URL Shortener is a production-ready web application that converts long URLs into short, shareable links. Built with Spring Boot 3.x, it provides a RESTful API with a responsive web interface, featuring click tracking, rate limiting, and caching capabilities.

### 1.1 Key Features
- **URL Shortening**: Generate short codes (6 characters, Base62 encoding)
- **Custom Aliases**: User-defined short codes (4-20 alphanumeric characters)
- **Click Tracking**: Asynchronous tracking of clicks with IP addresses
- **Rate Limiting**: Redis-based sliding window (20 requests/minute per IP)
- **Caching**: Redis caching with 1-hour TTL for improved performance
- **API Documentation**: OpenAPI/Swagger integration
- **Responsive UI**: Vanilla JavaScript frontend

## 2. Architecture Overview

### 2.1 Architecture Style
**Layered Architecture** with the following layers:
- **Presentation Layer**: REST Controllers + Static Web UI
- **Business Logic Layer**: Service classes
- **Data Access Layer**: Spring Data repositories
- **Cross-Cutting Concerns**: Security, Caching, Rate Limiting, Async Processing

### 2.2 High-Level Component Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                        Client Layer                          │
│  ┌──────────────────┐         ┌──────────────────┐         │
│  │   Web Browser    │         │   API Clients    │         │
│  │  (HTML/CSS/JS)   │         │  (REST/Swagger)  │         │
│  └──────────────────┘         └──────────────────┘         │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                   Presentation Layer                         │
│  ┌──────────────────────────────────────────────────────┐  │
│  │           UrlController (REST API)                    │  │
│  │  - POST /shorten                                      │  │
│  │  - GET /{shortCode}                                   │  │
│  │  - GET /info                                          │  │
│  └──────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│              Cross-Cutting Concerns Layer                    │
│  ┌──────────────┐  ┌──────────────┐  ┌─────────────────┐  │
│  │ Rate Limiter │  │   Security   │  │  Cache Manager  │  │
│  │ (Interceptor)│  │   (CORS)     │  │    (Redis)      │  │
│  └──────────────┘  └──────────────┘  └─────────────────┘  │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                   Business Logic Layer                       │
│  ┌──────────────────┐         ┌──────────────────────────┐ │
│  │   UrlService     │         │  ClickTrackingService    │ │
│  │  - shortenUrl()  │         │  - trackClick() @Async   │ │
│  │  - getOriginal() │         │                          │ │
│  │  - increment()   │         │                          │ │
│  └──────────────────┘         └──────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                   Data Access Layer                          │
│  ┌──────────────────────┐    ┌──────────────────────────┐  │
│  │ UrlMappingRepository │    │ ClickEventRepository     │  │
│  │  (Spring Data)       │    │  (Spring Data)           │  │
│  └──────────────────────┘    └──────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                    Data Storage Layer                        │
│  ┌──────────────────┐         ┌──────────────────────────┐ │
│  │    MongoDB       │         │       Redis              │ │
│  │  - url_mappings  │         │  - Cache (1hr TTL)       │ │
│  │  - click_events  │         │  - Rate Limit Counters   │ │
│  └──────────────────┘         └──────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

## 3. Technology Stack

### 3.1 Backend Technologies
| Component | Technology | Version | Purpose |
|-----------|-----------|---------|---------|
| Language | Java | 17 | Core programming language |
| Framework | Spring Boot | 3.2.0 | Application framework |
| Web | Spring Web MVC | 3.2.0 | REST API development |
| Security | Spring Security | 3.2.0 | CORS configuration |
| Data Access | Spring Data MongoDB | 3.2.0 | MongoDB integration |
| Caching | Spring Data Redis | 3.2.0 | Redis integration |
| Async | Spring Async | 3.2.0 | Asynchronous processing |
| Documentation | Springdoc OpenAPI | 2.2.0 | API documentation |
| Build Tool | Maven | 3.6+ | Dependency management |

### 3.2 Database & Cache
| Component | Technology | Version | Purpose |
|-----------|-----------|---------|---------|
| Primary DB | MongoDB | 7.0 | Document storage |
| Cache/Rate Limit | Redis | 7.0 | In-memory data store |

### 3.3 Frontend Technologies
| Component | Technology | Purpose |
|-----------|-----------|---------|
| Markup | HTML5 | Structure |
| Styling | CSS3 | Presentation |
| Scripting | Vanilla JavaScript | Interactivity |

### 3.4 DevOps & Deployment
| Component | Technology | Purpose |
|-----------|-----------|---------|
| Containerization | Docker | Application packaging |
| Orchestration | Docker Compose | Multi-container setup |

## 4. System Components

### 4.1 Core Components

#### 4.1.1 URL Controller
- **Responsibility**: Handle HTTP requests and responses
- **Endpoints**:
  - `POST /shorten`: Create short URL
  - `GET /{shortCode}`: Redirect to original URL
  - `GET /info`: System information
- **Error Handling**: Comprehensive exception handling with appropriate HTTP status codes

#### 4.1.2 URL Service
- **Responsibility**: Core business logic for URL shortening
- **Key Functions**:
  - Generate unique 6-character Base62 short codes
  - Validate URLs and aliases
  - Handle custom alias creation
  - Increment click counts asynchronously
- **Algorithm**: Secure random Base62 encoding with collision detection

#### 4.1.3 Click Tracking Service
- **Responsibility**: Track URL access events
- **Features**:
  - Asynchronous click recording
  - IP address tracking
  - Timestamp recording
- **Performance**: Non-blocking operations to avoid latency

### 4.2 Infrastructure Components

#### 4.2.1 Rate Limiter (Interceptor)
- **Algorithm**: Sliding Window using Redis Sorted Sets
- **Configuration**: 20 requests per 60 seconds per IP
- **Scope**: Applied to `/shorten` endpoint only
- **Response**: HTTP 429 when limit exceeded

#### 4.2.2 Cache Manager
- **Technology**: Redis with Spring Cache abstraction
- **TTL**: 1 hour for URL lookups
- **Cache Key Pattern**: `urls:{shortCode}`
- **Eviction**: Time-based expiration

#### 4.2.3 Security Configuration
- **CORS**: Configured for localhost origins
- **CSRF**: Disabled (stateless API)
- **Authentication**: None (public API)

#### 4.2.4 Async Executor
- **Thread Pool**: 4 core threads, 8 max threads
- **Queue Capacity**: 100 tasks
- **Use Cases**: Click tracking, click count updates

## 5. Data Models

### 5.1 UrlMapping (MongoDB Collection)
```
{
  "_id": "ObjectId",
  "shortCode": "string (unique, indexed)",
  "originalUrl": "string",
  "createdAt": "LocalDateTime",
  "clickCount": "long"
}
```

### 5.2 ClickEvent (MongoDB Collection)
```
{
  "_id": "ObjectId",
  "shortCode": "string",
  "ipAddress": "string",
  "clickedAt": "LocalDateTime"
}
```

### 5.3 Redis Data Structures

#### Cache Entries
```
Key: urls:{shortCode}
Value: originalUrl (string)
TTL: 3600 seconds
```

#### Rate Limit Entries
```
Key: ratelimit:{ipAddress}
Type: Sorted Set
Members: timestamp strings
Scores: timestamp values
TTL: 60 seconds
```

## 6. API Specifications

### 6.1 Shorten URL
```
POST /shorten
Content-Type: application/json

Request:
{
  "url": "https://example.com/long/url",
  "alias": "custom" // optional
}

Success Response (200):
{
  "shortUrl": "http://localhost:8080/custom",
  "originalUrl": "https://example.com/long/url"
}

Error Responses:
- 400: Invalid URL or alias format
- 409: Alias already taken
- 429: Rate limit exceeded
- 503: Could not generate unique code
```

### 6.2 Redirect to Original URL
```
GET /{shortCode}

Success Response (302):
Location: {originalUrl}

Error Responses:
- 400: Invalid short code format
- 404: Short URL not found
```

### 6.3 System Info
```
GET /info

Response (200):
{
  "status": "running",
  "note": "In-memory storage resets on restart"
}
```

## 7. Non-Functional Requirements

### 7.1 Performance
- **Response Time**: < 100ms for cached lookups
- **Throughput**: 1000+ requests/second (with caching)
- **Concurrency**: Thread pool handles 8 concurrent async operations

### 7.2 Scalability
- **Horizontal Scaling**: Stateless design allows multiple instances
- **Database**: MongoDB supports sharding for large datasets
- **Cache**: Redis can be clustered for high availability

### 7.3 Reliability
- **Data Persistence**: MongoDB ensures data durability
- **Async Resilience**: Click tracking failures don't affect redirects
- **Error Handling**: Comprehensive exception handling

### 7.4 Security
- **Input Validation**: URL format, length, and alias validation
- **Rate Limiting**: Prevents abuse and DDoS attacks
- **CORS**: Controlled cross-origin access
- **Secure Random**: Cryptographically secure short code generation

### 7.5 Maintainability
- **Layered Architecture**: Clear separation of concerns
- **Dependency Injection**: Loose coupling via Spring
- **Logging**: SLF4J with configurable levels
- **API Documentation**: Auto-generated Swagger UI

## 8. Deployment Architecture

### 8.1 Docker Compose Setup
```
┌─────────────────────────────────────────────┐
│           Docker Compose Network            │
│                                             │
│  ┌──────────────┐                          │
│  │   App        │                          │
│  │   (Port      │                          │
│  │   8080)      │                          │
│  └──────┬───────┘                          │
│         │                                   │
│         ├──────────┐                        │
│         │          │                        │
│  ┌──────▼──────┐  ┌▼──────────┐           │
│  │  MongoDB    │  │   Redis   │           │
│  │  (Port      │  │   (Port   │           │
│  │  27017)     │  │   6379)   │           │
│  └─────────────┘  └───────────┘           │
│                                             │
└─────────────────────────────────────────────┘
```

### 8.2 Environment Configuration
- **BASE_URL**: Configurable base URL for short links
- **MONGO_URI**: MongoDB connection string
- **REDIS_HOST/PORT**: Redis connection details
- **Rate Limit**: Configurable request limits

## 9. Data Flow Diagrams

### 9.1 URL Shortening Flow
```
User → Frontend → POST /shorten → Rate Limiter → Controller
                                        ↓
                                   UrlService
                                        ↓
                            ┌───────────┴───────────┐
                            │                       │
                      Validate URL          Generate/Validate
                            │                  Short Code
                            │                       │
                            └───────────┬───────────┘
                                        ↓
                                  Save to MongoDB
                                        ↓
                                Return Short URL
```

### 9.2 URL Redirect Flow
```
User → GET /{code} → Controller → UrlService
                                      ↓
                              Check Redis Cache
                                      ↓
                            ┌─────────┴─────────┐
                            │                   │
                        Cache Hit          Cache Miss
                            │                   │
                            │            Query MongoDB
                            │                   │
                            │            Cache Result
                            │                   │
                            └─────────┬─────────┘
                                      ↓
                              Return Original URL
                                      ↓
                            ┌─────────┴─────────┐
                            │                   │
                    Async: Track Click   Async: Increment
                    (ClickTrackingService)  (UrlService)
                            │                   │
                      Save ClickEvent    Update clickCount
                       to MongoDB          in MongoDB
```

### 9.3 Rate Limiting Flow
```
Request → RateLimitInterceptor
              ↓
    Get IP Address (clientIp)
              ↓
    Redis Key: "ratelimit:{ip}"
              ↓
    Remove Expired Entries
    (older than 60 seconds)
              ↓
    Count Current Requests
              ↓
    ┌─────────┴─────────┐
    │                   │
Count >= 20        Count < 20
    │                   │
Return 429         Add Request
    │              to Sorted Set
    │                   │
    │              Set TTL (60s)
    │                   │
    │              Allow Request
    │                   │
    └─────────┬─────────┘
              ↓
        Continue/Reject
```

## 10. Monitoring & Observability

### 10.1 Logging Strategy
- **Framework**: SLF4J with Logback
- **Levels**:
  - INFO: URL creation, redirects
  - DEBUG: Click tracking details
  - ERROR: Exceptions and failures
- **Log Locations**: Console output (Docker logs)

### 10.2 Metrics (Potential)
- Request count per endpoint
- Response time percentiles
- Cache hit/miss ratio
- Rate limit rejections
- Database query performance

### 10.3 Health Checks
- `/info` endpoint for basic health status
- Spring Boot Actuator (can be added)

## 11. Future Enhancements

### 11.1 Functional Enhancements
- URL expiration dates
- Analytics dashboard (click statistics, geographic data)
- QR code generation
- User authentication and URL management
- Bulk URL shortening
- URL preview before redirect

### 11.2 Technical Enhancements
- Distributed tracing (Zipkin/Jaeger)
- Metrics collection (Prometheus)
- API rate limiting per user
- Database connection pooling optimization
- CDN integration for static assets
- Multi-region deployment

### 11.3 Security Enhancements
- Malicious URL detection
- CAPTCHA for abuse prevention
- API key authentication
- URL blacklisting
- HTTPS enforcement

## 12. Assumptions & Constraints

### 12.1 Assumptions
- Single-region deployment
- Moderate traffic (< 10K requests/day)
- No user authentication required
- URLs are publicly accessible
- Short codes don't need to be memorable

### 12.2 Constraints
- 6-character short codes limit: 62^6 = ~56 billion URLs
- Rate limit: 20 requests/minute per IP
- URL length: Maximum 2048 characters
- Alias length: 4-20 alphanumeric characters
- Cache TTL: 1 hour (may cause stale data)

## 13. Glossary

| Term | Definition |
|------|------------|
| Short Code | 6-character Base62 identifier for shortened URL |
| Alias | Custom user-defined short code |
| Base62 | Encoding using a-z, A-Z, 0-9 (62 characters) |
| Sliding Window | Rate limiting algorithm tracking requests in time window |
| TTL | Time To Live - cache expiration duration |
| Async | Asynchronous processing (non-blocking) |
| CORS | Cross-Origin Resource Sharing |
| REST | Representational State Transfer |

---

**Document Version**: 1.0  
**Last Updated**: 2024  
**Author**: System Architecture Team

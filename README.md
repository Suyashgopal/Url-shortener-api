# URL Shortener

A Spring Boot URL shortener API with a minimal vanilla JS frontend.

## Quick Start

```bash
./mvnw spring-boot:run
```

Then open http://localhost:8080

## API

| Method | Path | Description |
|--------|------|-------------|
| POST | `/shorten` | Shorten a URL |
| GET | `/{shortCode}` | Redirect to original URL |
| GET | `/info` | Service status |
| GET | `/swagger-ui.html` | Swagger UI |

### POST /shorten

```json
{ "url": "https://example.com", "alias": "mycode" }
```

Returns:
```json
{ "shortUrl": "http://localhost:8080/mycode", "originalUrl": "https://example.com", "shortCode": "mycode" }
```

## Configuration (application.properties)

| Property | Default | Description |
|----------|---------|-------------|
| `app.base-url` | `http://localhost:8080` | Base URL for short links (override with `BASE_URL` env var) |
| `app.mongodb.enabled` | `false` | Use MongoDB instead of in-memory store |
| `app.redis.enabled` | `false` | Enable Redis cache-aside on GET |
| `app.redis.rate-limiter.enabled` | `false` | Enable Redis sliding window rate limiter (20 req/60s per IP) |

## Docker

```bash
docker-compose up --build
```

To enable MongoDB + Redis persistence, set in `application.properties`:

```properties
app.mongodb.enabled=true
app.redis.enabled=true
app.redis.rate-limiter.enabled=true
```

## Features

- Base62 short code generation (6 chars, a-z A-Z 0-9)
- Collision-safe with up to 10 retries (503 if all fail)
- Custom alias support (409 if taken)
- URL validation (http/https only, max 2048 chars)
- Short code regex validation on redirect
- Optional MongoDB persistence
- Optional Redis cache-aside (1-hour TTL)
- Optional Redis sliding window rate limiter
- Async click tracking to MongoDB (non-blocking)
- CORS for localhost:3000 and localhost:8080
- Swagger UI at /swagger-ui.html

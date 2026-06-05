# URL Shortener API

A production-ready URL shortener REST API built with Spring Boot 3.x, MongoDB, and Redis.

## Features

- **URL Shortening**: Convert long URLs into short, shareable links
- **Custom Aliases**: Create custom short codes (4-20 alphanumeric characters)
- **Click Tracking**: Track clicks and IP addresses asynchronously
- **Rate Limiting**: Redis-based sliding window rate limiter (20 requests per minute)
- **Caching**: Redis caching for improved performance
- **REST API**: Clean RESTful endpoints with OpenAPI/Swagger documentation
- **Responsive Frontend**: Vanilla HTML/CSS/JS frontend
- **Docker Support**: Complete Docker and Docker Compose setup

## Tech Stack

- **Backend**: Java 17, Spring Boot 3.x, Spring Security, Spring Data MongoDB, Spring Data Redis
- **Database**: MongoDB for persistence, Redis for caching and rate limiting
- **Documentation**: Springdoc OpenAPI (Swagger)
- **Frontend**: HTML5, CSS3, Vanilla JavaScript
- **Containerization**: Docker, Docker Compose

## Quick Start

### Using Docker Compose (Recommended)

1. Clone the repository:
```bash
git clone <repository-url>
cd url-shortener
```

2. Build and run with Docker Compose:
```bash
docker-compose up --build
```

3. Access the application:
- Frontend: http://localhost:8080
- API Documentation: http://localhost:8080/swagger-ui.html
- MongoDB: localhost:27017
- Redis: localhost:6379

### Manual Setup

#### Prerequisites
- Java 17+
- Maven 3.6+
- MongoDB 5.0+
- Redis 6.0+

#### Steps

1. Build the application:
```bash
mvn clean package
```

2. Run the application:
```bash
java -jar target/url-shortener-1.0.0.jar
```

3. The application will be available at http://localhost:8080

## API Endpoints

### Shorten URL
```
POST /shorten
Content-Type: application/json

{
  "url": "https://example.com/very/long/url",
  "alias": "my-alias" // optional
}
```

**Response:**
```json
{
  "shortUrl": "http://localhost:8080/my-alias",
  "originalUrl": "https://example.com/very/long/url"
}
```

### Redirect to Original URL
```
GET /{shortCode}
```
Redirects to the original URL with HTTP 302 status.

### Application Info
```
GET /info
```

**Response:**
```json
{
  "status": "running",
  "note": "In-memory storage resets on restart"
}
```

## Error Responses

| Status Code | Error Message |
|-------------|---------------|
| 400 | URL is required |
| 400 | Please enter a valid URL starting with http:// or https:// |
| 400 | URL must not exceed 2048 characters |
| 400 | Alias must be 4-20 alphanumeric characters |
| 400 | Invalid short code format |
| 404 | Short URL not found |
| 409 | Alias already taken |
| 429 | Rate limit exceeded. Try again later. |
| 503 | Could not generate a unique short code. Please try again. |

## Configuration

The application can be configured using environment variables:

| Variable | Default | Description |
|----------|---------|-------------|
| `BASE_URL` | `http://localhost:8080` | Base URL for short URLs |
| `MONGO_URI` | `mongodb://localhost:27017/urlshortener` | MongoDB connection string |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |

## Rate Limiting

- **Rate**: 20 requests per minute per IP address
- **Implementation**: Redis-based sliding window algorithm
- **Scope**: Applied only to the `/shorten` endpoint

## Caching

- **Cache**: Redis with 1-hour TTL
- **Scope**: URL lookups (`/getOriginalUrl`)
- **Key Pattern**: `url:{shortCode}`

## Development

### Project Structure
```
src/main/java/com/urlshortener/
├── UrlShortenerApplication.java    # Main application class
├── controller/
│   └── UrlController.java          # REST endpoints
├── service/
│   ├── UrlService.java            # URL shortening logic
│   └── ClickTrackingService.java  # Click tracking
├── model/
│   ├── UrlMapping.java            # MongoDB document
│   └── ClickEvent.java            # MongoDB document
├── repository/
│   ├── UrlMappingRepository.java  # MongoDB repository
│   └── ClickEventRepository.java  # MongoDB repository
├── config/
│   ├── SecurityConfig.java        # Security configuration
│   ├── SwaggerConfig.java         # OpenAPI configuration
│   ├── RedisConfig.java          # Redis configuration
│   ├── AsyncConfig.java          # Async configuration
│   └── WebMvcConfig.java         # Web MVC configuration
└── interceptor/
    └── RateLimitInterceptor.java  # Rate limiting
```

### Running Tests
```bash
mvn test
```

### Building for Production
```bash
mvn clean package -DskipTests
```

## License

This project is licensed under the MIT License.

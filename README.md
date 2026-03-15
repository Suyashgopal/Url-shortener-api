# URL Shortener API

A production-grade URL shortener REST API built with Spring Boot, featuring JWT authentication, Redis caching, MongoDB persistence, and comprehensive analytics.

## Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Client App   │    │   Swagger UI    │    │   Postman       │
│                 │    │                 │    │                 │
└────────┬────────┘    └────────┬────────┘    └────────┬────────┘
         │                       │                       │
         └───────────────────────┼───────────────────────┘
                                 │
                    ┌────────────▼────────────┐
                    │   Spring Boot App       │
                    │   (Port 8080)           │
                    │                         │
                    │  ┌─────────────────────┐│
                    │  │   Controllers       ││
                    │  │   Services          ││
                    │  │   Security (JWT)    ││
                    │  │   Rate Limiting     ││
                    │  │   Exception Handler ││
                    │  └─────────────────────┘│
                    └────────────┬────────────┘
                                 │
                    ┌────────────▼────────────┐
                    │   Redis Cache           │
                    │   (Port 6379)            │
                    │   - URL redirects       │
                    │   - Rate limiting       │
                    │   - Analytics cache     │
                    └────────────┬────────────┘
                                 │
                    ┌────────────▼────────────┐
                    │   MongoDB               │
                    │   (Port 27017)          │
                    │   - Users               │
                    │   - URL mappings        │
                    │   - Click events        │
                    └─────────────────────────┘
```

## Tech Stack

- **Java 17** - Programming language
- **Spring Boot 3.x** - Application framework
- **Spring Security + JWT** - Authentication and authorization
- **MongoDB** - Primary database
- **Redis** - Caching and rate limiting
- **Docker + Docker Compose** - Containerization
- **Swagger/OpenAPI 3** - API documentation
- **JUnit 5 + Mockito** - Testing framework
- **Maven** - Build tool

## Features

- 🔐 JWT-based authentication with role-based access control
- 🚀 Base62 encoding for compact short URLs
- ⚡ Redis caching for fast URL redirects
- 🛡️ Rate limiting on redirect endpoints
- 📊 Comprehensive click analytics
- 🔄 Async click event processing
- 🎯 Custom alias support
- ⏰ URL expiration
- 📱 RESTful API design
- 📖 Swagger documentation

## Prerequisites

- Java 17+
- Docker and Docker Compose
- Maven (for local development)

## Quick Start

1. **Clone the repository**
   ```bash
   git clone <repository-url>
   cd url-shortener
   ```

2. **Start all services**
   ```bash
   docker-compose up --build
   ```

3. **Access the API**
   - API Base URL: `http://localhost:8080`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - MongoDB: `localhost:27017`
   - Redis: `localhost:6379`

## Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `MONGO_URI` | `mongodb://localhost:27017/urlshortener` | MongoDB connection string |
| `REDIS_HOST` | `localhost` | Redis server host |
| `REDIS_PORT` | `6379` | Redis server port |
| `JWT_SECRET` | `your-256-bit-secret-key-here` | JWT signing secret |
| `BASE_URL` | `http://localhost:8080` | Base URL for short links |

## API Endpoints

### Authentication

#### Register User
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "user@example.com",
    "password": "password123"
  }'
```

#### Login
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "user@example.com",
    "password": "password123"
  }'
```

#### Get Current User
```bash
curl -X GET http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer <jwt-token>"
```

### URL Management

#### Create Short URL
```bash
curl -X POST http://localhost:8080/api/urls/shorten \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <jwt-token>" \
  -d '{
    "originalUrl": "https://www.example.com/very/long/url",
    "customAlias": "mylink",
    "expiryDays": 7
  }'
```

#### Get User URLs
```bash
curl -X GET "http://localhost:8080/api/urls?page=0&size=10&active=true" \
  -H "Authorization: Bearer <jwt-token>"
```

#### Get URL Details
```bash
curl -X GET http://localhost:8080/api/urls/abc123 \
  -H "Authorization: Bearer <jwt-token>"
```

#### Delete URL
```bash
curl -X DELETE http://localhost:8080/api/urls/abc123 \
  -H "Authorization: Bearer <jwt-token>"
```

#### Deactivate URL
```bash
curl -X PATCH http://localhost:8080/api/urls/abc123/deactivate \
  -H "Authorization: Bearer <jwt-token>"
```

### Public Redirect

#### Redirect to Original URL
```bash
curl -I http://localhost:8080/r/abc123
```

### Admin Endpoints (Requires ADMIN role)

#### Get All URLs
```bash
curl -X GET "http://localhost:8080/api/admin/urls?page=0&size=20" \
  -H "Authorization: Bearer <admin-jwt-token>"
```

#### Get Platform Statistics
```bash
curl -X GET http://localhost:8080/api/admin/stats \
  -H "Authorization: Bearer <admin-jwt-token>"
```

## Caching Strategy

The application uses Redis with a **cache-aside pattern**:

1. **URL Redirect Cache**
   - Key: `url:{shortCode}`
   - Value: `originalUrl`
   - TTL: 1 hour
   - Populated on first redirect request

2. **Analytics Cache**
   - Key: `analytics:{shortCode}`
   - Value: `clickCount`
   - TTL: 5 minutes
   - Used for serving cached click counts

3. **Rate Limiting Cache**
   - Key: `ratelimit:{ipAddress}`
   - Value: Request count
   - TTL: 60 seconds (sliding window)
   - Limit: 20 requests per minute per IP

## Rate Limiting

- **Scope**: Per IP address on `/r/**` endpoints
- **Limit**: 20 requests per 60 seconds
- **Response**: HTTP 429 with retry-after header
- **Implementation**: Redis-based token bucket algorithm

## Base62 Encoding

The application uses Base62 encoding for generating compact short codes:

- **Charset**: `0-9a-zA-Z` (62 characters)
- **Length**: 6 characters (57 billion possible combinations)
- **Collision Handling**: Automatic regeneration with max 5 retries
- **Custom Aliases**: 3-20 characters, alphanumeric + hyphens

## Error Handling

All API errors return a consistent JSON format:

```json
{
  "timestamp": "2024-01-01T00:00:00Z",
  "status": 404,
  "error": "Short URL not found",
  "message": "Short URL not found: abc123",
  "path": "/r/abc123"
}
```

### HTTP Status Codes

- `200` - Success
- `201` - Created
- `204` - No Content
- `400` - Bad Request
- `401` - Unauthorized
- `403` - Forbidden
- `404` - Not Found
- `409` - Conflict
- `410` - Gone (URL expired)
- `429` - Too Many Requests
- `500` - Internal Server Error

## Development

### Running Tests
```bash
mvn test
```

### Building the Application
```bash
mvn clean package
```

### Running Locally (without Docker)
```bash
# Start MongoDB and Redis locally
mvn spring-boot:run
```

## Security Considerations

- JWT tokens expire after 24 hours
- Passwords are hashed using BCrypt
- Rate limiting prevents abuse
- Input validation on all endpoints
- HTTPS recommended for production
- Environment variables for sensitive data

## Monitoring and Analytics

The application tracks:
- Total URLs created
- Total users registered
- Click counts per URL
- Click timestamps and IP addresses
- User agent information

## License

MIT License - see LICENSE file for details.

## Support

For support and questions, please contact:
- Email: support@urlshortener.com
- GitHub Issues: [Repository Issues]

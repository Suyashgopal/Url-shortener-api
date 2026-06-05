# API Documentation - URL Shortener

## Overview

The URL Shortener API provides RESTful endpoints for creating shortened URLs and redirecting to original URLs. The API is stateless, requires no authentication, and includes rate limiting for abuse prevention.

**Base URL**: `http://localhost:8080`

**API Version**: 1.0.0

**Content Type**: `application/json`

**OpenAPI/Swagger UI**: `http://localhost:8080/swagger-ui.html`

## Table of Contents

1. [Authentication](#authentication)
2. [Rate Limiting](#rate-limiting)
3. [Error Handling](#error-handling)
4. [Endpoints](#endpoints)
   - [POST /shorten](#post-shorten)
   - [GET /{shortCode}](#get-shortcode)
   - [GET /info](#get-info)
5. [Examples](#examples)
6. [Error Codes](#error-codes)

---

## Authentication

**Status**: Not required

The API is publicly accessible and does not require authentication. All endpoints can be accessed without API keys or tokens.

---

## Rate Limiting

**Algorithm**: Sliding Window (Redis-based)

**Limits**:
- **Endpoint**: `/shorten` only
- **Rate**: 20 requests per 60 seconds
- **Scope**: Per IP address

**Headers** (not currently implemented):
```
X-RateLimit-Limit: 20
X-RateLimit-Remaining: 15
X-RateLimit-Reset: 1704067260
```

**Rate Limit Exceeded Response**:
```http
HTTP/1.1 429 Too Many Requests
Content-Type: application/json

{
  "error": "Rate limit exceeded. Try again later."
}
```

---

## Error Handling

### Error Response Format

All errors follow a consistent JSON format:

```json
{
  "error": "Error message describing what went wrong"
}
```

### HTTP Status Codes

| Code | Status | Description |
|------|--------|-------------|
| 200 | OK | Request successful |
| 302 | Found | Redirect to original URL |
| 400 | Bad Request | Invalid request parameters |
| 404 | Not Found | Resource not found |
| 409 | Conflict | Resource conflict (duplicate alias) |
| 429 | Too Many Requests | Rate limit exceeded |
| 500 | Internal Server Error | Server error |
| 503 | Service Unavailable | Service temporarily unavailable |

---

## Endpoints

### POST /shorten

Create a shortened URL from a long URL.

#### Request

**Method**: `POST`

**URL**: `/shorten`

**Headers**:
```
Content-Type: application/json
```

**Body Parameters**:

| Parameter | Type | Required | Description | Constraints |
|-----------|------|----------|-------------|-------------|
| url | string | Yes | The long URL to shorten | Must start with http:// or https://, max 2048 characters |
| alias | string | No | Custom short code | 4-20 alphanumeric characters, must be unique |

**Request Body Example**:
```json
{
  "url": "https://www.example.com/very/long/url/path?query=params",
  "alias": "mylink"
}
```

#### Response

**Success Response** (200 OK):

```json
{
  "shortUrl": "http://localhost:8080/mylink",
  "originalUrl": "https://www.example.com/very/long/url/path?query=params"
}
```

**Response Fields**:

| Field | Type | Description |
|-------|------|-------------|
| shortUrl | string | The complete shortened URL |
| originalUrl | string | The original URL (trimmed) |

#### Error Responses

**400 Bad Request** - Missing URL:
```json
{
  "error": "URL is required"
}
```

**400 Bad Request** - Invalid URL format:
```json
{
  "error": "Please enter a valid URL starting with http:// or https://"
}
```

**400 Bad Request** - URL too long:
```json
{
  "error": "URL must not exceed 2048 characters"
}
```

**400 Bad Request** - Invalid alias format:
```json
{
  "error": "Alias must be 4-20 alphanumeric characters"
}
```

**409 Conflict** - Alias already taken:
```json
{
  "error": "Alias already taken"
}
```

**429 Too Many Requests** - Rate limit exceeded:
```json
{
  "error": "Rate limit exceeded. Try again later."
}
```

**503 Service Unavailable** - Cannot generate unique code:
```json
{
  "error": "Could not generate a unique short code. Please try again."
}
```

#### cURL Example

```bash
# With custom alias
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://www.example.com/long/url",
    "alias": "mylink"
  }'

# Without alias (auto-generated)
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://www.example.com/long/url"
  }'
```

---

### GET /{shortCode}

Redirect to the original URL associated with the short code.

#### Request

**Method**: `GET`

**URL**: `/{shortCode}`

**Path Parameters**:

| Parameter | Type | Required | Description | Constraints |
|-----------|------|----------|-------------|-------------|
| shortCode | string | Yes | The short code to resolve | 4-20 alphanumeric characters |

**Headers**: None required

#### Response

**Success Response** (302 Found):

```http
HTTP/1.1 302 Found
Location: https://www.example.com/original/url
```

The browser will automatically follow the redirect to the original URL.

**Response Headers**:

| Header | Value | Description |
|--------|-------|-------------|
| Location | Original URL | The URL to redirect to |

#### Error Responses

**400 Bad Request** - Invalid short code format:
```json
{
  "error": "Invalid short code format"
}
```

**404 Not Found** - Short code doesn't exist:
```json
{
  "error": "Short URL not found"
}
```

#### Side Effects

When a short URL is accessed:
1. The click is tracked asynchronously (IP address and timestamp)
2. The click count is incremented asynchronously
3. These operations do not block the redirect

#### cURL Example

```bash
# Follow redirect
curl -L http://localhost:8080/mylink

# Don't follow redirect (see 302 response)
curl -i http://localhost:8080/mylink
```

#### Browser Example

Simply navigate to the short URL in any browser:
```
http://localhost:8080/mylink
```

---

### GET /info

Get system information and status.

#### Request

**Method**: `GET`

**URL**: `/info`

**Headers**: None required

**Parameters**: None

#### Response

**Success Response** (200 OK):

```json
{
  "status": "running",
  "note": "In-memory storage resets on restart"
}
```

**Response Fields**:

| Field | Type | Description |
|-------|------|-------------|
| status | string | Current system status |
| note | string | Additional information |

#### cURL Example

```bash
curl http://localhost:8080/info
```

---

## Examples

### Example 1: Create Short URL with Auto-Generated Code

**Request**:
```bash
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://github.com/spring-projects/spring-boot"
  }'
```

**Response**:
```json
{
  "shortUrl": "http://localhost:8080/aB3xY9",
  "originalUrl": "https://github.com/spring-projects/spring-boot"
}
```

### Example 2: Create Short URL with Custom Alias

**Request**:
```bash
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://spring.io/projects/spring-boot",
    "alias": "springboot"
  }'
```

**Response**:
```json
{
  "shortUrl": "http://localhost:8080/springboot",
  "originalUrl": "https://spring.io/projects/spring-boot"
}
```

### Example 3: Access Short URL

**Request**:
```bash
curl -L http://localhost:8080/springboot
```

**Response**:
```
(Redirects to https://spring.io/projects/spring-boot)
```

### Example 4: Duplicate Alias Error

**Request**:
```bash
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://example.com",
    "alias": "springboot"
  }'
```

**Response** (409 Conflict):
```json
{
  "error": "Alias already taken"
}
```

### Example 5: Invalid URL Error

**Request**:
```bash
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "not-a-valid-url"
  }'
```

**Response** (400 Bad Request):
```json
{
  "error": "Please enter a valid URL starting with http:// or https://"
}
```

### Example 6: Rate Limit Exceeded

**Request** (21st request within 60 seconds):
```bash
curl -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://example.com"
  }'
```

**Response** (429 Too Many Requests):
```json
{
  "error": "Rate limit exceeded. Try again later."
}
```

---

## Error Codes

### Complete Error Reference

| HTTP Code | Error Message | Cause | Solution |
|-----------|---------------|-------|----------|
| 400 | URL is required | Missing or empty URL field | Provide a valid URL in the request body |
| 400 | Please enter a valid URL starting with http:// or https:// | Invalid URL format or protocol | Ensure URL starts with http:// or https:// |
| 400 | URL must not exceed 2048 characters | URL too long | Shorten the URL or use a different URL |
| 400 | Alias must be 4-20 alphanumeric characters | Invalid alias format | Use only letters and numbers, 4-20 characters |
| 400 | Invalid short code format | Invalid short code in path | Use only alphanumeric characters, 4-20 length |
| 404 | Short URL not found | Short code doesn't exist | Verify the short code is correct |
| 409 | Alias already taken | Duplicate custom alias | Choose a different alias |
| 429 | Rate limit exceeded. Try again later. | Too many requests | Wait 60 seconds before retrying |
| 500 | Internal server error | Unexpected server error | Contact support or retry later |
| 503 | Could not generate a unique short code. Please try again. | Collision after 10 retries | Retry the request |

---

## Validation Rules

### URL Validation

1. **Required**: URL must not be null or empty
2. **Format**: Must be a valid URL (parseable)
3. **Protocol**: Must start with `http://` or `https://`
4. **Length**: Maximum 2048 characters
5. **Trimming**: Leading/trailing whitespace is removed

**Valid Examples**:
```
https://example.com
http://example.com/path?query=value
https://subdomain.example.com:8080/path
```

**Invalid Examples**:
```
example.com                    (missing protocol)
ftp://example.com              (wrong protocol)
https://                       (incomplete URL)
javascript:alert('xss')        (wrong protocol)
```

### Alias Validation

1. **Optional**: Can be null or empty (auto-generates)
2. **Format**: Must match regex `[a-zA-Z0-9]{4,20}`
3. **Characters**: Only letters (a-z, A-Z) and numbers (0-9)
4. **Length**: Minimum 4, maximum 20 characters
5. **Uniqueness**: Must not already exist in database
6. **Case-Sensitive**: "MyLink" and "mylink" are different

**Valid Examples**:
```
mylink
MyLink123
test
a1b2c3d4
```

**Invalid Examples**:
```
my-link                (contains hyphen)
my_link                (contains underscore)
my link                (contains space)
abc                    (too short, < 4 chars)
abcdefghijklmnopqrstuvwxyz  (too long, > 20 chars)
```

### Short Code Validation

1. **Format**: Must match regex `[a-zA-Z0-9]{4,20}`
2. **Characters**: Only letters and numbers
3. **Length**: 4-20 characters
4. **Case-Sensitive**: "AbC123" and "abc123" are different

---

## Performance Characteristics

### Response Times

| Endpoint | Scenario | Typical Response Time |
|----------|----------|----------------------|
| POST /shorten | First time | 20-50ms |
| POST /shorten | With rate limiting | 22-52ms |
| GET /{shortCode} | Cache hit | 1-3ms |
| GET /{shortCode} | Cache miss | 10-30ms |
| GET /info | Always | <1ms |

### Caching

- **Cache**: Redis with 1-hour TTL
- **Scope**: GET /{shortCode} responses only
- **Hit Ratio**: 60-80% (typical workload)
- **Invalidation**: Time-based (1 hour)

### Async Operations

The following operations are performed asynchronously (non-blocking):

1. **Click Tracking**: Recording click events with IP and timestamp
2. **Click Count**: Incrementing the click counter

These operations do not affect redirect latency.

---

## Integration Guide

### JavaScript/Fetch

```javascript
// Shorten URL
async function shortenUrl(url, alias = null) {
  const response = await fetch('http://localhost:8080/shorten', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ url, alias })
  });
  
  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.error);
  }
  
  return await response.json();
}

// Usage
try {
  const result = await shortenUrl('https://example.com', 'mylink');
  console.log('Short URL:', result.shortUrl);
} catch (error) {
  console.error('Error:', error.message);
}
```

### Python/Requests

```python
import requests

def shorten_url(url, alias=None):
    payload = {'url': url}
    if alias:
        payload['alias'] = alias
    
    response = requests.post(
        'http://localhost:8080/shorten',
        json=payload
    )
    
    if response.status_code == 200:
        return response.json()
    else:
        raise Exception(response.json()['error'])

# Usage
try:
    result = shorten_url('https://example.com', 'mylink')
    print(f"Short URL: {result['shortUrl']}")
except Exception as e:
    print(f"Error: {e}")
```

### Java/RestTemplate

```java
RestTemplate restTemplate = new RestTemplate();

Map<String, String> request = new HashMap<>();
request.put("url", "https://example.com");
request.put("alias", "mylink");

try {
    ResponseEntity<Map> response = restTemplate.postForEntity(
        "http://localhost:8080/shorten",
        request,
        Map.class
    );
    
    Map<String, String> result = response.getBody();
    System.out.println("Short URL: " + result.get("shortUrl"));
} catch (HttpClientErrorException e) {
    System.err.println("Error: " + e.getResponseBodyAsString());
}
```

---

## OpenAPI/Swagger

### Access Swagger UI

**URL**: `http://localhost:8080/swagger-ui.html`

The Swagger UI provides:
- Interactive API documentation
- Try-it-out functionality for all endpoints
- Request/response examples
- Schema definitions

### OpenAPI JSON

**URL**: `http://localhost:8080/v3/api-docs`

Download the OpenAPI specification in JSON format for:
- Code generation (client libraries)
- API testing tools
- Documentation generation

---

## Best Practices

### 1. Error Handling

Always handle errors gracefully:

```javascript
try {
  const result = await shortenUrl(url);
  // Success
} catch (error) {
  if (error.message.includes('Rate limit')) {
    // Wait and retry
  } else if (error.message.includes('Alias already taken')) {
    // Try different alias
  } else {
    // Generic error handling
  }
}
```

### 2. Rate Limiting

Implement client-side rate limiting:

```javascript
const rateLimiter = {
  requests: [],
  maxRequests: 20,
  windowMs: 60000,
  
  canMakeRequest() {
    const now = Date.now();
    this.requests = this.requests.filter(t => now - t < this.windowMs);
    return this.requests.length < this.maxRequests;
  },
  
  recordRequest() {
    this.requests.push(Date.now());
  }
};
```

### 3. Validation

Validate input before sending requests:

```javascript
function isValidUrl(url) {
  try {
    const parsed = new URL(url);
    return parsed.protocol === 'http:' || parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

function isValidAlias(alias) {
  return /^[a-zA-Z0-9]{4,20}$/.test(alias);
}
```

### 4. Retry Logic

Implement exponential backoff for retries:

```javascript
async function shortenUrlWithRetry(url, alias, maxRetries = 3) {
  for (let i = 0; i < maxRetries; i++) {
    try {
      return await shortenUrl(url, alias);
    } catch (error) {
      if (i === maxRetries - 1) throw error;
      await new Promise(resolve => setTimeout(resolve, 1000 * Math.pow(2, i)));
    }
  }
}
```

---

**Document Version**: 1.0  
**Last Updated**: 2024  
**Contact**: API Support Team

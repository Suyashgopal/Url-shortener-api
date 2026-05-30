# URL Shortener

A small Spring Boot URL shortener with in-memory storage and a static web UI.

## What It Does

- Creates short links for valid `http` and `https` URLs.
- Redirects short links through `/r/{code}`.
- Serves the UI from the Spring Boot app at `http://localhost:8080`.
- Stores links in memory, so links reset when the app restarts.

## Run Locally

```bash
mvn spring-boot:run
```

Open `http://localhost:8080`.

If you do not have Maven installed, Docker can build and run the app:

```bash
docker compose up --build
```

## API

Create a short URL:

```bash
curl -X POST http://localhost:8080/api/shorten \
  -H "Content-Type: application/json" \
  -d "{\"url\":\"https://example.com\"}"
```

Example response:

```json
{
  "shortUrl": "http://localhost:8080/r/abc123",
  "originalUrl": "https://example.com"
}
```

Redirect:

```bash
curl -I http://localhost:8080/r/abc123
```

## Configuration

| Variable | Default | Description |
| --- | --- | --- |
| `PORT` | `8080` | Server port |
| `APP_BASE_URL` | `http://localhost:${PORT}` | Base URL used when generating short links |

## Build And Test

```bash
mvn test
mvn package
```

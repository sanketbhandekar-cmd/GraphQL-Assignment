# graphql-auth

Basic Spring Boot + GraphQL backend with login authentication and in-memory caching.

## Stack

- Java 21
- Spring Boot 4.2.1 (Web MVC + Spring for GraphQL)
- Maven Wrapper (`./mvnw`)
- Spring Cache (`ConcurrentMapCacheManager`)

## Running the app

```bash
./mvnw spring-boot:run
```

The server starts on `http://localhost:8080`.
GraphiQL UI is enabled at `http://localhost:8080/graphiql`.

## Demo users

Users are stored in memory in `AuthService.java`:

| Username | Password   |
|----------|------------|
| `admin`  | `admin123` |
| `user`   | `user123`  |

Passwords are hashed with SHA-256. Tokens are generated with `UUID.randomUUID()` and kept in a `ConcurrentHashMap`.

## How auth works

- `AuthInterceptor` reads the `Authorization: Bearer <token>` header on incoming `/graphql` requests and puts `username` in the GraphQL context if the token is valid.
- `login` is public and returns a token for valid credentials, or an `UNAUTHORIZED` error otherwise.
- `profile`, `secretMessage` and `cacheStats` check for `username` in the context and return an `UNAUTHORIZED` error if the token is missing or invalid.

## Example queries

Login (mutation):

```graphql
mutation {
  login(username: "admin", password: "admin123") {
    token
    username
  }
}
```

Pass the returned token in the request headers:

```json
{
  "Authorization": "Bearer <token>"
}
```

Fetch profile and secret message:

```graphql
query {
  profile {
    username
    message
    dbCallNumber
    fetchedAt
  }
  secretMessage
}
```

Check cache stats:

```graphql
query {
  cacheStats {
    totalRequests
    dbCalls
    cacheHits
  }
}
```

## Caching check (1,000 requests)

`ProfileService.getProfile(username)` simulates a slow DB call (`Thread.sleep(1500)`) and is cached with `@Cacheable(value = "profiles", key = "#username", sync = true)`.

Running 1,000 sequential `profile` requests for `admin` gave:

```text
Request #1 (DB):    1527.3 ms | dbCallNumber=1 | fetchedAt=2026-12-22T11:08:17.772628Z
Request #2 (Cache): 3.5 ms | dbCallNumber=1 | fetchedAt=2026-12-22T11:08:17.772628Z
Request #1000:      1.7 ms | dbCallNumber=1 | fetchedAt=2026-12-22T11:08:17.772628Z

Avg time for requests 2..1000: 1.65 ms
Unique fetchedAt timestamps across 1,000 calls: 1 (expected: 1)
Unique dbCallNumber values across 1,000 calls:  {1} (expected: {1})
Server cacheStats: {'totalRequests': 1000, 'dbCalls': 1, 'cacheHits': 999}
```

The server log also prints `>>> HITTING DB for user=admin (DB call #1)` only once.

To re-run the check while the app is running:

```bash
python3 - << 'EOF'
import json, time, urllib.request

URL = "http://localhost:8080/graphql"

def gql(query, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(
        URL,
        data=json.dumps({"query": query}).encode(),
        headers=headers,
    )
    t0 = time.perf_counter()
    with urllib.request.urlopen(req) as resp:
        body = json.loads(resp.read().decode())
    return body, (time.perf_counter() - t0) * 1000

token = gql('mutation { login(username: "admin", password: "admin123") { token } }')[0]["data"]["login"]["token"]
query = "query { profile { username message dbCallNumber fetchedAt } }"

times, timestamps, db_numbers = [], set(), set()
for i in range(1, 1001):
    res, ms = gql(query, token)
    p = res["data"]["profile"]
    times.append(ms)
    timestamps.add(p["fetchedAt"])
    db_numbers.add(p["dbCallNumber"])
    if i in (1, 2, 1000):
        print(f"Request #{i}: {ms:.1f} ms | dbCallNumber={p['dbCallNumber']} | fetchedAt={p['fetchedAt']}")

print(f"Avg (2..1000): {sum(times[1:]) / len(times[1:]):.2f} ms")
print(f"Unique fetchedAt: {len(timestamps)}, Unique dbCallNumber: {db_numbers}")
print("cacheStats:", gql("query { cacheStats { totalRequests dbCalls cacheHits } }", token)[0]["data"]["cacheStats"])
EOF
```

## Notes

This is meant as a small demo project, not for production use:
- Users, tokens and cached profiles are all kept in memory and reset on restart.
- Passwords use plain SHA-256 instead of BCrypt/Argon2.
- Tokens don't expire and there is no logout/registration endpoint yet.
- `ConcurrentMapCacheManager` has no TTL or size limit (swap in Caffeine or Redis if needed).
- GraphiQL should be turned off outside local dev.

# Emerging Infrastructure Project Maturity Assessment for Adoption Decisions

Enter a GitHub repository. The system collects data through the GitHub REST API, applies
rule-based scoring (0-100), and returns a classification, an adoption recommendation,
risks and charts. It also compares star popularity with the health score.

**Stack:** React 18 + Chart.js · Spring Boot 3.5 (Java 17+) · MySQL 8 (or H2 for a quick run)

## 1. Install
| Tool | Version | Check |
|---|---|---|
| Java JDK | 17 or newer | `java -version` |
| Maven | 3.6.3 or newer | `mvn -version` |
| Node.js | 20 LTS or newer | `node -v` |
| MySQL | 8 (optional for the quick run) | |

The first run needs internet access to download libraries.

## 2. GitHub token (strongly recommended)
Without a token GitHub allows only 60 requests/hour and 10 searches/minute. That is only a few
analyses, and the issue trend covers 3 months. With a token you get 5,000 requests/hour and 6 months.

GitHub > Settings > Developer settings > Personal access tokens > Fine-grained tokens >
Generate (access to public repositories is enough). Set it in the **same terminal** that starts the backend:

    Windows CMD:         set GITHUB_TOKEN=your_token
    Windows PowerShell:  $env:GITHUB_TOKEN="your_token"
    macOS / Linux:       export GITHUB_TOKEN=your_token

Never commit the token or put it in the frontend.

## 3. Start the backend (terminal 1)

### Option A: quick run, no MySQL
    cd backend
    mvn spring-boot:run -Dspring-boot.run.profiles=h2

In PowerShell, quote the option: `mvn spring-boot:run "-Dspring-boot.run.profiles=h2"`

### Option B: MySQL
Make sure MySQL is running. The database `maturity_db` and its table are created automatically.
The default user/password is `root` / `root`. To change it, set `DB_USER` and `DB_PASSWORD`
(same syntax as the token above). Then:

    cd backend
    mvn spring-boot:run

If you have Docker instead of a MySQL installation, first run `docker compose up -d` in the project folder.
If port 3306 is already in use, use your installed MySQL.

Wait for the `Started MaturityApplication` message.

## 4. Start the frontend (terminal 2)
    cd frontend
    npm install
    npm run dev

Open **http://localhost:5173**.

## 5. Run the tests
    cd backend
    mvn test

These test the scoring rules and URL parsing with synthetic data (no network or database needed),
including "a popular single-maintainer project cannot be Highly Mature" and
"an archived project with 90,000 stars is not recommended".

## REST API
| Method | Path | Purpose |
|---|---|---|
| POST | `/api/analyze` with `{"url":"helm/helm"}` | Analyze and save |
| GET | `/api/history` | Latest 100 analyses |
| GET | `/api/history/{id}` | Stored full report |
| DELETE | `/api/history/{id}` | Delete an entry |

The API has no login. It is meant to run on your own machine; add authentication before hosting it publicly.

## Structure
    backend/src/main/java/com/maturity/
      github/       GitHub REST client, URL parser
      scoring/      ScoringEngine (all rules)
      service/      analysis workflow
      persistence/  MySQL entity and repository
      web/          REST controller, error handling
      model/        data records
    frontend/src/   dashboard and Chart.js charts
    docs/SCORING.md method and limitations

## Troubleshooting
| Problem | Fix |
|---|---|
| `mvn` not recognized | Install Maven and add its `bin` folder to PATH, or open `backend` in IntelliJ IDEA and run `MaturityApplication` (for H2 set the active profile to `h2`) |
| MySQL "Access denied" | Set `DB_USER` / `DB_PASSWORD`, or use option A |
| "Communications link failure" | MySQL is not running; start it or use option A |
| "GitHub rate limit reached" | Set `GITHUB_TOKEN`; searches reset after about a minute, other requests within an hour |
| "Cannot reach the backend" or HTTP 500 on every action | Check terminal 1 is running without errors |
| Port 8080 in use | Change `server.port` and the proxy target in `frontend/vite.config.js` |
| Commit chart shows only recent weeks | GitHub was still computing statistics; analyze again later |

## Future work
ML-based prediction, security vulnerability scanning, side-by-side comparison and
longitudinal trend analysis. (Only a simple score history per repository exists today.)

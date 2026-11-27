package com.maturity.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maturity.model.RepoData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Collects repository facts through the GitHub REST API. */
@Component
public class GitHubClient {

    private static final int CONTRIBUTOR_PAGES = 5;
    private static final int COMMIT_PAGES = 10;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String token;

    public GitHubClient(ObjectMapper mapper,
                        @Value("${github.api-url}") String baseUrl,
                        @Value("${github.token:}") String token) {
        this.mapper = mapper;
        this.baseUrl = baseUrl;
        this.token = token == null ? "" : token.trim();
    }

    public boolean hasToken() {
        return !token.isEmpty();
    }

    public RepoData fetch(String owner, String name) {
        List<String> warnings = new ArrayList<>();
        Instant now = Instant.now();

        JsonNode repo = get("/repos/" + owner + "/" + name).body();
        // Use the canonical name (handles renamed or transferred repositories).
        String fullName = repo.path("full_name").asText(owner + "/" + name);
        String path = "/repos/" + fullName;

        // Contributors (all-time)
        List<RepoData.Contributor> contributors = new ArrayList<>();
        boolean contributorsTruncated = false;
        for (int page = 1; page <= CONTRIBUTOR_PAGES; page++) {
            Response r = get(path + "/contributors?per_page=100&page=" + page);
            for (JsonNode c : r.body()) {
                String login = c.path("login").asText("");
                if (!isBot(login, c.path("type").asText(""))) {
                    contributors.add(new RepoData.Contributor(login, c.path("contributions").asInt()));
                }
            }
            if (!r.hasNext()) break;
            if (page == CONTRIBUTOR_PAGES) contributorsTruncated = true;
        }

        // Latest commit (may be older than the 90-day window)
        Instant lastCommit = null;
        JsonNode latest = get(path + "/commits?per_page=1").body();
        if (latest.size() > 0) lastCommit = commitDate(latest.get(0));

        // Commits in the last 90 days
        String since = now.minus(90, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
        Map<String, Integer> authors = new HashMap<>();
        List<Instant> commitDates = new ArrayList<>();
        boolean commitsTruncated = false;
        int commitCount = 0;
        for (int page = 1; page <= COMMIT_PAGES; page++) {
            Response r = get(path + "/commits?per_page=100&page=" + page + "&since=" + since);
            for (JsonNode c : r.body()) {
                commitCount++;
                Instant date = commitDate(c);
                if (date != null) commitDates.add(date);
                if (c.path("parents").size() > 1) continue; // merge commits do not show who wrote code
                String login = c.path("author").path("login").asText("");
                String type = c.path("author").path("type").asText("");
                String key = !login.isEmpty() ? login : c.path("commit").path("author").path("name").asText("unknown");
                if (!isBot(key, type)) authors.merge(key, 1, Integer::sum);
            }
            if (!r.hasNext()) break;
            if (page == COMMIT_PAGES) commitsTruncated = true;
        }
        if (commitsTruncated) warnings.add("More than 1,000 commits in 90 days; maintainer share is based on the newest 1,000.");
        List<RepoData.Contributor> recentAuthors = authors.entrySet().stream()
                .map(e -> new RepoData.Contributor(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(RepoData.Contributor::contributions).reversed())
                .toList();

        // Releases (newest 100; drafts and pre-releases ignored)
        Response rel = get(path + "/releases?per_page=100");
        List<RepoData.Release> releases = new ArrayList<>();
        for (JsonNode n : rel.body()) {
            if (n.path("draft").asBoolean() || n.path("prerelease").asBoolean()) continue;
            Instant at = instant(n.path("published_at"));
            if (at != null) releases.add(new RepoData.Release(n.path("tag_name").asText(), at));
        }

        List<RepoData.WeekCount> weekly = weeklyCommits(path, commitDates, commitsTruncated, now, warnings);

        RepoData.IssueStats issues = null;
        try {
            issues = issueStats(fullName, now);
            if (!hasToken()) warnings.add("No GitHub token: issue trend covers 3 months instead of 6.");
        } catch (GitHubException e) {
            warnings.add("Issue statistics unavailable: " + e.getMessage());
        }
        if (contributorsTruncated) warnings.add("Contributor list limited to the first 500 entries.");

        String licenseId = repo.path("license").isObject() ? repo.path("license").path("spdx_id").asText("NOASSERTION") : null;

        return new RepoData(fullName,
                repo.path("description").isNull() ? "" : repo.path("description").asText(""),
                repo.path("html_url").asText(),
                repo.path("language").isNull() ? "" : repo.path("language").asText(""),
                repo.path("stargazers_count").asInt(),
                repo.path("forks_count").asInt(),
                repo.path("subscribers_count").asInt(),
                repo.path("archived").asBoolean(),
                repo.path("disabled").asBoolean(),
                licenseId,
                instant(repo.path("created_at")),
                lastCommit,
                contributors, contributorsTruncated,
                recentAuthors, commitCount, commitsTruncated,
                weekly, releases, rel.hasNext(), issues, warnings);
    }

    /** 52 weeks from the statistics API; falls back to the 90-day commit list. */
    private List<RepoData.WeekCount> weeklyCommits(String path, List<Instant> dates, boolean truncated,
                                                   Instant now, List<String> warnings) {
        try {
            for (int attempt = 0; attempt < 3; attempt++) {
                Response r = get(path + "/stats/commit_activity");
                if (r.status() == 200 && r.body().isArray() && r.body().size() > 0) {
                    List<RepoData.WeekCount> out = new ArrayList<>();
                    for (JsonNode w : r.body()) {
                        LocalDate day = Instant.ofEpochSecond(w.path("week").asLong()).atZone(ZoneOffset.UTC).toLocalDate();
                        out.add(new RepoData.WeekCount(day.toString(), w.path("total").asInt()));
                    }
                    return out;
                }
                if (r.status() != 202) break; // 202 = GitHub is still computing
                Thread.sleep(2000);
            }
        } catch (GitHubException e) {
            // optional data: fall through to the fallback
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        warnings.add("52-week statistics not ready; the commit chart shows recent weeks only. Re-run later for the full year.");
        TreeMap<LocalDate, Integer> weeks = new TreeMap<>();
        Instant start = truncated
                ? dates.stream().min(Comparator.naturalOrder()).orElse(now)
                : now.minus(90, ChronoUnit.DAYS);
        for (LocalDate d = weekStart(start); !d.isAfter(weekStart(now)); d = d.plusWeeks(1)) weeks.put(d, 0);
        for (Instant i : dates) weeks.computeIfPresent(weekStart(i), (k, v) -> v + 1);
        return weeks.entrySet().stream().map(e -> new RepoData.WeekCount(e.getKey().toString(), e.getValue())).toList();
    }

    private static LocalDate weekStart(Instant i) {
        return i.atZone(ZoneOffset.UTC).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
    }

    /**
     * Uses the search API, which (unlike /issues) excludes pull requests.
     * Search is limited to 10 requests/minute without a token and 30 with one.
     */
    private RepoData.IssueStats issueStats(String fullName, Instant now) {
        int months = hasToken() ? 6 : 3;
        String base = "repo:" + fullName + " is:issue";
        int open = searchCount(base + " is:open");

        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();
        YearMonth current = YearMonth.from(today);
        List<RepoData.MonthCount> monthly = new ArrayList<>();
        // Complete months only, so a part month never looks like a drop.
        for (int i = months; i >= 1; i--) {
            YearMonth m = current.minusMonths(i);
            String range = m.atDay(1) + ".." + m.atEndOfMonth();
            monthly.add(new RepoData.MonthCount(m.toString(),
                    searchCount(base + " created:" + range),
                    searchCount(base + " closed:" + range)));
        }

        JsonNode closed = search(base + " is:closed closed:>=" + today.minusDays(180), 100).path("items");
        List<Double> days = new ArrayList<>();
        for (JsonNode n : closed) {
            Instant c = instant(n.path("created_at"));
            Instant x = instant(n.path("closed_at"));
            if (c != null && x != null) days.add(Duration.between(c, x).toSeconds() / 86400.0);
        }
        Collections.sort(days);
        Double median = days.isEmpty() ? null
                : (days.get((days.size() - 1) / 2) + days.get(days.size() / 2)) / 2;
        return new RepoData.IssueStats(open, monthly, median);
    }

    private int searchCount(String query) {
        return search(query, 1).path("total_count").asInt();
    }

    private JsonNode search(String query, int perPage) {
        return get("/search/issues?per_page=" + perPage + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)).body();
    }

    private record Response(int status, JsonNode body, boolean hasNext) {}

    private Response get(String path) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "maturity-assessment");
        if (hasToken()) b.header("Authorization", "Bearer " + token);
        try {
            HttpResponse<String> r = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
            int s = r.statusCode();
            if (s == 200) {
                boolean next = r.headers().firstValue("link").map(l -> l.contains("rel=\"next\"")).orElse(false);
                return new Response(s, mapper.readTree(r.body()), next);
            }
            // 202: statistics pending. 204 / 409: empty repository.
            if (s == 202 || s == 204 || s == 409) return new Response(s, mapper.createArrayNode(), false);
            if (s == 401) throw new GitHubException(401, "GitHub rejected the token. Check GITHUB_TOKEN.");
            if (s == 404) throw new GitHubException(404, "Repository not found. Check the URL; private repositories need a token with access.");
            boolean limited = s == 429 || r.headers().firstValue("x-ratelimit-remaining").map("0"::equals).orElse(false)
                    || r.body().toLowerCase(Locale.ROOT).contains("rate limit");
            if (limited) {
                throw new GitHubException(429, "GitHub rate limit reached. "
                        + (hasToken() ? "Wait a minute and retry." : "Set GITHUB_TOKEN, or wait and retry."));
            }
            throw new GitHubException(502, "GitHub API returned HTTP " + s);
        } catch (IOException e) {
            throw new GitHubException(502, "Could not reach GitHub: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GitHubException(502, "Request to GitHub was interrupted");
        }
    }

    private static boolean isBot(String login, String type) {
        String l = login.toLowerCase(Locale.ROOT);
        return "Bot".equals(type) || l.endsWith("[bot]") || l.endsWith("-bot") || l.endsWith("-robot");
    }

    private static Instant commitDate(JsonNode commit) {
        return instant(commit.path("commit").path("committer").path("date"));
    }

    private static Instant instant(JsonNode n) {
        return n == null || !n.isTextual() ? null : Instant.parse(n.asText());
    }
}

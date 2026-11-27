package com.maturity.scoring;

import com.maturity.github.RepoUrlParser;
import com.maturity.model.RepoData;
import com.maturity.model.Report;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Uses synthetic repositories, so no network or database is needed. */
class ScoringEngineTest {

    private final ScoringEngine engine = new ScoringEngine();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    private Instant ago(int days) {
        return now.minus(Duration.ofDays(days));
    }

    private List<RepoData.Contributor> people(int count, int each) {
        List<RepoData.Contributor> list = new ArrayList<>();
        for (int i = 0; i < count; i++) list.add(new RepoData.Contributor("dev" + i, each));
        return list;
    }

    private RepoData repo(int stars, List<RepoData.Contributor> all, List<RepoData.Contributor> recent,
                          int commits, int lastCommitDays, boolean archived, String license,
                          RepoData.IssueStats issues) {
        List<RepoData.Release> releases = new ArrayList<>();
        for (int i = 0; i < 12; i++) releases.add(new RepoData.Release("v1." + i, ago(10 + i * 30)));
        return new RepoData("test/repo", "", "", "Go", stars, stars / 5, 10, archived, false, license,
                ago(2000), ago(lastCommitDays), all, false, recent, commits, false,
                List.of(), releases, false, issues, List.of());
    }

    private RepoData.IssueStats healthyIssues() {
        return new RepoData.IssueStats(20, List.of(new RepoData.MonthCount("2025-12", 50, 52)), 5.0);
    }

    @Test
    void healthyProjectIsHighlyMature() {
        Report r = engine.evaluate(repo(30000, people(300, 10), people(40, 8), 320, 1, false, "Apache-2.0", healthyIssues()), now);
        assertEquals(100, r.score());
        assertEquals("Highly Mature", r.classification());
    }

    @Test
    void popularSingleMaintainerProjectCannotBeHighlyMature() {
        List<RepoData.Contributor> solo = new ArrayList<>(people(250, 1));
        solo.add(new RepoData.Contributor("hero", 5000));
        List<RepoData.Contributor> recent = List.of(new RepoData.Contributor("hero", 300), new RepoData.Contributor("x", 5));
        Report r = engine.evaluate(repo(80000, solo, recent, 305, 1, false, "MIT", healthyIssues()), now);
        assertTrue(r.score() <= 74);
        assertNotEquals("Highly Mature", r.classification());
        assertTrue(r.risks().stream().anyMatch(s -> s.contains("Single-maintainer")));
    }

    @Test
    void archivedProjectIsNotRecommendedHoweverManyStars() {
        Report r = engine.evaluate(repo(90000, people(300, 10), people(40, 8), 320, 1, true, "MIT", healthyIssues()), now);
        assertEquals(30, r.score());
        assertEquals("Not recommended", r.recommendation());
        assertTrue(r.popularity().verdict().startsWith("Popularity overstates"));
    }

    @Test
    void missingLicenseCapsScore() {
        Report r = engine.evaluate(repo(5000, people(300, 10), people(40, 8), 320, 1, false, null, healthyIssues()), now);
        assertEquals(49, r.score());
    }

    @Test
    void staleProjectIsCapped() {
        Report r = engine.evaluate(repo(5000, people(300, 10), List.of(), 0, 500, false, "MIT", healthyIssues()), now);
        assertTrue(r.score() <= 40);
    }

    @Test
    void missingIssueDataIsRescaledNotPenalised() {
        Report r = engine.evaluate(repo(30000, people(300, 10), people(40, 8), 320, 1, false, "Apache-2.0", null), now);
        assertEquals(100, r.score());
        assertTrue(r.summary().contains("partial"));
    }

    @Test
    void starsAloneDoNotMakeAProjectMature() {
        RepoData d = new RepoData("test/hype", "", "", "Go", 100000, 8000, 10, false, false, "MIT",
                ago(900), ago(200), people(1, 100), false, List.of(), 0, false,
                List.of(), List.of(), false, null, List.of());
        Report r = engine.evaluate(d, now);
        assertEquals("Immature", r.classification());
    }

    @Test
    void busFactorCountsPeopleCoveringHalfTheWork() {
        assertEquals(1, ScoringEngine.busFactor(List.of(new RepoData.Contributor("a", 60), new RepoData.Contributor("b", 40))));
        assertEquals(5, ScoringEngine.busFactor(people(10, 10)));
        assertEquals(0, ScoringEngine.busFactor(List.of()));
    }

    @Test
    void parsesRepositoryAddresses() {
        for (String s : List.of("https://github.com/helm/helm", "github.com/helm/helm/", "helm/helm",
                "https://github.com/helm/helm.git", "git@github.com:helm/helm.git", "https://github.com/helm/helm/tree/main")) {
            assertEquals(new RepoUrlParser.RepoId("helm", "helm"), RepoUrlParser.parse(s), s);
        }
        assertThrows(IllegalArgumentException.class, () -> RepoUrlParser.parse("https://gitlab.com/a/b"));
        assertThrows(IllegalArgumentException.class, () -> RepoUrlParser.parse("hello"));
    }
}

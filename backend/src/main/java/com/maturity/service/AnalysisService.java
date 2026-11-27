package com.maturity.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maturity.github.GitHubClient;
import com.maturity.github.RepoUrlParser;
import com.maturity.model.RepoData;
import com.maturity.model.Report;
import com.maturity.persistence.AnalysisRecord;
import com.maturity.persistence.AnalysisRecordRepository;
import com.maturity.scoring.ScoringEngine;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class AnalysisService {

    private final GitHubClient gitHub;
    private final AnalysisRecordRepository records;
    private final ObjectMapper mapper;
    private final ScoringEngine engine = new ScoringEngine();

    public AnalysisService(GitHubClient gitHub, AnalysisRecordRepository records, ObjectMapper mapper) {
        this.gitHub = gitHub;
        this.records = records;
        this.mapper = mapper;
    }

    public record HistoryItem(Long id, String repoName, int score, String classification,
                              String recommendation, int stars, int forks, Instant analyzedAt) {}

    public Report analyze(String url) {
        RepoUrlParser.RepoId id = RepoUrlParser.parse(url);
        RepoData data = gitHub.fetch(id.owner(), id.name());
        Report report = engine.evaluate(data, Instant.now());
        try {
            records.save(new AnalysisRecord(data.fullName(), report.score(), report.classification(),
                    report.recommendation(), data.stars(), data.forks(), report.analyzedAt(),
                    mapper.writeValueAsString(report)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not save the report", e);
        }
        return report;
    }

    public List<HistoryItem> history() {
        return records.findTop100ByOrderByAnalyzedAtDesc().stream()
                .map(r -> new HistoryItem(r.getId(), r.getRepoName(), r.getScore(), r.getClassification(),
                        r.getRecommendation(), r.getStars(), r.getForks(), r.getAnalyzedAt()))
                .toList();
    }

    /** Returns the stored report JSON. */
    public String storedReport(Long id) {
        return records.findById(id)
                .orElseThrow(() -> new NoSuchElementException("History entry not found"))
                .getReportJson();
    }

    public void delete(Long id) {
        records.deleteById(id);
    }
}

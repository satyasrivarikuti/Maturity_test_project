package com.maturity.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "analysis_history", indexes = @Index(columnList = "repo_name"))
public class AnalysisRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "repo_name", nullable = false, length = 150)
    private String repoName;

    private int score;

    @Column(length = 30)
    private String classification;

    @Column(length = 60)
    private String recommendation;

    private int stars;
    private int forks;

    @Column(name = "analyzed_at", nullable = false)
    private Instant analyzedAt;

    @Lob
    @Column(name = "report_json", nullable = false, length = 4_000_000)
    private String reportJson;

    protected AnalysisRecord() {}

    public AnalysisRecord(String repoName, int score, String classification, String recommendation,
                          int stars, int forks, Instant analyzedAt, String reportJson) {
        this.repoName = repoName;
        this.score = score;
        this.classification = classification;
        this.recommendation = recommendation;
        this.stars = stars;
        this.forks = forks;
        this.analyzedAt = analyzedAt;
        this.reportJson = reportJson;
    }

    public Long getId() { return id; }
    public String getRepoName() { return repoName; }
    public int getScore() { return score; }
    public String getClassification() { return classification; }
    public String getRecommendation() { return recommendation; }
    public int getStars() { return stars; }
    public int getForks() { return forks; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public String getReportJson() { return reportJson; }
}

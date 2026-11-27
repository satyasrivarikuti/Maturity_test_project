package com.maturity.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AnalysisRecordRepository extends JpaRepository<AnalysisRecord, Long> {
    List<AnalysisRecord> findTop100ByOrderByAnalyzedAtDesc();
}

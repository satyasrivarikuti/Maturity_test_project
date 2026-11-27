package com.maturity.web;

import com.maturity.model.Report;
import com.maturity.service.AnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final AnalysisService service;

    public AnalysisController(AnalysisService service) {
        this.service = service;
    }

    public record AnalyzeRequest(String url) {}

    @PostMapping("/analyze")
    public Report analyze(@RequestBody AnalyzeRequest request) {
        return service.analyze(request.url());
    }

    @GetMapping("/history")
    public List<AnalysisService.HistoryItem> history() {
        return service.history();
    }

    @GetMapping(value = "/history/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public String report(@PathVariable("id") Long id) {
        return service.storedReport(id);
    }

    @DeleteMapping("/history/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}

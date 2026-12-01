package app.powerzone.progress;

import app.powerzone.progress.dto.ProgressRequest;
import app.powerzone.progress.dto.ProgressResponse;
import app.powerzone.progress.dto.ProgressSummaryResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import app.powerzone.common.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/progress")
public class ProgressController {

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @PostMapping
    public ResponseEntity<ProgressResponse> register(@Valid @RequestBody ProgressRequest request) {
        ProgressResponse response = progressService.register(SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/progress/" + response.id()))
                .body(response);
    }

    @GetMapping
    public List<ProgressResponse> list(
            @RequestParam(required = false) Long exerciseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return progressService.list(SecurityUtils.currentUserId(), exerciseId, from, to);
    }

    @GetMapping("/summary")
    public List<ProgressSummaryResponse> summary() {
        return progressService.summary(SecurityUtils.currentUserId());
    }

    @GetMapping("/charts")
    public List<ChartPoint> charts(
            @RequestParam(required = false) Long exerciseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return progressService.chart(SecurityUtils.currentUserId(), exerciseId, from, to);
    }

}

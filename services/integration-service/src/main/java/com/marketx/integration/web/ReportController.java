package com.marketx.integration.web;

import com.marketx.common.error.ApiException;
import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import com.marketx.integration.domain.ContractNote;
import com.marketx.integration.domain.EodJobRun;
import com.marketx.integration.repo.ContractNoteRepository;
import com.marketx.integration.repo.EodJobRunRepository;
import org.apache.camel.ProducerTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@RestController
public class ReportController {

    public record FileDto(String name, long sizeBytes, Instant modifiedAt) {}

    public record ContractNoteDto(Long id, LocalDate tradeDate, int tradeCount, BigDecimal buyValue,
                                  BigDecimal sellValue, BigDecimal totalCharges, Instant createdAt) {}

    private final EodJobRunRepository runs;
    private final ContractNoteRepository notes;
    private final ProducerTemplate camel;
    private final Path filesDir;

    public ReportController(EodJobRunRepository runs, ContractNoteRepository notes, ProducerTemplate camel,
                            @Value("${marketx.files-dir}") String filesDir) {
        this.runs = runs;
        this.notes = notes;
        this.camel = camel;
        this.filesDir = Path.of(filesDir);
    }

    // ---------------------------------------------------------------- admin

    @GetMapping("/api/v1/admin/reports/jobs")
    public PageResponse<EodJobRun> jobs(@CurrentUser AuthUser admin,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        admin.requireAdmin();
        return PageResponse.of(runs.findAllByOrderByIdDesc(PageRequest.of(page, Math.min(size, 100))));
    }

    /** Re-runs bhavcopy and contract notes for a date (idempotent: files and rows are overwritten). */
    @PostMapping("/api/v1/admin/reports/eod/run")
    public Map<String, Object> runEod(@CurrentUser AuthUser admin,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        admin.requireAdmin();
        camel.sendBodyAndHeader("direct:eod-run", "", "tradeDate", date.toString());
        return Map.of("tradeDate", date.toString(), "status", "COMPLETED");
    }

    @GetMapping("/api/v1/admin/reports/files/{folder}")
    public List<FileDto> files(@CurrentUser AuthUser admin, @PathVariable String folder) throws IOException {
        admin.requireAdmin();
        Path dir = folder(folder);
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(Files::isRegularFile).map(p -> {
                try {
                    return new FileDto(p.getFileName().toString(), Files.size(p), Files.getLastModifiedTime(p).toInstant());
                } catch (IOException e) {
                    return new FileDto(p.getFileName().toString(), 0, null);
                }
            }).sorted(Comparator.comparing(FileDto::name).reversed()).toList();
        }
    }

    @GetMapping("/api/v1/admin/reports/files/{folder}/{name}")
    public ResponseEntity<Resource> download(@CurrentUser AuthUser admin, @PathVariable String folder,
                                             @PathVariable String name) {
        admin.requireAdmin();
        if (!name.matches("[A-Za-z0-9_.-]+\\.csv")) throw ApiException.badRequest("MALFORMED_REQUEST", "Bad file name");
        return file(folder(folder).resolve(name));
    }

    // ---------------------------------------------------------------- investor

    @GetMapping("/api/v1/reports/contract-notes")
    public List<ContractNoteDto> myNotes(@CurrentUser AuthUser user) {
        return notes.findByUserIdOrderByTradeDateDesc(user.id()).stream()
                .map(n -> new ContractNoteDto(n.getId(), n.getTradeDate(), n.getTradeCount(), n.getBuyValue(),
                        n.getSellValue(), n.getTotalCharges(), n.getCreatedAt())).toList();
    }

    @GetMapping("/api/v1/reports/contract-notes/{id}/download")
    public ResponseEntity<Resource> myNote(@CurrentUser AuthUser user, @PathVariable Long id) {
        ContractNote n = notes.findById(id).filter(x -> x.getUserId().equals(user.id()))
                .orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Contract note not found"));
        return file(Path.of(n.getFilePath()));
    }

    // ---------------------------------------------------------------- helpers

    private Path folder(String folder) {
        return switch (folder) {
            case "bhavcopy" -> filesDir.resolve("bhavcopy");
            case "ipo" -> filesDir.resolve("ipo");
            case "failed" -> filesDir.resolve("inbox").resolve("failed");
            default -> throw ApiException.notFound("NOT_FOUND", "Unknown report folder");
        };
    }

    private ResponseEntity<Resource> file(Path path) {
        if (!Files.isRegularFile(path)) throw ApiException.notFound("NOT_FOUND", "File not found");
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
                .body(new FileSystemResource(path));
    }
}

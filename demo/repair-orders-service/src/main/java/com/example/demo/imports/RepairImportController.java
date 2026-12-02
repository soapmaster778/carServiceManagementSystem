package com.example.demo.imports;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/repair-imports")
public class RepairImportController {
    private final Job job;
    private final JobLauncher launcher;
    private final JobRepository repository;
    private final JdbcTemplate jdbc;
    private final Path directory;

    public RepairImportController(@Qualifier("repairImportJob") Job job,
                                  @Qualifier("repairImportLauncher") JobLauncher launcher,
                                  JobRepository repository, JdbcTemplate jdbc,
                                  @Value("${repair.import.directory:./data/imports}") String directory) {
        this.job = job; this.launcher = launcher; this.repository = repository; this.jdbc = jdbc;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ImportStarted start(@RequestParam("file") MultipartFile file,
                               @RequestParam(defaultValue = "false") boolean rerun) throws Exception {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")
                || !name.toLowerCase(Locale.ROOT).endsWith(".csv") || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected a non-empty CSV file with a safe filename");
        }
        Files.createDirectories(directory);
        Path path = directory.resolve(UUID.randomUUID() + ".csv");
        String hash;
        try (InputStream input = file.getInputStream(); DigestInputStream digest = new DigestInputStream(input, sha256())) {
            Files.copy(digest, path);
            hash = HexFormat.of().formatHex(digest.getMessageDigest().digest());
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(path);
            throw exception;
        }

        boolean reserved = false;
        try {
            try {
                jdbc.update("INSERT INTO imported_files(file_hash, imported_at) VALUES (?, CURRENT_TIMESTAMP)", hash);
                reserved = true;
            } catch (DuplicateKeyException duplicate) {
                if (!rerun) throw new ResponseStatusException(HttpStatus.CONFLICT, "This file has already been imported; set rerun=true to import again");
            }
            var parameters = new JobParametersBuilder().addString("fileHash", hash)
                    .addString("file", path.toString(), false);
            if (rerun) parameters.addString("runId", UUID.randomUUID().toString());
            JobExecution execution = launcher.run(job, parameters.toJobParameters());
            return new ImportStarted(execution.getId());
        } catch (Exception exception) {
            if (reserved) jdbc.update("DELETE FROM imported_files WHERE file_hash = ?", hash);
            Files.deleteIfExists(path);
            throw exception;
        }
    }

    @GetMapping("/{id}")
    public ImportStatus status(@PathVariable long id) {
        JobExecution execution = repository.getJobExecution(id);
        if (execution == null || !"repairImportJob".equals(execution.getJobInstance().getJobName())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Import execution not found");
        }
        long read = 0, write = 0, filter = 0, skip = 0;
        for (var step : execution.getStepExecutions()) {
            read += step.getReadCount(); write += step.getWriteCount();
            filter += step.getFilterCount(); skip += step.getSkipCount();
        }
        return new ImportStatus(id, execution.getStatus().name(), read, write, filter, skip);
    }

    private MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException("SHA-256 unavailable", exception); }
    }

    public record ImportStarted(long executionId) { }
    public record ImportStatus(long executionId, String status, long read, long write, long filter, long skip) { }
}

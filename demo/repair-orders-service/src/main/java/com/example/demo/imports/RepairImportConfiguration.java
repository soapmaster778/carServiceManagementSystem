package com.example.demo.imports;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.listener.SkipListener;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineTokenizer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class RepairImportConfiguration {
    private static final Logger log = LoggerFactory.getLogger(RepairImportConfiguration.class);

    @Bean
    @StepScope
    FlatFileItemReader<RepairImportRow> repairImportReader(@Value("#{jobParameters['file']}") String file) {
        DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer();
        tokenizer.setNames("customerName", "phone", "carBrand", "carModel", "licensePlate", "issueDescription", "status");
        return new FlatFileItemReaderBuilder<RepairImportRow>().name("repairImportReader")
                .resource(new FileSystemResource(file)).linesToSkip(1).encoding("UTF-8")
                .lineMapper((line, lineNumber) -> {
                    var f = tokenizer.tokenize(line);
                    return new RepairImportRow(lineNumber, f.readString(0), f.readString(1), f.readString(2),
                            f.readString(3), f.readString(4), f.readString(5), f.readString(6));
                }).build();
    }

    @Bean
    Step repairImportStep(JobRepository repository, PlatformTransactionManager transactionManager,
                          FlatFileItemReader<RepairImportRow> repairImportReader,
                          RepairImportProcessor processor, RepairImportWriter writer,
                          @Value("${repair.import.chunk-size:50}") int chunkSize,
                          @Value("${repair.import.skip-limit:20}") int skipLimit) {
        SkipListener<RepairImportRow, RepairImportRow> skips = new SkipListener<>() {
            @Override public void onSkipInRead(Throwable error) {
                if (error instanceof FlatFileParseException parse)
                    log.warn("Skipped CSV line {}: {}", parse.getLineNumber(), parse.getMessage());
                else log.warn("Skipped CSV input: {}", error.getMessage());
            }
            @Override public void onSkipInProcess(RepairImportRow row, Throwable error) {
                log.warn("Skipped CSV line {}: {}", row.line(), error.getMessage());
            }
            @Override public void onSkipInWrite(RepairImportRow row, Throwable error) {
                log.warn("Skipped CSV line {}: {}", row.line(), error.getMessage());
            }
        };
        return new StepBuilder("repairImportStep", repository).<RepairImportRow, RepairImportRow>chunk(chunkSize)
                .transactionManager(transactionManager).reader(repairImportReader).processor(processor).writer(writer)
                .faultTolerant().skip(FlatFileParseException.class, InvalidImportRowException.class)
                .skipLimit(skipLimit).skipListener(skips).build();
    }

    @Bean
    Job repairImportJob(JobRepository repository, Step repairImportStep) {
        JobExecutionListener identity = new JobExecutionListener() {
            @Override public void beforeJob(JobExecution execution) {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated("batch:repair-import", null, List.of()));
                SecurityContextHolder.setContext(context);
            }
            @Override public void afterJob(JobExecution execution) { SecurityContextHolder.clearContext(); }
        };
        return new JobBuilder("repairImportJob", repository).listener(identity).start(repairImportStep).build();
    }

    @Bean
    ThreadPoolTaskExecutor repairImportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1); executor.setMaxPoolSize(1); executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("repair-import-");
        return executor;
    }

    @Bean
    JobLauncher repairImportLauncher(JobRepository repository, @Qualifier("repairImportExecutor") ThreadPoolTaskExecutor executor) throws Exception {
        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(repository); launcher.setTaskExecutor(executor); launcher.afterPropertiesSet();
        return launcher;
    }
}

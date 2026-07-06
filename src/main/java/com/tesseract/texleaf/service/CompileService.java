package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.payload.response.CompileResponse;
import com.tesseract.texleaf.payload.response.CompileResponse.CompileErrorDetail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compiles a project's root .tex file with the configured engine (Tectonic by default).
 * One compile at a time per project; output goes to <project>/.texleaf/.
 */
@Slf4j
@Service
public class CompileService {

    private static final Pattern TEX_ERROR = Pattern.compile("^(?:error: )?(.+?\\.tex):(\\d+):\\s*(.+)$");

    private final StorageService storage;
    private final String engine;
    private final long timeoutSeconds;
    private final ConcurrentHashMap<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public CompileService(StorageService storage,
                          @Value("${app.latex.engine}") String engine,
                          @Value("${app.latex.timeout-seconds}") long timeoutSeconds) {
        this.storage = storage;
        this.engine = Path.of(engine).toAbsolutePath().normalize().toString();
        this.timeoutSeconds = timeoutSeconds;
    }

    public CompileResponse compile(Project project) {
        ReentrantLock lock = locks.computeIfAbsent(project.getId(), id -> new ReentrantLock());
        if (!lock.tryLock()) throw TexleafException.compileInProgress();
        try {
            return doCompile(project);
        } finally {
            lock.unlock();
        }
    }

    private CompileResponse doCompile(Project project) {
        Path dir = storage.projectDir(project.getId());
        Path mainFile = dir.resolve(project.getRootFile()).normalize();
        if (!mainFile.startsWith(dir) || !Files.isRegularFile(mainFile)) {
            throw TexleafException.rootFileNotFound(project.getRootFile());
        }
        Path outDir = storage.outputDir(project.getId());
        try {
            Files.createDirectories(outDir);

            ProcessBuilder pb = new ProcessBuilder(
                    engine, "--keep-logs", "--outdir", outDir.toString(), mainFile.toString());
            pb.directory(dir.toFile());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            // drain output on another thread so a full pipe buffer can't deadlock waitFor
            CompletableFuture<String> outputFuture = CompletableFuture.supplyAsync(() -> {
                try (var in = process.getInputStream()) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    return "(failed to read compiler output: " + e.getMessage() + ")";
                }
            });
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new CompileResponse(false, "Compilation timed out after " + timeoutSeconds + "s",
                        List.of(), pdfExists(project));
            }
            String output = outputFuture.join();
            boolean success = process.exitValue() == 0;
            if (!success) {
                log.info("Compile failed for project {}: exit {}", project.getId(), process.exitValue());
            }
            return new CompileResponse(success, output, parseErrors(output), pdfExists(project));
        } catch (IOException e) {
            return new CompileResponse(false,
                    "Failed to run LaTeX engine '" + engine + "': " + e.getMessage()
                    + "\nInstall Tectonic or point app.latex.engine at a pdflatex-compatible binary.",
                    List.of(), pdfExists(project));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TexleafException(com.tesseract.texleaf.constant.ErrorCodes.INTERNAL_ERROR,
                    "Compile interrupted", org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public Path pdfPath(Project project) {
        String base = project.getRootFile().replaceFirst("\\.tex$", "");
        int slash = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        if (slash >= 0) base = base.substring(slash + 1);
        return storage.outputDir(project.getId()).resolve(base + ".pdf");
    }

    public boolean pdfExists(Project project) {
        return Files.isRegularFile(pdfPath(project));
    }

    private List<CompileErrorDetail> parseErrors(String output) {
        List<CompileErrorDetail> errors = new ArrayList<>();
        for (String line : output.split("\n")) {
            Matcher m = TEX_ERROR.matcher(line.strip());
            if (m.matches()) {
                try {
                    errors.add(new CompileErrorDetail(m.group(1), Integer.parseInt(m.group(2)), m.group(3)));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return errors;
    }
}

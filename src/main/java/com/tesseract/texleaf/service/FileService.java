package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.payload.response.FileResponses.FileNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class FileService {

    private final StorageService storage;

    public List<FileNode> tree(Long projectId) {
        Path root = storage.projectDir(projectId);
        return children(root, root);
    }

    private List<FileNode> children(Path root, Path dir) {
        try (Stream<Path> stream = Files.list(dir)) {
            List<FileNode> nodes = new ArrayList<>();
            for (Path path : stream.sorted(Comparator
                    .comparing((Path p) -> !Files.isDirectory(p))
                    .thenComparing(p -> p.getFileName().toString().toLowerCase())).toList()) {
                String name = path.getFileName().toString();
                if (name.equals(".git") || name.equals(StorageService.OUTPUT_DIR)) continue;
                String rel = root.relativize(path).toString();
                if (Files.isDirectory(path)) {
                    nodes.add(new FileNode(name, rel, "folder", children(root, path)));
                } else {
                    nodes.add(new FileNode(name, rel, "file", null));
                }
            }
            return nodes;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String read(Long projectId, String path) {
        Path file = storage.resolve(projectId, path);
        if (!Files.isRegularFile(file)) throw TexleafException.fileNotFound(path);
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new TexleafException(
                    com.tesseract.texleaf.constant.ErrorCodes.NOT_TEXT_FILE,
                    "Not a text file: " + path,
                    org.springframework.http.HttpStatus.BAD_REQUEST);
        }
    }

    public byte[] readBytes(Long projectId, String path) {
        Path file = storage.resolve(projectId, path);
        if (!Files.isRegularFile(file)) throw TexleafException.fileNotFound(path);
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void write(Long projectId, String path, String content) {
        Path file = storage.resolve(projectId, path);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content == null ? "" : content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void writeBytes(Long projectId, String path, byte[] content) {
        Path file = storage.resolve(projectId, path);
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void create(Long projectId, String path, boolean folder) {
        Path target = storage.resolve(projectId, path);
        if (Files.exists(target)) throw TexleafException.fileExists(path);
        try {
            if (folder) {
                Files.createDirectories(target);
            } else {
                Files.createDirectories(target.getParent());
                Files.createFile(target);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void delete(Long projectId, String path) {
        Path target = storage.resolve(projectId, path);
        if (!Files.exists(target)) throw TexleafException.fileNotFound(path);
        try (Stream<Path> stream = Files.walk(target)) {
            for (Path p : stream.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void rename(Long projectId, String from, String to) {
        Path source = storage.resolve(projectId, from);
        Path target = storage.resolve(projectId, to);
        if (!Files.exists(source)) throw TexleafException.fileNotFound(from);
        if (Files.exists(target)) throw TexleafException.fileExists(to);
        try {
            Files.createDirectories(target.getParent());
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

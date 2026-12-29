package com.ayri.core;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/files")
public class FileController {

	@PostMapping("/search")
    public ResponseEntity<Map<String,Object>> searchFiles(@RequestBody Map<String, String> payload) {
        String rootDir = payload.getOrDefault("directory", System.getProperty("user.home"));
        String query = payload.getOrDefault("query", "").trim().toLowerCase();
        List<String> matches = new ArrayList<>();

        Path start = resolveDirectory(rootDir);
        System.out.println("SEARCH REQUEST -> rawDir: " + rootDir + " | resolved: " + start + " | query: " + query);

        if (!Files.exists(start) || !Files.isDirectory(start)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Directory not found: " + start));
        }

        try {
            Files.walkFileTree(start, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    String name = dir.getFileName() != null ? dir.getFileName().toString().toLowerCase() : "";
                    if (name.equals("appdata")
                            || name.equals("application data")
                            || name.equals("local settings")
                            || name.startsWith("$")) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    if (!query.isEmpty() && name.contains(query)) {
                        matches.add(dir.toAbsolutePath().toString());
                        if (matches.size() >= 20) {
                            return FileVisitResult.TERMINATE;
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String fileName = file.getFileName() != null ? file.getFileName().toString().toLowerCase() : "";
                    if (!query.isEmpty() && fileName.contains(query)) {
                        matches.add(file.toAbsolutePath().toString());
                    }
                    return matches.size() >= 20 ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error searching files: " + e.getMessage()));
        }

        System.out.println("SEARCH MATCHES (" + matches.size() + "): " + matches);
        return ResponseEntity.ok(Map.of("matches", matches, "count", matches.size()));
    }

    private Path resolveDirectory(String directory) {
        String userHome = System.getProperty("user.home");
        if (directory == null || directory.isBlank()) {
            return Paths.get(userHome);
        }

        String cleaned = directory.trim().replace("/", "\\");
        String lower = cleaned.toLowerCase();

        if (lower.contains("desktop")) {
            Path oneDriveDesktop = Paths.get(userHome, "OneDrive", "Desktop");
            return Files.exists(oneDriveDesktop) ? oneDriveDesktop : Paths.get(userHome, "Desktop");
        } else if (lower.contains("download")) {
            return Paths.get(userHome, "Downloads");
        } else if (lower.contains("document")) {
            Path oneDriveDocs = Paths.get(userHome, "OneDrive", "Documents");
            return Files.exists(oneDriveDocs) ? oneDriveDocs : Paths.get(userHome, "Documents");
        } else if (lower.equals("home") || lower.equals("~") || lower.equals("user") || lower.contains("users\\anand")) {
            return Paths.get(userHome);
        }

        return Paths.get(cleaned);
    }

    @PostMapping("/read")
    public ResponseEntity<Map<String,String>> readFile(@RequestBody Map<String, String> payload) {
        String filePath = payload.getOrDefault("path", "");
        try {
            Path path = Paths.get(filePath);
            if (!Files.exists(path) || Files.isDirectory(path)) {
                return ResponseEntity.badRequest().body(Map.of("error", "File not found: " + filePath));
            }
            String content = Files.readString(path);
            if (content.length() > 8000) {
                content = content.substring(0, 8000) + "\n...[truncated]";
            }
            return ResponseEntity.ok(Map.of("path", filePath, "content", content));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/write")
    public ResponseEntity<Map<String,String>> writeFile(@RequestBody Map<String, String> payload) {
        String filePath = payload.getOrDefault("path", "");
        String content = payload.getOrDefault("content", "");
        try {
            Path path = Paths.get(filePath);
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, content);
            return ResponseEntity.ok(Map.of("result", "Saved file to " + filePath));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
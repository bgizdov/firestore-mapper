package io.github.bgizdov.firestore.mapper.examples;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that every Java block in README.md and docs/*.md is a verbatim copy of a tagged region
 * of a file in this module. Markdown side: {@code <!-- snippet: File.java#name -->} directly above a
 * fenced {@code java} block. Java side: {@code // tag::name[]} ... {@code // end::name[]}.
 */
class DocsSnippetsTest {

    private static final Pattern MARKER = Pattern.compile("^\\s*<!--\\s*snippet:\\s*(\\S+?)#(\\S+?)\\s*-->\\s*$");
    private static final String FENCE = "```";

    private record Block(Path file, int line, String marker, List<String> content) {
        String where() {
            return file + ":" + line;
        }
    }

    @Test
    void everySnippetMatchesItsSourceRegion() throws IOException {
        final Path root = repositoryRoot();
        final List<String> violations = new ArrayList<>();
        for (final Path md : markdownFiles(root)) {
            for (final Block block : blocks(root, md)) {
                if (block.marker() == null) {
                    continue;
                }
                final List<String> region = resolve(root, block, new ArrayList<>());
                if (region != null && !region.equals(block.content())) {
                    violations.add(block.where() + " java block differs from " + block.marker());
                }
            }
        }
        assertThat(violations).as("snippets that differ from their source").isEmpty();
    }

    @Test
    void everyJavaBlockHasAMarker() throws IOException {
        final Path root = repositoryRoot();
        final List<String> violations = new ArrayList<>();
        for (final Path md : markdownFiles(root)) {
            for (final Block block : blocks(root, md)) {
                if (block.marker() == null) {
                    violations.add(block.where() + " java block has no snippet marker above it");
                }
            }
        }
        assertThat(violations).as("java blocks without a marker").isEmpty();
    }

    @Test
    void everyMarkerResolves() throws IOException {
        final Path root = repositoryRoot();
        final List<String> violations = new ArrayList<>();
        for (final Path md : markdownFiles(root)) {
            for (final Block block : blocks(root, md)) {
                if (block.marker() != null) {
                    resolve(root, block, violations);
                }
            }
        }
        assertThat(violations).as("markers that do not resolve").isEmpty();
    }

    @Test
    void docsPagesContainMarkedBlocks() throws IOException {
        final Path root = repositoryRoot();
        final Path docs = root.resolve("docs");
        final List<Path> pages = markdownFiles(root).stream()
                .filter(p -> p.startsWith(docs))
                .toList();
        assertThat(pages).as("markdown pages found under docs/").isNotEmpty();

        long marked = 0;
        for (final Path page : pages) {
            marked += blocks(root, page).stream().filter(b -> b.marker() != null).count();
        }
        assertThat(marked).as("marked java blocks found in docs/*.md").isPositive();
    }

    /** Returns the de-indented region, or null after adding the reason to {@code violations}. */
    private static List<String> resolve(final Path root, final Block block, final List<String> violations) throws IOException {
        final int hash = block.marker().indexOf('#');
        final String fileName = block.marker().substring(0, hash);
        final String tag = block.marker().substring(hash + 1);

        final List<Path> matches;
        try (Stream<Path> files = Files.walk(root.resolve("firestore-mapper-examples/src/main/java"))) {
            matches = files.filter(p -> p.getFileName().toString().equals(fileName)).toList();
        }
        if (matches.isEmpty()) {
            violations.add(block.where() + " unknown file " + fileName);
            return null;
        }
        if (matches.size() > 1) {
            violations.add(block.where() + " ambiguous file name " + fileName + ": " + matches);
            return null;
        }

        final List<String> lines = Files.readAllLines(matches.get(0));
        int start = -1;
        int end = -1;
        for (int i = 0; i < lines.size(); i++) {
            final String trimmed = lines.get(i).trim();
            if (start < 0 && trimmed.equals("// tag::" + tag + "[]")) {
                start = i + 1;
            } else if (start >= 0 && trimmed.equals("// end::" + tag + "[]")) {
                end = i;
                break;
            }
        }
        if (start < 0 || end < 0) {
            violations.add(block.where() + " missing region " + tag + " in " + fileName);
            return null;
        }
        return deindent(lines.subList(start, end));
    }

    private static List<String> deindent(final List<String> lines) {
        final int indent = lines.stream()
                .filter(l -> !l.isBlank())
                .mapToInt(l -> l.length() - l.stripLeading().length())
                .min().orElse(0);
        return lines.stream().map(l -> l.isBlank() ? "" : l.substring(indent)).toList();
    }

    private static List<Block> blocks(final Path root, final Path md) throws IOException {
        final List<String> lines = Files.readAllLines(md);
        final Path relative = root.relativize(md);
        final List<Block> result = new ArrayList<>();
        boolean inFence = false;
        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            if (!inFence && line.trim().equals(FENCE + "java")) {
                String marker = null;
                if (i > 0) {
                    final Matcher m = MARKER.matcher(lines.get(i - 1));
                    if (m.matches()) {
                        marker = m.group(1) + "#" + m.group(2);
                    }
                }
                final List<String> content = new ArrayList<>();
                int j = i + 1;
                while (j < lines.size() && !lines.get(j).trim().equals(FENCE)) {
                    content.add(lines.get(j).isBlank() ? "" : lines.get(j));
                    j++;
                }
                result.add(new Block(relative, i + 1, marker, content));
                i = j;
            } else if (line.trim().startsWith(FENCE)) {
                inFence = !inFence;
            }
        }
        return result;
    }

    private static List<Path> markdownFiles(final Path root) throws IOException {
        final List<Path> files = new ArrayList<>();
        files.add(root.resolve("README.md"));
        final Path docs = root.resolve("docs");
        if (Files.isDirectory(docs)) {
            try (Stream<Path> stream = Files.list(docs)) {
                stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".md"))
                        .sorted().forEach(files::add);
            }
        }
        return files;
    }

    private static Path repositoryRoot() {
        final String multiModule = System.getProperty("maven.multiModuleProjectDirectory");
        if (multiModule != null && !multiModule.isBlank()) {
            return Paths.get(multiModule).toAbsolutePath();
        }
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null) {
            if (Files.exists(dir.resolve("pom.xml")) && Files.isDirectory(dir.resolve("firestore-mapper-examples"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("repository root not found from " + Paths.get("").toAbsolutePath());
    }
}

package io.github.bgizdov.firestore.mapper.processor;

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Compiles sources in memory with the JDK compiler, optionally running {@link MetadataGenerator}, and keeps the
 * generated sources, the class files and the diagnostics.
 */
final class InMemoryCompiler {

    private final Map<String, String> sources = new LinkedHashMap<>();
    private final Map<String, String> previousSourceOutput = new LinkedHashMap<>();
    private final Map<String, String> sourcePath = new LinkedHashMap<>();
    private final List<String> options = new ArrayList<>();
    private final List<Path> classpath = new ArrayList<>();
    private final List<Path> modulePath = new ArrayList<>();
    private final List<Processor> otherProcessors = new ArrayList<>();
    private boolean runProcessor = true;

    static InMemoryCompiler create() {
        final InMemoryCompiler compiler = new InMemoryCompiler();
        compiler.classpath.add(codeSource(io.github.bgizdov.firestore.mapper.entity.Entity.class));
        return compiler;
    }

    /** Adds a source; {@code qualifiedName} is the top-level type the file declares. */
    InMemoryCompiler source(final String qualifiedName, final String text) {
        sources.put(qualifiedName, text);
        return this;
    }

    InMemoryCompiler option(final String option) {
        options.add(option);
        return this;
    }

    InMemoryCompiler classpath(final Path entry) {
        classpath.add(entry);
        return this;
    }

    /** Moves the library from the class path to the module path, for sources with a {@code module-info}. */
    InMemoryCompiler libraryOnModulePath(final Path workDir) {
        final Path library = classpath.remove(0);
        modulePath.add(Files.isDirectory(library) ? jar(library, workDir.resolve("firestore-mapper.jar")) : library);
        return this;
    }

    private static Path jar(final Path classes, final Path target) {
        try (java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(Files.newOutputStream(target));
             java.util.stream.Stream<Path> files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                out.putNextEntry(new java.util.jar.JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                Files.copy(file, out);
                out.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return target;
    }

    InMemoryCompiler classpathOf(final Class<?> type) {
        return classpath(codeSource(type));
    }

    /** Pretends an earlier build left this file in the generated-sources output directory. */
    InMemoryCompiler previousSourceOutput(final String qualifiedName, final String text) {
        previousSourceOutput.put(qualifiedName, text);
        return this;
    }

    /** Puts a file on the source path: visible to the compiler, but not one of the compiled inputs. */
    InMemoryCompiler sourcePathFile(final String qualifiedName, final String text) {
        sourcePath.put(qualifiedName, text);
        return this;
    }

    /** Runs another processor before this one, in every round. */
    InMemoryCompiler processor(final Processor processor) {
        otherProcessors.add(processor);
        return this;
    }

    InMemoryCompiler withoutProcessor() {
        runProcessor = false;
        return this;
    }

    Result compile() {
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final StandardJavaFileManager standard = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
        try {
            standard.setLocationFromPaths(StandardLocation.CLASS_PATH, classpath);
            if (!modulePath.isEmpty()) {
                standard.setLocationFromPaths(StandardLocation.MODULE_PATH, modulePath);
            }
            if (!sourcePath.isEmpty()) {
                final Path dir = Files.createTempDirectory("sourcepath");
                for (Map.Entry<String, String> file : sourcePath.entrySet()) {
                    final Path path = dir.resolve(file.getKey().replace('.', '/') + ".java");
                    Files.createDirectories(path.getParent());
                    Files.writeString(path, file.getValue());
                }
                standard.setLocationFromPaths(StandardLocation.SOURCE_PATH, List.of(dir));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        final MemoryFileManager fileManager = new MemoryFileManager(standard, previousSourceOutput);
        final List<JavaFileObject> units = sources.entrySet().stream()
                .map(e -> new SourceFile(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        final List<String> allOptions = new ArrayList<>(options);
        if (!runProcessor) {
            allOptions.add("-proc:none");
        }
        final JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, diagnostics, allOptions, null, units);
        if (runProcessor) {
            final List<Processor> processors = new ArrayList<>(otherProcessors);
            processors.add(new MetadataGenerator());
            task.setProcessors(processors);
        }
        final boolean success = task.call();
        return new Result(success, diagnostics.getDiagnostics(), fileManager.generatedSources, fileManager.classes);
    }

    static Path codeSource(final Class<?> type) {
        try {
            return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    record Result(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics,
                  Map<String, String> generatedSources, Map<String, byte[]> classes) {

        List<Diagnostic<? extends JavaFileObject>> diagnostics(final Diagnostic.Kind kind) {
            return diagnostics.stream().filter(d -> d.getKind() == kind).collect(Collectors.toList());
        }

        List<String> messages(final Diagnostic.Kind kind) {
            return diagnostics(kind).stream().map(d -> d.getMessage(Locale.ROOT)).collect(Collectors.toList());
        }

        String generated(final String qualifiedName) {
            return generatedSources.get(qualifiedName);
        }

        /** Loads the compiled classes, with the test class path as parent. */
        ClassLoader classLoader() {
            return new ClassLoader(InMemoryCompiler.class.getClassLoader()) {
                @Override
                protected Class<?> findClass(final String name) throws ClassNotFoundException {
                    final byte[] bytes = classes.get(name);
                    if (bytes == null) {
                        throw new ClassNotFoundException(name);
                    }
                    return defineClass(name, bytes, 0, bytes.length);
                }
            };
        }

        @Override
        public String toString() {
            return diagnostics.stream().map(d -> d.getKind() + " " + d.getLineNumber() + ": " + d.getMessage(Locale.ROOT))
                    .collect(Collectors.joining("\n"));
        }
    }

    private static final class SourceFile extends SimpleJavaFileObject {
        private final String text;

        SourceFile(final String qualifiedName, final String text) {
            super(URI.create("mem:///" + qualifiedName.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
            this.text = text;
        }

        @Override
        public CharSequence getCharContent(final boolean ignoreEncodingErrors) {
            return text;
        }
    }

    /** An output file; generated sources are kept as text, class files as bytes. */
    private static final class OutputFile extends SimpleJavaFileObject {
        private final String name;
        private final Map<String, String> textSink;
        private final Map<String, byte[]> byteSink;

        OutputFile(final String name, final Kind kind, final Map<String, String> textSink, final Map<String, byte[]> byteSink) {
            super(URI.create("mem:///out/" + name.replace('.', '/') + kind.extension), kind);
            this.name = name;
            this.textSink = textSink;
            this.byteSink = byteSink;
        }

        @Override
        public OutputStream openOutputStream() {
            return new ByteArrayOutputStream() {
                @Override
                public void close() {
                    if (textSink != null) {
                        textSink.put(name, new String(toByteArray(), StandardCharsets.UTF_8));
                    } else {
                        byteSink.put(name, toByteArray());
                    }
                }
            };
        }

        @Override
        public InputStream openInputStream() throws IOException {
            if (textSink != null && textSink.containsKey(name)) {
                return new ByteArrayInputStream(textSink.get(name).getBytes(StandardCharsets.UTF_8));
            }
            throw new FileNotFoundException(toUri().toString());
        }

        @Override
        public CharSequence getCharContent(final boolean ignoreEncodingErrors) throws IOException {
            if (textSink != null && textSink.containsKey(name)) {
                return textSink.get(name);
            }
            throw new FileNotFoundException(toUri().toString());
        }
    }

    private static final class MemoryFileManager extends ForwardingJavaFileManager<JavaFileManager> {
        private final Map<String, String> generatedSources = new LinkedHashMap<>();
        private final Map<String, String> sourceOutputFiles;
        private final Map<String, byte[]> classes = new LinkedHashMap<>();

        MemoryFileManager(final JavaFileManager delegate, final Map<String, String> previousSourceOutput) {
            super(delegate);
            this.sourceOutputFiles = new LinkedHashMap<>(previousSourceOutput);
        }

        @Override
        public JavaFileObject getJavaFileForOutput(final Location location, final String className,
                                                   final JavaFileObject.Kind kind, final FileObject sibling) {
            if (kind == JavaFileObject.Kind.SOURCE) {
                return new OutputFile(className, kind, new ForwardingMap(generatedSources, sourceOutputFiles), null);
            }
            return new OutputFile(className, kind, null, classes);
        }

        @Override
        public FileObject getFileForOutput(final Location location, final String packageName, final String relativeName,
                                           final FileObject sibling) {
            final String simple = relativeName.endsWith(".java")
                    ? relativeName.substring(0, relativeName.length() - ".java".length()) : relativeName;
            final String name = packageName.isEmpty() ? simple : packageName + "." + simple;
            return new OutputFile(name, JavaFileObject.Kind.OTHER, sourceOutputFiles, null);
        }

        @Override
        public boolean isSameFile(final FileObject a, final FileObject b) {
            if (a instanceof SimpleJavaFileObject || b instanceof SimpleJavaFileObject) {
                return a.toUri().equals(b.toUri());
            }
            return super.isSameFile(a, b);
        }
    }

    /** Writes go to both maps: the generated sources of this run and the output directory as a whole. */
    private static final class ForwardingMap extends java.util.AbstractMap<String, String> {
        private final Map<String, String> generated;
        private final Map<String, String> output;

        ForwardingMap(final Map<String, String> generated, final Map<String, String> output) {
            this.generated = generated;
            this.output = output;
        }

        @Override
        public String put(final String key, final String value) {
            output.put(key, value);
            return generated.put(key, value);
        }

        @Override
        public String get(final Object key) {
            return generated.get(key);
        }

        @Override
        public boolean containsKey(final Object key) {
            return generated.containsKey(key);
        }

        @Override
        public java.util.Set<Entry<String, String>> entrySet() {
            return generated.entrySet();
        }
    }
}

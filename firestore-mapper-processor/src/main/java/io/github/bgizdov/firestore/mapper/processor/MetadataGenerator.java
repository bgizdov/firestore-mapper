package io.github.bgizdov.firestore.mapper.processor;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.FilerException;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.JavaFileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.Writer;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Writes a metadata class for every {@code @Entity} class or record (the entity's simple name plus a suffix, {@code _} unless
 * {@code -Afirestore.mapper.metadataSuffix} says otherwise, in the entity's package), and reports entity mistakes the
 * library would only find at run time. Hand-written {@code @Metadata} classes are checked too, with warnings.
 */
public final class MetadataGenerator extends AbstractProcessor {

    private static final String DEFAULT_SUFFIX = "_";

    private Elements elements;
    private EntityChecks entityChecks;
    private MetadataChecks metadataChecks;
    private MetadataSource metadataSource;
    private String suffix;
    private boolean suffixReported;
    /** Entities whose class waits for a field type another processor has not generated yet. */
    private final Set<String> pending = new LinkedHashSet<>();
    /** Entities whose checks wait for a superclass or a referenced class another processor has not generated yet. */
    private final Set<String> pendingChecks = new LinkedHashSet<>();
    /** Top-level types compiled from source in this run, so a hand-written class is never taken for stale output. */
    private final Set<String> sourceTypes = new HashSet<>();

    @Override
    public synchronized void init(final ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        elements = processingEnv.getElementUtils();
        entityChecks = new EntityChecks(elements, processingEnv.getTypeUtils(), processingEnv.getMessager());
        metadataChecks = new MetadataChecks(elements, processingEnv.getTypeUtils(), processingEnv.getMessager());
        metadataSource = new MetadataSource(elements, processingEnv.getTypeUtils());
        suffix = processingEnv.getOptions().containsKey(Names.SUFFIX_OPTION)
                ? processingEnv.getOptions().get(Names.SUFFIX_OPTION) : DEFAULT_SUFFIX;
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Set.of(Names.ENTITY, Names.METADATA);
    }

    @Override
    public Set<String> getSupportedOptions() {
        return Set.of(Names.SUFFIX_OPTION);
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
        if (!validSuffix(suffix)) {
            if (!suffixReported) {
                suffixReported = true;
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "-A" + Names.SUFFIX_OPTION + "="
                        + (suffix == null ? "" : suffix)
                        + " is not valid: the suffix must be one or more characters allowed in a Java identifier");
            }
            return false;
        }
        for (TypeElement type : ElementFilter.typesIn(round.getRootElements())) {
            sourceTypes.add(type.getQualifiedName().toString());
        }
        final TypeElement metadata = elements.getTypeElement(Names.METADATA);
        if (metadata != null) {
            for (TypeElement type : ElementFilter.typesIn(round.getElementsAnnotatedWith(metadata))) {
                metadataChecks.check(type);
            }
        }
        final boolean lastRound = round.processingOver();
        retryPending(lastRound);
        final TypeElement entity = elements.getTypeElement(Names.ENTITY);
        if (entity != null) {
            for (TypeElement type : ElementFilter.typesIn(round.getElementsAnnotatedWith(entity))) {
                if (entityChecks.isClassOrRecord(type)) {
                    checkAndGenerate(type, lastRound);
                }
            }
        }
        return false;
    }

    private void checkAndGenerate(final TypeElement entity, final boolean lastRound) {
        if (!lastRound && !entityChecks.resolved(entity)) {
            pendingChecks.add(entity.getQualifiedName().toString());
            return;
        }
        entityChecks.check(entity);
        generate(entity, lastRound);
    }

    private void retryPending(final boolean lastRound) {
        final Set<String> waitingChecks = new LinkedHashSet<>(pendingChecks);
        pendingChecks.clear();
        for (String name : waitingChecks) {
            final TypeElement type = elements.getTypeElement(name);
            if (type != null) {
                checkAndGenerate(type, lastRound);
            }
        }
        final Set<String> waiting = new LinkedHashSet<>(pending);
        pending.clear();
        for (String name : waiting) {
            final TypeElement type = elements.getTypeElement(name);
            if (type != null) {
                generate(type, lastRound);
            }
        }
    }

    private void generate(final TypeElement entity, final boolean lastRound) {
        final String packageName = elements.getPackageOf(entity).getQualifiedName().toString();
        final String simpleName = nestedName(entity) + suffix;
        final String qualifiedName = packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
        if (isPrivate(entity)) {
            warn("Not generating " + qualifiedName + ": entity " + entity.getQualifiedName()
                    + " is private or nested in a private class", entity);
            return;
        }
        final TypeElement existing = elements.getTypeElement(qualifiedName);
        if (existing != null && !isOwnOutput(existing, packageName, simpleName)) {
            warn("Not generating " + qualifiedName + " for entity " + entity.getQualifiedName()
                    + ": a class with that name exists and was not generated by firestore-mapper-processor;"
                    + " delete it to use the generated class", entity);
            return;
        }
        final String source;
        try {
            source = metadataSource.render(entity, packageName, simpleName);
        } catch (TypeWriter.UnresolvedTypeException e) {
            if (lastRound) {
                warn("Not generating " + qualifiedName + ": the field type " + e.getMessage() + " could not be resolved", entity);
            } else {
                pending.add(entity.getQualifiedName().toString());
            }
            return;
        }
        write(entity, packageName, simpleName, source);
    }

    private void write(final TypeElement entity, final String packageName, final String simpleName, final String source) {
        final String qualifiedName = packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
        try {
            final JavaFileObject file = processingEnv.getFiler().createSourceFile(qualifiedName, entity);
            try (Writer writer = file.openWriter()) {
                writer.write(source);
            }
        } catch (FilerException e) {
            // the earlier build's output is itself an input (generated sources on the source path): it cannot be
            // regenerated, which is fine only while it is what this build would write
            if (!source.equals(previousOutput(packageName, simpleName))) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "Cannot regenerate " + qualifiedName + ": "
                        + e.getMessage() + ": an out-of-date copy generated by an earlier build is a compilation input"
                        + " (generated sources on the source path?); delete it or run a clean build", entity);
            }
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "Could not write " + qualifiedName + ": " + e.getMessage(), entity);
        }
    }

    /**
     * Whether an existing type with the generated name is this processor's output. In sources it carries
     * {@code @Generated} naming the processor; compiled by an earlier build, that annotation is gone (it has source
     * retention), so the source the processor left in the generated-sources directory is read instead; a class
     * compiled from this run's sources without the annotation is always hand-written.
     */
    private boolean isOwnOutput(final TypeElement existing, final String packageName, final String simpleName) {
        if (Annotations.generatedByThisProcessor(existing)) {
            return true;
        }
        if (sourceTypes.contains(existing.getQualifiedName().toString())) {
            return false;
        }
        final String previous = previousOutput(packageName, simpleName);
        return previous != null && previous.contains(MetadataSource.OWN_MARKER);
    }

    /** The source an earlier build left in the generated-sources directory, or null. */
    private String previousOutput(final String packageName, final String simpleName) {
        try {
            final FileObject previous = processingEnv.getFiler()
                    .getResource(StandardLocation.SOURCE_OUTPUT, packageName, simpleName + ".java");
            return previous.getCharContent(true).toString();
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            return null;
        }
    }

    private static boolean validSuffix(final String suffix) {
        return suffix != null && !suffix.isEmpty() && suffix.chars().allMatch(Character::isJavaIdentifierPart);
    }

    /** {@code Outer_Inner} for {@code Outer.Inner}; the simple name for a top-level class. */
    private static String nestedName(final TypeElement type) {
        final StringBuilder name = new StringBuilder(type.getSimpleName());
        Element enclosing = type.getEnclosingElement();
        while (enclosing instanceof TypeElement) {
            name.insert(0, enclosing.getSimpleName() + "_");
            enclosing = enclosing.getEnclosingElement();
        }
        return name.toString();
    }

    private static boolean isPrivate(final TypeElement type) {
        Element current = type;
        while (current instanceof TypeElement) {
            if (current.getModifiers().contains(Modifier.PRIVATE)) {
                return true;
            }
            current = current.getEnclosingElement();
        }
        return false;
    }

    private void warn(final String message, final Element element) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, message, element);
    }
}

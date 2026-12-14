package io.github.bgizdov.firestore.mapper.processor;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.ModuleElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Renders the source of one metadata class: a {@code public static final} attribute per non-static field declared
 * on the entity, or per component of a record entity, filled by a static initializer through {@code Attributes}.
 */
final class MetadataSource {

    /**
     * What every generated source contains, {@code @Generated} naming this processor, simple or qualified, or a
     * comment holding the same text where {@code @Generated} cannot be used; it is how the processor recognizes its
     * own output in the generated-sources directory.
     */
    static final String OWN_MARKER = "Generated(\"" + Names.GENERATOR + "\")";

    private static final String JAVA_COMPILER = "java.compiler";

    private final Elements elements;
    private final Types types;

    MetadataSource(final Elements elements, final Types types) {
        this.elements = elements;
        this.types = types;
    }

    String render(final TypeElement entity, final String packageName, final String simpleName)
            throws TypeWriter.UnresolvedTypeException {
        final TypeWriter writer = new TypeWriter(elements, types, packageName, simpleName);
        final List<? extends Element> fields = entity.getKind() == ElementKind.RECORD
                ? entity.getRecordComponents()
                : ElementFilter.fieldsIn(entity.getEnclosedElements()).stream()
                        .filter(f -> !f.getModifiers().contains(Modifier.STATIC))
                        .collect(Collectors.toList());

        final ModuleElement module = elements.getModuleOf(entity);
        final boolean annotate = readsJavaCompiler(module);
        final String generated = annotate ? writer.reference(Names.GENERATED) : null;
        final String metadata = writer.reference(Names.METADATA);
        final String entityName = writer.reference(entity);

        final StringBuilder declarations = new StringBuilder();
        final StringBuilder initializer = new StringBuilder();
        String attributes = null;
        final SortedSet<String> staticImports = new TreeSet<>();
        for (Element field : fields) {
            final String name = field.getSimpleName().toString();
            final List<? extends TypeMirror> mapTypes = stringKeyedMap(field.asType());
            final String type;
            final String factory;
            if (mapTypes != null) {
                type = writer.reference(Names.MAP_ATTRIBUTE) + "<" + entityName + ", " + writer.typeArgument(mapTypes.get(0))
                        + ", " + writer.typeArgument(mapTypes.get(1)) + ">";
                factory = "mapAttribute";
            } else {
                type = writer.reference(Names.ATTRIBUTE) + "<" + entityName + ", " + writer.typeArgument(field.asType()) + ">";
                factory = "attribute";
            }
            declarations.append("    public static final ").append(type).append(' ').append(name).append(";\n");
            if (attributes == null) {
                // a field named Attributes would hide the class in the initializer, and a qualified name can be
                // hidden by a field named after its first package (io); methods are never hidden by fields
                attributes = fields.stream().anyMatch(f -> f.getSimpleName().contentEquals("Attributes"))
                        ? "" : writer.reference(Names.ATTRIBUTES);
                if (attributes.contains(".")) {
                    attributes = "";
                }
            }
            initializer.append("        ").append(name).append(" = ");
            if (attributes.isEmpty()) {
                staticImports.add(Names.ATTRIBUTES + "." + factory);
            } else {
                initializer.append(attributes).append('.');
            }
            initializer.append(factory).append('(').append(entityName).append(".class, \"").append(name).append("\");\n");
        }

        final StringBuilder source = new StringBuilder();
        if (!packageName.isEmpty()) {
            source.append("package ").append(packageName).append(";\n\n");
        }
        for (String imported : writer.imports()) {
            source.append("import ").append(imported).append(";\n");
        }
        if (!staticImports.isEmpty()) {
            source.append('\n');
            for (String imported : staticImports) {
                source.append("import static ").append(imported).append(";\n");
            }
        }
        source.append('\n');
        if (annotate) {
            source.append('@').append(generated).append(OWN_MARKER.substring("Generated".length())).append('\n');
        } else {
            source.append("// ").append(OWN_MARKER).append(": @Generated is left out because module ")
                    .append(module.getQualifiedName()).append(" does not read java.compiler\n");
        }
        source.append('@').append(metadata).append('(').append(entityName).append(".class)\n")
                .append("public final class ").append(simpleName).append(" {\n\n");
        if (!fields.isEmpty()) {
            source.append(declarations).append('\n')
                    .append("    static {\n").append(initializer).append("    }\n\n");
        }
        source.append("    private ").append(simpleName).append("() {\n")
                .append("    }\n")
                .append("}\n");
        return source.toString();
    }

    /**
     * Whether code in the module can use {@code javax.annotation.processing.Generated}: always in the unnamed module,
     * and in a named one when it requires {@code java.compiler}, directly or through {@code requires transitive}.
     */
    private static boolean readsJavaCompiler(final ModuleElement module) {
        if (module == null || module.isUnnamed()) {
            return true;
        }
        final Deque<ModuleElement> queue = new ArrayDeque<>();
        ElementFilter.requiresIn(module.getDirectives()).forEach(r -> queue.add(r.getDependency()));
        final Set<String> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            final ModuleElement current = queue.poll();
            if (current == null || !seen.add(current.getQualifiedName().toString())) {
                continue;
            }
            if (current.getQualifiedName().contentEquals(JAVA_COMPILER)) {
                return true;
            }
            for (ModuleElement.RequiresDirective requires : ElementFilter.requiresIn(current.getDirectives())) {
                if (requires.isTransitive()) {
                    queue.add(requires.getDependency());
                }
            }
        }
        return false;
    }

    /** The key and value types of a {@code java.util.Map<String, V>} field, or null for any other type. */
    private static List<? extends TypeMirror> stringKeyedMap(final TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) {
            return null;
        }
        final DeclaredType declared = (DeclaredType) type;
        final List<? extends TypeMirror> arguments = declared.getTypeArguments();
        if (!((TypeElement) declared.asElement()).getQualifiedName().contentEquals("java.util.Map") || arguments.size() != 2) {
            return null;
        }
        final TypeMirror key = arguments.get(0);
        final boolean stringKey = key.getKind() == TypeKind.DECLARED
                && ((TypeElement) ((DeclaredType) key).asElement()).getQualifiedName().contentEquals("java.lang.String");
        return stringKey ? arguments : null;
    }
}

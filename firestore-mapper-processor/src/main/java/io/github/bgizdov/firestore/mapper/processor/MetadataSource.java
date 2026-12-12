package io.github.bgizdov.firestore.mapper.processor;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders the source of one metadata class: a {@code public static volatile} attribute per non-static field declared
 * on the entity, filled by a static initializer through {@code Attributes}.
 */
final class MetadataSource {

    /**
     * What every generated source contains, {@code @Generated} naming this processor, simple or qualified; it is how
     * the processor recognizes its own output in the generated-sources directory.
     */
    static final String OWN_MARKER = "Generated(\"" + Names.GENERATOR + "\")";

    private final Elements elements;
    private final Types types;

    MetadataSource(final Elements elements, final Types types) {
        this.elements = elements;
        this.types = types;
    }

    String render(final TypeElement entity, final String packageName, final String simpleName)
            throws TypeWriter.UnresolvedTypeException {
        final TypeWriter writer = new TypeWriter(elements, types, packageName, simpleName);
        final List<VariableElement> fields = ElementFilter.fieldsIn(entity.getEnclosedElements()).stream()
                .filter(f -> !f.getModifiers().contains(Modifier.STATIC))
                .collect(Collectors.toList());

        final String generated = writer.reference(Names.GENERATED);
        final String metadata = writer.reference(Names.METADATA);
        final String entityName = writer.reference(entity);

        final StringBuilder declarations = new StringBuilder();
        final StringBuilder initializer = new StringBuilder();
        String attributes = null;
        for (VariableElement field : fields) {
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
            declarations.append("    public static volatile ").append(type).append(' ').append(name).append(";\n");
            if (attributes == null) {
                // a field named Attributes would hide the class in the initializer
                attributes = fields.stream().anyMatch(f -> f.getSimpleName().contentEquals("Attributes"))
                        ? Names.ATTRIBUTES : writer.reference(Names.ATTRIBUTES);
            }
            initializer.append("        ").append(name).append(" = ").append(attributes).append('.').append(factory)
                    .append('(').append(entityName).append(".class, \"").append(name).append("\");\n");
        }

        final StringBuilder source = new StringBuilder();
        if (!packageName.isEmpty()) {
            source.append("package ").append(packageName).append(";\n\n");
        }
        for (String imported : writer.imports()) {
            source.append("import ").append(imported).append(";\n");
        }
        source.append('\n')
                .append('@').append(generated).append(OWN_MARKER.substring("Generated".length())).append('\n')
                .append('@').append(metadata).append('(').append(entityName).append(".class)\n")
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

package io.github.bgizdov.firestore.mapper.processor;

import javax.annotation.processing.Messager;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The checks on a hand-written {@code @Metadata} class. The library no longer scans for such classes, so every one of
 * them is live: a field that cannot be filled fails the class initializer, and is an error here. A static
 * {@code Attribute} field that is not final is the shape the scan used to fill; nothing fills it now, so it is a
 * warning. Fields that are not attributes and are not named after an entity field are helper constants and are left alone.
 */
final class MetadataChecks {

    private final Elements elements;
    private final Types types;
    private final Messager messager;

    MetadataChecks(final Elements elements, final Types types, final Messager messager) {
        this.elements = elements;
        this.types = types;
        this.messager = messager;
    }

    void check(final TypeElement metadata) {
        if (Annotations.generatedByThisProcessor(metadata)) {
            return;
        }
        final Optional<AnnotationMirror> mirror = Annotations.find(metadata, Names.METADATA);
        final Object value = mirror.map(m -> Annotations.value(elements, m, "value")).orElse(null);
        if (!(value instanceof TypeMirror) || ((TypeMirror) value).getKind() != TypeKind.DECLARED) {
            return;
        }
        final TypeElement target = (TypeElement) ((DeclaredType) value).asElement();
        final Set<String> targetFields = ElementFilter.fieldsIn(target.getEnclosedElements()).stream()
                .filter(f -> !f.getModifiers().contains(Modifier.STATIC))
                .map(f -> f.getSimpleName().toString())
                .collect(Collectors.toSet());
        final TypeElement attribute = elements.getTypeElement(Names.ATTRIBUTE);
        if (attribute == null) {
            return;
        }
        final String className = elements.getBinaryName(metadata).toString();
        for (VariableElement field : ElementFilter.fieldsIn(metadata.getEnclosedElements())) {
            if (!field.getModifiers().contains(Modifier.STATIC)) {
                continue;
            }
            final String name = field.getSimpleName().toString();
            final boolean isAttribute = types.isAssignable(types.erasure(field.asType()), types.erasure(attribute.asType()));
            if (isAttribute && !targetFields.contains(name)) {
                error("field not mapped correctly: " + name + ", class: " + className, field);
            } else if (!isAttribute && targetFields.contains(name)) {
                error("field should be of type Attribute: " + name + ", class: " + className, field);
            } else if (isAttribute && !field.getModifiers().contains(Modifier.FINAL)) {
                messager.printMessage(Diagnostic.Kind.WARNING, "static Attribute field is not final: " + name + ", class: "
                        + className + "; hand-written metadata classes are no longer filled by a package scan,"
                        + " declare it public static final and initialise it with Attributes.attribute (see docs/entities.md)", field);
            }
        }
    }

    private void error(final String message, final javax.lang.model.element.Element element) {
        messager.printMessage(Diagnostic.Kind.ERROR, message, element);
    }
}

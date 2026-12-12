package io.github.bgizdov.firestore.mapper.processor;

import javax.annotation.processing.Messager;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.ElementKind;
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
 * The checks the package scan makes on a hand-written {@code @Metadata} class at start-up, as warnings: such a class
 * does no harm today unless it is in a scanned package, so adding the processor must not break the build.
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
        if (target.getKind() == ElementKind.RECORD) {
            warn("@Metadata target is a record: records cannot be entities before 3.0, class: "
                    + elements.getBinaryName(target), metadata);
            return;
        }
        final Set<String> targetFields = ElementFilter.fieldsIn(target.getEnclosedElements()).stream()
                .map(f -> f.getSimpleName().toString())
                .collect(Collectors.toSet());
        final TypeElement attribute = elements.getTypeElement(Names.ATTRIBUTE);
        final String className = elements.getBinaryName(metadata).toString();
        for (VariableElement field : ElementFilter.fieldsIn(metadata.getEnclosedElements())) {
            final String name = field.getSimpleName().toString();
            if (!targetFields.contains(name)) {
                warn("field not mapped correctly: " + name + ", class: " + className, field);
            } else if (attribute != null
                    && !types.isAssignable(types.erasure(field.asType()), types.erasure(attribute.asType()))) {
                warn("field should be of type Attribute: " + name + ", class: " + className, field);
            }
        }
    }

    private void warn(final String message, final javax.lang.model.element.Element element) {
        messager.printMessage(Diagnostic.Kind.WARNING, message, element);
    }
}

package io.github.bgizdov.firestore.mapper.processor;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reads annotations by qualified name, so the annotation classes are never loaded. */
final class Annotations {

    private Annotations() {
    }

    static Optional<AnnotationMirror> find(final Element element, final String qualifiedName) {
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            final TypeElement type = (TypeElement) mirror.getAnnotationType().asElement();
            if (type.getQualifiedName().contentEquals(qualifiedName)) {
                return Optional.of(mirror);
            }
        }
        return Optional.empty();
    }

    static boolean has(final Element element, final String qualifiedName) {
        return find(element, qualifiedName).isPresent();
    }

    /** The value of an annotation element, the default included. */
    static Object value(final Elements elements, final AnnotationMirror mirror, final String name) {
        final Map<? extends ExecutableElement, ? extends AnnotationValue> values = elements.getElementValuesWithDefaults(mirror);
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry : values.entrySet()) {
            if (entry.getKey().getSimpleName().contentEquals(name)) {
                return entry.getValue().getValue();
            }
        }
        return null;
    }

    /** Whether the element carries {@code @Generated} naming this processor. */
    static boolean generatedByThisProcessor(final Element element) {
        return find(element, Names.GENERATED).map(mirror -> {
            for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry : mirror.getElementValues().entrySet()) {
                if (entry.getKey().getSimpleName().contentEquals("value") && entry.getValue().getValue() instanceof List<?> list) {
                    return list.stream().anyMatch(v -> Names.GENERATOR.equals(((AnnotationValue) v).getValue()));
                }
            }
            return false;
        }).orElse(false);
    }
}

package io.github.bgizdov.firestore.mapper.processor;

import javax.annotation.processing.Messager;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Compile-time versions of the entity checks the library makes at run time. Messages match the run-time ones where
 * one exists. Errors for declarations the library rejects. A field type the library refuses to serialize is a warning
 * on a class, since a field without a getter is never serialized, and an error on a record, whose every component is
 * stored.
 */
final class EntityChecks {

    private static final String CHARACTERS = "Characters are not supported, please use Strings";
    private static final String ARRAYS = "Serializing Arrays is not supported, please use Lists instead";
    private static final String COLLECTIONS = "Serializing Collections is not supported, please use Lists instead";
    private static final String MAP_KEYS = "Maps with non-string keys are not supported";
    /** How deep the serialization check follows type arguments, for types that grow on every level. */
    private static final int MAX_DEPTH = 32;

    private final Elements elements;
    private final Types types;
    private final Messager messager;

    EntityChecks(final Elements elements, final Types types, final Messager messager) {
        this.elements = elements;
        this.types = types;
        this.messager = messager;
    }

    /** Check 1: whether the annotated type is a class or a record. Reports and returns false otherwise. */
    boolean isClassOrRecord(final TypeElement entity) {
        final String problem;
        if (entity.getKind() == ElementKind.ENUM) {
            problem = "an entity must be a class, not an enum";
        } else if (entity.getKind().isInterface()) {
            problem = "an entity must be a class, not an interface";
        } else {
            return true;
        }
        error("Class " + binaryName(entity) + " is annotated with @Entity: " + problem, entity);
        return false;
    }

    /**
     * Whether everything the checks read is resolved: the superclasses and the classes named by {@code @Parent} and
     * {@code @IdReference}. A type another processor generates in a later round is not resolved yet.
     */
    boolean resolved(final TypeElement entity) {
        if (!hierarchyResolved(entity)) {
            return false;
        }
        for (VariableElement field : ElementFilter.fieldsIn(entity.getEnclosedElements())) {
            for (String annotation : List.of(Names.PARENT, Names.ID_REFERENCE)) {
                final Optional<AnnotationMirror> mirror = Annotations.find(field, annotation);
                if (mirror.isPresent() && !resolvedValue(Annotations.value(elements, mirror.get(), "value"))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A class literal javac could not resolve is the string {@code "<error>"} or an error type. */
    private static boolean resolvedValue(final Object value) {
        return value == null || value instanceof TypeMirror && ((TypeMirror) value).getKind() != TypeKind.ERROR;
    }

    /** Checks 2 to 6 on an entity class; a check that needs a type that is not resolved is left to the compiler. */
    void check(final TypeElement entity) {
        final List<VariableElement> hierarchy = hierarchyFields(entity);
        if (hierarchyResolved(entity) && hierarchy.stream().noneMatch(f -> Annotations.has(f, Names.ID))) {
            // the run-time message prints the Class, "class com.example.Foo"
            error("@Id not found for class: class " + binaryName(entity), entity);
        }
        for (String marker : List.of(Names.ID, Names.PARENT, Names.CREATE_TIME, Names.UPDATE_TIME)) {
            checkSingle(entity, hierarchy, marker);
        }
        // a record component's field carries the component's annotations
        final Diagnostic.Kind storedTypeKind = entity.getKind() == ElementKind.RECORD
                ? Diagnostic.Kind.ERROR : Diagnostic.Kind.WARNING;
        for (VariableElement field : ElementFilter.fieldsIn(entity.getEnclosedElements())) {
            if (field.getModifiers().contains(Modifier.STATIC)) {
                continue;
            }
            checkReference(field, Names.PARENT, "@Parent");
            checkReference(field, Names.ID_REFERENCE, "@IdReference");
            checkStoredType(field, storedTypeKind);
        }
    }

    /** Check 3: at most one field with the marker, in the class and its superclasses. */
    private void checkSingle(final TypeElement entity, final List<VariableElement> hierarchy, final String marker) {
        final List<VariableElement> marked = new ArrayList<>();
        for (VariableElement field : hierarchy) {
            if (Annotations.has(field, marker)) {
                marked.add(field);
            }
        }
        if (marked.size() < 2) {
            return;
        }
        Element where = entity;
        for (VariableElement field : marked) {
            if (field.getEnclosingElement().equals(entity)) {
                where = field;
            }
        }
        final String simpleName = marker.substring(marker.lastIndexOf('.') + 1);
        error("Multiple @" + simpleName + " mapping found or class: " + binaryName(entity), where);
    }

    /** Checks 4 and 5: {@code @Parent} and {@code @IdReference} name an entity or a collection. */
    private void checkReference(final VariableElement field, final String annotation, final String display) {
        final Optional<AnnotationMirror> mirror = Annotations.find(field, annotation);
        if (mirror.isEmpty()) {
            return;
        }
        final Object rawValue = Annotations.value(elements, mirror.get(), "value");
        if (!resolvedValue(rawValue)) {
            return;
        }
        final TypeMirror value = (TypeMirror) rawValue;
        final String collection = (String) Annotations.value(elements, mirror.get(), "collection");
        final boolean noValue = value == null || isDefault(value);
        if (noValue && (collection == null || collection.isEmpty())) {
            error("Parent is missing either value/collection for field: " + field.getSimpleName(), field);
        } else if (!noValue && value.getKind() == TypeKind.DECLARED) {
            final TypeElement target = (TypeElement) ((DeclaredType) value).asElement();
            if (!Annotations.has(target, Names.ENTITY)) {
                error(display + " on field " + field.getSimpleName() + " names " + target.getQualifiedName()
                        + ", which is not an @Entity", field);
            }
        }
    }

    private static boolean isDefault(final TypeMirror value) {
        return value.getKind() == TypeKind.DECLARED
                && ((TypeElement) ((DeclaredType) value).asElement()).getQualifiedName().contentEquals(Names.ID_REFERENCE_DEFAULT);
    }

    /** Check 6: types the mapper refuses to serialize, unless the field is not stored as is. */
    private void checkStoredType(final VariableElement field, final Diagnostic.Kind kind) {
        if (field.getModifiers().contains(Modifier.TRANSIENT) || Annotations.has(field, Names.TRANSIENT)
                || Annotations.has(field, Names.CONVERT)) {
            return;
        }
        final String problem = serializationProblem(field.asType(), new HashSet<>());
        if (problem != null) {
            messager.printMessage(kind, problem, field);
        }
    }

    /**
     * What the mapper refuses in the type, or null. {@code visiting} holds the types on the current path, so a type
     * such as {@code class Node extends HashMap<String, Node>} is looked at once.
     */
    private String serializationProblem(final TypeMirror type, final Set<String> visiting) {
        if (!visiting.add(type.toString()) || visiting.size() > MAX_DEPTH) {
            return null;
        }
        try {
            return serializationProblemOf(type, visiting);
        } finally {
            visiting.remove(type.toString());
        }
    }

    private String serializationProblemOf(final TypeMirror type, final Set<String> visiting) {
        if (type.getKind() == TypeKind.CHAR) {
            return CHARACTERS;
        }
        if (type.getKind() == TypeKind.ARRAY) {
            return ARRAYS;
        }
        if (type.getKind() != TypeKind.DECLARED) {
            return null;
        }
        final DeclaredType declared = (DeclaredType) type;
        if (isNamed(declared, "java.lang.Character")) {
            return CHARACTERS;
        }
        final DeclaredType map = supertype(declared, "java.util.Map");
        if (map != null) {
            return mapProblem(map, visiting);
        }
        if (supertype(declared, "java.util.Collection") == null) {
            return null;
        }
        final DeclaredType list = supertype(declared, "java.util.List");
        if (list != null) {
            return list.getTypeArguments().isEmpty() ? null : serializationProblem(list.getTypeArguments().get(0), visiting);
        }
        // a Collection or Iterable declaration can still hold a List
        final TypeElement listElement = elements.getTypeElement("java.util.List");
        final boolean couldBeAList = listElement != null
                && types.isAssignable(types.erasure(listElement.asType()), types.erasure(declared));
        return couldBeAList ? null : COLLECTIONS;
    }

    private String mapProblem(final DeclaredType map, final Set<String> visiting) {
        if (map.getTypeArguments().size() != 2) {
            return null;
        }
        final TypeMirror key = map.getTypeArguments().get(0);
        if (key.getKind() == TypeKind.DECLARED && !isNamed((DeclaredType) key, "java.lang.String")) {
            return MAP_KEYS;
        }
        return serializationProblem(map.getTypeArguments().get(1), visiting);
    }

    /** The type as seen through the named supertype (itself included), or null when it is not one. */
    private DeclaredType supertype(final DeclaredType type, final String qualifiedName) {
        if (isNamed(type, qualifiedName)) {
            return type;
        }
        for (TypeMirror parent : types.directSupertypes(type)) {
            if (parent.getKind() == TypeKind.DECLARED) {
                final DeclaredType found = supertype((DeclaredType) parent, qualifiedName);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean isNamed(final DeclaredType type, final String qualifiedName) {
        return ((TypeElement) type.asElement()).getQualifiedName().contentEquals(qualifiedName);
    }

    /**
     * Non-static fields of the class, then of each superclass up to {@code Object}. A field shadowed by one of the
     * same name in a subclass is left out: the mapper reads the most derived one.
     */
    private static List<VariableElement> hierarchyFields(final TypeElement entity) {
        final List<VariableElement> fields = new ArrayList<>();
        final Set<String> names = new HashSet<>();
        TypeElement current = entity;
        while (current != null && !current.getQualifiedName().contentEquals("java.lang.Object")) {
            for (VariableElement field : ElementFilter.fieldsIn(current.getEnclosedElements())) {
                if (!field.getModifiers().contains(Modifier.STATIC) && names.add(field.getSimpleName().toString())) {
                    fields.add(field);
                }
            }
            final TypeMirror superclass = current.getSuperclass();
            current = superclass.getKind() == TypeKind.DECLARED ? (TypeElement) ((DeclaredType) superclass).asElement() : null;
        }
        return fields;
    }

    /** Whether every superclass up to {@code Object} is resolved. */
    private static boolean hierarchyResolved(final TypeElement entity) {
        TypeElement current = entity;
        while (current != null && !current.getQualifiedName().contentEquals("java.lang.Object")) {
            final TypeMirror superclass = current.getSuperclass();
            if (superclass.getKind() == TypeKind.ERROR) {
                return false;
            }
            current = superclass.getKind() == TypeKind.DECLARED ? (TypeElement) ((DeclaredType) superclass).asElement() : null;
        }
        return true;
    }

    private String binaryName(final TypeElement type) {
        return elements.getBinaryName(type).toString();
    }

    private void error(final String message, final Element element) {
        messager.printMessage(Diagnostic.Kind.ERROR, message, element);
    }
}

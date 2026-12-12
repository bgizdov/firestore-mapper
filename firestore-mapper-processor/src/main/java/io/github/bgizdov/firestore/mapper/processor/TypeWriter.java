package io.github.bgizdov.firestore.mapper.processor;

import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.StringJoiner;
import java.util.TreeSet;

/**
 * Writes type names for one generated source file. A type is written by its simple name when no other type in the
 * file claims that name, and imported when it is outside the file's package and {@code java.lang}; otherwise it is
 * written qualified. Type annotations are dropped and primitives are boxed. A type variable is written as its erasure,
 * or as {@code ?} inside a type argument, where its erasure can break the variable's bound. A type the generated class
 * cannot access (a private nested type, or a protected one of another package) is written as {@code Object}, or as
 * {@code ?} inside a type argument.
 */
final class TypeWriter {

    /** Thrown when a type is not resolved yet, for example one another processor generates in a later round. */
    static final class UnresolvedTypeException extends Exception {
        private static final long serialVersionUID = 1L;

        UnresolvedTypeException(final String type) {
            super(type, null, false, false);
        }
    }

    /** A type that cannot be written in the generated class; the nearest type argument becomes {@code ?}. */
    private static final class InexpressibleTypeException extends Exception {
        private static final long serialVersionUID = 1L;

        InexpressibleTypeException() {
            super(null, null, false, false);
        }
    }

    private final Elements elements;
    private final Types types;
    private final String packageName;
    private final Map<String, String> claimed = new HashMap<>();
    private final SortedSet<String> imports = new TreeSet<>();

    TypeWriter(final Elements elements, final Types types, final String packageName, final String ownSimpleName) {
        this.elements = elements;
        this.types = types;
        this.packageName = packageName;
        claimed.put(ownSimpleName, qualify(packageName, ownSimpleName));
    }

    SortedSet<String> imports() {
        return imports;
    }

    /** A top-level type given by its qualified name. */
    String reference(final String qualifiedName) {
        final int dot = qualifiedName.lastIndexOf('.');
        return reference(qualifiedName.substring(0, Math.max(dot, 0)), qualifiedName.substring(dot + 1), "");
    }

    /** A class or interface, written raw. */
    String reference(final TypeElement type) {
        TypeElement top = type;
        final StringBuilder nested = new StringBuilder();
        while (top.getEnclosingElement() instanceof TypeElement enclosing) {
            nested.insert(0, "." + top.getSimpleName());
            top = enclosing;
        }
        final String topPackage = elements.getPackageOf(top).getQualifiedName().toString();
        return reference(topPackage, top.getSimpleName().toString(), nested.toString());
    }

    /** A field type as an attribute's type argument: primitives boxed, {@code Object} when it cannot be written. */
    String typeArgument(final TypeMirror type) throws UnresolvedTypeException {
        if (type.getKind().isPrimitive()) {
            return reference(types.boxedClass((PrimitiveType) type));
        }
        try {
            return type(type, false);
        } catch (InexpressibleTypeException e) {
            return reference("java.lang.Object");
        }
    }

    /** A type argument of a generic type; {@code ?} when it cannot be written. */
    private String argument(final TypeMirror type) throws UnresolvedTypeException {
        try {
            return type(type, true);
        } catch (InexpressibleTypeException e) {
            return "?";
        }
    }

    private String type(final TypeMirror type, final boolean inArgument)
            throws UnresolvedTypeException, InexpressibleTypeException {
        switch (type.getKind()) {
            case ARRAY:
                return type(((ArrayType) type).getComponentType(), inArgument) + "[]";
            case DECLARED:
                return declared((DeclaredType) type);
            case TYPEVAR:
                if (inArgument) {
                    throw new InexpressibleTypeException();
                }
                return type(types.erasure(type), false);
            case WILDCARD:
                return wildcard((WildcardType) type);
            case ERROR:
                throw new UnresolvedTypeException(type.toString());
            default:
                if (type.getKind().isPrimitive()) {
                    return primitiveName(type.getKind());
                }
                return type.toString();
        }
    }

    private String declared(final DeclaredType type) throws UnresolvedTypeException, InexpressibleTypeException {
        final TypeElement element = (TypeElement) type.asElement();
        if (!accessible(element)) {
            throw new InexpressibleTypeException();
        }
        final TypeMirror enclosing = type.getEnclosingType();
        final String name;
        if (enclosing.getKind() == TypeKind.DECLARED && !((DeclaredType) enclosing).getTypeArguments().isEmpty()
                && !element.getModifiers().contains(Modifier.STATIC)) {
            name = declared((DeclaredType) enclosing) + "." + element.getSimpleName();
        } else {
            name = reference(element);
        }
        if (type.getTypeArguments().isEmpty()) {
            return name;
        }
        final StringJoiner arguments = new StringJoiner(", ", "<", ">");
        for (TypeMirror argument : type.getTypeArguments()) {
            arguments.add(argument(argument));
        }
        return name + arguments;
    }

    /** A wildcard is always a type argument; a bound that cannot be written makes the whole argument {@code ?}. */
    private String wildcard(final WildcardType type) throws UnresolvedTypeException, InexpressibleTypeException {
        if (type.getExtendsBound() != null) {
            return "? extends " + type(type.getExtendsBound(), true);
        }
        if (type.getSuperBound() != null) {
            return "? super " + type(type.getSuperBound(), true);
        }
        return "?";
    }

    /**
     * Whether a top-level class of the file's package can name the type: no type on its nesting path is private, and
     * a protected or package-private one is in the file's package.
     */
    private boolean accessible(final TypeElement type) {
        Element current = type;
        while (current instanceof TypeElement) {
            final Set<Modifier> modifiers = current.getModifiers();
            if (modifiers.contains(Modifier.PRIVATE)) {
                return false;
            }
            if (!modifiers.contains(Modifier.PUBLIC)
                    && !elements.getPackageOf(current).getQualifiedName().contentEquals(packageName)) {
                return false;
            }
            current = current.getEnclosingElement();
        }
        return true;
    }

    private String reference(final String topPackage, final String simpleName, final String nested) {
        final String qualified = qualify(topPackage, simpleName);
        final String owner = claimed.get(simpleName);
        if (qualified.equals(owner)) {
            return simpleName + nested;
        }
        if (owner != null || topPackage.isEmpty() && !packageName.isEmpty()) {
            return qualified + nested;
        }
        if (topPackage.equals("java.lang") && !packageName.equals("java.lang")) {
            // a type of the file's own package with the same simple name would hide java.lang's
            if (elements.getTypeElement(qualify(packageName, simpleName)) != null) {
                return qualified + nested;
            }
        } else if (!topPackage.equals(packageName)) {
            imports.add(qualified);
        }
        claimed.put(simpleName, qualified);
        return simpleName + nested;
    }

    private static String qualify(final String packageName, final String simpleName) {
        return packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
    }

    private static String primitiveName(final TypeKind kind) {
        return kind.name().toLowerCase(java.util.Locale.ROOT);
    }
}

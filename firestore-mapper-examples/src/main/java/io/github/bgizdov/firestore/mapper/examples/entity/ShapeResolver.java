package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.DocumentTypeResolver;

import java.util.Map;

// tag::resolver[]
public class ShapeResolver implements DocumentTypeResolver {
    public Class<?> resolve(Map<String, Object> values) {
        return "round".equals(values.get("kind")) ? Circle.class : null; // null = Shape itself
    }
}
// end::resolver[]

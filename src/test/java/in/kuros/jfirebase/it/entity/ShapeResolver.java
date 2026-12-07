package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.DocumentTypeResolver;

import java.util.Map;

public class ShapeResolver implements DocumentTypeResolver {

    @Override
    public Class<?> resolve(final Map<String, Object> values) {
        return "round".equals(values.get("kind")) ? Circle.class : Shape.class;
    }
}

package io.github.bgizdov.firestore.mapper.metadata;

import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttributesTest {

    @Test
    void attributeWrapsTheDeclaredField() throws Exception {
        final Attribute<TestClass, String> attribute = Attributes.attribute(TestClass.class, "testValue");

        assertThat(attribute).isExactlyInstanceOf(AttributeImpl.class);
        assertThat(attribute.getField()).isEqualTo(TestClass.class.getDeclaredField("testValue"));
        assertThat(attribute.getDeclaringType()).isEqualTo(TestClass.class);
        assertThat(attribute.getName()).isEqualTo("testValue");
    }

    @Test
    void mapAttributeWrapsTheDeclaredField() throws Exception {
        final MapAttribute<TestClass, String, String> attribute = Attributes.mapAttribute(TestClass.class, "testMap");

        assertThat(attribute).isExactlyInstanceOf(MapAttributeImpl.class);
        assertThat(attribute.getField()).isEqualTo(TestClass.class.getDeclaredField("testMap"));
        assertThat(attribute.getDeclaringType()).isEqualTo(TestClass.class);
        assertThat(attribute.getName()).isEqualTo("testMap");
    }

    @Test
    void attributeMatchesTheOneTheScanBuilds() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.entity");

        final Attribute<TestClass, String> built = Attributes.attribute(TestClass.class, "testId");
        final MapAttribute<TestClass, String, String> builtMap = Attributes.mapAttribute(TestClass.class, "testMap");

        assertThat(built.getClass()).isEqualTo(TestClass_.testId.getClass());
        assertThat(built.getField()).isEqualTo(TestClass_.testId.getField());
        assertThat(built.getDeclaringType()).isEqualTo(TestClass_.testId.getDeclaringType());
        assertThat(builtMap.getClass()).isEqualTo(TestClass_.testMap.getClass());
        assertThat(builtMap.getField()).isEqualTo(TestClass_.testMap.getField());
    }

    @Test
    void attributeRejectsAMissingField() {
        assertThatThrownBy(() -> Attributes.attribute(TestClass.class, "missing"))
                .isInstanceOf(MetadataException.class)
                .hasMessage("field missing is not declared on entity " + TestClass.class.getName());
    }

    @Test
    void mapAttributeRejectsAMissingField() {
        assertThatThrownBy(() -> Attributes.<TestClass, String, String>mapAttribute(TestClass.class, "missing"))
                .isInstanceOf(MetadataException.class)
                .hasMessage("field missing is not declared on entity " + TestClass.class.getName());
    }

    @Test
    void inheritedFieldsAreNotFound() {
        assertThatThrownBy(() -> Attributes.attribute(Child.class, "inherited"))
                .isInstanceOf(MetadataException.class)
                .hasMessage("field inherited is not declared on entity " + Child.class.getName());
    }

    @Test
    void staticFieldsAreNotAttributes() {
        assertThatThrownBy(() -> Attributes.attribute(Child.class, "CONSTANT"))
                .isInstanceOf(MetadataException.class)
                .hasMessage("field CONSTANT is not declared on entity " + Child.class.getName());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatThrownBy(() -> Attributes.attribute(null, "x")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Attributes.attribute(TestClass.class, null)).isInstanceOf(NullPointerException.class);
    }

    static class Base {
        private String inherited;
    }

    static class Child extends Base {
        static final String CONSTANT = "c";
        private Map<String, String> own;
    }
}

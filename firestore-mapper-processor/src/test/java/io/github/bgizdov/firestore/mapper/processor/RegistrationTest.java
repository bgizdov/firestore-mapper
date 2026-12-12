package io.github.bgizdov.firestore.mapper.processor;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import io.github.bgizdov.firestore.mapper.entity.Transient;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;
import org.junit.jupiter.api.Test;

import javax.annotation.processing.Processor;
import javax.lang.model.SourceVersion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class RegistrationTest {

    @Test
    void isAServiceLoaderProcessor() {
        final Set<Class<?>> processors = ServiceLoader.load(Processor.class).stream()
                .map(ServiceLoader.Provider::type)
                .collect(Collectors.toSet());

        assertThat(processors).contains(MetadataGenerator.class);
    }

    @Test
    void isAnAggregatingGradleProcessor() throws IOException {
        assertThat(resource("META-INF/gradle/incremental.annotation.processors"))
                .isEqualTo("io.github.bgizdov.firestore.mapper.processor.MetadataGenerator,aggregating\n");
    }

    @Test
    void declaresItsAnnotationsOptionAndSourceVersion() {
        final MetadataGenerator generator = new MetadataGenerator();

        assertThat(generator.getSupportedAnnotationTypes()).containsExactlyInAnyOrder(Entity.class.getName(), Metadata.class.getName());
        assertThat(generator.getSupportedOptions()).containsExactly("firestore.mapper.metadataSuffix");
        assertThat(generator.getSupportedSourceVersion()).isEqualTo(SourceVersion.latestSupported());
    }

    @Test
    void namesMatchTheLibrary() {
        assertThat(Names.ENTITY).isEqualTo(Entity.class.getName());
        assertThat(Names.ID).isEqualTo(Id.class.getName());
        assertThat(Names.PARENT).isEqualTo(Parent.class.getName());
        assertThat(Names.ID_REFERENCE).isEqualTo(IdReference.class.getName());
        assertThat(Names.ID_REFERENCE_DEFAULT).isEqualTo(IdReference.DEFAULT.class.getCanonicalName());
        assertThat(Names.CREATE_TIME).isEqualTo(CreateTime.class.getName());
        assertThat(Names.UPDATE_TIME).isEqualTo(UpdateTime.class.getName());
        assertThat(Names.TRANSIENT).isEqualTo(Transient.class.getName());
        assertThat(Names.CONVERT).isEqualTo(Convert.class.getName());
        assertThat(Names.METADATA).isEqualTo(Metadata.class.getName());
        assertThat(Names.ATTRIBUTE).isEqualTo(Attribute.class.getName());
        assertThat(Names.MAP_ATTRIBUTE).isEqualTo(MapAttribute.class.getName());
        assertThat(Names.ATTRIBUTES).isEqualTo(Attributes.class.getName());
        assertThat(Names.GENERATOR).isEqualTo(MetadataGenerator.class.getName());
    }

    private static String resource(final String name) throws IOException {
        try (InputStream in = RegistrationTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as(name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

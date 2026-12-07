package io.github.bgizdov.firestore.mapper.util;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ClassLoaderUtilTest {

    @Test
    void loadsClassThroughTheContextClassLoader() throws Exception {
        ClassLoader original = Thread.currentThread().getContextClassLoader();
        AtomicBoolean asked = new AtomicBoolean();
        ClassLoader spy = new ClassLoader(original) {
            @Override public Class<?> loadClass(String name) throws ClassNotFoundException {
                if (name.equals(Person.class.getName())) asked.set(true);
                return super.loadClass(name);
            }
        };
        Thread.currentThread().setContextClassLoader(spy);
        try {
            assertThat(ClassLoaderUtil.loadClass(Person.class.getName())).isEqualTo(Person.class);
            assertThat(asked).isTrue();
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }
    }
}

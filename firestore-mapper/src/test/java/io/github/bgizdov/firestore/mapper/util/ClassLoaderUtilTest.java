package io.github.bgizdov.firestore.mapper.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import javassist.bytecode.ClassFile;
import org.reflections.vfs.Vfs;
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

    @Test
    void unknownClassNamesFailWithTheNameAsMessage() {
        assertThatThrownBy(() -> ClassLoaderUtil.loadClass("no.such.Type"))
                .isInstanceOf(ClassNotFoundException.class)
                .hasMessage("no.such.Type");
    }

    @Test
    void loadsAClassFromAVfsFileRelativePath() throws Exception {
        final Vfs.File file = new Vfs.File() {
            @Override public String getName() {
                return "Person.class";
            }

            @Override public String getRelativePath() {
                return Person.class.getName().replace('.', '/') + ".class";
            }

            @Override public InputStream openInputStream() {
                throw new UnsupportedOperationException();
            }
        };

        assertThat(ClassLoaderUtil.loadClass(file)).isEqualTo(Person.class);
    }

    @Test
    void loadsAClassFromAJavassistClassFile() throws Exception {
        try (InputStream bytes = Person.class.getResourceAsStream("Person.class")) {
            final ClassFile classFile = new ClassFile(new DataInputStream(bytes));

            assertThat(ClassLoaderUtil.loadClass(classFile)).isEqualTo(Person.class);
        }
    }

    @Test
    void detectsAnAnnotationByItsName() {
        assertThat(ClassLoaderUtil.isAnnotationPresent(Person.class, Entity.class)).isTrue();
        assertThat(ClassLoaderUtil.isAnnotationPresent(Person.class, Id.class)).isFalse();
    }
}

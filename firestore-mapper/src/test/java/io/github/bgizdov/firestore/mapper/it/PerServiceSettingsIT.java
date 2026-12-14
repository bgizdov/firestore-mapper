package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedEmployee;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedEmployee_;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPerson;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPerson_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Settings belong to a service: two services with different prefixes and naming strategies, in one
 * JVM, read and write independently, in any order, and one query object runs against both.
 */
class PerServiceSettingsIT extends EmulatorTestSupport {

    /** NONE strategy, no prefix: the service EmulatorTestSupport creates. */
    private PersistenceService plain;
    /** SNAKE_CASE strategy and the prefix "fu_", created after the plain one. */
    private PersistenceService snake;

    @BeforeEach
    void createBothServices() {
        plain = service;
        snake = PersistenceServiceFactory.create(firestore, PersistenceConfig.builder()
            .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).collectionPrefix("fu_").build());
    }

    private static PrefixedPerson person(final String id, final String name, final int age) {
        final PrefixedPerson person = new PrefixedPerson();
        person.setPersonId(id);
        person.setName(name);
        person.setAge(age);
        return person;
    }

    private static PrefixedEmployee employee(final String personId, final String id, final int salary) {
        final PrefixedEmployee employee = new PrefixedEmployee();
        employee.setPersonId(personId);
        employee.setEmployeeId(id);
        employee.setSalary(salary);
        return employee;
    }

    @Test
    void eachServiceWritesWithItsOwnPrefixAndNames() {
        snake.create(person("p1", "Snake", 30));
        plain.create(person("p1", "Plain", 40));
        snake.create(employee("p1", "e1", 10));
        plain.create(employee("p1", "e1", 20));

        assertThat(rawDocument("fu_person/p1")).containsEntry("person_id", "p1").containsEntry("name", "Snake")
            .containsKeys("last_modified", "created").doesNotContainKey("personId").doesNotContainKey("lastModified");
        assertThat(rawDocument("person/p1")).containsEntry("personId", "p1").containsEntry("name", "Plain")
            .containsKeys("lastModified", "created").doesNotContainKey("person_id").doesNotContainKey("last_modified");
        assertThat(rawDocument("fu_person/p1/fu_employee/e1")).containsEntry("employee_id", "e1")
            .containsEntry("salary", 10L);
        assertThat(rawDocument("person/p1/employee/e1")).containsEntry("employeeId", "e1")
            .containsEntry("salary", 20L);
    }

    @Test
    void eachServiceReadsItsOwnDocuments() {
        snake.create(person("p1", "Snake", 30));
        plain.create(person("p1", "Plain", 40));

        assertThat(snake.findById(collection(PrefixedPerson.class).withId("p1")).orElseThrow().getName())
            .isEqualTo("Snake");
        assertThat(plain.findById(collection(PrefixedPerson.class).withId("p1")).orElseThrow().getName())
            .isEqualTo("Plain");
        assertThat(snake.find(collection(PrefixedPerson.class))).extracting(PrefixedPerson::getAge).containsExactly(30);
        assertThat(plain.find(collection(PrefixedPerson.class))).extracting(PrefixedPerson::getAge).containsExactly(40);
    }

    /** One query object, with attribute filters, orderings and a selection, runs against both services. */
    @Test
    void oneQueryRunsAgainstBothServices() {
        for (PersistenceService target : List.of(snake, plain)) {
            final String suffix = target == snake ? "-s" : "-p";
            target.create(person("a", "Ann" + suffix, 30));
            target.create(person("b", "Bob" + suffix, 40));
            target.create(person("c", "Cid" + suffix, 50));
        }
        final Query<PrefixedPerson> query = collection(PrefixedPerson.class)
            .whereGreaterThan(PrefixedPerson_.age, 35)
            .orderBy(PrefixedPerson_.age)
            .orderByDesc(PrefixedPerson_.lastModified);

        assertThat(snake.find(query)).extracting(PrefixedPerson::getName).containsExactly("Bob-s", "Cid-s");
        assertThat(plain.find(query)).extracting(PrefixedPerson::getName).containsExactly("Bob-p", "Cid-p");
        assertThat(snake.count(query)).isEqualTo(2L);
        assertThat(plain.count(query)).isEqualTo(2L);
        assertThat(snake.sum(query, PrefixedPerson_.age)).isEqualTo(90L);
        assertThat(plain.aggregate(query, Aggregation.<PrefixedPerson>sum(PrefixedPerson_.age))
            .<Number>get(Aggregation.<PrefixedPerson>sum(PrefixedPerson_.age))).isEqualTo(90L);
        assertThat(snake.find(query)).extracting(PrefixedPerson::getName).containsExactly("Bob-s", "Cid-s");
    }

    @Test
    void oneQueryPagesAndProjectsAgainstBothServices() {
        for (PersistenceService target : List.of(plain, snake)) {
            final String suffix = target == snake ? "-s" : "-p";
            target.create(person("a", "Ann" + suffix, 30));
            target.create(person("b", "Bob" + suffix, 40));
        }
        final Query<PrefixedPerson> query = collection(PrefixedPerson.class).orderBy(PrefixedPerson_.age);

        final Page<PrefixedPerson> snakeFirst = snake.page(query, 1);
        final Page<PrefixedPerson> plainFirst = plain.page(query, 1);
        assertThat(snakeFirst.getItems()).extracting(PrefixedPerson::getName).containsExactly("Ann-s");
        assertThat(plainFirst.getItems()).extracting(PrefixedPerson::getName).containsExactly("Ann-p");
        assertThat(snake.page(query, 1, snakeFirst.nextPageToken().orElseThrow()).getItems())
            .extracting(PrefixedPerson::getName).containsExactly("Bob-s");
        assertThat(plain.page(query, 1, plainFirst.nextPageToken().orElseThrow()).getItems())
            .extracting(PrefixedPerson::getName).containsExactly("Bob-p");

        final Query<PrefixedPerson> selected = collection(PrefixedPerson.class)
            .whereEqualTo(PrefixedPerson_.personId, "b").select(PrefixedPerson_.name, PrefixedPerson_.age);
        assertThat(snake.find(selected)).extracting(PrefixedPerson::getName, PrefixedPerson::getAge)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("Bob-s", 40));
        assertThat(plain.find(selected)).extracting(PrefixedPerson::getName, PrefixedPerson::getAge)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("Bob-p", 40));
        assertThat(snake.find(query.project(NameAndAge.class))).containsExactly(
            new NameAndAge("Ann-s", 30), new NameAndAge("Bob-s", 40));
        assertThat(plain.find(query.project(NameAndAge.class))).containsExactly(
            new NameAndAge("Ann-p", 30), new NameAndAge("Bob-p", 40));
    }

    record NameAndAge(String name, Integer age) { }

    /** A key query and key writes hold no settings: each service resolves the path with its own prefix. */
    @Test
    void oneKeyQueryAndKeyWritesResolveInEachService() {
        snake.create(employee("p1", "e1", 10));
        plain.create(employee("p1", "e1", 20));
        final List<AttributeValue<PrefixedEmployee, ?>> keys = Arrays.asList(
            AttributeValue.of(PrefixedEmployee_.personId, "p1"), AttributeValue.of(PrefixedEmployee_.employeeId, "e1"));
        final QueryBuilder<PrefixedEmployee> byKeys = QueryBuilder.withKeys(keys);
        final UpdateAttribute<PrefixedEmployee> raise = UpdateAttribute
            .<PrefixedEmployee, String, String>withKeys(PrefixedEmployee_.personId, "p1")
            .withKey(PrefixedEmployee_.employeeId, "e1")
            .update(PrefixedEmployee_.salary, 99);
        final SetAttribute<PrefixedEmployee> phone = SetAttribute
            .<PrefixedEmployee, String, String>withKeys(PrefixedEmployee_.personId, "p1")
            .withKey(PrefixedEmployee_.employeeId, "e1")
            .set(PrefixedEmployee_.phoneNumbers, "home", "123");

        snake.update(raise);
        plain.writeInBatch(batch -> batch.set(phone));
        snake.runTransaction(tx -> {
            tx.set(phone);
            return null;
        });

        assertThat(snake.findById(byKeys).orElseThrow().getSalary()).isEqualTo(99);
        assertThat(plain.findById(byKeys).orElseThrow().getSalary()).isEqualTo(20);
        final Map<String, Object> snakeRaw = rawDocument("fu_person/p1/fu_employee/e1");
        final Map<String, Object> plainRaw = rawDocument("person/p1/employee/e1");
        assertThat(snakeRaw).containsEntry("salary", 99L).containsEntry("phone_numbers", Map.of("home", "123"))
            .containsKey("modified_date").doesNotContainKey("phoneNumbers").doesNotContainKey("modifiedDate");
        assertThat(plainRaw).containsEntry("salary", 20L).containsEntry("phoneNumbers", Map.of("home", "123"))
            .containsKey("modifiedDate").doesNotContainKey("phone_numbers").doesNotContainKey("modified_date");
        final Optional<PrefixedEmployee> inSnakeTransaction = snake.runTransaction(tx -> tx.findById(byKeys));
        final List<PrefixedEmployee> inPlainTransaction = plain.runTransaction(tx -> tx.get(
            collection(PrefixedPerson.class).withId("p1").subCollection(PrefixedEmployee.class)));
        assertThat(inSnakeTransaction.orElseThrow().getSalary()).isEqualTo(99);
        assertThat(inPlainTransaction).extracting(PrefixedEmployee::getSalary).containsExactly(20);
    }

    /** Creating a service changes nothing for the services that exist: there is no shared setting. */
    @Test
    void creatingAnotherServiceLeavesTheOthersAlone() {
        snake.create(person("p1", "Snake", 30));
        PersistenceServiceFactory.create(firestore, PersistenceConfig.builder()
            .namingStrategy(PropertyNamingStrategies.KEBAB_CASE).collectionPrefix("other_").build());
        PersistenceServiceFactory.create(firestore);

        snake.update(UpdateAttribute.<PrefixedPerson, String, String>withKeys(PrefixedPerson_.personId, "p1")
            .update(PrefixedPerson_.age, 31));

        assertThat(rawDocument("fu_person/p1")).containsEntry("age", 31L).containsKey("last_modified");
        assertThat(snake.findById(collection(PrefixedPerson.class).withId("p1")).orElseThrow().getAge()).isEqualTo(31);
        assertThat(rawDocument("person/p1")).isNull();
    }

    /** Two services with different settings write and read the same class from parallel threads. */
    @Test
    void twoServicesWorkFromConcurrentThreads() throws Exception {
        final int perService = 50;
        final ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            final List<Future<?>> tasks = new ArrayList<>();
            for (int i = 0; i < perService; i++) {
                final String id = "c" + i;
                final int age = i;
                tasks.add(executor.submit(() -> {
                    snake.create(person(id, "Snake" + age, age));
                    assertThat(snake.findById(collection(PrefixedPerson.class).withId(id)).orElseThrow().getName())
                        .isEqualTo("Snake" + age);
                }));
                tasks.add(executor.submit(() -> {
                    plain.create(person(id, "Plain" + age, age));
                    assertThat(plain.findById(collection(PrefixedPerson.class).withId(id)).orElseThrow().getName())
                        .isEqualTo("Plain" + age);
                }));
            }
            for (final Future<?> task : tasks) {
                task.get(60, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        for (int i = 0; i < perService; i++) {
            assertThat(rawDocument("fu_person/c" + i)).containsEntry("person_id", "c" + i)
                .containsEntry("name", "Snake" + i).doesNotContainKey("personId");
            assertThat(rawDocument("person/c" + i)).containsEntry("personId", "c" + i)
                .containsEntry("name", "Plain" + i).doesNotContainKey("person_id");
        }
    }
}

package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

class AggregationIT extends EmulatorTestSupport {

    private void people(final int... ages) {
        for (int i = 0; i < ages.length; i++) {
            final Person p = new Person();
            p.setPersonId("p" + i);
            p.setName("n" + i);
            p.setAge(ages[i]);
            service.create(p);
        }
    }

    private void product(final String id, final Double rating, final BigDecimal weight) {
        final Product p = new Product();
        p.setId(id);
        p.setRating(rating);
        p.setWeight(weight);
        service.create(p);
    }

    @Test
    void sumOfIntegersIsLong() {
        people(20, 30, 40);
        assertThat(service.sum(collection(Person.class), Person_.age)).isEqualTo(90L);
    }

    @Test
    void sumOfDoublesIsDouble() {
        product("a", 1.5, null);
        product("b", 2.5, null);
        assertThat(service.sum(collection(Product.class), Product_.rating)).isEqualTo(4.0);
    }

    @Test
    void averageOfAges() {
        people(20, 30, 40);
        assertThat(service.average(collection(Person.class), Person_.age)).isEqualTo(Optional.of(30.0));
    }

    @Test
    void averageOfNothingIsEmpty() {
        assertThat(service.average(collection(Person.class), Person_.age)).isEmpty();
    }

    @Test
    void sumOfNothingIsZero() {
        assertThat(service.sum(collection(Person.class), Person_.age)).isEqualTo(0L);
    }

    @Test
    void aggregateRunsSeveralInOneCall() {
        people(20, 30, 40);
        final Aggregation<Person, Long> count = Aggregation.count();
        final Aggregation<Person, Number> sum = Aggregation.sum(Person_.age);
        final Aggregation<Person, Optional<Double>> avg = Aggregation.average(Person_.age);
        final AggregationResult result = service.aggregate(collection(Person.class), count, sum, avg, Aggregation.sum(Person_.age));
        assertThat(result.get(count)).isEqualTo(3L);
        assertThat(result.get(sum)).isEqualTo(90L);
        assertThat(result.get(avg)).isEqualTo(Optional.of(30.0));
    }

    @Test
    void sumOfBigDecimalField() {
        product("a", null, new BigDecimal("1.5"));
        product("b", null, new BigDecimal("2.0"));
        assertThat(service.sum(collection(Product.class), Product_.weight).doubleValue()).isEqualTo(3.5);
    }

    @Test
    @SuppressWarnings("deprecation")
    void oldStringSumUnchanged() {
        people(20, 30, 40);
        assertThat(service.sum(collection(Person.class), "age")).isEqualTo(90L);
    }

    @Test
    void countOnlyAggregate() {
        people(20, 30, 40);
        final Aggregation<Person, Long> count = Aggregation.count();
        assertThat(service.aggregate(collection(Person.class), count).get(count)).isEqualTo(3L);
    }

    @Test
    void averageOnlyAggregate() {
        people(20, 30, 40);
        final Aggregation<Person, Optional<Double>> avg = Aggregation.average(Person_.age);
        assertThat(service.aggregate(collection(Person.class), avg).get(avg)).isEqualTo(Optional.of(30.0));
    }
}

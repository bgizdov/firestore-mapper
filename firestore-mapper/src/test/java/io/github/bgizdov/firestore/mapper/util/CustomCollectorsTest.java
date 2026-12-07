package io.github.bgizdov.firestore.mapper.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collector;

import static org.assertj.core.api.Assertions.assertThat;

class CustomCollectorsTest {

    @Test
    void toMapKeepsTheLastValueForADuplicateKey() {
        final Map<Integer, String> result = Arrays.asList("a", "bb", "cc").stream()
                .collect(CustomCollectors.toMap(String::length, s -> s));

        assertThat(result).isEqualTo(Map.of(1, "a", 2, "cc"));
    }

    @Test
    void toMapWithMergeFunctionPassesNullForTheFirstOccurrence() {
        final List<String> seenOld = new ArrayList<>();

        final Map<Integer, String> result = Arrays.asList("a", "bb", "cc").stream()
                .collect(CustomCollectors.toMap(String::length, s -> s, (old, added) -> {
                    seenOld.add(old);
                    return old == null ? added : old + added;
                }));

        assertThat(result).isEqualTo(Map.of(1, "a", 2, "bbcc"));
        assertThat(seenOld).containsExactly(null, null, "bb");
    }

    @Test
    void collectorExposesItsPartsAndCombinesPartialMaps() {
        final Collector<String, Map<Integer, String>, Map<Integer, String>> collector =
                CustomCollectors.toMap(String::length, s -> s);

        final Map<Integer, String> left = new HashMap<>(Map.of(1, "a"));
        final Map<Integer, String> right = new HashMap<>(Map.of(2, "bb"));

        assertThat(collector.combiner().apply(left, right)).isEqualTo(Map.of(1, "a", 2, "bb"));
        assertThat(collector.finisher().apply(left)).isSameAs(left);
        assertThat(collector.supplier().get()).isEmpty();
        assertThat(collector.characteristics()).containsExactly(Collector.Characteristics.IDENTITY_FINISH);
        assertThat(Collections.nCopies(50, "xy").parallelStream().collect(collector)).isEqualTo(Map.of(2, "xy"));
    }
}

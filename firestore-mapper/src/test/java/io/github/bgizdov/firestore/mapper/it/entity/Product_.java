package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Metadata(Product.class)
public class Product_ {

    public static volatile Attribute<Product, String> id;
    public static volatile Attribute<Product, String> name;
    public static volatile Attribute<Product, Money> price;
    public static volatile Attribute<Product, List<Money>> history;
    public static volatile MapAttribute<Product, String, Money> regional;
    public static volatile Attribute<Product, Instant> releasedAt;
    public static volatile Attribute<Product, BigDecimal> weight;
    public static volatile Attribute<Product, Integer> stock;
    public static volatile Attribute<Product, Double> rating;
    public static volatile Attribute<Product, String> category;
}

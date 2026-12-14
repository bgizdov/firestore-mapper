package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Metadata(Product.class)
public class Product_ {

    public static final Attribute<Product, String> id = Attributes.attribute(Product.class, "id");
    public static final Attribute<Product, String> name = Attributes.attribute(Product.class, "name");
    public static final Attribute<Product, Money> price = Attributes.attribute(Product.class, "price");
    public static final Attribute<Product, List<Money>> history = Attributes.attribute(Product.class, "history");
    public static final MapAttribute<Product, String, Money> regional =
            Attributes.mapAttribute(Product.class, "regional");
    public static final Attribute<Product, Instant> releasedAt = Attributes.attribute(Product.class, "releasedAt");
    public static final Attribute<Product, BigDecimal> weight = Attributes.attribute(Product.class, "weight");
    public static final Attribute<Product, Integer> stock = Attributes.attribute(Product.class, "stock");
    public static final Attribute<Product, Double> rating = Attributes.attribute(Product.class, "rating");
    public static final Attribute<Product, String> category = Attributes.attribute(Product.class, "category");
}

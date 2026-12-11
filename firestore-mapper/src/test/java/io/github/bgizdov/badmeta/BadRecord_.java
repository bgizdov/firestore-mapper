package io.github.bgizdov.badmeta;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(BadRecord.class)
public class BadRecord_ {

    public static volatile Attribute<BadRecord, String> name;
}

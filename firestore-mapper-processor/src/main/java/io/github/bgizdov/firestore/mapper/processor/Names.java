package io.github.bgizdov.firestore.mapper.processor;

/**
 * Qualified names of the library types the processor reads or writes. The processor works on names only, so it needs
 * nothing but itself on the processor path and never loads user or library classes.
 */
final class Names {

    static final String ENTITY = "io.github.bgizdov.firestore.mapper.entity.Entity";
    static final String ID = "io.github.bgizdov.firestore.mapper.entity.Id";
    static final String PARENT = "io.github.bgizdov.firestore.mapper.entity.Parent";
    static final String ID_REFERENCE = "io.github.bgizdov.firestore.mapper.entity.IdReference";
    static final String ID_REFERENCE_DEFAULT = "io.github.bgizdov.firestore.mapper.entity.IdReference.DEFAULT";
    static final String CREATE_TIME = "io.github.bgizdov.firestore.mapper.entity.CreateTime";
    static final String UPDATE_TIME = "io.github.bgizdov.firestore.mapper.entity.UpdateTime";
    static final String TRANSIENT = "io.github.bgizdov.firestore.mapper.entity.Transient";
    static final String CONVERT = "io.github.bgizdov.firestore.mapper.convert.Convert";
    static final String METADATA = "io.github.bgizdov.firestore.mapper.metadata.Metadata";
    static final String ATTRIBUTE = "io.github.bgizdov.firestore.mapper.metadata.Attribute";
    static final String MAP_ATTRIBUTE = "io.github.bgizdov.firestore.mapper.metadata.MapAttribute";
    static final String ATTRIBUTES = "io.github.bgizdov.firestore.mapper.metadata.Attributes";
    static final String GENERATOR = "io.github.bgizdov.firestore.mapper.processor.MetadataGenerator";
    static final String GENERATED = "javax.annotation.processing.Generated";
    static final String SUFFIX_OPTION = "firestore.mapper.metadataSuffix";

    private Names() {
    }
}
